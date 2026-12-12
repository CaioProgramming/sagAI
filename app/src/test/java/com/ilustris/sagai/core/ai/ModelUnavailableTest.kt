package com.ilustris.sagai.core.ai

import com.ilustris.sagai.core.network.GeminiApiClient
import com.ilustris.sagai.core.network.GeminiHttpException
import okhttp3.OkHttpClient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A 404 from generateContent means the model is gone for this key (retired, or never offered to
 * it). It is remembered for the session so later picks skip it, instead of paying one failed
 * request per call like a 503 would.
 */
class ModelUnavailableTest {
    private val catalog = ModelCatalog(GeminiApiClient(OkHttpClient()))

    private fun http(
        code: Int,
        message: String,
    ) = GeminiHttpException(code, """{"error":{"code":$code,"message":"$message","status":"X"}}""")

    @Test
    fun `a 404 saying the model is gone is unavailable`() {
        assertTrue(isModelUnavailable(http(404, "This model models/gemini-2.5-flash-lite is no longer available to new users.")))
        assertTrue(isModelUnavailable(http(404, "models/gemini-9-x is not found for API version v1beta")))
    }

    @Test
    fun `overload, quota and bad requests are not unavailability`() {
        assertFalse(isModelUnavailable(http(503, "This model is currently experiencing high demand.")))
        assertFalse(isModelUnavailable(http(429, "You exceeded your current quota")))
        assertFalse(isModelUnavailable(http(400, "model not found in the request body")))
        assertFalse(isModelUnavailable(IllegalStateException("not found")))
    }

    @Test
    fun `a model marked unavailable stays so, with or without the models prefix`() {
        assertFalse(catalog.isUnavailable("gemini-2.5-flash-lite"))

        catalog.markUnavailable("models/gemini-2.5-flash-lite")

        assertTrue(catalog.isUnavailable("gemini-2.5-flash-lite"))
        assertTrue(catalog.isUnavailable("models/gemini-2.5-flash-lite"))
        assertFalse(catalog.isUnavailable("gemini-3.5-flash-lite"))
    }

    @Test
    fun `the schema-enforced rules include the one about the error field`() {
        assertTrue("ERROR_HANDLING" in SCHEMA_ENFORCED_RULES)
    }
}
