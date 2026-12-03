package com.agarthavision.domain.inference

/**
 * Where a captured frame is in getting its model output.
 *
 * Capture no longer waits on a model, and no longer sends every tap to one either: it saves the
 * sample as [AWAITING_REVIEW] and the medtech keeps or retakes it on the capture screen
 * (14zcqnu1eg2). Keeping it moves it to [QUEUED], and the background inference queue moves it on
 * from there. A frame goes [AWAITING_REVIEW] → [QUEUED] → [IN_INFERENCE] → [READY], or ends at
 * [MANUAL] when there will never be a model output for it. A retaken frame is deleted outright.
 *
 * **Only [READY] carries a model's answer.** A pending frame also has zero predictions, and zero
 * predictions on a [READY] frame is a real clean field. Anything that reads "no boxes" as "no
 * eggs" has to ask this first — see [isPending].
 *
 * Stored in `samples.inference_state` as [value]. Local only: Supabase never sees it, because a
 * pending sample is never verified and so never synced.
 */
enum class InferenceState(val value: String) {
    /**
     * Just captured, waiting for the medtech to keep or retake it. The inference queue skips it:
     * no model, cloud or on-device, sees a frame the medtech has not kept.
     */
    AWAITING_REVIEW("awaiting_review"),

    /** Kept and waiting its turn. Nothing has been asked of any model yet. */
    QUEUED("queued"),

    /** The one frame the queue is running right now, on the cloud or on this phone. */
    IN_INFERENCE("in_inference"),

    /** A model answered. The predictions on the row are its output, possibly empty. */
    READY("ready"),

    /**
     * No model output, and there never will be: the medtech cancelled inference, both engines
     * kept failing until the retry limit, or the frame was captured before the queue existed
     * with the container unreachable.
     */
    MANUAL("manual"),
    ;

    /** True while a model output may still arrive: the frame must not be read or verified yet. */
    val isPending: Boolean
        get() = this == AWAITING_REVIEW || this == QUEUED || this == IN_INFERENCE

    companion object {
        fun fromValue(value: String?): InferenceState? = entries.firstOrNull { it.value == value }
    }
}
