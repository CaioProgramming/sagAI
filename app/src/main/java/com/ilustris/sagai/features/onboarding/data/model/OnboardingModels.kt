package com.ilustris.sagai.features.onboarding.data.model

data class OnboardingConfig(
    val context: String = "",
    val keyPoints: List<String> = emptyList(),
    val tone: String = "casual",
)

data class OnboardingContent(
    val pages: List<OnboardingPage> = emptyList(),
)

data class OnboardingPage(
    val title: String = "",
    val description: String = "",
    val emoji: String = "",
)

/**
 * An image listed in Remote Config (`avatar_faces`, `story_faces`). Only Gson creates it, so it has
 * to stay in this package: anywhere R8 is free to strip it, and the lists then parse as empty.
 */
data class OnboardingAsset(
    val image: String,
)
