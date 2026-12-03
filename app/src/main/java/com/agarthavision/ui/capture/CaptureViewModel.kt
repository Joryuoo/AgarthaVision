package com.agarthavision.ui.capture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.agarthavision.core.camera.CachedFrame
import com.agarthavision.core.camera.FrameSampler
import com.agarthavision.core.connectivity.NetworkMonitor
import com.agarthavision.core.session.SessionManager
import com.agarthavision.core.session.SessionState
import com.agarthavision.core.util.ElapsedClock
import com.agarthavision.data.repository.FlaggedFrameStore
import com.agarthavision.domain.inference.InferenceState
import com.agarthavision.domain.model.FlaggedFrame
import com.agarthavision.domain.usecase.capture.CaptureFieldUseCase
import com.agarthavision.domain.usecase.capture.KeepCapturedFrameUseCase
import com.agarthavision.domain.usecase.capture.ReleaseAwaitingCapturesUseCase
import com.agarthavision.domain.usecase.verify.DeleteQueueItemsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * State holder for the Capture screen.
 *
 * Per ADR-005, the active session = the medtech's open smear. The screen has no
 * Start/Stop control any more; the picker creates sessions, and only [endSession]
 * closes one. Capture is medtech-triggered (Track 2.13): there is no auto-timer or
 * inference pause/resume sub-state any more — [onCapture] snapshots the cached frame
 * and saves it, awaiting review. Nothing on this screen waits on a model, so there is no busy
 * state (14zcqntj6nz).
 *
 * **Upstream collectors** (wired in `init`):
 * - [sessionManager].state → updates the active-session mirror in [CaptureState].
 * - [flaggedFrameStore].state → mirrors the queue into `flaggedFrames`.
 * - [networkMonitor].status → on `Disconnected`, latches `isConnectionLost = true`.
 *   The latch is cleared **only** by a successful [resumeConnection] probe (per
 *   CONTEXT.md).
 *
 * **Keep or retake (14zcqnu1eg2):** every saved tap is a frame awaiting review, and
 * [CaptureState.reviewPhoto] is the oldest one in the active session. The screen shows it over
 * the camera with Keep ([onKeep]: to the inference queue) and Retake ([onRetakeConfirmed]:
 * deleted, never inferred). The photo is read from the store rather than held here, so one
 * left waiting by a killed process is shown again when the screen comes back. One left waiting
 * in another session is released to the queue ([ReleaseAwaitingCapturesUseCase]). The queue
 * lives on its own route (`VerificationQueueScreen` + `VerificationQueueViewModel`); Capture
 * navigates there via a callback.
 *
 * See CONTEXT.md.
 */
