package com.agarthavision.domain.usecase.capture

import com.agarthavision.domain.inference.InferenceQueue
import com.agarthavision.domain.repository.AuthRepository
import com.agarthavision.domain.repository.InferenceQueueRepository
import com.agarthavision.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/** Photos left waiting in another session are kept, never stranded (14zcqnu1eg2, AC5). */
@OptIn(ExperimentalCoroutinesApi::class)
class ReleaseAwaitingCapturesUseCaseTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository: InferenceQueueRepository = mock()
    private val authRepository: AuthRepository = mock()
    private val inferenceQueue: InferenceQueue = mock()
    private val useCase = ReleaseAwaitingCapturesUseCase(repository, authRepository, inferenceQueue)

    @Test
    fun `AC5 photos waiting outside the active session are released for the signed-in medtech`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            whenever(authRepository.currentLocalUserId()).thenReturn("user-1")
            whenever(repository.releaseAwaitingReview("session-2", "user-1")).thenReturn(2)

            assertEquals(Result.success(2), useCase("session-2"))

            verify(repository).releaseAwaitingReview("session-2", "user-1")
            verify(inferenceQueue).notifyQueued()
        }

    @Test
    fun `nothing to release does not wake the queue`() =
        runTest(mainDispatcherRule.testDispatcher.scheduler) {
            whenever(authRepository.currentLocalUserId()).thenReturn("user-1")
            whenever(repository.releaseAwaitingReview("session-2", "user-1")).thenReturn(0)

            assertEquals(Result.success(0), useCase("session-2"))

            verify(inferenceQueue, never()).notifyQueued()
        }
}
