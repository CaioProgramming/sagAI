package com.ilustris.sagai.core.ai

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import com.ilustris.sagai.core.ai.model.AIError
import com.ilustris.sagai.core.ai.model.GeneratedContent
import java.lang.reflect.GenericArrayType
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.lang.reflect.WildcardType
import kotlin.reflect.full.declaredMemberProperties
import kotlin.reflect.full.primaryConstructor

/**
 * The Gemini `responseSchema` for a call whose output is an `AIGeneration<dataType>` envelope
 * (`{"data": ..., "error": ...}`), built from the same Gson-facing shape the prompt-side
 * `buildDataStructure` used to describe: the declared fields of [dataType], minus [excludedFields].
 *
 * Returns null when any part of the type can't be expressed in Gemini's schema subset (maps,
 * untyped `Any`, interfaces, cycles, a class with nothing left to describe). The caller then keeps
 * describing the structure in the prompt, as before — a type that can't be constrained is never
 * sent half-constrained.
 */
fun buildGeminiResponseSchema(
    dataType: Type,
    excludedFields: List<String>,
    includeError: Boolean = false,
): JsonObject? =
    try {
        val data = schemaOf(dataType, excludedFields, mutableSetOf())
        val error = if (includeError) schemaOf(AIError::class.java, emptyList(), mutableSetOf()) else null
        if (data == null || (includeError && error == null)) {
            null
        } else {
            val properties = linkedMapOf("data" to data)
            // A constrained model fills every property it is shown, so an optional `error` object
            // comes back populated on healthy answers and reads as a guardrail block. Only calls
            // that carry the safety instructions get it, and it is nullable with the rule spelled out.
            error?.let {
                it.addProperty("nullable", true)
                it.addProperty("description", "Null unless the request must be refused. Never fill it on a normal answer.")
                properties["error"] = it
            }
            objectSchema(properties = properties, required = emptyList())
        }
    } catch (e: Exception) {
        null
    }

private fun schemaOf(
    type: Type,
    excluded: List<String>,
    visiting: MutableSet<Class<*>>,
): JsonObject? =
    when (type) {
        is Class<*> -> classSchema(type, excluded, visiting)
        is ParameterizedType -> parameterizedSchema(type, excluded, visiting)
        is WildcardType -> type.upperBounds.firstOrNull()?.let { schemaOf(it, excluded, visiting) }
        is GenericArrayType -> schemaOf(type.genericComponentType, excluded, visiting)?.let(::arraySchema)
        else -> null
    }

private fun parameterizedSchema(
    type: ParameterizedType,
    excluded: List<String>,
    visiting: MutableSet<Class<*>>,
): JsonObject? {
    val raw = type.rawType as? Class<*> ?: return null
    val first = type.actualTypeArguments.firstOrNull()
    return when {
        raw == GeneratedContent::class.java -> {
            val data = first?.let { schemaOf(it, excluded, visiting) } ?: return null
            val properties = linkedMapOf<String, JsonObject>()
            if ("data" !in excluded) properties["data"] = data
            if ("finalMessage" !in excluded) properties["finalMessage"] = primitive("STRING")
            if (properties.isEmpty()) null else objectSchema(properties, properties.keys.toList())
        }

        Collection::class.java.isAssignableFrom(raw) ->
            first?.let { schemaOf(it, excluded, visiting) }?.let(::arraySchema)

        else -> null
    }
}

private fun classSchema(
    clazz: Class<*>,
    excluded: List<String>,
    visiting: MutableSet<Class<*>>,
): JsonObject? =
    when {
        clazz.isEnum -> enumSchema(clazz)

        clazz == String::class.java || clazz == Char::class.java || clazz == Character::class.java -> primitive("STRING")

        clazz in INTEGER_TYPES -> primitive("INTEGER")

        clazz in NUMBER_TYPES -> primitive("NUMBER")

        clazz == Boolean::class.java || clazz == java.lang.Boolean::class.java -> primitive("BOOLEAN")

        clazz.isArray -> schemaOf(clazz.componentType, excluded, visiting)?.let(::arraySchema)

        clazz.isInterface || clazz == Any::class.java || Map::class.java.isAssignableFrom(clazz) -> null

        else -> objectClassSchema(clazz, excluded, visiting)
    }

