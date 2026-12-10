package com.avshishi.app.ai

import com.avshishi.core.agent.LlmClient
import com.avshishi.core.agent.LlmRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.HttpURLConnection
import java.net.URL

class CloudException(message: String) : Exception(message)

/**
 * Google Gemini over its REST API. Only ever called after the user approved the exact request.
 */
class GeminiClient(
    private val apiKey: () -> String?,
    private val model: () -> String,
) : LlmClient {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun complete(request: LlmRequest): String = withContext(Dispatchers.IO) {
        val key = apiKey() ?: throw CloudException("no key")
        val name = model().ifBlank { DEFAULT_MODEL }
        val body = buildJsonObject {
            putJsonObject("systemInstruction") { putJsonArray("parts") { addJsonObject { put("text", request.systemPrompt) } } }
            putJsonArray("contents") {
                request.history.forEach { turn ->
                    addJsonObject {
                        put("role", if (turn.fromUser) "user" else "model")
                        putJsonArray("parts") { addJsonObject { put("text", turn.text) } }
                    }
                }
                addJsonObject {
                    put("role", "user")
                    putJsonArray("parts") { addJsonObject { put("text", request.userMessage) } }
                }
            }
        }
        val response = http("POST", "$BASE/models/${name.removePrefix("models/")}:generateContent", key, body.toString())
        val root = json.parseToJsonElement(response).jsonObject
        val parts = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject?.get("parts")?.jsonArray ?: throw CloudException("empty response")
        parts.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull }.joinToString("")
    }

    /** The models this key may use for text generation, newest names first. */
    suspend fun listModels(): List<String> = withContext(Dispatchers.IO) {
        val key = apiKey() ?: throw CloudException("no key")
        val root = json.parseToJsonElement(http("GET", "$BASE/models?pageSize=200", key, null)).jsonObject
        root["models"]?.jsonArray.orEmpty().mapNotNull { m ->
            val o = m.jsonObject
            val methods = o["supportedGenerationMethods"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
            val n = o["name"]?.jsonPrimitive?.contentOrNull
            if ("generateContent" in methods && n != null) n.removePrefix("models/") else null
        }.sortedDescending()
    }

    private fun http(method: String, url: String, key: String, body: String?): String {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 90_000
            setRequestProperty("x-goog-api-key", key)
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (body != null) doOutput = true
        }
        try {
            if (body != null) c.outputStream.use { it.write(body.toByteArray()) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw CloudException("HTTP $code: ${text.take(300)}")
            return text
        } finally {
            c.disconnect()
        }
    }

    companion object {
        private const val BASE = "https://generativelanguage.googleapis.com/v1beta"
        const val DEFAULT_MODEL = "gemini-flash-latest"

        /** Picks a sensible default from the list: a "flash" model, preferring "latest". */
        fun pickDefault(models: List<String>): String =
            models.firstOrNull { it == DEFAULT_MODEL }
                ?: models.firstOrNull { it.contains("flash") && !it.contains("lite") && !it.contains("image") && !it.contains("tts") }
                ?: models.firstOrNull()
                ?: DEFAULT_MODEL

    }
}
