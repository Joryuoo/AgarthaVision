---
type: process
status: verified
verified: 2026-12-03
commit: c9d16183
---

# capture

Getting a frame off the microscope and into a state a human can review.

**Input** — a live camera stream and an active session.
**Output** — a `flagged` [`Sample`](../objects/Sample.md) row plus a JPEG on disk, or nothing.

**consumes** [`Session`](../objects/Session.md)
**produces** [`Sample`](../objects/Sample.md) (status `flagged`)

## Movement

1. **Bind the camera.** `CaptureScreen` calls `CameraManager.bindAnalysis` with the
   `FrameSampler` as analyzer. Only `Preview` and `ImageAnalysis` are bound — there is **no
   `ImageCapture` use case**, so there is no hardware shutter (`core/camera/CameraManager.kt`).
   Both use cases are pinned to the same 4:3 aspect-ratio strategy so they share one field of
   view; the analyzer asks for 640×640 with `FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER`, which
   prefers a stream at or above that size so the frame is only ever downscaled. Backpressure
   `KEEP_ONLY_LATEST` (`core/camera/CameraManager.kt`).
2. **Cache every frame, stamped.** `FrameSampler.analyze` converts the `ImageProxy` to JPEG
   bytes and publishes them to `latestFrame` as a `CachedFrame(jpegBytes, elapsedRealtimeMs)`
   on *every* frame (`core/camera/FrameSampler.kt`). The stamp is an `ElapsedClock` reading
   taken as the frame is encoded (`core/util/ElapsedClock.kt`), and it is what lets the read
   end tell a live frame from a leftover — see step 3. That is
   all it does now — there is no timer, no session gate, and no auto-dispatch to inference. It
   runs on a single background thread owned by `CameraManager`, not the main one — encoding
   every frame on the UI thread was visible as preview jank.
   `toJpegBytes` rotates by `imageInfo.rotationDegrees`, centre-crops to a square, then
   downscales to 640 (`core/util/ImageExtensions.kt::toJpegBytes`), so every device posts the same
   geometry. Cropping before scaling is what keeps the image from stretching. A device that
   cannot supply 640 is encoded at its native square size rather than upscaled.
3. **Wait for the tap, and check the frame is live.** Capture is medtech-triggered, one frame
   per field — a fecal smear is read by choosing ~10 likely fields, not by sweeping the slide
   continuously, so the old 2-second timer was removed. The shutter calls
   `CaptureViewModel.onCapture`, which snapshots `latestFrame` and hands the bytes to
   `CaptureFieldUseCase` (`ui/capture/CaptureViewModel.kt`,
   `domain/usecase/capture/CaptureFieldUseCase.kt`). No active session, no frame cached yet,
   **or a frame older than `MAX_FRAME_AGE_MS` (1 s)** sets an error and returns without
   capturing. The last of those is the one that matters: `FrameSampler` is process-scoped and
   nothing resets it, so without the age check a tap arriving before the analyzer had delivered
   a frame for the current binding would record the *previous* session's image under this
   session's id (86d4au2n1). Stale and absent share one message — from the medtech's side both
   mean "the camera isn't ready, tap again". A tap within **750 ms** of the last saved one is
   dropped (`CAPTURE_COOLDOWN_MS` in `CaptureViewModel::saveOnce`): a jittery double-tap once
   saved nine samples of one field in 1.25 s. The save itself runs under `NonCancellable`, so
   leaving the screen mid-save still keeps the frame.
4. **Save it awaiting review, and return.** `CaptureFieldUseCase` builds a `FrameSource.MODEL`
   frame with no predictions and `inference_state = 'awaiting_review'`, saves it (step 5), and
   returns. It waits on no model (14zcqntj6ny) and no longer wakes the inference queue, which
   skips a frame awaiting review (14zcqnu1eg2). Until the medtech keeps it (step 6), no model,
   cloud or on-device, sees the frame
   (`domain/usecase/capture/CaptureFieldUseCase.kt`).
5. **Persist.** The frame goes to `FlaggedFrameStore.add`, which runs
   `PersistFlaggedFrameUseCase`: it writes the JPEG under
   `filesDir/users/{owner}/samples/{sampleId}.jpg` and inserts a `SampleEntity` with
   `status = flagged` and `inference_state = 'awaiting_review'` (`FlaggedFrameStore.kt::add`,
   `PersistFlaggedFrameUseCase.kt::invoke`, `SampleImageStore.kt::persistJpeg`). Owner is the
   cached identity; the code keeps an unowned `local` folder (`UNOWNED_FOLDER`) that mandatory
   login leaves unused. The predictions land in `predictions_json` later, when
   [`infer`](infer.md) completes.
