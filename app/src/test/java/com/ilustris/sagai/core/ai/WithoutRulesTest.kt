package com.ilustris.sagai.core.ai

import com.ilustris.sagai.core.ai.model.SplitPrompt
import com.ilustris.sagai.core.ai.model.withoutRules
import org.junit.Assert.assertEquals
import org.junit.Test

class WithoutRulesTest {
    @Test
    fun `removes the named rules at any depth and keeps the rest`() {
        val core =
            mapOf(
                "directives" to mapOf("LINGUISTIC_SOVEREIGNTY" to "lang", "STRUCTURAL_MATCHING" to "schema below"),
                "rules" to mapOf("MARKDOWN_FENCING" to "fence", "ERROR_HANDLING" to "null error"),
                "role" to "core",
            )

        val result = core.withoutRules(setOf("STRUCTURAL_MATCHING", "MARKDOWN_FENCING"))

        assertEquals(
            mapOf(
                "directives" to mapOf("LINGUISTIC_SOVEREIGNTY" to "lang"),
                "rules" to mapOf("ERROR_HANDLING" to "null error"),
                "role" to "core",
            ),
            result,
        )
    }

    @Test
    fun `rendering drops the rules before the buckets are flattened to text`() {
        val prompt =
            SplitPrompt(
                instructionBuckets = mapOf("rules" to mapOf("MARKDOWN_FENCING" to "fence", "ERROR_HANDLING" to "null error")),
                processedTemplate = "",
            )

        val rendered = prompt.renderInstructions(excludingRules = setOf("MARKDOWN_FENCING"))

        assertEquals(false, rendered.getValue("rules").contains("MARKDOWN_FENCING"))
        assertEquals(true, rendered.getValue("rules").contains("ERROR_HANDLING"))
    }
}
