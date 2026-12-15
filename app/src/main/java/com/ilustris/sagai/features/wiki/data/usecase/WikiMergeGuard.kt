package com.ilustris.sagai.features.wiki.data.usecase

import com.ilustris.sagai.features.wiki.data.model.MergeWiki
import com.ilustris.sagai.features.wiki.data.model.Wiki

/** A merge the guard accepted: [keep] is updated to [merged], [discard] is deleted. */
data class ApprovedMerge(
    val keep: Wiki,
    val discard: Wiki,
    val merged: Wiki,
)

/**
 * Deterministic safety net around the model's merge suggestions. The model only *proposes*;
 * a pair is applied only when we can verify it is the same subject and nothing is lost.
 * When in doubt the originals are kept.
 */
object WikiMergeGuard {
    const val MAX_MERGES_PER_RUN = 3
    private const val MIN_TOKEN_LENGTH = 4
    private const val MIN_CONTENT_RETENTION = 0.7

    /**
     * @param shown the wikis that were sent to the model (the only ones it may merge).
     * @param current fresh copies of the saga's wikis; an item missing here no longer exists.
     */
    fun approve(
        candidates: List<MergeWiki>,
        shown: List<Wiki>,
        current: List<Wiki>,
    ): List<ApprovedMerge> {
        val used = mutableSetOf<Int>()
        val approved = mutableListOf<ApprovedMerge>()
        for (candidate in candidates) {
            if (approved.size >= MAX_MERGES_PER_RUN) break
            val secondTitle = candidate.secondItem ?: continue
            val first = resolve(candidate.firstItem, shown, current) ?: continue
            val second = resolve(secondTitle, shown, current) ?: continue
            if (first.id == second.id || first.id in used || second.id in used) continue
            if (!isSafe(first, second, candidate.mergedItem)) continue
            used += first.id
            used += second.id
            approved +=
                ApprovedMerge(
                    keep = first,
                    discard = second,
                    merged =
                        first.copy(
                            title = candidate.mergedItem.title.trim(),
                            content = candidate.mergedItem.content.trim(),
                            emojiTag = candidate.mergedItem.emojiTag ?: first.emojiTag ?: second.emojiTag,
                            isFeatured = first.isFeatured || second.isFeatured,
                        ),
                )
        }
        return approved
    }

    /** Title must identify exactly one shown wiki, and that wiki must still exist. */
    private fun resolve(
        title: String,
        shown: List<Wiki>,
        current: List<Wiki>,
    ): Wiki? {
        val matches = shown.filter { it.title.trim().equals(title.trim(), ignoreCase = true) }.distinctBy { it.id }
        if (matches.size != 1) return null
        return current.firstOrNull { it.id == matches.single().id }
    }

    private fun isSafe(
        first: Wiki,
        second: Wiki,
        merged: Wiki,
    ): Boolean {
        if (first.sagaId != second.sagaId) return false
        if (first.type == null || first.type != second.type || merged.type != first.type) return false
        if (merged.title.isBlank() || merged.content.isBlank()) return false
        if (!sameSubject(first.title, second.title)) return false
        return retains(first.content, merged.content) && retains(second.content, merged.content)
    }

    /** Same subject = one title's words all appear in the other ("Dark Spire" / "The Dark Spire of Aldor"). */
    private fun sameSubject(
        a: String,
        b: String,
    ): Boolean {
        val ta = tokens(a)
        val tb = tokens(b)
        if (ta.isEmpty() || tb.isEmpty()) return a.trim().equals(b.trim(), ignoreCase = true)
        return ta.containsAll(tb) || tb.containsAll(ta)
    }

    /** The merged text must still carry most of the original's significant words. */
    private fun retains(
        original: String,
        merged: String,
    ): Boolean {
        val originalTokens = tokens(original)
        if (originalTokens.isEmpty()) return true
        val mergedTokens = tokens(merged)
        return originalTokens.count { it in mergedTokens }.toDouble() / originalTokens.size >= MIN_CONTENT_RETENTION
    }

    private fun tokens(text: String): Set<String> =
        text
            .lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= MIN_TOKEN_LENGTH }
            .toSet()
}
