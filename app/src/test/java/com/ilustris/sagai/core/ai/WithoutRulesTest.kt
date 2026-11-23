package com.ilustris.sagai.core.ai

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
}
