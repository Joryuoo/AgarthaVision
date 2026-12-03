package com.agarthavision.domain.usecase.capture

import com.agarthavision.domain.inference.InferenceQueue
import com.agarthavision.domain.repository.AuthRepository
import com.agarthavision.domain.repository.InferenceQueueRepository
import javax.inject.Inject

/**
 * Keeps every photo still awaiting review outside the active session (14zcqnu1eg2).
 *
 * A photo is kept or retaken on the capture screen of the session it was taken in. If the
 * medtech moves to another session with one still waiting, nothing would ever show it again and
 * it would sit unread forever. Releasing it sends it to the inference queue as if it had been
 * kept: a photo the medtech took is never silently dropped, and a poor one can still be deleted
 * from the verification queue.
 *
 * Scoped to the signed-in medtech's own frames. Returns `Result<Int>` (C4): how many were
 * released.
 */
class ReleaseAwaitingCapturesUseCase @Inject constructor(
    private val inferenceQueueRepository: InferenceQueueRepository,
    private val authRepository: AuthRepository,
    private val inferenceQueue: InferenceQueue,
) {
    suspend operator fun invoke(activeSessionId: String): Result<Int> = runCatching {
        // Cached identity, like FlaggedFrameStore: the live Supabase id is null offline.
        val userId = authRepository.currentLocalUserId()
        val released = inferenceQueueRepository.releaseAwaitingReview(activeSessionId, userId)
        if (released > 0) inferenceQueue.notifyQueued()
        released
    }
}
