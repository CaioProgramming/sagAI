package com.ilustris.sagai.features.saga.detail.data.model

import com.ilustris.sagai.core.narrative.NarrativeRules
import com.ilustris.sagai.features.act.data.model.Act
import com.ilustris.sagai.features.act.data.model.ActContent
import com.ilustris.sagai.features.act.data.model.Book
import com.ilustris.sagai.features.home.data.model.ActMetadata
import com.ilustris.sagai.features.home.data.model.Saga
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChroniclesGateTest {
    private val rules = NarrativeRules(loreUpdateLimit = 1, chapterUpdateLimit = 1, actUpdateLimit = 3)

    @Test
    fun `act with synthesized content is complete even when the model left the title blank`() {
        val act = Act(title = "", content = "Summary of the closed act")

        assertTrue(ActContent(data = act).isComplete(rules))
        assertTrue(ActMetadata(data = act).isComplete(rules))
    }

    @Test
    fun `act without synthesized content is not complete`() {
        val act = Act(title = "Titled but not synthesized", content = "")

        assertFalse(ActContent(data = act).isComplete(rules))
        assertFalse(ActMetadata(data = act).isComplete(rules))
    }

    @Test
    fun `chronicles hidden until an act is closed or a book is sealed`() {
        assertFalse(SagaDetailResume(saga = Saga()).hasChronicles)
    }

    @Test
    fun `chronicles shown once an act is completed`() {
        assertTrue(SagaDetailResume(saga = Saga(), completedActsCount = 1).hasChronicles)
    }

    @Test
    fun `chronicles shown when a sealed book exists`() {
        val book = Book(actId = 1, actTitle = "", sagaTitle = "S", coverQuote = "quote")

        assertTrue(SagaDetailResume(saga = Saga(), generatedBooks = listOf(book)).hasChronicles)
    }
}
