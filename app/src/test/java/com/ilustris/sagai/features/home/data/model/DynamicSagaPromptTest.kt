package com.ilustris.sagai.features.home.data.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicSagaPromptTest {
    @Test
    fun `plain title and subtitle are well formed`() {
        assertTrue(DynamicSagaPrompt("Caio, o deserto não perdoa erros.", "O sol se põe. O que você fará?").isWellFormed())
    }

    @Test
    fun `title carrying the subtitle key is rejected`() {
        val title = "Caio, o sangue dos deuses é sua presa.  \", \"subtitle\": \"A magia não é um presente?\"}} {"
        assertFalse(DynamicSagaPrompt(title, "A magia não é um presente.").isWellFormed())
    }

    @Test
    fun `title full of line breaks is rejected`() {
        assertFalse(DynamicSagaPrompt("Caio, o sangue dos deuses." + "\n".repeat(200), "Algo.").isWellFormed())
    }

    @Test
    fun `blank text is rejected`() {
        assertFalse(DynamicSagaPrompt("", "Algo.").isWellFormed())
        assertFalse(DynamicSagaPrompt("Algo.", " ").isWellFormed())
    }

    @Test
    fun `subtitle may use two lines but not more`() {
        assertTrue(DynamicSagaPrompt("Título.", "Linha um.\nLinha dois.").isWellFormed())
        assertFalse(DynamicSagaPrompt("Título.", "a\nb\nc").isWellFormed())
    }
}
