package com.ilustris.sagai.features.act.data.usecase

import com.ilustris.sagai.features.act.data.model.Act

/** Total generation attempts when the model hands back a blank act title (first try + one retry). */
internal const val ACT_TITLE_MAX_ATTEMPTS = 2

internal const val BLANK_ACT_TITLE_MESSAGE = "Act generation returned a blank title"

/**
 * Runs [generate] until it yields a result whose title is not blank, at most
 * [ACT_TITLE_MAX_ATTEMPTS] times. Returns null when every attempt came back null or untitled,
 * so callers fail instead of persisting a broken act.
 */
internal suspend fun <T> generateWithTitle(
    titleOf: (T) -> String?,
    generate: suspend () -> T?,
): T? {
    repeat(ACT_TITLE_MAX_ATTEMPTS) {
        val result = generate()
        if (result != null && !titleOf(result).isNullOrBlank()) return result
    }
    return null
}

/** An act that already has its story but lost its title and is worth repairing. */
internal fun Act.needsTitleRepair(): Boolean = title.isBlank() && content.isNotBlank()
