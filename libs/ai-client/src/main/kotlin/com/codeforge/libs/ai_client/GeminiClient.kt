// Modul: :libs:ai-client
package com.codeforge.libs.ai_client

import com.codeforge.core.domain.ai.AiChatMessage
import com.codeforge.core.domain.ai.AiChatOptions
import com.codeforge.core.domain.ai.AiEvent
import com.codeforge.core.domain.ai.AiRole
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Streaming-Client für die Google-Gemini-API (`streamGenerateContent`). */
@Singleton
class GeminiClient @Inject constructor() {

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Sendet [messages] und liefert die Antwort als Strom von [AiEvent]s.
     *
     * @param messages bisheriger Gesprächsverlauf.
     * @param options Modell, API-Schlüssel, Basis-URL und Generierungsoptionen.
     */
    fun stream(messages: List<AiChatMessage>, options: AiChatOptions): Flow<AiEvent> = flow {
        val baseUrl = AiHttpSupport.normalizeBaseUrl(options.baseUrl, "https://generativelanguage.googleapis.com", listOf("/v1beta", "/v1"))
        val apiKey = AiHttpSupport.cleanKey(options.apiKey)
        val url = URI.create("$baseUrl/v1beta/models/${options.model.trim()}:streamGenerateContent?alt=sse").toURL()

        val systemMessages = messages.filter { it.role == AiRole.SYSTEM }.joinToString("\n\n") { it.content }
        val dialogMessages = messages.filter { it.role != AiRole.SYSTEM }

        val body = buildJsonObject {
            if (systemMessages.isNotBlank()) {
                put(
                    "systemInstruction",
                    buildJsonObject {
                        put(
                            "parts",
                            buildJsonArray {
                                add(buildJsonObject { put("text", systemMessages) })
                            }
                        )
                    }
                )
            }
            put(
                "contents",
                buildJsonArray {
                    for (msg in dialogMessages) {
                        add(
                            buildJsonObject {
                                put("role", if (msg.role == AiRole.ASSISTANT) "model" else "user")
                                put(
                                    "parts",
                                    buildJsonArray {
                                        add(buildJsonObject { put("text", msg.content) })
                                    }
                                )
                            }
                        )
                    }
                }
            )
            val genConfig = buildJsonObject {
                options.temperature?.let { put("temperature", it.toDouble()) }
                options.maxTokens?.let { put("maxOutputTokens", it) }
            }
            if (genConfig.isNotEmpty()) {
                put("generationConfig", genConfig)
            }
        }.toString()

        var attempts = 0
        val maxAttempts = 3
        var delayMs = 1000L
        var connection: HttpURLConnection? = null

        while (attempts < maxAttempts) {
            attempts++
            try {
                connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 60_000
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "text/event-stream")
                    setRequestProperty("x-goog-api-key", apiKey)
                }

                connection.outputStream.use { os ->
                    OutputStreamWriter(os, Charsets.UTF_8).use { it.write(body) }
                }

                val responseCode = connection.responseCode
                if (responseCode == 429 || responseCode in 500..599) {
                    if (attempts < maxAttempts) {
                        connection.disconnect()
                        delay(delayMs)
                        delayMs *= 2
                        continue
                    }
                }

                if (responseCode !in 200..299) {
                    val errBody = try {
                        connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                    } catch (_: Exception) {
                        ""
                    }
                    val apiMessage = errorMessage(errBody)
                    val keyRejected = responseCode == 401 || responseCode == 403 ||
                        (responseCode == 400 && apiMessage.contains("API key", ignoreCase = true))
                    val msg = when {
                        keyRejected -> Res.string(R.string.ai_error_invalid_key)
                        responseCode == 429 -> Res.string(R.string.ai_error_quota_exceeded)
                        else -> Res.string(R.string.ai_error_generic, "HTTP $responseCode: $apiMessage")
                    }
                    emit(AiEvent.Error(msg))
                    emit(AiEvent.Done)
                    return@flow
                }

                val parser = SseEventParser()
                BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        val event = parser.parseLine(line!!) ?: continue
                        val data = event.data.trim()

                        if (data.isNotBlank()) {
                            try {
                                val root = json.parseToJsonElement(data).jsonObject

                                root["usageMetadata"]?.jsonObject?.let { u ->
                                    val prompt = u["promptTokenCount"]?.jsonPrimitive?.intOrNull ?: 0
                                    val completion = u["candidatesTokenCount"]?.jsonPrimitive?.intOrNull ?: 0
                                    val total = u["totalTokenCount"]?.jsonPrimitive?.intOrNull ?: (prompt + completion)
                                    emit(AiEvent.Usage(prompt, completion, total))
                                }

                                val candidates = root["candidates"]?.jsonArray
                                if (candidates != null && candidates.isNotEmpty()) {
                                    val parts = candidates[0].jsonObject["content"]?.jsonObject?.get("parts")?.jsonArray
                                    if (parts != null) {
                                        for (part in parts) {
                                            val text = part.jsonObject["text"]?.jsonPrimitive?.content
                                            if (!text.isNullOrEmpty()) {
                                                emit(AiEvent.TextDelta(text))
                                            }
                                        }
                                    }
                                }
                            } catch (_: Exception) {
                                // Ignore non-json lines
                            }
                        }
                    }
                }

                emit(AiEvent.Done)
                return@flow
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                if (attempts < maxAttempts) {
                    delay(delayMs)
                    delayMs *= 2
                    continue
                }
                emit(AiEvent.Error(AiHttpSupport.describe(e), e))
                emit(AiEvent.Done)
                return@flow
            } catch (e: Exception) {
                emit(AiEvent.Error(Res.string(R.string.ai_error_generic, e.message ?: e.toString()), e))
                emit(AiEvent.Done)
                return@flow
            } finally {
                connection?.disconnect()
            }
        }
    }.flowOn(Dispatchers.IO)

    /** Liest `error.message` aus Googles Fehler-JSON, sonst den Rohtext (gekürzt). */
    private fun errorMessage(body: String): String = try {
        json.parseToJsonElement(body).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
    } catch (_: Exception) {
        null
    } ?: body.take(300)

    /**
     * Prüft Schlüssel und Erreichbarkeit mit einer minimalen Anfrage.
     *
     * @return Erfolg mit kurzer Rückmeldung oder Fehler mit nutzerlesbarer Meldung.
     */
    suspend fun testConnection(options: AiChatOptions): Result<String> {
        // Zuerst die vollständige Modellliste: ein unbekanntes Modell wird sofort gemeldet statt als Timeout.
        // Schlägt die Liste selbst fehl (Netz, Schlüsselbeschränkung), entscheidet die eigentliche Testanfrage.
        fetchModels(options).getOrNull()?.let { available ->
            missingModelMessage(options.model, available)?.let { return Result.failure(IOException(it)) }
        }
        val testOptions = options.copy(maxTokens = 5)
        val msg = AiChatMessage(id = "test", role = AiRole.USER, content = "Ping")
        var responseText = ""
        var errorMsg: String? = null

        try {
            stream(listOf(msg), testOptions).collect { event ->
                when (event) {
                    is AiEvent.TextDelta -> responseText += event.text
                    is AiEvent.Error -> errorMsg = event.message
                    else -> Unit
                }
            }
        } catch (e: Exception) {
            return Result.failure(e)
        }

        return if (errorMsg != null) {
            Result.failure(IOException(errorMsg))
        } else {
            Result.success(responseText.ifEmpty { "OK" })
        }
    }

    /**
     * Lädt die für den Schlüssel verfügbaren Modelle.
     *
     * @return Liste der Modellnamen oder Fehler.
     */
    suspend fun fetchModels(options: AiChatOptions): Result<List<String>> = withContext(Dispatchers.IO) {
        val baseUrl = AiHttpSupport.normalizeBaseUrl(options.baseUrl, "https://generativelanguage.googleapis.com", listOf("/v1beta", "/v1"))
        val key = AiHttpSupport.cleanKey(options.apiKey)
        val models = LinkedHashSet<String>()
        var pageToken: String? = null
        try {
            // Die Liste ist seitenweise (Standard 50 Einträge): alle Seiten lesen, sonst fehlen Modelle.
            repeat(MAX_MODEL_PAGES) {
                val query = "pageSize=1000" + (pageToken?.let { "&pageToken=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: "")
                val connection = (URI.create("$baseUrl/v1beta/models?$query").toURL().openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("x-goog-api-key", key)
                }
                try {
                    if (connection.responseCode !in 200..299) {
                        return@withContext Result.failure(IOException("HTTP ${connection.responseCode}"))
                    }
                    val root = json.parseToJsonElement(connection.inputStream.bufferedReader().use { it.readText() }).jsonObject
                    root["models"]?.jsonArray?.forEach {
                        val name = it.jsonObject["name"]?.jsonPrimitive?.content ?: return@forEach
                        models += name.removePrefix("models/")
                    }
                    pageToken = root["nextPageToken"]?.jsonPrimitive?.content?.takeIf { it.isNotEmpty() }
                } finally {
                    connection.disconnect()
                }
                if (pageToken == null) return@withContext Result.success(models.sorted())
            }
            Result.success(models.sorted())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        private const val MAX_MODEL_PAGES = 10

        /** Meldung, wenn [model] nicht in [available] steht; `null`, wenn es verfügbar ist oder die Liste leer bleibt. */
        internal fun missingModelMessage(model: String, available: List<String>): String? {
            val wanted = model.trim().removePrefix("models/")
            if (wanted.isEmpty() || available.isEmpty() || wanted in available) return null
            val hints = available.filter { "flash" in it && "tts" !in it && "image" !in it }.ifEmpty { available }.take(5)
            return Res.string(R.string.ai_error_model_unavailable, wanted, hints.joinToString(", "))
        }
    }
}
