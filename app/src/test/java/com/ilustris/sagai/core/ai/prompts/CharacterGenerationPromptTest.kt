package com.ilustris.sagai.core.ai.prompts

import com.ilustris.sagai.core.ai.services.PromptService
import com.ilustris.sagai.features.act.data.model.Act
import com.ilustris.sagai.features.act.data.model.ActContent
import com.ilustris.sagai.features.chapter.data.model.Chapter
import com.ilustris.sagai.features.chapter.data.model.ChapterContent
import com.ilustris.sagai.features.home.data.model.Saga
import com.ilustris.sagai.features.home.data.model.SagaContent
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CharacterGenerationPromptTest {
    private fun saga(vararg spectra: String?) =
        SagaContent(
            data = Saga(),
            acts =
                listOf(
                    ActContent(
                        data = Act(id = 1),
                        chapters =
                            spectra.mapIndexed { index, spectrum ->
                                ChapterContent(data = Chapter(id = index + 1, actId = 1, playerSpectrum = spectrum))
                            },
                    ),
                ),
        )

    /** The `context` args [CharacterPrompts.characterGeneration] hands to the blueprint. */
    private fun generationContext(saga: SagaContent): Map<*, *> {
        val args = slot<Any>()
        val promptService = mockk<PromptService>()
        coEvery { promptService.buildSplitBlueprint(any(), capture(args), any()) } returns mockk()

        runBlocking { CharacterPrompts.characterGeneration(promptService, saga, description = "A vendor.") }

        return (args.captured as Map<*, *>)["context"] as Map<*, *>
    }

    @Test
    fun `generation carries the latest spectrum of the saga`() {
        val context = generationContext(saga("first read", "latest read", null))

        assertEquals("latest read", context["PlayerSpectrum"])
    }

    @Test
    fun `generation without a spectrum sends the same args as before`() {
        val without = generationContext(saga(null, "  "))
        val with = generationContext(saga(null, "a read"))

        assertFalse("PlayerSpectrum" in without)
        assertEquals(with - "PlayerSpectrum", without)
    }
}
