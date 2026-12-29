package com.lpms.app.data

import android.content.Context
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class GeminiTokenUsage(
    val promptTokens: Int,
    val outputTokens: Int,
    val totalTokens: Int = promptTokens + outputTokens,
)

data class GeminiResponse(
    val text: String,
    val usage: GeminiTokenUsage,
    val model: String,
)

sealed class GeminiError(val userMessage: String) {
    data class ConsentRequired(
        val message: String = "Please accept the Gemini privacy notice in Settings before connecting.",
    ) : GeminiError(message)

    data class NoApiKey(
        val message: String = "No Gemini API key saved. Add your key in Settings or use Offline mode.",
    ) : GeminiError(message)

    data class InvalidApiKey(
        val message: String = "Invalid Gemini API key. Check your key in Settings and try again.",
    ) : GeminiError(message)

    data class NoInternet(
        val message: String = "No internet connection. Check your network or use Offline mode.",
    ) : GeminiError(message)

    data class RateLimitReached(
        val message: String = "Free limit reached, try later or use Offline mode",
    ) : GeminiError(message)

    data class BlockedOrEmpty(
        val message: String = "Gemini returned an empty or blocked answer. Try rephrasing your question.",
    ) : GeminiError(message)

    data class InvalidModel(
        val message: String = GeminiModelCatalog.UNAVAILABLE_MODEL_MESSAGE,
    ) : GeminiError(message)

    data class ServerError(
        val message: String = "Gemini server error. Please try again in a moment.",
    ) : GeminiError(message)

    data class RequestError(
        val message: String,
    ) : GeminiError(message)
}

sealed class GeminiResult {
    data class Success(val response: GeminiResponse) : GeminiResult()
    data class Failure(val error: GeminiError) : GeminiResult()
}

/**
 * Lightweight Gemini REST API client using HttpURLConnection and org.json on Dispatchers.IO.
 * Sends the API key strictly in the x-goog-api-key header, never in the URL, and never logs it.
 */
