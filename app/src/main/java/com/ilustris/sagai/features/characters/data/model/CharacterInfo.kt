package com.ilustris.sagai.features.characters.data.model

import androidx.annotation.StringRes
import com.ilustris.sagai.R
import java.util.UUID

data class CharacterInfo(
    val name: String = "",
    val gender: Gender,
    val description: String = "",
    val id: String? = UUID.randomUUID().toString(),
)

enum class Gender {
    MALE,
    FEMALE,
    Other,
}

@StringRes
fun Gender.labelRes(): Int =
    when (this) {
        Gender.MALE -> R.string.character_gender_male
        Gender.FEMALE -> R.string.character_gender_female
        Gender.Other -> R.string.character_gender_other
    }
