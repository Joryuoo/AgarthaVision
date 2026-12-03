package com.agarthavision.domain.usecase.capture

import com.agarthavision.domain.inference.InferenceQueue
import com.agarthavision.domain.repository.InferenceQueueRepository
import javax.inject.Inject

/**
 * The medtech kept the photo they just took: it leaves review and joins the inference queue
 * (14zcqnu1eg2).
 *
 * Until this runs, a captured frame is `InferenceState.AWAITING_REVIEW` and no model sees it.
 * The write is conditional, so a double tap on Keep, or a Keep landing after the photo was
 * retaken, changes nothing and does not wake the queue.
 *
 * Returns `Result<Boolean>` (C4): true when the frame was kept, false when it was no longer
 * awaiting review.
 */
class KeepCapturedFrameUseCase @Inject constructor(
    private val inferenceQueueRepository: InferenceQueueRepository,
    private val inferenceQueue: InferenceQueue,
) {
    suspend operator fun invoke(sampleId: String): Result<Boolean> = runCatching {
        val kept = inferenceQueueRepository.keep(sampleId)
        // After the write, never before: the queue reads the row, so waking it first could find
        // nothing queued and go back to sleep with this frame unseen.
        if (kept) inferenceQueue.notifyQueued()
        kept
    }
}
