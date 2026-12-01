---
type: process
status: verified
verified: 2026-11-05
commit: 2cc16989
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
4. **Queue it for a model, and return.** `CaptureFieldUseCase` builds a `FrameSource.MODEL`
   frame with no predictions and `inference_state = 'queued'`, saves it (step 5), wakes the
   inference queue, and returns. It waits on no model (14zcqntj6ny). The model output arrives
   later from the background queue, cloud first with the on-device model as the fallback; what
   happens there is [`infer`](infer.md). Until it does, the frame's empty prediction list is not
   a clean field.
   (`domain/usecase/capture/CaptureFieldUseCase.kt`).
5. **Persist.** The frame goes to `FlaggedFrameStore.add`, which runs
   `PersistFlaggedFrameUseCase`: it writes the JPEG under
   `filesDir/users/{owner}/samples/{sampleId}.jpg` and inserts a `SampleEntity` with
   `status = flagged` and `inference_state = 'queued'` (`FlaggedFrameStore.kt::add`,
   `PersistFlaggedFrameUseCase.kt::invoke`, `SampleImageStore.kt::persistJpeg`). Owner is the
   cached identity; the code keeps an unowned `local` folder (`UNOWNED_FOLDER`) that mandatory
   login leaves unused. The predictions land in `predictions_json` later, when
   [`infer`](infer.md) completes.

## Confirmation and gallery thumbnail

The tap is confirmed by a preview thumbnail of the exact photo just saved, bottom-left above the
gallery thumbnail, not by a toast. `CaptureViewModel.saveOnce` sets `CaptureState.capturePreview`
to a `CapturedPhoto(sampleId, jpegBytes)` (newer replaces older). `CapturePhotoPreview` shows it
and auto-dismisses after an accessibility-aware timeout (4 s base); a tap moves it to
`viewedPhoto`, which opens `PhotoViewerOverlay` (photo only, pinch zoom, not the verification
sheet). Both clear when the active session changes. The bottom-left queue button is now a
rounded-square thumbnail of the newest unreviewed frame (`VerificationQueueButton`), still
badged with the unreviewed count. Inference timing is unchanged
(`ui/capture/CapturePhotoPreview.kt`, `PhotoViewerOverlay.kt`, `CaptureScreen.kt`).

## One entrance, two outcomes

There is no separate no-model entrance, and the tap no longer decides the outcome. Every tap
queues the frame for a model. Whatever the queue gets decides what the sample is: any model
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
- Inference now runs once per shutter tap, not on a timer. A field costs exactly one
  inference call; there is no idle sampling burning the GPU droplet between taps.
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
