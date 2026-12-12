package com.ilustris.sagai.core.ai

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.ilustris.sagai.core.network.GeminiApiCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class GeminiRequestBuilderResponseSchemaTest {
    private val schema: JsonObject =
        JsonParser
            .parseString("""{"type":"OBJECT","properties":{"data":{"type":"STRING"}}}""")
            .asJsonObject

    private fun encodedGenerationConfig(assembly: GeminiRequestAssembly) =
        JsonParser
            .parseString(GeminiApiCodec.encodeRequestJson(assembly.request))
            .asJsonObject
            .getAsJsonObject("generationConfig")

    @Test
    fun `a call that does not opt in sends no schema and no mime type`() {
        val assembly = geminiRequest { task("hi") }

        assertNull(assembly.request.generationConfig.responseSchema)
        assertNull(assembly.request.generationConfig.responseMimeType)
        val config = encodedGenerationConfig(assembly)
        assertFalse(config.has("responseSchema"))
        assertFalse(config.has("response_mime_type"))
    }

    @Test
    fun `an opted-in call sends the schema and forces application json`() {
        val assembly = geminiRequest {
            task("hi")
            responseSchema(schema)
        }

        assertEquals("application/json", assembly.request.generationConfig.responseMimeType)
        val config = encodedGenerationConfig(assembly)
        assertEquals("application/json", config.get("response_mime_type").asString)
        assertEquals(schema, config.getAsJsonObject("responseSchema"))
    }
}
