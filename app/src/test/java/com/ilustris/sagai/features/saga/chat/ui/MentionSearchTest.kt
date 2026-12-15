package com.ilustris.sagai.features.saga.chat.ui

import com.ilustris.sagai.features.characters.data.model.Character
import com.ilustris.sagai.features.characters.data.model.CharacterProfile
import com.ilustris.sagai.features.characters.data.model.Details
import com.ilustris.sagai.features.saga.chat.ui.components.ItemsType
import com.ilustris.sagai.features.saga.chat.ui.components.detectQueryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MentionSearchTest {
    private val characters =
        listOf(
            character("Marzia", "Sancha"),
            character("Milo", null),
        )

    private fun character(
        name: String,
        lastName: String?,
    ) = Character(name = name, lastName = lastName, details = Details(), profile = CharacterProfile())

    private fun search(input: String) =
        (detectQueryType(input, input.length, characters, emptyList()) as? ItemsType.Characters)
            ?.filteredCharacters
            ?.map { it.name }

    @Test
    fun `mention matches by first name`() {
        assertEquals(listOf("Marzia"), search("@marz"))
    }

    @Test
    fun `mention matches by surname`() {
        assertEquals(listOf("Marzia"), search("oi @Sanch"))
    }

    @Test
    fun `mention with no match shows nothing`() {
        assertNull(search("@zzz"))
    }
}
