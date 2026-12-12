package com.ilustris.sagai.features.newsaga.data.model

import com.ilustris.sagai.features.characters.data.model.CharacterInfo

data class SagaBook(
    val draft: SagaDraft = SagaDraft(),
    val characters: List<CharacterInfo> = emptyList(),
)