private fun objectClassSchema(
    clazz: Class<*>,
    excluded: List<String>,
    visiting: MutableSet<Class<*>>,
): JsonObject? {
    if (!visiting.add(clazz)) return null
    try {
        val denied = excluded + "\$stable" + "companion"
        val fields =
            clazz.declaredFields.filter {
                !Modifier.isStatic(it.modifiers) &&
                    !Modifier.isTransient(it.modifiers) &&
                    !it.isSynthetic &&
                    !it.name.startsWith("$") &&
                    it.name !in denied
            }
        if (fields.isEmpty()) return null

        val (required, nullable) = fieldOptionality(clazz)
        val properties = linkedMapOf<String, JsonObject>()
        val requiredNames = mutableListOf<String>()
        for (field in fields) {
            val schema = schemaOf(field.genericType, excluded, visiting) ?: return null
            // Gson reads and writes the @SerializedName, so that is the name the model must use.
            val name = field.getAnnotation(SerializedName::class.java)?.value ?: field.name
            // A constrained model tends to fill every property it is shown, so an optional object
            // comes back as an empty shell unless the schema says null is a valid answer.
            if (field.name in nullable) schema.addProperty("nullable", true)
            properties[name] = schema
            if (field.name in required) requiredNames += name
        }
        return objectSchema(properties, requiredNames)
    } finally {
        visiting.remove(clazz)
    }
}

private data class FieldOptionality(
    /** Non-null and without a constructor default: the model must always produce these. */
    val required: Set<String> = emptySet(),
    /** Declared nullable: the model may answer `null`. */
    val nullable: Set<String> = emptySet(),
)

/**
 * Read from [clazz]'s Kotlin properties. Empty when Kotlin metadata isn't readable (a Java class,
 * or metadata stripped by R8): then nothing is forced or relaxed and the schema only constrains
 * shape.
 */
private fun fieldOptionality(clazz: Class<*>): FieldOptionality =
    try {
        val kClass = clazz.kotlin
        val params = kClass.primaryConstructor?.parameters?.associateBy { it.name } ?: emptyMap()
        val (nullable, nonNull) = kClass.declaredMemberProperties.partition { it.returnType.isMarkedNullable }
        FieldOptionality(
            required = nonNull.filter { params[it.name]?.isOptional == false }.map { it.name }.toSet(),
            nullable = nullable.map { it.name }.toSet(),
        )
    } catch (e: Throwable) {
        FieldOptionality()
    }

private fun enumSchema(clazz: Class<*>): JsonObject {
    val names =
        clazz.enumConstants.map { constant ->
            val name = (constant as Enum<*>).name
            clazz.getField(name).getAnnotation(SerializedName::class.java)?.value ?: name
        }
    return primitive("STRING").apply {
        add("enum", JsonArray().also { array -> names.forEach(array::add) })
    }
}

private fun primitive(type: String) = JsonObject().apply { addProperty("type", type) }

private fun arraySchema(items: JsonObject) =
    JsonObject().apply {
        addProperty("type", "ARRAY")
        add("items", items)
    }

private fun objectSchema(
    properties: Map<String, JsonObject>,
    required: List<String>,
) = JsonObject().apply {
    addProperty("type", "OBJECT")
    add("properties", JsonObject().also { obj -> properties.forEach { (name, schema) -> obj.add(name, schema) } })
    add("propertyOrdering", JsonArray().also { array -> properties.keys.forEach(array::add) })
    if (required.isNotEmpty()) {
        add("required", JsonArray().also { array -> required.forEach(array::add) })
    }
}

private val INTEGER_TYPES =
    setOf<Class<*>>(
        Int::class.java,
        Integer::class.java,
        Long::class.java,
        java.lang.Long::class.java,
        Short::class.java,
        java.lang.Short::class.java,
        Byte::class.java,
        java.lang.Byte::class.java,
    )

private val NUMBER_TYPES =
    setOf<Class<*>>(
        Float::class.java,
        java.lang.Float::class.java,
        Double::class.java,
        java.lang.Double::class.java,
    )