6. **Keep or retake.** The saved photo covers the camera in `CaptureReviewOverlay` with
   **Keep** and **Retake**, and stays until one is tapped: no timeout, no tap-outside dismiss
   (14zcqnu1eg2). Pinch zoom to 5× is there to judge focus.
   - **Keep** runs `KeepCapturedFrameUseCase`: one conditional write, `awaiting_review` →
     `queued` (`SampleDao.kt::keepForInference`), then wakes the inference queue. A second tap
     finds the row already moved and changes nothing. The model output arrives later from
     [`infer`](infer.md); until it does, the frame's empty prediction list is not a clean field.
   - **Retake** asks for confirmation, then deletes the frame through
     `DeleteQueueItemsUseCase` (a hard delete, the frame is unverified). It never reached a
     model and never syncs.

   (`ui/capture/CaptureReviewOverlay.kt`, `CaptureViewModel.kt::onKeep`,
   `::onRetakeConfirmed`, `domain/usecase/capture/KeepCapturedFrameUseCase.kt`.)

## The photo under review

`CaptureState.reviewPhoto` is not held in memory: `CaptureViewModel` reads it from
`FlaggedFrameStore.state` as the oldest frame of the active session still `awaiting_review`. So a
photo left waiting by a killed process, or by leaving the screen, is shown again when the capture
screen comes back, and photos are checked in the order they were taken. While one is under
review the overlay covers the shutter, and `onCapture` refuses a tap that still lands (a hardware
key, TalkBack), so photos cannot stack up unchecked. The connection-loss banner and the error
toast are drawn inside the overlay, so neither is hidden.

A photo can only be kept or retaken in its own session. When the capture screen sees an active
session, `ReleaseAwaitingCapturesUseCase` queues every frame of the signed-in medtech still
`awaiting_review` in any other session (`SampleDao.kt::releaseAwaitingReviewOutsideSession`):
kept, never dropped, and still deletable from the queue.

The bottom-left queue button is a rounded-square thumbnail of the newest frame to verify
(`VerificationQueueButton`), badged with that count. A photo not yet kept is left out of both
(`CaptureScreen.kt`, `CaptureViewModel.kt`).

## One entrance, two outcomes

There is no separate no-model entrance, and the tap no longer decides the outcome. Every kept
photo is queued for a model. Whatever the queue gets decides what the sample is: any model
answer, zero detections included, makes it `ready`, an **AI Capture** (`FrameSource.MODEL`). A
clean field is recorded like any other AI Capture, since a negative result is still a result.
A cancel, or both engines failing until the retry limit, makes it `manual`, a **Manual Capture**
(`FrameSource.MANUAL`). Rows captured before version 23 while the container was unreachable
are manual too. `SubmitVerificationUseCase` handles both, and refuses a sample still pending. Aggregating clean fields as an LPF-density denominator is a separate concern
(86d4a6jxw).

## Discarding

A flagged frame can be dropped before verification: the JPEG is deleted and the row removed
(`DeleteFlaggedSampleUseCase::invoke`, reached from `FlaggedFrameStore.remove` and from the
queue's batch delete). This is the only hard deletion the system permits — a verified sample is
tombstoned instead. See [`delete-sample`](delete-sample.md) and `../../constraints.md` C8.

## Hits

- **The flagged queue is Room-backed, not in-memory.** `FlaggedFrameStore` observes
  `samples WHERE status = 'flagged'` and rebuilds `FlaggedFrame` objects, re-reading the JPEG
  off disk each time (`FlaggedFrameStore.kt::state`, `::toFlaggedFrame`). Any older
  claim that flagged frames are transient and lost on process death is stale.
- **Login is mandatory on first launch.** Because authentication is required before entering
  the app, a valid cached local identity is guaranteed when opening an active patient session
  and capturing frames.
- Inference runs once per kept photo, not per tap and not on a timer. A retaken photo costs no
  inference call, and there is no idle sampling burning the GPU droplet between taps.
- **The frame cache outlives the camera binding, and that is handled at the read end.**
  `FrameSampler` is a `@Singleton` with no session knowledge and no reset — by design. A new
  session, leaving and re-entering the screen, any rebind: all of them leave the previous
  frame resident. The freshness stamp is what makes every one of those paths fail closed,
  including ones nobody enumerated. Adding a reset call instead would only cover the paths
  someone remembered.
- Changing the analysis resolution changes the coordinate space of every bounding box, since
  the server returns pixel coordinates.
- Changing the crop, the aspect-ratio strategy, or `PreviewView.scaleType` breaks
  `CaptureFrameBoundary`. The brackets it draws are only truthful because preview and analysis
  share a field of view and the preview is `FIT_CENTER` — under `FILL_CENTER` the analysed
  region is wider than the display and no on-screen box can mark it
  (`ui/components/CaptureFrameBoundary.kt`, `MicroscopyViewport.kt::MicroscopyViewport`,
  `scaleType = FIT_CENTER`).

## Does not hit

- **Sync.** Nothing in capture talks to Supabase. A flagged sample is purely local until
  [`validate`](validate.md) submits it.
- **LPF density ranges or reports.** Every aggregate query excludes `status = 'flagged'`
  (`grep -n "status != 'flagged'"` over `DetectionDao.kt`, `SampleDao.kt`, `SessionDao.kt`). An
  unverified frame
  counts for nothing — that is `../../constraints.md` C7 enforced structurally.
- **Detection rows.** None exist yet. Predictions live only as cached JSON on the sample until
  a human rules on them.
