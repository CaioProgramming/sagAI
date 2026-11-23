package com.ilustris.sagai.core.ai

import com.ilustris.sagai.core.ai.model.SplitPrompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WithoutRulesTest {
    private val flattened =
        SplitPrompt(
            instructionBuckets =
                mapOf(
                    "Persona" to "core",
                    "Directives" to "LINGUISTIC_SOVEREIGNTY: lang\nSTRUCTURAL_MATCHING: schema below",
                    "rules" to "MARKDOWN_FENCING: fence\nERROR_HANDLING: null error",
                ),
            processedTemplate = "",
            ruleBuckets =
                mapOf(
                    "Directives" to mapOf("LINGUISTIC_SOVEREIGNTY" to "lang", "STRUCTURAL_MATCHING" to "schema below"),
                    "rules" to mapOf("MARKDOWN_FENCING" to "fence", "ERROR_HANDLING" to "null error"),
                ),
        )

    @Test
    fun `a rule inside a flattened bucket is left out and the others stay`() {
        val rendered = flattened.renderInstructions(excludingRules = setOf("STRUCTURAL_MATCHING", "MARKDOWN_FENCING"))

        assertFalse(rendered.getValue("Directives").contains("STRUCTURAL_MATCHING"))
        assertTrue(rendered.getValue("Directives").contains("LINGUISTIC_SOVEREIGNTY"))
        assertFalse(rendered.getValue("rules").contains("MARKDOWN_FENCING"))
        assertTrue(rendered.getValue("rules").contains("ERROR_HANDLING"))
    }

    @Test
    fun `a bucket left with no rules disappears`() {
        val rendered = flattened.renderInstructions(excludingRules = setOf("MARKDOWN_FENCING", "ERROR_HANDLING"))

        assertFalse(rendered.containsKey("rules"))
    }

    @Test
    fun `a rule stored as its own bucket is left out by key`() {
        val perRule = SplitPrompt(instructionBuckets = mapOf("SILENCE" to "quiet", "KEEP" to "me"), processedTemplate = "")

        assertEquals(setOf("KEEP"), perRule.renderInstructions(excludingRules = setOf("SILENCE")).keys)
    }

    @Test
    fun `nothing is excluded by default`() {
        assertTrue(flattened.renderInstructions().getValue("Directives").contains("STRUCTURAL_MATCHING"))
    }
}
