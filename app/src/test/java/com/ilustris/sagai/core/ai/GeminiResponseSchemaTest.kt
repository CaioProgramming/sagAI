package com.ilustris.sagai.core.ai

import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import com.ilustris.sagai.core.ai.model.GeneratedContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiResponseSchemaTest {
    private enum class Mood { CALM, TENSE }

    private data class Inner(
        val label: String,
    )

    private data class Sample(
        val title: String,
        val count: Int,
        val ratio: Double,
        val done: Boolean,
        val mood: Mood,
        val tags: List<String>,
        val inner: Inner,
        @SerializedName("renamed") val original: String,
        val note: String? = null,
        val internalFlag: Boolean = false,
    )

    private data class WithOptionalObject(
        val inner: Inner? = null,
    )

    private data class WithMap(
        val scores: Map<String, Int>,
    )

    private fun data(schema: JsonObject) = schema.getAsJsonObject("properties").getAsJsonObject("data")

    private fun props(schema: JsonObject) = schema.getAsJsonObject("properties")

    @Test
    fun `envelope is data only unless the call carries safety instructions`() {
        val schema = buildGeminiResponseSchema(Sample::class.java, emptyList())!!

        assertEquals("OBJECT", schema.get("type").asString)
        assertTrue(props(schema).has("data"))
        assertTrue(!props(schema).has("error"))
    }

    @Test
    fun `an interactive call gets a nullable error that is never required`() {
        val schema = buildGeminiResponseSchema(Sample::class.java, emptyList(), includeError = true)!!
        val error = props(schema).getAsJsonObject("error")

        assertTrue(error.get("nullable").asBoolean)
        assertTrue(error.has("description"))
        assertNull(schema.get("required"))
    }

    @Test
    fun `fields map to schema types, enums, arrays and nested objects`() {
        val sample = props(data(buildGeminiResponseSchema(Sample::class.java, emptyList())!!))

        assertEquals("STRING", sample.getAsJsonObject("title").get("type").asString)
        assertEquals("INTEGER", sample.getAsJsonObject("count").get("type").asString)
        assertEquals("NUMBER", sample.getAsJsonObject("ratio").get("type").asString)
        assertEquals("BOOLEAN", sample.getAsJsonObject("done").get("type").asString)
        assertEquals(listOf("CALM", "TENSE"), sample.getAsJsonObject("mood").getAsJsonArray("enum").map { it.asString })
        assertEquals("ARRAY", sample.getAsJsonObject("tags").get("type").asString)
        assertEquals("STRING", sample.getAsJsonObject("tags").getAsJsonObject("items").get("type").asString)
        assertEquals("STRING", props(sample.getAsJsonObject("inner")).getAsJsonObject("label").get("type").asString)
    }

    @Test
    fun `the Gson serialized name is the property name`() {
        val sample = props(data(buildGeminiResponseSchema(Sample::class.java, emptyList())!!))

        assertTrue(sample.has("renamed"))
        assertTrue(!sample.has("original"))
    }

    @Test
    fun `excluded fields are left out`() {
        val sample = props(data(buildGeminiResponseSchema(Sample::class.java, listOf("count", "internalFlag"))!!))

        assertTrue(!sample.has("count"))
        assertTrue(!sample.has("internalFlag"))
        assertTrue(sample.has("title"))
    }

    @Test
    fun `non-null fields without a default are required`() {
        val required = data(buildGeminiResponseSchema(Sample::class.java, emptyList())!!)
            .getAsJsonArray("required").map { it.asString }.toSet()

        assertTrue("title" in required)
        assertTrue("renamed" in required)
        assertTrue("note" !in required)
        assertTrue("internalFlag" !in required)
    }

    @Test
    fun `only fields declared nullable accept null`() {
        val sample = props(data(buildGeminiResponseSchema(Sample::class.java, emptyList())!!))

        assertTrue(sample.getAsJsonObject("note").get("nullable").asBoolean)
        assertTrue(!sample.getAsJsonObject("title").has("nullable"))
        // A default alone doesn't make null a legal value.
        assertTrue(!sample.getAsJsonObject("internalFlag").has("nullable"))
    }

    @Test
    fun `an optional object accepts null while its own required fields stay required`() {
        val optional = props(data(buildGeminiResponseSchema(WithOptionalObject::class.java, emptyList())!!))
            .getAsJsonObject("inner")

        assertTrue(optional.get("nullable").asBoolean)
        assertEquals(listOf("label"), optional.getAsJsonArray("required").map { it.asString })
    }

    @Test
    fun `a plain string is a string data field`() {
        val schema = buildGeminiResponseSchema(String::class.java, emptyList())!!

        assertEquals("STRING", data(schema).get("type").asString)
    }

    @Test
    fun `a list of objects is an array of objects`() {
        val type = object : com.google.gson.reflect.TypeToken<List<Inner>>() {}.type
        val array = data(buildGeminiResponseSchema(type, emptyList())!!)

        assertEquals("ARRAY", array.get("type").asString)
        assertEquals("OBJECT", array.getAsJsonObject("items").get("type").asString)
    }

    @Test
    fun `GeneratedContent wraps data and finalMessage`() {
        val type = object : com.google.gson.reflect.TypeToken<GeneratedContent<Inner>>() {}.type
        val content = props(data(buildGeminiResponseSchema(type, emptyList())!!))

        assertEquals("OBJECT", content.getAsJsonObject("data").get("type").asString)
        assertEquals("STRING", content.getAsJsonObject("finalMessage").get("type").asString)
    }

    @Test
    fun `a type with a map can't be constrained so no schema is built`() {
        assertNull(buildGeminiResponseSchema(WithMap::class.java, emptyList()))
        assertNotNull(buildGeminiResponseSchema(Inner::class.java, emptyList()))
    }
}
