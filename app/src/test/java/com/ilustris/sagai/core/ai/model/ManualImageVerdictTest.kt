package com.ilustris.sagai.core.ai.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualImageVerdictTest {
    @Test
    fun okAndPartialAreAccepted() {
        val verdict =
            ManualImageVerdict(
                matchesPrompt = ManualImageVerdict.MATCH_PARTIAL,
                matchesStyle = ManualImageVerdict.MATCH_OK,
            )
        assertEquals(ManualImageResult.Accepted, verdict.toResult())
    }

    @Test
    fun clearMissOnPromptIsRejectedWithReason() {
        val verdict =
            ManualImageVerdict(
                matchesPrompt = "FAIL",
                reason = "Shows a beach, not a castle.",
            )
        val result = verdict.toResult()
        assertTrue(result is ManualImageResult.Rejected)
        assertEquals("Shows a beach, not a castle.", (result as ManualImageResult.Rejected).reason)
    }

    @Test
    fun clearMissOnStyleIsRejected() {
        val verdict = ManualImageVerdict(matchesStyle = ManualImageVerdict.MATCH_FAIL)
        assertTrue(verdict.toResult() is ManualImageResult.Rejected)
    }

    @Test
    fun explicitContentIsRejectedEvenWhenItMatches() {
        val verdict = ManualImageVerdict(explicitContent = true)
        assertTrue(verdict.toResult() is ManualImageResult.Rejected)
    }
}