@HiltViewModel
@Suppress("LongParameterList") // Hilt-injected collaborators; each is a distinct dependency.
class CaptureViewModel @Inject constructor(
    private val sessionManager: SessionManager,
    private val flaggedFrameStore: FlaggedFrameStore,
    private val frameSampler: FrameSampler,
    private val networkMonitor: NetworkMonitor,
    private val captureFieldUseCase: CaptureFieldUseCase,
    private val clock: ElapsedClock,
    private val deleteQueueItems: DeleteQueueItemsUseCase,
    private val keepCapturedFrame: KeepCapturedFrameUseCase,
    private val releaseAwaitingCaptures: ReleaseAwaitingCapturesUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(CaptureState())
    val state: StateFlow<CaptureState> = _state.asStateFlow()

    /** The cached frame the last tap saved, compared by identity. See [saveOnce]. */
    private var lastSavedFrame: CachedFrame? = null

    /** When the last saved tap landed, on [clock]. See [saveOnce]. */
    private var lastSavedAtMs: Long? = null

    init {
        // The /health poll runs only while a capture screen is mounted. Gating it on the
        // session instead would now mean polling forever, since sessions never end.
        networkMonitor.acquire()

        viewModelScope.launch {
            sessionManager.state.collect { sessionState ->
                _state.update { current ->
                    val next = when (sessionState) {
                        SessionState.Idle -> current.copy(
                            activeSessionId = null,
                            activeSessionLabel = null,
                        )
                        is SessionState.Active -> current.copy(
                            activeSessionId = sessionState.session.sessionId,
                            activeSessionLabel = sessionState.session.label,
                        )
                    }
                    // A photo belongs to the smear it was taken in: never carry it across. The
                    // store re-emits for the new session and sets the next one, if any.
                    if (next.activeSessionId != current.activeSessionId) {
                        next.copy(reviewPhoto = null)
                    } else {
                        next
                    }
                }
                (sessionState as? SessionState.Active)?.session?.sessionId?.let(::releaseOtherSessions)
            }
        }

        viewModelScope.launch {
            flaggedFrameStore.state.collect { frames ->
                val (awaiting, reviewable) = frames.partition {
                    it.inferenceState == InferenceState.AWAITING_REVIEW
                }
                // Oldest first, so photos are checked in the order they were taken.
                val next = awaiting.minWithOrNull(compareBy<FlaggedFrame> { it.capturedAt }.thenBy { it.sampleId })
                _state.update { current ->
                    current.copy(
                        // The badge and thumbnail count frames to verify; a photo not yet kept
                        // is not one.
                        flaggedFrames = reviewable,
                        reviewPhoto = next?.let { frame ->
                            // Same id: keep the bytes already shown, so a re-read cannot flicker.
                            current.reviewPhoto?.takeIf { it.sampleId == frame.sampleId }
                                ?: CapturedPhoto(frame.sampleId, frame.jpegBytes)
                        },
                    )
                }
            }
        }

        viewModelScope.launch {
            networkMonitor.status.collect { status ->
                if (status is NetworkMonitor.Status.Disconnected) {
                    _state.update { it.copy(isConnectionLost = true) }
                }
                // Do NOT clear isConnectionLost on Connected — only resumeConnection() success clears it
            }
        }
    }


    /**
     * Keeps the photo under review: it leaves review and joins the background inference queue.
     * The store then re-emits and the screen returns to the camera, or shows the next photo
     * waiting. A second tap on the same photo finds it already kept and changes nothing.
     */
    fun onKeep() {
        val photo = _state.value.reviewPhoto ?: return
        viewModelScope.launch {
            keepCapturedFrame(photo.sampleId).onFailure { throwable ->
                _state.update { it.copy(errorMessage = throwable.message ?: "Could not keep the photo.") }
            }
        }
    }

    /**
     * Deletes the photo under review, after the screen's confirm dialog. It was never queued, so
     * no model sees it and nothing syncs. Goes through [DeleteQueueItemsUseCase], which
     * hard-deletes an unverified frame. On failure the photo stays under review and the error is
     * shown.
     */
    fun onRetakeConfirmed() {
        val photo = _state.value.reviewPhoto ?: return
        viewModelScope.launch {
            deleteQueueItems(setOf(photo.sampleId)).onFailure { throwable ->
                _state.update { it.copy(errorMessage = throwable.message ?: "Could not delete the photo.") }
            }
        }
    }

    /** Keeps photos left awaiting review in any session other than [activeSessionId]. */
    private fun releaseOtherSessions(activeSessionId: String) {
        viewModelScope.launch { releaseAwaitingCaptures(activeSessionId) }
    }

    /**
     * Snapshots the cached frame and saves it, queued for a model output that the background
     * inference queue produces later: cloud first, the on-device model as the fallback. Nothing
     * here waits on a model. See [CaptureFieldUseCase].
     *
     * The cached frame must be **fresh**, not merely present. `FrameSampler` is process-
     * scoped and its cache survives a session change, a screen exit and a camera rebind, so
     * a tap landing before the analyzer has delivered a frame for the current binding would
     * otherwise record the *previous* session's image under this session's id — and here a
     * session is a patient. Anything older than [MAX_FRAME_AGE_MS] is refused with the same
     * "waiting for a live frame" message as no frame at all; from the medtech's side the
     * two cases are one thing, "the camera isn't ready, tap again".
     */
    fun onCapture() {
        val sessionId = _state.value.activeSessionId
        if (sessionId == null) {
            _state.update { it.copy(errorMessage = "No active session available.") }
            return
        }
        val cached = frameSampler.latestFrame.value
        if (cached == null || clock.elapsedRealtimeMs() - cached.elapsedRealtimeMs > MAX_FRAME_AGE_MS) {
            _state.update { it.copy(errorMessage = "Waiting for a live frame.") }
            return
        }
        saveOnce(sessionId, cached)
    }

    /**
     * Saves [cached] unless the last tap already saved it, or landed less than
     * [CAPTURE_COOLDOWN_MS] ago.
     *
     * Nothing locks the shutter between taps any more. Refusing the same cached frame twice is
     * not enough on its own: the analyzer replaces the frame about every 33 ms, so the second
     * tap of a double tap usually finds a new, near-identical frame, and rapid tapping saved
     * nine samples of one field in 1.25 s on a Redmi Note 11. The cooldown drops those extra
     * taps. It is far shorter than moving the slide to a new field, so it never costs a
     * deliberate capture.
     */
    private fun saveOnce(sessionId: String, cached: CachedFrame) {
        val tappedAtMs = clock.elapsedRealtimeMs()
        val inCooldown = lastSavedAtMs?.let { tappedAtMs - it < CAPTURE_COOLDOWN_MS } == true
        // One photo at a time: the review covers the shutter, and a tap that still lands (a
        // hardware key, TalkBack) must not stack a second photo behind the first (14zcqnu1eg2).
        val underReview = _state.value.reviewPhoto != null
        if (cached === lastSavedFrame || inCooldown || underReview) return
        lastSavedFrame = cached
        lastSavedAtMs = tappedAtMs
        viewModelScope.launch {
            _state.update { it.copy(errorMessage = null) }
            // The save takes milliseconds, so the screen no longer locks around it. It must
            // still finish if the medtech leaves in those milliseconds: a cancelled save would
            // drop a frame they saw the shutter take.
            // Success needs nothing here: the saved row is awaiting review, and the store's
            // re-emission puts it under review.
            withContext(NonCancellable) { captureFieldUseCase(sessionId, cached.jpegBytes) }
                .onFailure { throwable ->
                    // Nothing was saved, so the same frame may be tried again, at once.
                    if (lastSavedFrame === cached) {
                        lastSavedFrame = null
                        lastSavedAtMs = null
                    }
                    _state.update { it.copy(errorMessage = throwable.message ?: "Capture failed.") }
                }
        }
    }

    /**
     * Clears [CaptureState.errorMessage] once the screen has surfaced it (as a toast),
     * so the same error can fire again on the next tap.
     */
    override fun onCleared() {
        networkMonitor.release()
        super.onCleared()
    }

    fun clearErrorMessage() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun resumeConnection() {
        viewModelScope.launch {
            _state.update { it.copy(isProbingConnection = true) }
            val healthy = networkMonitor.probe()
            if (healthy) {
                _state.update { it.copy(isConnectionLost = false, isProbingConnection = false) }
            } else {
                _state.update { it.copy(isProbingConnection = false) }
            }
        }
    }

    private companion object {
        /**
         * How old a cached frame may be and still be captured.
         *
         * A bound analyzer delivers roughly 30 frames a second, so a genuinely live frame is
         * never more than about 33 ms old — a full second is unreachable while the camera is
         * running. Every stale path, meanwhile, leaves a gap far longer than this: a new
         * session, re-entering the screen, a camera rebind, a permission re-grant. So the
         * threshold costs nothing in normal use and fails closed in all of them.
         */
        private const val MAX_FRAME_AGE_MS = 1_000L

        /**
         * The shortest gap between two saved taps. Long enough to drop a double tap or a burst
         * (about 150 ms apart when tapping fast), short enough that moving to the next field,
         * which takes well over a second, is never refused.
         */
        private const val CAPTURE_COOLDOWN_MS = 750L
    }
}


