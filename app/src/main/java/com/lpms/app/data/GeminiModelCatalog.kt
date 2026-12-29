package com.lpms.app.data

enum class GeminiModelTier(val tagLabel: String, val sortOrder: Int) {
    FLASH_LITE("Cheapest", 0),
    FLASH("Balanced", 1),
    PRO("Best quality", 2),
    OTHER("", 3),
}

data class GeminiModelInfo(
    val id: String,
    val displayName: String,
    val inputTokenLimit: Int? = null,
) {
    val tier: GeminiModelTier
        get() = GeminiModelCatalog.tierForId(id)

    val tagLabel: String
        get() = tier.tagLabel
}

sealed class GeminiModelListResult {
    data class Live(val models: List<GeminiModelInfo>) : GeminiModelListResult()
    data class Fallback(
        val models: List<GeminiModelInfo>,
        val note: String = FALLBACK_NOTE,
    ) : GeminiModelListResult()

    companion object {
        const val FALLBACK_NOTE = "Could not load the live list."
    }
}

/**
 * Filtering, sorting, tagging, friendly display naming, and current built-in fallback
 * catalog for Gemini text models.
 */
object GeminiModelCatalog {

    const val PRICING_URL = "https://ai.google.dev/pricing"
    const val UNAVAILABLE_MODEL_MESSAGE =
        "This model is not available for your key. Pick another model."

    private val VERSION_REGEX = Regex("gemini-(\\d+)(?:\\.(\\d+))?", RegexOption.IGNORE_CASE)

    private val EXCLUDED_ID_TOKENS = listOf(
        "embedding",
        "embed",
        "imagen",
        "image",
        "audio",
        "tts",
        "speech",
        "live",
        "veo",
        "lyria",
        "robotics",
        "computer-use",
        "deep-research",
        "vision",
        "tuning",
        "aqa",
        "deprecated",
    )

    private val DEPRECATED_PREFIXES = listOf(
        "gemini-1.0",
        "gemini-1.5",
        "gemini-pro",
        "gemini-ultra",
    )

    /**
     * Built-in fallback list from current Gemini API documentation,
     * sorted Flash-Lite first, then Flash, then Pro (newest first in each group).
     */
    val fallbackModels: List<GeminiModelInfo> = listOf(
        GeminiModelInfo(
            id = "gemini-3.5-flash-lite",
            displayName = "Gemini 3.5 Flash-Lite",
            inputTokenLimit = 1_048_576,
        ),
        GeminiModelInfo(
            id = "gemini-3.1-flash-lite",
            displayName = "Gemini 3.1 Flash-Lite",
            inputTokenLimit = 1_048_576,
        ),
        GeminiModelInfo(
            id = "gemini-2.5-flash-lite",
            displayName = "Gemini 2.5 Flash-Lite",
            inputTokenLimit = 1_048_576,
        ),
        GeminiModelInfo(
            id = "gemini-3.8-flash",
            displayName = "Gemini 3.8 Flash",
            inputTokenLimit = 1_048_576,
        ),
        GeminiModelInfo(
            id = "gemini-3.6-flash",
            displayName = "Gemini 3.6 Flash",
            inputTokenLimit = 1_048_576,
        ),
        GeminiModelInfo(
            id = "gemini-2.5-flash",
            displayName = "Gemini 2.5 Flash",
            inputTokenLimit = 1_048_576,
        ),
        GeminiModelInfo(
            id = "gemini-3.1-pro",
            displayName = "Gemini 3.1 Pro",
            inputTokenLimit = 1_048_576,
        ),
        GeminiModelInfo(
            id = "gemini-2.5-pro",
            displayName = "Gemini 2.5 Pro",
            inputTokenLimit = 1_048_576,
        ),
    )

    val defaultModelId: String
        get() = fallbackModels.first().id

    fun tierForId(modelId: String): GeminiModelTier {
        val lower = modelId.lowercase()
        return when {
            lower.contains("flash-lite") -> GeminiModelTier.FLASH_LITE
            lower.contains("flash") -> GeminiModelTier.FLASH
            lower.contains("pro") -> GeminiModelTier.PRO
            else -> GeminiModelTier.OTHER
        }
    }

