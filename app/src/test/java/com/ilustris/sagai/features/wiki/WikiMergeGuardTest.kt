package com.ilustris.sagai.features.wiki

import com.ilustris.sagai.features.wiki.data.model.MergeWiki
import com.ilustris.sagai.features.wiki.data.model.Wiki
import com.ilustris.sagai.features.wiki.data.model.WikiType
import com.ilustris.sagai.features.wiki.data.usecase.WikiMergeGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WikiMergeGuardTest {
    private fun wiki(
        id: Int,
        title: String,
        content: String = "The ancient obsidian tower watches the northern plains.",
        type: WikiType? = WikiType.LOCATION,
        featured: Boolean = false,
    ) = Wiki(id = id, title = title, content = content, type = type, sagaId = 1, isFeatured = featured)

    private fun candidate(
        a: Wiki,
        b: Wiki?,
        mergedTitle: String = a.title,
        mergedContent: String = "${a.content} ${b?.content.orEmpty()}",
        type: WikiType? = a.type,
    ) = MergeWiki(a.title, b?.title, Wiki(title = mergedTitle, content = mergedContent, type = type, sagaId = 1))

    private val spire = wiki(1, "Dark Spire", "Obsidian tower guarded by silent monks overlooking the northern plains.")
    private val spire2 = wiki(2, "The Dark Spire of Aldor", "Tower built by Aldor, haunted by restless ghosts after the siege.")
    private val all = listOf(spire, spire2)

    @Test
    fun `approves a clear duplicate and keeps featured flag`() {
        val s2 = spire2.copy(isFeatured = true)
        val result = WikiMergeGuard.approve(listOf(candidate(spire, s2)), listOf(spire, s2), listOf(spire, s2))
        assertEquals(1, result.size)
        assertEquals(1, result[0].keep.id)
        assertEquals(2, result[0].discard.id)
        assertTrue(result[0].merged.isFeatured)
        assertEquals(1, result[0].merged.id)
    }

    @Test
    fun `rejects pair with no second item or same item twice`() {
        assertTrue(WikiMergeGuard.approve(listOf(candidate(spire, null)), all, all).isEmpty())
        val self = MergeWiki("Dark Spire", "dark spire", spire)
        assertTrue(WikiMergeGuard.approve(listOf(self), all, all).isEmpty())
    }

    @Test
    fun `rejects different types`() {
        val item = spire2.copy(type = WikiType.ITEM)
        val list = listOf(spire, item)
        assertTrue(WikiMergeGuard.approve(listOf(candidate(spire, item)), list, list).isEmpty())
    }

    @Test
    fun `rejects merged type that differs from originals`() {
        assertTrue(WikiMergeGuard.approve(listOf(candidate(spire, spire2, type = WikiType.CONCEPT)), all, all).isEmpty())
    }

    @Test
    fun `rejects related but different subjects`() {
        val a = wiki(1, "Dark Spire")
        val b = wiki(2, "Crimson Harbor")
        assertTrue(WikiMergeGuard.approve(listOf(candidate(a, b)), listOf(a, b), listOf(a, b)).isEmpty())
    }

    @Test
    fun `rejects merge that drops information`() {
        val lossy = candidate(spire, spire2, mergedContent = "A tower.")
        assertTrue(WikiMergeGuard.approve(listOf(lossy), all, all).isEmpty())
    }

    @Test
    fun `never reuses an item in two pairs`() {
        val third = wiki(3, "Dark Spire Aldor", "Tower of Aldor haunted by restless ghosts after the siege.")
        val list = listOf(spire, spire2, third)
        val result =
            WikiMergeGuard.approve(
                listOf(candidate(spire, spire2), candidate(spire, third), candidate(spire2, third)),
                list,
                list,
            )
        assertEquals(1, result.size)
    }

    @Test
    fun `ambiguous title is skipped`() {
        val dup = spire.copy(id = 9)
        val list = listOf(spire, dup, spire2)
        assertTrue(WikiMergeGuard.approve(listOf(candidate(spire, spire2)), list, list).isEmpty())
    }

    @Test
    fun `skips items no longer in the saga or not shown to the model`() {
        assertTrue(WikiMergeGuard.approve(listOf(candidate(spire, spire2)), all, listOf(spire)).isEmpty())
        assertTrue(WikiMergeGuard.approve(listOf(candidate(spire, spire2)), listOf(spire), all).isEmpty())
    }

    @Test
    fun `caps merges per run`() {
        val pairs =
            (0 until 5).map { i ->
                wiki(10 + i * 2, "Place$i Keep", "Stone fortress number $i holds grain and soldiers.") to
                    wiki(11 + i * 2, "The Place$i Keep Hall", "Stone fortress number $i holds grain and soldiers.")
            }
        val list = pairs.flatMap { listOf(it.first, it.second) }
        val result = WikiMergeGuard.approve(pairs.map { candidate(it.first, it.second) }, list, list)
        assertEquals(WikiMergeGuard.MAX_MERGES_PER_RUN, result.size)
    }
}
