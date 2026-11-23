package com.ilustris.sagai.core.ai.model

import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName

/**
 * Request/Response models for Gemini REST API audio generation.
 * Based on: https://ai.google.dev/gemini-api/docs/speech-generation
 */

// region Request Models

data class GeminiRequest(
    val contents: List<GeminiContent>,
    @SerializedName("generationConfig")
    val generationConfig: GeminiGenerationConfig,
    @SerializedName("system_instruction")
    val systemInstruction: GeminiContent? = null,
)

data class GeminiContent(
    val parts: List<GeminiPart>,
    val role: String = "user",
)

data class GeminiPart(
    val text: String? = null,
    @SerializedName("inline_data")
    val inlineData: GeminiInlineData? = null,
)

data class GeminiGenerationConfig(
    @SerializedName("response_modalities")
    val responseModalities: List<String>? = null,
    @SerializedName("speech_config")
    val speechConfig: GeminiSpeechConfig? = null,
    @SerializedName("temperature")
    val temperature: Float? = null,
    @SerializedName("response_mime_type")
    val responseMimeType: String? = null,
    /** Constrains the output to this OpenAPI-subset schema. Only sent when a call opts in. */
    @SerializedName("responseSchema")
    val responseSchema: JsonObject? = null,
    @SerializedName("thinkingConfig")
    val thinkingConfig: GeminiThinkingConfig? = null,
)

data class GeminiThinkingConfig(
    @SerializedName("includeThoughts")
    val includeThoughts: Boolean? = null,
    @SerializedName("thinkingLevel")
    val thinkingLevel: String? = null,
    /** Gemini 2.5's way of steering reasoning; mutually exclusive with [thinkingLevel]. */
    @SerializedName("thinkingBudget")
    val thinkingBudget: Int? = null,
)

/** Exactly one of [voiceConfig] (one voice) or [multiSpeakerVoiceConfig] (up to two named speakers). */
data class GeminiSpeechConfig(
    @SerializedName("voice_config")
    val voiceConfig: GeminiVoiceConfig? = null,
    @SerializedName("multi_speaker_voice_config")
    val multiSpeakerVoiceConfig: GeminiMultiSpeakerVoiceConfig? = null,
)

data class GeminiMultiSpeakerVoiceConfig(
    @SerializedName("speaker_voice_configs")
    val speakerVoiceConfigs: List<GeminiSpeakerVoiceConfig>,
)

/** [speaker] must match the "Name:" prefix used for that speaker's lines in the prompt. */
data class GeminiSpeakerVoiceConfig(
    val speaker: String,
    @SerializedName("voice_config")
    val voiceConfig: GeminiVoiceConfig,
)

data class GeminiVoiceConfig(
    @SerializedName("prebuilt_voice_config")
    val prebuiltVoiceConfig: PrebuiltVoiceConfig,
)

data class PrebuiltVoiceConfig(
    @SerializedName("voice_name")
    val voiceName: String,
)

// endregion

// region Response Models

data class GeminiErrorResponse(
    val error: GeminiError?,
)

data class GeminiResponse(
    val candidates: List<GeminiCandidate>?,
    val usageMetadata: GeminiUsageMetadata?,
    val error: GeminiError?,
    /**
     * Present, with [candidates] absent entirely, when Gemini refuses the request before ever
     * attempting to answer it — the prompt itself tripped a platform-level filter. This is a
     * different mechanism from [GeminiCandidate.finishReason] "SAFETY": that is the model judging
     * its own would-be answer mid-generation; this is Google's infrastructure judging the request
     * before the model runs at all, over the *whole* prompt — history, blueprint and all, not just
     * what the user just typed.
     */
    val promptFeedback: GeminiPromptFeedback? = null,
)

data class GeminiPromptFeedback(
    val blockReason: String? = null,
)

data class GeminiCandidate(
    val content: GeminiResponseContent?,
    val finishReason: String?,
)

data class GeminiResponseContent(
    val parts: List<GeminiResponsePart>?,
    val role: String?,
)

data class GeminiResponsePart(
    val text: String?,
    val inlineData: GeminiInlineData?,
    @SerializedName("thought")
    val thought: Boolean? = null,
)

data class GeminiInlineData(
    val mimeType: String?,
    val data: String?, // Base64 encoded audio data
)

data class GeminiUsageMetadata(
    val promptTokenCount: Int?,
    val candidatesTokenCount: Int?,
    val totalTokenCount: Int?,
    /**
     * Reasoning tokens. Routinely the largest share of the output — measured at 943 against 164 of
     * content on one reply — and they count against the user's quota like any other.
     */
    val thoughtsTokenCount: Int? = null,
)

data class GeminiError(
    val code: Int?,
    val message: String?,
    val status: String?,
    val details: List<GeminiErrorDetail>? = null,
)

data class GeminiErrorDetail(
    @SerializedName("@type")
    val type: String? = null,
    val retryDelay: String? = null,
    val violations: List<GeminiQuotaViolation>? = null,
)

data class GeminiQuotaViolation(
    val quotaMetric: String? = null,
    val quotaId: String? = null,
    val quotaDimensions: Map<String, String>? = null,
    val quotaValue: String? = null,
)

data class GeminiCountTokensResponse(
    val totalTokens: Int?,
    val totalBillableCharacters: Int?,
)

// endregion

// region Builder Extensions

/**
 * Creates a GeminiRequest for audio generation with the specified text, voice, and performance instruction.
 */
fun createAudioGenerationRequest(
    text: String,
    voice: Voice,
    instruction: String? = null,
): GeminiRequest {
    val fullPrompt =
        if (instruction != null) {
            "Instruction: $instruction\n\nScript: $text"
        } else {
            text
        }
    return GeminiRequest(
        contents =
            listOf(
                GeminiContent(
                    parts = listOf(GeminiPart(text = fullPrompt)),
                ),
            ),
        generationConfig =
            GeminiGenerationConfig(
                responseModalities = listOf("AUDIO"),
                speechConfig =
                    GeminiSpeechConfig(
                        voiceConfig =
                            GeminiVoiceConfig(
                                prebuiltVoiceConfig =
                                    PrebuiltVoiceConfig(
                                        voiceName = voice.id,
                                    ),
                            ),
                    ),
            ),
    )
}

/**
 * Two-speaker TTS: [script] has one line per turn, each prefixed with its speaker's name and a
 * colon ("Irin: …"), and [speakers] maps each of those names to a voice. Gemini TTS takes at most
 * two speakers per request.
 */
fun createMultiSpeakerAudioRequest(
    script: String,
    speakers: Map<String, Voice>,
    instruction: String? = null,
): GeminiRequest {
    require(speakers.size in 1..2) { "Multi-speaker TTS takes one or two speakers, got ${speakers.size}" }
    val fullPrompt =
        if (instruction != null) {
            "Instruction: $instruction\n\nScript:\n$script"
        } else {
            script
        }
    return GeminiRequest(
        contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = fullPrompt)))),
        generationConfig =
            GeminiGenerationConfig(
                responseModalities = listOf("AUDIO"),
                speechConfig =
                    GeminiSpeechConfig(
                        multiSpeakerVoiceConfig =
                            GeminiMultiSpeakerVoiceConfig(
                                speakerVoiceConfigs =
                                    speakers.map { (name, voice) ->
                                        GeminiSpeakerVoiceConfig(
                                            speaker = name,
                                            voiceConfig = GeminiVoiceConfig(PrebuiltVoiceConfig(voiceName = voice.id)),
                                        )
                                    },
                            ),
                    ),
            ),
    )
}

// endregion