/**
 * Immutable UI state surface for the Capture screen.
 *
 * @property activeSessionId Room sessionId of the active smear (null when idle).
 * @property activeSessionLabel the smear label entered in the picker, shown in
 *   the top app bar / REC badge area for orientation.
 * @property errorMessage transient error surfaced as a toast, then cleared via
 *   [CaptureViewModel.clearErrorMessage].
 * @property flaggedFrames frames in the active session waiting to be verified: the store's frames
 *   minus any photo not yet kept.
 * @property isConnectionLost latched true when [NetworkMonitor] reports
 *   `Disconnected`. NOT auto-cleared on reconnect — only [resumeConnection]
 *   success clears it.
 * @property isProbingConnection true while [resumeConnection] is awaiting a
 *   `/health` probe.
 * @property reviewPhoto the oldest photo in the active session awaiting keep or retake, shown over
 *   the camera until the medtech answers. Null when nothing is waiting.
 */
data class CaptureState(
    val activeSessionId: String? = null,
    val activeSessionLabel: String? = null,
    val errorMessage: String? = null,
    val flaggedFrames: List<FlaggedFrame> = emptyList(),
    val isConnectionLost: Boolean = false,
    val isProbingConnection: Boolean = false,
    val reviewPhoto: CapturedPhoto? = null,
)

/**
 * A photo a shutter tap saved, shown for keep or retake.
 *
 * Equality is by [sampleId] alone, like [FlaggedFrame]: array equality is by reference, so
 * comparing the bytes would make a photo unequal to itself. The id is the row's primary key.
 */
data class CapturedPhoto(val sampleId: String, val jpegBytes: ByteArray) {
    override fun equals(other: Any?): Boolean =
        this === other || (other is CapturedPhoto && sampleId == other.sampleId)

    override fun hashCode(): Int = sampleId.hashCode()

    override fun toString(): String = "CapturedPhoto(sampleId=$sampleId)"
}
