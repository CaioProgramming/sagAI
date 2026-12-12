package com.ilustris.sagai.features.home.data.model

import com.ilustris.sagai.features.newsaga.data.model.Genre

data class DynamicSagaPrompt(
    val title: String = "",
    val subtitle: String = "",
    val genre: Genre? = null,
) {
    /**
     * Some models now and then leak the JSON around the fields into the text (a title carrying the
     * subtitle key, a field filled with line breaks). The result is only shown when both texts are
     * plain, short and free of that residue.
     */
    fun isWellFormed(): Boolean =
        title.isNotBlank() &&
            subtitle.isNotBlank() &&
            title.length <= MAX_TITLE_LENGTH &&
            subtitle.length <= MAX_SUBTITLE_LENGTH &&
            '\n' !in title &&
            subtitle.count { it == '\n' } <= 1 &&
            listOf(title, subtitle).none { text ->
                text.any { it == '{' || it == '}' } || text.contains("subtitle", ignoreCase = true)
            }

    private companion object {
        const val MAX_TITLE_LENGTH = 120
        const val MAX_SUBTITLE_LENGTH = 300
    }
}