    fun isEligibleTextModel(
        id: String,
        displayName: String,
        description: String,
        supportedMethods: List<String>,
    ): Boolean {
        if ("generateContent" !in supportedMethods) return false

        val lowerId = id.lowercase().trim()
        if (!lowerId.startsWith("gemini-")) return false

        if (DEPRECATED_PREFIXES.any { lowerId == it || lowerId.startsWith("$it-") }) {
            return false
        }

        if (EXCLUDED_ID_TOKENS.any { lowerId.contains(it) }) {
            return false
        }

        val lowerName = displayName.lowercase()
        val lowerDesc = description.lowercase()
        if (lowerName.contains("deprecated") ||
            lowerDesc.contains("deprecated") ||
            lowerDesc.contains("discontinued") ||
            lowerDesc.contains("shut down") ||
            lowerName.contains("embedding") ||
            lowerName.contains("image generation") ||
            lowerName.contains("native audio") ||
            lowerName.contains("text-to-speech")
        ) {
            return false
        }

        return true
    }

    fun sortModels(models: List<GeminiModelInfo>): List<GeminiModelInfo> {
        return models
            .distinctBy { it.id.lowercase() }
            .sortedWith(
                compareBy<GeminiModelInfo> { it.tier.sortOrder }
                    .thenByDescending { parseVersionScore(it.id) }
                    .thenBy { isPreRelease(it.id) }
                    .thenByDescending { it.id.lowercase() },
            )
    }

    fun newestFlashLite(models: List<GeminiModelInfo>): GeminiModelInfo? {
        return sortModels(models).firstOrNull { it.tier == GeminiModelTier.FLASH_LITE }
    }

    fun friendlyNameForId(
        modelId: String,
        knownModels: List<GeminiModelInfo> = fallbackModels,
    ): String {
        val trimmed = modelId.trim()
        if (trimmed.isEmpty()) return fallbackModels.first().displayName
        knownModels.firstOrNull { it.id.equals(trimmed, ignoreCase = true) }
            ?.displayName
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }

        fallbackModels.firstOrNull { it.id.equals(trimmed, ignoreCase = true) }
            ?.displayName
            ?.let { return it }

        return trimmed
            .split('-')
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                when (part.lowercase()) {
                    "gemini" -> "Gemini"
                    "flash" -> "Flash"
                    "lite" -> "Lite"
                    "pro" -> "Pro"
                    "preview" -> "Preview"
                    "exp" -> "Exp"
                    else -> part.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase() else ch.toString()
                    }
                }
            }
            .replace("Flash Lite", "Flash-Lite")
    }

    /**
     * Compact display suffix for Chat and Studio mode labels, e.g.
     * "gemini-3.5-flash-lite" -> "3.5 flash-lite", "gemini-3.8-flash" -> "3.8 flash".
     */
    fun shortBadgeLabel(modelId: String): String {
        val trimmed = modelId.trim()
        if (trimmed.isEmpty()) return "flash-lite"
        val withoutPrefix = trimmed.removePrefix("gemini-").removePrefix("Gemini-")
        val match = Regex("^(\\d+(?:\\.\\d+)?)-(.+)$").find(withoutPrefix)
        return if (match != null) {
            "${match.groupValues[1]} ${match.groupValues[2]}"
        } else {
            withoutPrefix
        }
    }

    fun formatTokenLimit(limit: Int?): String? {
        if (limit == null || limit <= 0) return null
        com.lpms.app.rust.LpmsRustCore.formatTokenLimitOrNull(limit.toLong())
            ?.takeIf { it.isNotEmpty() }
            ?.let { return it }
        return when {
            limit >= 1_000_000 -> {
                val roundedTenths = kotlin.math.round(limit / 100_000.0).toLong()
                if (roundedTenths % 10L == 0L) {
                    "${roundedTenths / 10L}M input tokens"
                } else {
                    "${roundedTenths / 10L}.${roundedTenths % 10L}M input tokens"
                }
            }
            limit >= 1_000 -> "${(limit + 500) / 1_000}K input tokens"
            else -> "$limit input tokens"
        }
    }

    private fun parseVersionScore(modelId: String): Int {
        val match = VERSION_REGEX.find(modelId) ?: return 0
        val major = match.groupValues[1].toIntOrNull() ?: 0
        val minor = match.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
        return major * 100 + minor
    }

    private fun isPreRelease(modelId: String): Int {
        val lower = modelId.lowercase()
        return when {
            lower.contains("exp") -> 2
            lower.contains("preview") || lower.contains("beta") -> 1
            else -> 0
        }
    }
}
