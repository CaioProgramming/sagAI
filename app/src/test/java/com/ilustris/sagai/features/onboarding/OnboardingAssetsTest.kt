package com.ilustris.sagai.features.onboarding

import com.ilustris.sagai.features.onboarding.data.model.OnboardingAsset
import com.ilustris.sagai.ui.animations.nextAvatar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnboardingAssetsTest {
    @Test
    fun `no icons shows no avatar`() {
        assertNull(nextAvatar(emptyList(), current = null))
    }

    @Test
    fun `a single distinct icon never swaps`() {
        assertEquals("a", nextAvatar(listOf("a", "a"), current = null))
        assertNull(nextAvatar(listOf("a", "a"), current = "a"))
    }

    @Test
    fun `swaps to a different icon`() {
        assertEquals("b", nextAvatar(listOf("a", "b"), current = "a"))
    }

    /** Only Gson creates it: outside this package R8 strips it in release and the lists parse empty. */
    @Test
    fun `remote asset model stays in a package R8 keeps`() {
        assertEquals("com.ilustris.sagai.features.onboarding.data.model", OnboardingAsset::class.java.name.substringBeforeLast('.'))
    }
}
