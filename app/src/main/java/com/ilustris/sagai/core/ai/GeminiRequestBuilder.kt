package com.ilustris.sagai.core.ai

import android.graphics.Bitmap
import android.util.Base64
import com.google.gson.JsonObject
import com.ilustris.sagai.core.ai.model.AudioAttachment
import com.ilustris.sagai.core.ai.model.GeminiContent
import com.ilustris.sagai.core.ai.model.GeminiGenerationConfig
import com.ilustris.sagai.core.ai.model.GeminiInlineData
import com.ilustris.sagai.core.ai.model.GeminiPart
import com.ilustris.sagai.core.ai.model.GeminiRequest
import com.ilustris.sagai.core.ai.model.GeminiThinkingConfig
import com.ilustris.sagai.core.ai.model.ImageReference
import java.io.ByteArrayOutputStream

private const val JSON_MIME_TYPE = "application/json"

/**
 * Result of assembling a [GeminiRequest] for generate/streaming call sites.
 */
data class GeminiRequestAssembly(
    val request: GeminiRequest,
    val contentParts: List<GeminiPart>,
    val fullPromptText: String,
    val systemInstruction: String,
    val taskPrompt: String,
)

/**
 * DSL builder for Gemini API requests shared by [GemmaClient.generate] and [GemmaClient.generateStreaming].
 */
class GeminiRequestBuilder internal constructor() {
    private var taskPrompt: String = ""
    private var systemInstruction: String = ""
    private var references: List<ImageReference> = emptyList()
    private var audio: AudioAttachment? = null
    private var requirement: ModelRequirement = ModelRequirement.MEDIUM
    private var temperatureRandomness: Float = 0.5f
    private var includeSystemInFullPrompt: Boolean = true
    private var thinkingConfig: GeminiThinkingConfig? = null
    private var responseSchema: JsonObject? = null

    fun task(value: String) {
        taskPrompt = value
    }

    fun system(value: String) {
        systemInstruction = value
    }

    fun references(values: List<ImageReference?>) {
        references = values.filterNotNull()
    }

    /** Inline audio after the task prompt; null (the default) sends none. */
    fun audio(value: AudioAttachment?) {
        audio = value
    }

    fun generation(
        requirement: ModelRequirement,
        temperatureRandomness: Float = 0.5f,
    ) {
        this.requirement = requirement
        this.temperatureRandomness = temperatureRandomness
    }

    /**
     * The thinking control for this request, already shaped for the model's family (see
     * [ModelCatalog.thinkingConfig]). Null omits `thinkingConfig` entirely — for a tier with
     * thinking switched off, or a model whose default is what we want.
     */
    fun thinking(config: GeminiThinkingConfig?) {
        thinkingConfig = config
    }

    /**
     * Opt-in output schema. Null (the default) sends the plain-text request as before; a schema
     * also forces `application/json` so the model answers in the shape it describes.
     */
    fun responseSchema(value: JsonObject?) {
        responseSchema = value
    }

    /** Whether [buildFullPromptText] should embed the system instruction (token diagnostics). */
    fun fullPrompt(includeSystemInstruction: Boolean = true) {
        includeSystemInFullPrompt = includeSystemInstruction
    }

    fun build(): GeminiRequestAssembly {
        require(taskPrompt.isNotBlank()) { "Gemini request requires a task prompt" }

        val contentParts = buildGeminiContentParts(taskPrompt, references, audio)
        val fullPromptText =
            buildFullPromptText(
                taskPrompt = if (audio != null) "$taskPrompt\n\n[player audio attached]" else taskPrompt,
                referenceDescriptions = references.map { it.description },
                systemInstruction = systemInstruction.takeIf { includeSystemInFullPrompt },
            )

        val request =
            GeminiRequest(
                contents = listOf(GeminiContent(parts = contentParts)),
                systemInstruction =
                    GeminiContent(
                        parts = listOf(GeminiPart(text = systemInstruction)),
                    ),
                generationConfig =
                    GeminiGenerationConfig(
                        temperature =
                            resolveGenerationTemperature(
                                requirement,
                                temperatureRandomness,
                            ),
                        responseMimeType = if (responseSchema != null) JSON_MIME_TYPE else null,
                        responseSchema = responseSchema,
                        thinkingConfig = thinkingConfig,
                    ),
            )

        return GeminiRequestAssembly(
            request = request,
            contentParts = contentParts,
            fullPromptText = fullPromptText,
            systemInstruction = systemInstruction,
            taskPrompt = taskPrompt,
        )
    }
}

fun geminiRequest(block: GeminiRequestBuilder.() -> Unit): GeminiRequestAssembly = GeminiRequestBuilder().apply(block).build()

fun buildGeminiContentParts(
    taskPrompt: String,
    references: List<ImageReference> = emptyList(),
    audio: AudioAttachment? = null,
): List<GeminiPart> =
    buildList {
        add(GeminiPart(text = taskPrompt))
        audio?.let {
            add(GeminiPart(text = "PLAYER AUDIO: the player's latest turn, spoken. Listen to it as latestMessage."))
            add(GeminiPart(inlineData = GeminiInlineData(mimeType = it.mimeType, data = it.toBase64())))
        }
        references.forEach { reference ->
            add(
                GeminiPart(
                    inlineData =
                        GeminiInlineData(
                            mimeType = "image/jpeg",
                            data = reference.bitmap.toGeminiBase64(),
                        ),
                ),
            )
            add(GeminiPart(text = reference.description))
        }
    }

internal fun resolveGenerationTemperature(
    requirement: ModelRequirement,
    temperatureRandomness: Float,
): Float =
    if (requirement == ModelRequirement.MINIMAL || requirement == ModelRequirement.LOW) {
        0.1f
    } else {
        temperatureRandomness
    }

internal fun Bitmap.toGeminiBase64(): String {
    val byteArrayOutputStream = ByteArrayOutputStream()
    compress(Bitmap.CompressFormat.JPEG, 80, byteArrayOutputStream)
    val byteArray = byteArrayOutputStream.toByteArray()
    return Base64.encodeToString(byteArray, Base64.NO_WRAP)
}
