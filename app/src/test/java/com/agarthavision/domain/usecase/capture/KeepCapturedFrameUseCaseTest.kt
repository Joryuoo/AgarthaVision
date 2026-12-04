package com.agarthavision.domain.usecase.capture

import com.agarthavision.domain.inference.InferenceQueue
import com.agarthavision.domain.repository.InferenceQueueRepository
import com.agarthavision.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/** Keep moves a reviewed photo into the inference queue (14zcqnu1eg2, AC3). */
@OptIn(ExperimentalCoroutinesApi::class)
class KeepCapturedFrameUseCaseTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository: InferenceQueueRepository = mock()
    private val inferenceQueue: InferenceQueue = mock()
    private val useCase = KeepCapturedFrameUseCase(repository, inferenceQueue)

    @Test
    fun `AC3 keeping a photo queues it and wakes the queue after the write`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            whenever(repository.keep("sample-1")).thenReturn(true)

            assertEquals(Result.success(true), useCase("sample-1"))

            inOrder(repository, inferenceQueue) {
                verify(repository).keep("sample-1")
                verify(inferenceQueue).notifyQueued()
            }
        }

    @Test
    fun `AC3 a second keep on the same photo changes nothing and does not wake the queue`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            whenever(repository.keep("sample-1")).thenReturn(false)

            assertEquals(Result.success(false), useCase("sample-1"))

            verify(inferenceQueue, never()).notifyQueued()
        }

    @Test
    fun `a failed write is reported and does not wake the queue`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            whenever(repository.keep("sample-1")).thenAnswer { error("db closed") }

            assertTrue(useCase("sample-1").isFailure)

            verify(inferenceQueue, never()).notifyQueued()
        }
}
