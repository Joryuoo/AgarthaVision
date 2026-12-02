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
import com.agarthavision.domain.model.FlaggedFrame
import com.agarthavision.domain.usecase.capture.CaptureFieldUseCase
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
 * and saves it, queued for the background inference queue. Nothing on this screen waits on
 * a model, so there is no busy state (14zcqntj6nz).
 *
 * **Upstream collectors** (wired in `init`):
 * - [sessionManager].state → updates the active-session mirror in [CaptureState].
 * - [flaggedFrameStore].state → mirrors the queue into `flaggedFrames`.
 * - [networkMonitor].status → on `Disconnected`, latches `isConnectionLost = true`.
 *   The latch is cleared **only** by a successful [resumeConnection] probe (per
 *   CONTEXT.md).
 *
 * **Capture confirmation:** each saved tap sets [CaptureState.capturePreview], the photo
 * just taken, which the screen shows as a thumbnail. Opening it moves it to
 * [CaptureState.viewedPhoto] (a photo-only viewer, not the verification sheet). The queue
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
                    // A photo belongs to the smear it was taken in: never carry it across.
                    if (next.activeSessionId != current.activeSessionId) {
                        next.copy(capturePreview = null, viewedPhoto = null)
                    } else {
                        next
                    }
                }
            }
        }

        viewModelScope.launch {
            flaggedFrameStore.state.collect { frames ->
                _state.update { it.copy(flaggedFrames = frames) }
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


    /** Clears the preview, but only if it is still the one [sampleId] names (a newer tap may have replaced it). */
    fun onCapturePreviewDismissed(sampleId: String) {
        _state.update {
            if (it.capturePreview?.sampleId == sampleId) it.copy(capturePreview = null) else it
        }
    }

    /** Moves the preview into the photo viewer. No-op if the preview is no longer [sampleId]. */
    fun onCapturePreviewOpened(sampleId: String) {
        _state.update {
            val preview = it.capturePreview
            if (preview?.sampleId == sampleId) {
                it.copy(capturePreview = null, viewedPhoto = preview)
            } else {
                it
            }
        }
    }

    fun onPhotoViewerDismissed() {
        _state.update { it.copy(viewedPhoto = null) }
    }

    /**
     * Discards the photo open in the viewer, after the screen's confirm dialog. Goes through
     * [DeleteQueueItemsUseCase], so an unreviewed frame is removed outright and anything already
     * verified is tombstoned, the same as deleting it from the queue. The viewer closes either way:
     * on failure it would otherwise cover the error toast, and the photo stays in the queue.
     */
    fun onPhotoDiscarded() {
        val photo = _state.value.viewedPhoto ?: return
        viewModelScope.launch {
            deleteQueueItems(setOf(photo.sampleId)).fold(
                onSuccess = {
                    _state.update {
                        if (it.viewedPhoto?.sampleId == photo.sampleId) it.copy(viewedPhoto = null) else it
                    }
                },
                onFailure = { throwable ->
                    _state.update { it.copy(
                            // Close the viewer too: its backdrop would hide the error toast.
                            viewedPhoto = null,
                            errorMessage = throwable.message ?: "Could not discard the photo.",
                        ) }
                },
            )
        }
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
        if (cached === lastSavedFrame || inCooldown) return
        lastSavedFrame = cached
        lastSavedAtMs = tappedAtMs
        viewModelScope.launch {
            _state.update { it.copy(errorMessage = null) }
            // The save takes milliseconds, so the screen no longer locks around it. It must
            // still finish if the medtech leaves in those milliseconds: a cancelled save would
            // drop a frame they saw the shutter take.
            withContext(NonCancellable) { captureFieldUseCase(sessionId, cached.jpegBytes) }
                .onSuccess { outcome ->
                    // Newer replaces older: the preview always shows the latest tap.
                    _state.update {
                        it.copy(capturePreview = CapturedPhoto(outcome.sampleId, cached.jpegBytes))
                    }
                }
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
 * @property flaggedFrames mirror of [FlaggedFrameStore.state].
 * @property isConnectionLost latched true when [NetworkMonitor] reports
 *   `Disconnected`. NOT auto-cleared on reconnect — only [resumeConnection]
 *   success clears it.
 * @property isProbingConnection true while [resumeConnection] is awaiting a
 *   `/health` probe.
 * @property capturePreview the photo the last tap saved, shown as a transient thumbnail.
 * @property viewedPhoto the photo currently open in the photo-only viewer.
 */
data class CaptureState(
    val activeSessionId: String? = null,
    val activeSessionLabel: String? = null,
    val errorMessage: String? = null,
    val flaggedFrames: List<FlaggedFrame> = emptyList(),
    val isConnectionLost: Boolean = false,
    val isProbingConnection: Boolean = false,
    val capturePreview: CapturedPhoto? = null,
    val viewedPhoto: CapturedPhoto? = null,
)

/**
 * The photo a shutter tap just saved, for the preview thumbnail and the photo viewer.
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
