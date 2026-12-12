package com.ilustris.sagai.features.timeline.data.model

/** One line, copied verbatim from the real chat — never paraphrased. */
data class SimpleMessage(
    val speaker: String,
    val line: String,
)

/**
 * A real back-and-forth captured at event-synthesis time, when the chat is still on hand — so
 * later writers (the book, mainly) can quote what actually happened instead of inventing dialogue.
 * [respondent] is null when the line landed without a reply worth keeping.
 */
data class NotableExchange(
    val sender: SimpleMessage,
    val respondent: SimpleMessage? = null,
)

/**
 * Gson builds these by reflection, so a key the model left out arrives as null despite the
 * non-null types, and surfaces later as an NPE in `hashCode` when Compose compares state. This is
 * the one place that closes that gap: an exchange without a usable sender is dropped, and a
 * respondent without a usable line is cleared.
 */
fun List<NotableExchange>.withoutBrokenLines(): List<NotableExchange> =
    mapNotNull { exchange ->
        val sender = (exchange.sender as SimpleMessage?)?.takeIf { it.isUsable() } ?: return@mapNotNull null
        val respondent = (exchange.respondent as SimpleMessage?)?.takeIf { it.isUsable() }
        NotableExchange(sender, respondent)
    }

private fun SimpleMessage.isUsable(): Boolean = (speaker as String?) != null && (line as String?) != null
