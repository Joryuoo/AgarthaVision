package com.agarthavision.domain.usecase.capture

import com.agarthavision.data.repository.FlaggedFrameStore
import com.agarthavision.domain.inference.InferenceState
import com.agarthavision.domain.model.FlaggedFrame
import com.agarthavision.domain.model.FrameSource
import com.agarthavision.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Capture saves the frame and returns, awaiting the medtech's keep or retake (14zcqnu1eg2). The
 * use case holds neither an inference engine nor the inference queue, and that is the point: a
 * tap alone never reaches a model.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CaptureFieldUseCaseTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val flaggedFrameStore: FlaggedFrameStore = mock()

    private val useCase = CaptureFieldUseCase(flaggedFrameStore = flaggedFrameStore)

    @Test
    fun `AC1 capture saves a frame awaiting review with no model output yet`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            whenever(flaggedFrameStore.add(any())).thenReturn("sample-1")

            val result = useCase(sessionId = "session-1", jpegBytes = ByteArray(5))

            assertEquals(Result.success(CaptureOutcome("sample-1")), result)

            val frameCaptor = argumentCaptor<FlaggedFrame>()
            verify(flaggedFrameStore).add(frameCaptor.capture())
            val frame = frameCaptor.firstValue
            assertEquals(InferenceState.AWAITING_REVIEW, frame.inferenceState)
            assertEquals(FrameSource.MODEL, frame.source)
            assertTrue(frame.predictions.isEmpty())
            assertNull(frame.inferenceModelVersion)
            assertEquals("session-1", frame.sessionId)
        }

    @Test
    fun `a failed write fails the capture`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            whenever(flaggedFrameStore.add(any())).thenAnswer { error("disk full") }

            val result = useCase(sessionId = "session-1", jpegBytes = ByteArray(5))

            assertTrue(result.isFailure)
        }
}
