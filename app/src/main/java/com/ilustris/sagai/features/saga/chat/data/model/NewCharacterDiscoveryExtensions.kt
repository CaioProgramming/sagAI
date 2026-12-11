package com.ilustris.sagai.features.saga.chat.data.model

import com.ilustris.sagai.core.ai.prompts.ChatPrompts
import com.ilustris.sagai.core.utils.toAINormalize

/**
 * Null unless the reply actually named someone. A model can answer an optional object as an empty
 * shell (blank strings, or the text "null") instead of null, and each one would otherwise start a
 * new character generation. Gson ignores Kotlin nullability, so [NewCharacterDiscovery.name] can
 * also be missing altogether.
 */
fun NewCharacterDiscovery?.takeIfNamed(): NewCharacterDiscovery? =
    this?.takeIf { discovery ->
        val name = (discovery.name as String?)?.trim()
        !name.isNullOrEmpty() && !name.equals("null", ignoreCase = true)
    }

fun NewCharacterDiscovery.toGenerationDescription(
    userMessage: Message,
    replyMessage: Message,
): String =
    buildString {
        append(toAINormalize())
        appendLine()
        append(userMessage.toAINormalize(ChatPrompts.messageExclusions))
        appendLine()
        append(replyMessage.toAINormalize(ChatPrompts.messageExclusions))
    }
