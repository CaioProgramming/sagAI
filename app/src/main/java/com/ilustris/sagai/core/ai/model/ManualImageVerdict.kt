package com.ilustris.sagai.core.ai.model

import android.graphics.Bitmap
import com.ilustris.sagai.features.newsaga.data.model.Genre

/**
 * What the model says about an image a player brought back from Gemini by hand.
 *
 * [matchesPrompt] and [matchesStyle] are three-level strings (`ok`, `partial`, `fail`) rather than
 * booleans: an image made by hand in another app almost never matches the prompt to the letter,
 * and only a clear miss (`fail`) should cost the player a retry.
 */
data class ManualImageVerdict(
    val matchesPrompt: String = MATCH_OK,
    val matchesStyle: String = MATCH_OK,
    val explicitContent: Boolean = false,
    /** One short sentence for the player, in their language, saying what is wrong. Empty when nothing is. */
    val reason: String = "",
) {
    companion object {
        const val MATCH_OK = "ok"
        const val MATCH_PARTIAL = "partial"
        const val MATCH_FAIL = "fail"
    }
}

/** Everything the validator needs to judge one image. */
data class ManualImageContext(
    val genre: Genre,
    val imageType: ImageType,
)

sealed interface ManualImageResult {
    data object Accepted : ManualImageResult

    /** The image was judged and does not fit. [reason] is shown to the player, who can try another. */
    data class Rejected(
        val reason: String,
    ) : ManualImageResult

    /** The check itself could not run (offline, quota). The image is held back, not waved through. */
    data class Unavailable(
        val cause: Throwable? = null,
    ) : ManualImageResult
}

/** Turns a verdict into a result. Only a clear miss or explicit content blocks the image. */
fun ManualImageVerdict.toResult(): ManualImageResult =
    if (explicitContent ||
        matchesPrompt.equals(ManualImageVerdict.MATCH_FAIL, ignoreCase = true) ||
        matchesStyle.equals(ManualImageVerdict.MATCH_FAIL, ignoreCase = true)
    ) {
        ManualImageResult.Rejected(reason)
    } else {
        ManualImageResult.Accepted
    }

/** What the scan dialog shows while a submitted image is checked. [genre] tints the success glow. */
sealed interface ManualImageValidationState {
    data object Idle : ManualImageValidationState

    sealed interface Showing : ManualImageValidationState {
        val bitmap: Bitmap
        val genre: Genre?
    }

    data class Scanning(
        override val bitmap: Bitmap,
        override val genre: Genre?,
    ) : Showing

    data class Accepted(
        override val bitmap: Bitmap,
        override val genre: Genre?,
    ) : Showing

    /** [reason] may be blank; the dialog then falls back to a generic message. */
    data class Rejected(
        override val bitmap: Bitmap,
        override val genre: Genre?,
        val reason: String,
    ) : Showing

    data class Unavailable(
        override val bitmap: Bitmap,
        override val genre: Genre?,
    ) : Showing
}
