package com.ilustris.sagai.features.act.data.usecase

import com.ilustris.sagai.features.act.data.model.Act
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActTitleGuardTest {
    private fun run(vararg results: Act?): Pair<Act?, Int> {
        var calls = 0
        val out =
            runBlocking {
                generateWithTitle<Act>({ it.title }) { results[calls++] }
            }
        return out to calls
    }

    @Test
    fun `titled result is returned without retry`() {
        val (act, calls) = run(Act(title = "Ashes", content = "x"))
        assertEquals("Ashes", act?.title)
        assertEquals(1, calls)
    }

    @Test
    fun `blank title is retried once and the second result is used`() {
        val (act, calls) = run(Act(title = "  ", content = "x"), Act(title = "Ashes", content = "x"))
        assertEquals("Ashes", act?.title)
        assertEquals(2, calls)
    }

    @Test
    fun `two blank titles fail instead of returning a broken act`() {
        val (act, calls) = run(Act(content = "x"), Act(title = "", content = "x"))
        assertNull(act)
        assertEquals(2, calls)
    }

    @Test
    fun `null result counts as an attempt`() {
        val (act, calls) = run(null, Act(title = "Ashes"))
        assertEquals("Ashes", act?.title)
        assertEquals(2, calls)
    }

    @Test
    fun `repair only targets blank title with content`() {
        assertTrue(Act(title = "", content = "story").needsTitleRepair())
        assertTrue(Act(title = "  ", content = "story").needsTitleRepair())
        assertFalse(Act(title = "Ashes", content = "story").needsTitleRepair())
        assertFalse(Act(title = "", content = "").needsTitleRepair())
        assertFalse(Act(title = "", content = " ").needsTitleRepair())
    }
}
