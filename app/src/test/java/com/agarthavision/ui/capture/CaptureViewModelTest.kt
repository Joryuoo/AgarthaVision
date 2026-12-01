package com.agarthavision.ui.capture

import com.agarthavision.core.connectivity.NetworkMonitor
import com.agarthavision.core.camera.CachedFrame
import com.agarthavision.core.camera.FrameSampler
import com.agarthavision.core.session.SessionManager
import com.agarthavision.core.session.SessionState
import com.agarthavision.core.util.ElapsedClock
import com.agarthavision.data.local.entity.SessionEntity
import com.agarthavision.domain.inference.Prediction
import com.agarthavision.data.repository.FlaggedFrameStore
import com.agarthavision.domain.model.FlaggedFrame
import com.agarthavision.domain.usecase.capture.CaptureFieldUseCase
import com.agarthavision.domain.usecase.capture.CaptureOutcome
import com.agarthavision.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class CaptureViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val sessionState = MutableStateFlow<SessionState>(SessionState.Idle)
    private val framesState = MutableStateFlow<List<FlaggedFrame>>(emptyList())
    private val networkStatus = MutableStateFlow<NetworkMonitor.Status>(NetworkMonitor.Status.Connected)

    private val sessionManager: SessionManager = mock<SessionManager>().also {
        whenever(it.state).thenReturn(sessionState)
    }
    private val flaggedFrameStore: FlaggedFrameStore = mock<FlaggedFrameStore>().also {
        whenever(it.state).thenReturn(framesState)
    }
    private val latestFrame = MutableStateFlow<CachedFrame?>(null)
    private val frameSampler: FrameSampler = mock<FrameSampler>().also {
        whenever(it.latestFrame).thenReturn(latestFrame)
    }

    /**
     * Settable stand-in for `SystemClock.elapsedRealtime()`. Moving [now] by hand is what
     * lets the staleness tests below run on the plain JVM instead of on Robolectric.
     */
    private var now = 0L
    private val clock = ElapsedClock { now }
    private val networkMonitor: NetworkMonitor = mock<NetworkMonitor>().also {
        whenever(it.status).thenReturn(networkStatus)
    }
    private val captureFieldUseCase: CaptureFieldUseCase = mock()
    private val deleteQueueItems: com.agarthavision.domain.usecase.verify.DeleteQueueItemsUseCase = mock()

    /** Publishes a frame stamped at the current [now]. */
    private fun publishFrame(bytes: ByteArray = ByteArray(4)): ByteArray {
        latestFrame.value = CachedFrame(bytes, now)
        return bytes
    }

    private fun viewModel() = CaptureViewModel(
        sessionManager,
        flaggedFrameStore,
        frameSampler,
        networkMonitor,
        captureFieldUseCase,
        clock,
        deleteQueueItems,
    )

    private fun makeActiveState(): SessionState.Active {
        val entity = SessionEntity(
            sessionId = "session-1",
            userId = "user-1",
            patientId = "patient-1",
            deviceId = "device-1",
            startedAt = Instant.EPOCH.toEpochMilli(),
            label = "Smear 042",
        )
        return SessionState.Active(
            session = entity,
            startedAt = Instant.EPOCH,
        )
    }

    private fun makeFrame(sampleId: String = "sample-1", capturedAt: Instant = Instant.EPOCH) =
        FlaggedFrame(
            sampleId = sampleId,
            sessionId = "session-1",
            capturedAt = capturedAt,
            jpegBytes = ByteArray(4),
            predictions = listOf(Prediction("Ascaris", 0.9f, 100f, 100f, 50f, 50f)),
        )

    @Test
    fun `Disconnected status latches connection-lost banner`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            advanceUntilIdle()

            networkStatus.value = NetworkMonitor.Status.Disconnected
            advanceUntilIdle()

            assertTrue(vm.state.value.isConnectionLost)
        }

    @Test
    fun `subsequent Connected status does not auto-clear banner`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            advanceUntilIdle()

            networkStatus.value = NetworkMonitor.Status.Disconnected
            advanceUntilIdle()

            networkStatus.value = NetworkMonitor.Status.Connected
            advanceUntilIdle()

            assertTrue(vm.state.value.isConnectionLost)
        }

    @Test
    fun `resumeConnection on successful probe clears banner`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            whenever(networkMonitor.probe()).thenReturn(true)
            val vm = viewModel()
            sessionState.value = makeActiveState()
            advanceUntilIdle()
            networkStatus.value = NetworkMonitor.Status.Disconnected
            advanceUntilIdle()
            assertTrue(vm.state.value.isConnectionLost)

            vm.resumeConnection()
            advanceUntilIdle()

            assertEquals(false, vm.state.value.isConnectionLost)
            assertEquals(false, vm.state.value.isProbingConnection)
        }

    @Test
    fun `resumeConnection on failed probe keeps banner visible`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            whenever(networkMonitor.probe()).thenReturn(false)
            val vm = viewModel()
            sessionState.value = makeActiveState()
            advanceUntilIdle()
            networkStatus.value = NetworkMonitor.Status.Disconnected
            advanceUntilIdle()

            vm.resumeConnection()
            advanceUntilIdle()

            assertTrue(vm.state.value.isConnectionLost)
            assertEquals(false, vm.state.value.isProbingConnection)
        }

    /** Taps once and returns the state, with the use case answering [sampleId] for [bytes]. */
    private suspend fun kotlinx.coroutines.test.TestScope.captureOnce(
        vm: CaptureViewModel,
        sampleId: String,
        bytes: ByteArray = publishFrame(),
    ): ByteArray {
        whenever(captureFieldUseCase.invoke("session-1", bytes))
            .thenReturn(Result.success(CaptureOutcome(sampleId)))
        vm.onCapture()
        advanceUntilIdle()
        return bytes
    }

    @Test
    fun `onCapturePreviewDismissed with a mismatched id is a no-op`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            advanceUntilIdle()
            captureOnce(vm, "sample-1")

            vm.onCapturePreviewDismissed("sample-other")

            assertEquals("sample-1", vm.state.value.capturePreview?.sampleId)
        }

    @Test
    fun `onCapturePreviewDismissed with the matching id clears the preview`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            advanceUntilIdle()
            captureOnce(vm, "sample-1")

            vm.onCapturePreviewDismissed("sample-1")

            assertNull(vm.state.value.capturePreview)
        }

    @Test
    fun `onCapturePreviewOpened moves the preview to viewedPhoto`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            advanceUntilIdle()
            captureOnce(vm, "sample-1")

            vm.onCapturePreviewOpened("sample-1")

            assertNull(vm.state.value.capturePreview)
            assertEquals("sample-1", vm.state.value.viewedPhoto?.sampleId)
        }

    @Test
    fun `onCapturePreviewOpened with a mismatched id is a no-op`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            advanceUntilIdle()
            captureOnce(vm, "sample-1")

            vm.onCapturePreviewOpened("sample-other")

            assertEquals("sample-1", vm.state.value.capturePreview?.sampleId)
            assertNull(vm.state.value.viewedPhoto)
        }

    @Test
    fun `onPhotoViewerDismissed clears viewedPhoto`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            advanceUntilIdle()
            captureOnce(vm, "sample-1")
            vm.onCapturePreviewOpened("sample-1")
            assertNotNull(vm.state.value.viewedPhoto)

            vm.onPhotoViewerDismissed()

            assertNull(vm.state.value.viewedPhoto)
        }

    @Test
    fun `onPhotoDiscarded deletes the viewed sample and closes the viewer`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            whenever(deleteQueueItems(setOf("sample-1")))
                .thenReturn(Result.success(com.agarthavision.domain.usecase.verify.DeleteSummary(1, 0)))
            val vm = viewModel()
            sessionState.value = makeActiveState()
            advanceUntilIdle()
            captureOnce(vm, "sample-1")
            vm.onCapturePreviewOpened("sample-1")

            vm.onPhotoDiscarded()
            advanceUntilIdle()

            org.mockito.kotlin.verify(deleteQueueItems)(setOf("sample-1"))
            assertNull(vm.state.value.viewedPhoto)
        }

    @Test
    fun `onPhotoDiscarded keeps the viewer open and reports the error on failure`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            whenever(deleteQueueItems(setOf("sample-1")))
                .thenReturn(Result.failure(IllegalStateException("disk full")))
            val vm = viewModel()
            sessionState.value = makeActiveState()
            advanceUntilIdle()
            captureOnce(vm, "sample-1")
            vm.onCapturePreviewOpened("sample-1")

            vm.onPhotoDiscarded()
            advanceUntilIdle()

            assertNotNull(vm.state.value.viewedPhoto)
            assertEquals("disk full", vm.state.value.errorMessage)
        }

    @Test
    fun `a session change clears the preview and the viewed photo`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            advanceUntilIdle()
            captureOnce(vm, "sample-1")
            now += CAPTURE_COOLDOWN_MS
            captureOnce(vm, "sample-2", publishFrame(byteArrayOf(9, 9, 9, 9)))
            vm.onCapturePreviewOpened("sample-2")
            now += CAPTURE_COOLDOWN_MS
            captureOnce(vm, "sample-3", publishFrame(byteArrayOf(7, 7, 7, 7)))
            assertNotNull(vm.state.value.capturePreview)
            assertNotNull(vm.state.value.viewedPhoto)

            sessionState.value = SessionState.Idle
            advanceUntilIdle()

            assertNull(vm.state.value.capturePreview)
            assertNull(vm.state.value.viewedPhoto)
        }

    @Test
    fun `onCapture with no active session sets an error and does not call the use case`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            publishFrame()

            vm.onCapture()
            advanceUntilIdle()

            assertNotNull(vm.state.value.errorMessage)
            verify(captureFieldUseCase, never()).invoke(org.mockito.kotlin.any(), org.mockito.kotlin.any())
        }

    @Test
    fun `onCapture with no cached frame sets an error and does not call the use case`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            advanceUntilIdle()

            vm.onCapture()
            advanceUntilIdle()

            assertNotNull(vm.state.value.errorMessage)
            verify(captureFieldUseCase, never()).invoke(org.mockito.kotlin.any(), org.mockito.kotlin.any())
        }

    @Test
    fun `onCapture snapshots the cached frame and routes it through the use case`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            val bytes = publishFrame()
            whenever(captureFieldUseCase.invoke("session-1", bytes))
                .thenReturn(Result.success(CaptureOutcome("sample-1")))
            advanceUntilIdle()

            vm.onCapture()
            advanceUntilIdle()

            verify(captureFieldUseCase).invoke("session-1", bytes)
            assertNull(vm.state.value.errorMessage)
            assertEquals("sample-1", vm.state.value.capturePreview?.sampleId)
            assertTrue(bytes.contentEquals(vm.state.value.capturePreview?.jpegBytes))
        }

    /**
     * The regression this guard exists for. `FrameSampler` is process-scoped, so the last
     * frame of the previous session is still sitting in the cache when the next one starts.
     * A tap landing before the analyzer delivers a frame for the new binding must be
     * refused — recording it would file one patient's image under another's session, and
     * C8 makes that permanent once it is verified.
     */
    @Test
    fun `onCapture rejects a frame older than the freshness window`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            publishFrame()
            advanceUntilIdle()

            now += STALE_FRAME_AGE_MS

            vm.onCapture()
            advanceUntilIdle()

            assertNotNull(vm.state.value.errorMessage)
            verify(captureFieldUseCase, never()).invoke(org.mockito.kotlin.any(), org.mockito.kotlin.any())
        }

    /**
     * Pins the comparison to `>` rather than `>=`: a frame sitting exactly on the boundary
     * is still live. Without this, tightening the operator would pass silently.
     */
    @Test
    fun `onCapture accepts a frame exactly at the freshness boundary`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            val bytes = publishFrame()
            whenever(captureFieldUseCase.invoke("session-1", bytes))
                .thenReturn(Result.success(CaptureOutcome("sample-1")))
            advanceUntilIdle()

            now += MAX_FRAME_AGE_MS

            vm.onCapture()
            advanceUntilIdle()

            verify(captureFieldUseCase).invoke("session-1", bytes)
            assertNull(vm.state.value.errorMessage)
        }

    /**
     * Every successful tap is confirmed, and the preview carries the row that tap wrote and
     * the exact bytes that were saved.
     */
    @Test
    fun `onCapture sets a preview carrying the row it wrote`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            val bytes = publishFrame()
            advanceUntilIdle()

            captureOnce(vm, "sample-7", bytes)

            val preview = vm.state.value.capturePreview
            assertEquals("sample-7", preview?.sampleId)
            assertTrue(bytes.contentEquals(preview?.jpegBytes))
        }

    /**
     * Capture no longer waits on a model, so nothing holds the shutter between taps
     * (14zcqntj6nz). Two taps a cooldown apart are two saved frames; the newer preview replaces
     * the older.
     */
    @Test
    fun `a newer capture replaces the preview`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            advanceUntilIdle()

            captureOnce(vm, "sample-1")
            assertEquals("sample-1", vm.state.value.capturePreview?.sampleId)
            now += CAPTURE_COOLDOWN_MS
            captureOnce(vm, "sample-2", publishFrame(byteArrayOf(1, 2, 3, 4)))

            assertEquals("sample-2", vm.state.value.capturePreview?.sampleId)
        }

    /**
     * With no busy lock on the shutter, a double tap lands before the analyzer has replaced the
     * cached frame. Saving it twice would put one field in the queue as two samples.
     */
    @Test
    fun `a double tap on one cached frame saves it once`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            val bytes = publishFrame()
            whenever(captureFieldUseCase.invoke("session-1", bytes))
                .thenReturn(Result.success(CaptureOutcome("sample-1")))
            advanceUntilIdle()

            vm.onCapture()
            vm.onCapture()
            advanceUntilIdle()

            verify(captureFieldUseCase, times(1)).invoke("session-1", bytes)
        }

    /**
     * The analyzer replaces the cached frame every ~33 ms, so a fast double tap or a burst lands
     * on new, near-identical frames. Only the first tap inside the cooldown is saved.
     */
    @Test
    fun `taps inside the cooldown save only the first, even on a new frame`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            val first = publishFrame()
            whenever(captureFieldUseCase.invoke(org.mockito.kotlin.any(), org.mockito.kotlin.any()))
                .thenReturn(Result.success(CaptureOutcome("sample-1")))
            advanceUntilIdle()

            vm.onCapture()
            now += CAPTURE_COOLDOWN_MS - 1
            publishFrame(byteArrayOf(1, 2, 3, 4))
            vm.onCapture()
            advanceUntilIdle()

            verify(captureFieldUseCase, times(1)).invoke(org.mockito.kotlin.any(), org.mockito.kotlin.any())
            verify(captureFieldUseCase).invoke("session-1", first)
        }

    /** A save that failed wrote nothing, so tapping again on the same frame must retry it. */
    @Test
    fun `a failed save lets the same frame be tried again`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            val bytes = publishFrame()
            whenever(captureFieldUseCase.invoke("session-1", bytes)).thenReturn(
                Result.failure(IllegalStateException("disk full")),
                Result.success(CaptureOutcome("sample-1")),
            )
            advanceUntilIdle()

            vm.onCapture()
            advanceUntilIdle()
            vm.onCapture()
            advanceUntilIdle()

            verify(captureFieldUseCase, times(2)).invoke("session-1", bytes)
        }

    /**
     * The queue is a live Room query and its head moves without anyone tapping anything.
     * Nobody tapped the shutter here, so no preview may appear.
     */
    @Test
    fun `a queue that reshuffles on its own shows no preview`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            val vm = viewModel()
            sessionState.value = makeActiveState()
            val older = makeFrame(sampleId = "sample-older", capturedAt = Instant.EPOCH)
            val newer = makeFrame(sampleId = "sample-newer", capturedAt = Instant.ofEpochSecond(30))
            advanceUntilIdle()

            framesState.value = listOf(newer, older)
            advanceUntilIdle()
            framesState.value = listOf(older)
            advanceUntilIdle()

            assertNull(vm.state.value.capturePreview)
        }

    private companion object {
        /** Mirrors `CaptureViewModel.MAX_FRAME_AGE_MS`, which is private to that class. */
        private const val MAX_FRAME_AGE_MS = 1_000L

        /** Comfortably past the window — the gap a real session change leaves. */
        private const val STALE_FRAME_AGE_MS = 5_000L

        /** Mirrors `CaptureViewModel.CAPTURE_COOLDOWN_MS`, which is private to that class. */
        private const val CAPTURE_COOLDOWN_MS = 750L
    }
}
