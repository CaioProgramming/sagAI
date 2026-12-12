package com.ilustris.sagai.core.ai

import com.google.gson.JsonObject
import com.ilustris.sagai.core.ai.model.AudioAttachment
import com.ilustris.sagai.core.ai.model.ImageReference
import com.ilustris.sagai.core.ai.model.SplitPrompt
import com.ilustris.sagai.core.utils.toAINormalize
import com.ilustris.sagai.core.utils.toJsonFormat
import java.lang.reflect.Type

/**
 * Fully resolved system instructions for a Gemini call: core + safety + blueprint buckets.
 */
data class PreparedGenerationInstructions(
    val dataTypeName: String,
    val taskPrompt: String,
    val normalizedSystemInstruction: String,
    val auditSystemInstruction: String,
    val blueprintKey: String? = null,
    val sentVariables: String? = null,
    /**
     * The `responseSchema` for this call's `AIGeneration` envelope, set when the caller asked for
     * structured output and the type is expressible in it. When present the structure is no longer
     * described in the prompt — the API enforces it.
     */
    val responseSchema: JsonObject? = null,
)

suspend fun AIClient.prepareFromSplitPrompt(
    promptSplit: SplitPrompt,
    dataType: Type,
    requirement: ModelRequirement,
    requireTranslation: Boolean,
    describeOutput: Boolean,
    filterOutputFields: List<String>,
    userInteraction: Boolean,
    structuredOutput: Boolean = false,
): PreparedGenerationInstructions {
    val taskPrompt = promptSplit.processedTemplate
    val responseSchema = responseSchemaFor(structuredOutput, dataType, filterOutputFields, includeError = userInteraction)
    val (dataTypeName, outputStructure) =
        buildDataStructure(
            requirement,
            describeOutput && responseSchema == null,
            dataType,
            filterOutputFields,
        )
    val instructionsMap =
        buildUnifiedInstructions(
            requirement = requirement,
            requireTranslation = requireTranslation,
            dataTypeName = dataTypeName,
            outputStructure = outputStructure,
            structuredOutput = responseSchema != null,
            userInteraction = userInteraction,
            blueprintInstructions = promptSplit.renderInstructions(),
        )
    return PreparedGenerationInstructions(
        dataTypeName = dataTypeName,
        taskPrompt = taskPrompt,
        normalizedSystemInstruction = instructionsMap.toAINormalize(),
        auditSystemInstruction = instructionsMap.toJsonFormat(),
        blueprintKey = promptSplit.blueprintKey,
        sentVariables = promptSplit.sentVariables.toJsonFormat(),
        responseSchema = responseSchema,
    )
}

suspend fun AIClient.prepareFromRawPrompt(
    taskPrompt: String,
    dataType: Type,
    requirement: ModelRequirement,
    requireTranslation: Boolean,
    describeOutput: Boolean,
    filterOutputFields: List<String>,
    userInteraction: Boolean,
    blueprintInstructions: Map<String, Any> = emptyMap(),
    blueprintKey: String? = null,
    sentVariables: String? = null,
    structuredOutput: Boolean = false,
): PreparedGenerationInstructions {
    val responseSchema = responseSchemaFor(structuredOutput, dataType, filterOutputFields, includeError = userInteraction)
    val (dataTypeName, outputStructure) =
        buildDataStructure(
            requirement,
            describeOutput && responseSchema == null,
            dataType,
            filterOutputFields,
        )
    val instructionsMap =
        buildUnifiedInstructions(
            requirement = requirement,
            requireTranslation = requireTranslation,
            dataTypeName = dataTypeName,
            outputStructure = outputStructure,
            structuredOutput = responseSchema != null,
            userInteraction = userInteraction,
            blueprintInstructions = blueprintInstructions,
        )
    return PreparedGenerationInstructions(
        dataTypeName = dataTypeName,
        taskPrompt = taskPrompt,
        normalizedSystemInstruction = instructionsMap.toAINormalize(),
        auditSystemInstruction = instructionsMap.toJsonFormat(),
        blueprintKey = blueprintKey,
        sentVariables = sentVariables,
        responseSchema = responseSchema,
    )
}

