package com.ilustris.sagai.features.saga.chat.data.model

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NewCharacterDiscoveryTest {
    private fun discovery(name: String) = NewCharacterDiscovery(name = name, discoveryContext = "")

    @Test
    fun `an empty shell is no discovery`() {
        assertNull(discovery("").takeIfNamed())
        assertNull(discovery("   ").takeIfNamed())
        assertNull(discovery("null").takeIfNamed())
        assertNull((null as NewCharacterDiscovery?).takeIfNamed())
    }

    @Test
    fun `an object with no name at all is no discovery`() {
        assertNull(Gson().fromJson("{}", NewCharacterDiscovery::class.java).takeIfNamed())
    }

    @Test
    fun `a named newcomer is kept as is`() {
        val newcomer = discovery("Mira")

        assertEquals(newcomer, newcomer.takeIfNamed())
    }
}
