package com.ilustris.sagai.core.ai.prompts

import com.ilustris.sagai.core.ai.services.PromptService
import com.ilustris.sagai.core.narrative.NarrativeRules
import com.ilustris.sagai.features.home.data.model.Saga
import com.ilustris.sagai.features.home.data.model.SagaContent
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChapterIntroductionPromptTest {
    @Test
    fun `chapter introduction sends the saga context and the story context`() {
        val variables = slot<Map<String, String>>()
        val promptService = mockk<PromptService>()
        coEvery { promptService.buildSplitBlueprint(any(), capture(variables), any()) } returns mockk()

        runBlocking {
            ChapterPrompts.chapterIntroductionPrompt(
                promptService,
                SagaContent(data = Saga(title = "Ashes")),
                NarrativeRules(),
            )
        }

        assertEquals(setOf("sagaMainContext", "storyContext"), variables.captured.keys)
        assertTrue(variables.captured.getValue("sagaMainContext").contains("Ashes"))
    }
}