private fun responseSchemaFor(
    structuredOutput: Boolean,
    dataType: Type,
    filterOutputFields: List<String>,
    includeError: Boolean,
): JsonObject? =
    if (structuredOutput) {
        buildGeminiResponseSchema(dataType, filterOutputFields + SYSTEM_MANAGED_FIELDS, includeError)
    } else {
        null
    }

fun PreparedGenerationInstructions.toAuditContext(): GeminiGenerationAuditContext =
    GeminiGenerationAuditContext(
        blueprintKey = blueprintKey,
        dataType = dataTypeName,
        systemInstruction = auditSystemInstruction,
        sentVariables = sentVariables,
    )

fun PreparedGenerationInstructions.toSyncParams(
    model: String,
    requirement: ModelRequirement,
    logEnabled: Boolean,
    reportsQuota: Boolean = true,
    references: List<ImageReference?>,
    temperatureRandomness: Float,
    thinkingLevel: String?,
    onGuardrailBlock: (suspend (GuardrailsException) -> Unit)? = null,
    audio: AudioAttachment? = null,
): GeminiSyncGenerationParams =
    GeminiSyncGenerationParams(
        model = model,
        requirement = requirement,
        logEnabled = logEnabled,
        reportsQuota = reportsQuota,
        taskPrompt = taskPrompt,
        systemInstruction = normalizedSystemInstruction,
        references = references,
        temperatureRandomness = temperatureRandomness,
        thinkingLevel = thinkingLevel,
        audit = toAuditContext(),
        promptForFailureLog = taskPrompt,
        onGuardrailBlock = onGuardrailBlock,
        audio = audio,
        responseSchema = responseSchema,
    )

fun PreparedGenerationInstructions.toStreamingParams(
    model: String,
    requirement: ModelRequirement,
    logEnabled: Boolean,
    reportsQuota: Boolean = true,
    references: List<ImageReference?>,
    temperatureRandomness: Float,
    thinkingLevel: String?,
    includeSystemInFullPrompt: Boolean = true,
    onGuardrailBlock: (suspend (GuardrailsException) -> Unit)? = null,
): GeminiStreamingGenerationParams =
    GeminiStreamingGenerationParams(
        model = model,
        requirement = requirement,
        logEnabled = logEnabled,
        reportsQuota = reportsQuota,
        taskPrompt = taskPrompt,
        systemInstruction = normalizedSystemInstruction,
        references = references,
        temperatureRandomness = temperatureRandomness,
        thinkingLevel = thinkingLevel,
        audit = toAuditContext(),
        includeSystemInFullPrompt = includeSystemInFullPrompt,
        onGuardrailBlock = onGuardrailBlock,
        responseSchema = responseSchema,
    )

suspend inline fun <reified T> AIClient.prepareFromSplitPrompt(
    promptSplit: SplitPrompt,
    requirement: ModelRequirement,
    requireTranslation: Boolean,
    describeOutput: Boolean,
    filterOutputFields: List<String>,
    userInteraction: Boolean,
    structuredOutput: Boolean = false,
): PreparedGenerationInstructions =
    prepareFromSplitPrompt(
        promptSplit = promptSplit,
        dataType = getJavaType<T>(),
        requirement = requirement,
        requireTranslation = requireTranslation,
        describeOutput = describeOutput,
        filterOutputFields = filterOutputFields,
        userInteraction = userInteraction,
        structuredOutput = structuredOutput,
    )

suspend inline fun <reified T> AIClient.prepareFromRawPrompt(
    taskPrompt: String,
    requirement: ModelRequirement,
    requireTranslation: Boolean,
    describeOutput: Boolean,
    filterOutputFields: List<String>,
    userInteraction: Boolean,
    blueprintInstructions: Map<String, Any> = emptyMap(),
    blueprintKey: String? = null,
    sentVariables: String? = null,
    structuredOutput: Boolean = false,
): PreparedGenerationInstructions =
    prepareFromRawPrompt(
        taskPrompt = taskPrompt,
        dataType = getJavaType<T>(),
        requirement = requirement,
        requireTranslation = requireTranslation,
        describeOutput = describeOutput,
        filterOutputFields = filterOutputFields,
        userInteraction = userInteraction,
        blueprintInstructions = blueprintInstructions,
        blueprintKey = blueprintKey,
        sentVariables = sentVariables,
        structuredOutput = structuredOutput,
    )