class GeminiService(
    private val settingsRepository: GeminiSettingsRepository,
    private val usageCounter: UsageCounter,
) {

    /**
     * Generates a response from the configured Gemini model.
     *
     * @param systemInstruction Optional system instruction guiding model behavior.
     * @param userText User prompt text. Sanitized with [QuestionSanitizer] when enabled in settings
     *                 unless [applyQuestionSanitizer] is explicitly set to false.
     * @param maxOutputTokens Maximum output tokens; defaults to the user's Settings preference.
     */
    suspend fun generate(
        systemInstruction: String,
        userText: String,
        maxOutputTokens: Int? = null,
        applyQuestionSanitizer: Boolean? = null,
        modelOverride: String? = null,
    ): GeminiResult = withContext(Dispatchers.IO) {
        val settings = settingsRepository.getSettingsSnapshot()
        if (!settings.privacyConsentGiven) {
            return@withContext GeminiResult.Failure(GeminiError.ConsentRequired())
        }

        val apiKey = settingsRepository.getApiKey().trim()
        if (apiKey.isEmpty()) {
            return@withContext GeminiResult.Failure(GeminiError.NoApiKey())
        }

        val model = (modelOverride ?: settings.modelName)
            .trim()
            .ifBlank { GeminiSettingsRepository.DEFAULT_GEMINI_MODEL }
        if (!SAFE_MODEL_NAME_REGEX.matches(model)) {
            return@withContext GeminiResult.Failure(GeminiError.InvalidModel())
        }

        val shouldSanitize = applyQuestionSanitizer ?: settings.sanitizeQuestions
        val finalUserText = QuestionSanitizer.sanitize(userText, enabled = shouldSanitize)
        val tokenLimit = (maxOutputTokens ?: settings.maxAnswerLength.maxTokens).coerceIn(16, 8192)

        val firstAttempt = executeRequest(
            model = model,
            apiKey = apiKey,
            systemInstruction = systemInstruction,
            userText = finalUserText,
            maxOutputTokens = tokenLimit,
            includeThinkingConfig = true,
        )

        // If a custom or future model rejects thinkingConfig with HTTP 400, retry once without it.
        if (firstAttempt is InternalAttempt.RetryWithoutThinking) {
            val fallbackAttempt = executeRequest(
                model = model,
                apiKey = apiKey,
                systemInstruction = systemInstruction,
                userText = finalUserText,
                maxOutputTokens = tokenLimit,
                includeThinkingConfig = false,
            )
            return@withContext when (fallbackAttempt) {
                is InternalAttempt.Done -> fallbackAttempt.result
                is InternalAttempt.RetryWithoutThinking ->
                    GeminiResult.Failure(GeminiError.RequestError("Gemini rejected the request settings."))
            }
        }

        (firstAttempt as InternalAttempt.Done).result
    }

    /**
     * Sends a minimal test request to confirm the saved API key and model name work.
     */
    suspend fun testConnection(modelOverride: String? = null): GeminiResult {
        return generate(
            systemInstruction = "Reply with only the single word OK.",
            userText = "Reply OK.",
            maxOutputTokens = 128,
            applyQuestionSanitizer = false,
            modelOverride = modelOverride,
        )
    }

    /**
     * Fetches the live list of eligible text models from the Gemini API models.list endpoint
     * using the saved API key in the x-goog-api-key header. Falls back cleanly on any error.
     */
    suspend fun fetchAvailableModels(): GeminiModelListResult = withContext(Dispatchers.IO) {
        val apiKey = settingsRepository.getApiKey().trim()
        if (apiKey.isEmpty()) {
            return@withContext GeminiModelListResult.Fallback(
                models = GeminiModelCatalog.fallbackModels,
            )
        }

        val collected = mutableListOf<GeminiModelInfo>()
        var pageToken: String? = null
        var pagesFetched = 0

        try {
            while (pagesFetched < MAX_MODEL_LIST_PAGES) {
                pagesFetched++
                val endpoint = buildString {
                    append(BASE_URL)
                    append("?pageSize=100")
                    if (!pageToken.isNullOrBlank()) {
                        append("&pageToken=")
                        append(java.net.URLEncoder.encode(pageToken, "UTF-8"))
                    }
                }

                var connection: HttpURLConnection? = null
                val responseText = try {
                    val url = URL(endpoint)
                    connection = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = TIMEOUT_MS
                        readTimeout = TIMEOUT_MS
                        doInput = true
                        useCaches = false
                        setRequestProperty("Accept", "application/json")
                        setRequestProperty("x-goog-api-key", apiKey)
                    }
                    val code = connection.responseCode
                    if (code !in 200..299) {
                        return@withContext GeminiModelListResult.Fallback(
                            models = GeminiModelCatalog.fallbackModels,
                        )
                    }
                    readResponseBody(connection, isSuccess = true)
                } finally {
                    connection?.disconnect()
                }

                val root = JSONObject(responseText)
                val modelsArr = root.optJSONArray("models")
                if (modelsArr != null) {
                    for (i in 0 until modelsArr.length()) {
                        val obj = modelsArr.optJSONObject(i) ?: continue
                        val rawName = obj.optString("name", "").trim()
                        val modelId = rawName.removePrefix("models/").trim()
                        if (modelId.isEmpty()) continue

                        val displayName = obj.optString("displayName", "").trim()
                            .ifBlank { GeminiModelCatalog.friendlyNameForId(modelId) }
                        val description = obj.optString("description", "")
                        val inputLimit = obj.optInt("inputTokenLimit", -1).takeIf { it > 0 }
                        val methodsArr = obj.optJSONArray("supportedGenerationMethods")
                        val methods = buildList {
                            if (methodsArr != null) {
                                for (m in 0 until methodsArr.length()) {
                                    methodsArr.optString(m)?.takeIf { it.isNotBlank() }?.let { add(it) }
                                }
                            }
                        }

                        if (GeminiModelCatalog.isEligibleTextModel(
                                id = modelId,
                                displayName = displayName,
                                description = description,
                                supportedMethods = methods,
                            )
                        ) {
                            collected.add(
                                GeminiModelInfo(
                                    id = modelId,
                                    displayName = displayName,
                                    inputTokenLimit = inputLimit,
                                ),
                            )
                        }
                    }
                }

                pageToken = root.optString("nextPageToken", "").trim().ifBlank { null }
                if (pageToken == null) break
            }
        } catch (_: Exception) {
            return@withContext GeminiModelListResult.Fallback(
                models = GeminiModelCatalog.fallbackModels,
            )
        }

        val sorted = GeminiModelCatalog.sortModels(collected)
        if (sorted.isEmpty()) {
            GeminiModelListResult.Fallback(models = GeminiModelCatalog.fallbackModels)
        } else {
            GeminiModelListResult.Live(models = sorted)
        }
    }

    private suspend fun executeRequest(
        model: String,
        apiKey: String,
        systemInstruction: String,
        userText: String,
        maxOutputTokens: Int,
        includeThinkingConfig: Boolean,
    ): InternalAttempt {
        val endpoint = "$BASE_URL/$model:generateContent"
        val requestBody = buildRequestJson(
            model = model,
            systemInstruction = systemInstruction,
            userText = userText,
            maxOutputTokens = maxOutputTokens,
            includeThinkingConfig = includeThinkingConfig,
        ).toString()

        var connection: HttpURLConnection? = null
        return try {
            val url = URL(endpoint)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doInput = true
                doOutput = true
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("x-goog-api-key", apiKey)
            }

            connection.outputStream.use { out ->
                out.write(requestBody.toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val statusCode = connection.responseCode
            val responseText = readResponseBody(connection, statusCode in 200..299)

            if (statusCode in 200..299) {
                InternalAttempt.Done(parseSuccessResponse(responseText, model))
            } else {
                handleHttpError(
                    statusCode = statusCode,
                    errorBody = responseText,
                    canRetryWithoutThinking = includeThinkingConfig,
                )
            }
        } catch (_: UnknownHostException) {
            InternalAttempt.Done(GeminiResult.Failure(GeminiError.NoInternet()))
        } catch (_: ConnectException) {
            InternalAttempt.Done(GeminiResult.Failure(GeminiError.NoInternet()))
        } catch (_: NoRouteToHostException) {
            InternalAttempt.Done(GeminiResult.Failure(GeminiError.NoInternet()))
        } catch (_: SocketTimeoutException) {
            InternalAttempt.Done(
                GeminiResult.Failure(
                    GeminiError.NoInternet("Connection timed out. Check your internet or try again."),
                ),
            )
        } catch (_: SSLException) {
            InternalAttempt.Done(
                GeminiResult.Failure(
                    GeminiError.NoInternet("Secure connection failed. Check your network and device date."),
                ),
            )
        } catch (_: IOException) {
            InternalAttempt.Done(GeminiResult.Failure(GeminiError.NoInternet()))
        } finally {
            connection?.disconnect()
        }
    }

    private fun buildRequestJson(
        model: String,
        systemInstruction: String,
        userText: String,
        maxOutputTokens: Int,
        includeThinkingConfig: Boolean,
    ): JSONObject {
        val root = JSONObject()

        if (systemInstruction.isNotBlank()) {
            root.put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstruction)),
                ),
            )
        }

        root.put(
            "contents",
            JSONArray().put(
                JSONObject()
                    .put("role", "user")
                    .put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", userText)),
                    ),
            ),
        )

        val generationConfig = JSONObject().apply {
            put("temperature", DEFAULT_TEMPERATURE)
            put("maxOutputTokens", maxOutputTokens)
            if (includeThinkingConfig) {
                buildThinkingConfig(model)?.let { put("thinkingConfig", it) }
            }
        }
        root.put("generationConfig", generationConfig)

        return root
    }

    private fun buildThinkingConfig(model: String): JSONObject? {
        val lower = model.lowercase()
        return when {
            lower.startsWith("gemini-3") -> {
                val level = if (lower.contains("pro")) "LOW" else "MINIMAL"
                JSONObject().put("thinkingLevel", level)
            }
            lower.startsWith("gemini-2.5") && !lower.contains("pro") -> {
                JSONObject().put("thinkingBudget", 0)
            }
            else -> null
        }
    }

    private suspend fun parseSuccessResponse(
        responseBody: String,
        model: String,
    ): GeminiResult {
        val root = try {
            JSONObject(responseBody)
        } catch (_: JSONException) {
            return GeminiResult.Failure(
                GeminiError.ServerError("Unexpected response from Gemini. Please try again."),
            )
        }

        val usageObj = root.optJSONObject("usageMetadata")
        val promptTokens = usageObj?.optInt("promptTokenCount", 0)?.coerceAtLeast(0) ?: 0
        val candidatesTokens = usageObj?.optInt("candidatesTokenCount", 0)?.coerceAtLeast(0) ?: 0
        val thoughtsTokens = usageObj?.optInt("thoughtsTokenCount", 0)?.coerceAtLeast(0) ?: 0
        val outputTokens = candidatesTokens + thoughtsTokens
        val totalTokens = usageObj?.optInt("totalTokenCount", promptTokens + outputTokens)
            ?.coerceAtLeast(promptTokens + outputTokens)
            ?: (promptTokens + outputTokens)

        if (usageObj != null || promptTokens > 0 || outputTokens > 0) {
            usageCounter.recordUsage(promptTokens = promptTokens, outputTokens = outputTokens)
        }

        val promptFeedback = root.optJSONObject("promptFeedback")
        val blockReason = promptFeedback?.optString("blockReason", "").orEmpty()
        if (blockReason.isNotBlank()) {
            return GeminiResult.Failure(GeminiError.BlockedOrEmpty())
        }

        val candidates = root.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            return GeminiResult.Failure(GeminiError.BlockedOrEmpty())
        }

        val firstCandidate = candidates.optJSONObject(0)
            ?: return GeminiResult.Failure(GeminiError.BlockedOrEmpty())

        val finishReason = firstCandidate.optString("finishReason", "")
        val content = firstCandidate.optJSONObject("content")
        val parts = content?.optJSONArray("parts")

        val textBuilder = StringBuilder()
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                val partText = part.optString("text", "")
                if (partText.isNotEmpty()) {
                    textBuilder.append(partText)
                }
            }
        }

        val answerText = textBuilder.toString().trim()
        if (answerText.isEmpty()) {
            return if (finishReason in BLOCKED_FINISH_REASONS) {
                GeminiResult.Failure(GeminiError.BlockedOrEmpty())
            } else {
                GeminiResult.Failure(GeminiError.BlockedOrEmpty())
            }
        }

        return GeminiResult.Success(
            GeminiResponse(
                text = answerText,
                usage = GeminiTokenUsage(
                    promptTokens = promptTokens,
                    outputTokens = outputTokens,
                    totalTokens = totalTokens,
                ),
                model = model,
            ),
        )
    }

    private fun handleHttpError(
        statusCode: Int,
        errorBody: String,
        canRetryWithoutThinking: Boolean,
    ): InternalAttempt {
        val apiMessage = extractApiErrorMessage(errorBody)
        val lowerBody = errorBody.lowercase()
        val lowerMessage = apiMessage.lowercase()

        if (statusCode == 400 && canRetryWithoutThinking &&
            (lowerMessage.contains("thinking") || lowerBody.contains("thinkingconfig"))
        ) {
            return InternalAttempt.RetryWithoutThinking
        }

        val error: GeminiError = when {
            statusCode == 429 -> GeminiError.RateLimitReached()
            statusCode == 401 || statusCode == 403 -> GeminiError.InvalidApiKey()
            statusCode == 400 && (
                lowerBody.contains("api_key_invalid") ||
                    lowerMessage.contains("api key not valid") ||
                    lowerMessage.contains("api key")
                ) -> GeminiError.InvalidApiKey()
            statusCode == 404 -> GeminiError.InvalidModel()
            statusCode == 400 && (
                lowerMessage.contains("not found") ||
                    lowerMessage.contains("not supported") ||
                    (lowerMessage.contains("model") && lowerMessage.contains("invalid"))
                ) -> GeminiError.InvalidModel()
            statusCode in 500..599 -> GeminiError.ServerError()
            else -> GeminiError.RequestError(
                if (apiMessage.isNotBlank()) {
                    "Gemini request failed ($statusCode): ${apiMessage.take(140)}"
                } else {
                    "Gemini request failed (HTTP $statusCode)."
                },
            )
        }
        return InternalAttempt.Done(GeminiResult.Failure(error))
    }

    private fun extractApiErrorMessage(errorBody: String): String {
        if (errorBody.isBlank()) return ""
        return try {
            JSONObject(errorBody)
                .optJSONObject("error")
                ?.optString("message", "")
                .orEmpty()
                .trim()
        } catch (_: JSONException) {
            ""
        }
    }

    private fun readResponseBody(connection: HttpURLConnection, isSuccess: Boolean): String {
        val stream = if (isSuccess) {
            connection.inputStream
        } else {
            connection.errorStream ?: connection.inputStream
        } ?: return ""
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private sealed class InternalAttempt {
        data class Done(val result: GeminiResult) : InternalAttempt()
        data object RetryWithoutThinking : InternalAttempt()
    }

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        private const val TIMEOUT_MS = 30_000
        private const val DEFAULT_TEMPERATURE = 0.2
        private const val MAX_MODEL_LIST_PAGES = 4

        private val SAFE_MODEL_NAME_REGEX = Regex("^[A-Za-z0-9._-]{2,80}$")
        private val BLOCKED_FINISH_REASONS = setOf(
            "SAFETY",
            "RECITATION",
            "BLOCKLIST",
            "PROHIBITED_CONTENT",
            "SPII",
        )

        @Volatile
        private var instance: GeminiService? = null

        fun getInstance(context: Context): GeminiService {
            val appContext = context.applicationContext
            return instance ?: synchronized(this) {
                instance ?: GeminiService(
                    settingsRepository = GeminiSettingsRepository.getInstance(appContext),
                    usageCounter = UsageCounter.getInstance(appContext),
                ).also { instance = it }
            }
        }
    }
}
