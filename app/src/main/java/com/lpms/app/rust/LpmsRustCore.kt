package com.lpms.app.rust

/**
 * JNI bridge to the zero-dependency Rust core engine (`rust/lpms-core`).
 *
 * All functions use lossless UTF-16 JNI calls so Devanagari script and emoji glyphs
 * round-trip without Modified-UTF-8 corruption. If the native library is unavailable
 * (e.g., inside JVM unit tests without an Android NDK build), [isAvailable] is `false`
 * so callers can fall back cleanly to the hardened Kotlin implementations.
 */
object LpmsRustCore {

    @Volatile
    private var loaded: Boolean = false

    val isAvailable: Boolean
        get() = loaded

    init {
        loaded = try {
            System.loadLibrary("lpms_core")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    @JvmStatic
    external fun nativeVersion(): String

    @JvmStatic
    external fun nativeNormalizeDigits(input: String): String

    @JvmStatic
    external fun nativeSanitizeQuestion(text: String, enabled: Boolean): String

    @JvmStatic
    external fun nativeMatchNotebookEmoji(title: String): String

    @JvmStatic
    external fun nativeIsTextGarbled(text: String): Boolean

    @JvmStatic
    external fun nativeBuildFtsQuery(rawQuery: String, useOr: Boolean): String

    @JvmStatic
    external fun nativeComputeBm25(matchInfo: ByteArray): Double

    @JvmStatic
    external fun nativeExpandLegalQueryJson(rawQuery: String): String

    @JvmStatic
    external fun nativeFindSectionsJson(text: String): String

    @JvmStatic
    external fun nativeExtractKeyFactsJson(text: String): String

    @JvmStatic
    external fun nativeExtractTimelineJson(text: String): String

    @JvmStatic
    external fun nativeEscapeVCard(value: String): String

    @JvmStatic
    external fun nativeSplitPartiesJson(parties: String): String

    @JvmStatic
    external fun nativeDiaryAddDays(isoDate: String, deltaDays: Long, fallbackYear: Int): String

    @JvmStatic
    external fun nativeFormatTokenLimit(limit: Long): String

    @JvmStatic
    external fun nativeLimitationPresetsJson(): String

    @JvmStatic
    external fun nativeCalculateLimitationJson(
        presetId: String,
        startIso: String,
        todayIso: String,
        excludedDays: Long,
        fallbackYear: Int,
    ): String

    @JvmStatic
    external fun nativeSearchLawMappingsJson(query: String, familyFilter: String): String

    @JvmStatic
    external fun nativeParseCourtOrderJson(rawText: String): String

    @JvmStatic
    external fun nativeCheckConflictsJson(
        queryName: String,
        queryPhone: String,
        candidatesTsv: String,
    ): String

    @JvmStatic
    external fun nativeBuildWhatsAppMessage(
        templateId: String,
        lang: String,
        clientName: String,
        caseNumber: String,
        court: String,
        hearingDate: String,
        stage: String,
        amountDue: String,
        advocateName: String,
    ): String

    @JvmStatic
    external fun nativeEncryptBackup(
        plaintext: ByteArray,
        passphrase: String,
        salt: ByteArray,
        nonce: ByteArray,
    ): ByteArray?

    @JvmStatic
    external fun nativeDecryptBackup(blob: ByteArray, passphrase: String): ByteArray?

    @JvmStatic
    external fun nativeIsEncryptedBackup(blob: ByteArray): Boolean

    fun versionOrNull(): String? = if (loaded) runCatching { nativeVersion() }.getOrNull() else null

    fun normalizeDigitsOrNull(input: String): String? =
        if (loaded) runCatching { nativeNormalizeDigits(input) }.getOrNull() else null

    fun sanitizeQuestionOrNull(text: String, enabled: Boolean = true): String? =
        if (loaded) runCatching { nativeSanitizeQuestion(text, enabled) }.getOrNull() else null

    fun matchNotebookEmojiOrNull(title: String): String? =
        if (loaded) runCatching { nativeMatchNotebookEmoji(title) }.getOrNull() else null

    fun isTextGarbledOrNull(text: String): Boolean? =
        if (loaded) runCatching { nativeIsTextGarbled(text) }.getOrNull() else null

    fun buildFtsQueryOrNull(rawQuery: String, useOr: Boolean = false): String? =
        if (loaded) runCatching { nativeBuildFtsQuery(rawQuery, useOr) }.getOrNull() else null

    fun computeBm25OrNull(matchInfo: ByteArray?): Double? =
        if (loaded && matchInfo != null) runCatching { nativeComputeBm25(matchInfo) }.getOrNull() else null

    fun diaryAddDaysOrNull(isoDate: String, deltaDays: Long, fallbackYear: Int): String? =
        if (loaded) runCatching { nativeDiaryAddDays(isoDate, deltaDays, fallbackYear) }.getOrNull() else null

    fun escapeVCardOrNull(value: String): String? =
        if (loaded) runCatching { nativeEscapeVCard(value) }.getOrNull() else null

    fun formatTokenLimitOrNull(limit: Long): String? =
        if (loaded) runCatching { nativeFormatTokenLimit(limit) }.getOrNull() else null

    fun limitationPresetsJsonOrNull(): String? =
        if (loaded) runCatching { nativeLimitationPresetsJson() }.getOrNull() else null

    fun calculateLimitationJsonOrNull(
        presetId: String,
        startIso: String,
        todayIso: String,
        excludedDays: Long,
        fallbackYear: Int,
    ): String? = if (loaded) {
        runCatching { nativeCalculateLimitationJson(presetId, startIso, todayIso, excludedDays, fallbackYear) }.getOrNull()
    } else {
        null
    }

    fun searchLawMappingsJsonOrNull(query: String, familyFilter: String): String? =
        if (loaded) runCatching { nativeSearchLawMappingsJson(query, familyFilter) }.getOrNull() else null

    fun parseCourtOrderJsonOrNull(rawText: String): String? =
        if (loaded) runCatching { nativeParseCourtOrderJson(rawText) }.getOrNull() else null

    fun checkConflictsJsonOrNull(queryName: String, queryPhone: String, candidatesTsv: String): String? =
        if (loaded) runCatching { nativeCheckConflictsJson(queryName, queryPhone, candidatesTsv) }.getOrNull() else null

    fun buildWhatsAppMessageOrNull(
        templateId: String,
        lang: String,
        clientName: String,
        caseNumber: String,
        court: String,
        hearingDate: String,
        stage: String,
        amountDue: String,
        advocateName: String,
    ): String? = if (loaded) {
        runCatching {
            nativeBuildWhatsAppMessage(templateId, lang, clientName, caseNumber, court, hearingDate, stage, amountDue, advocateName)
        }.getOrNull()
    } else {
        null
    }

    fun encryptBackupOrNull(plaintext: ByteArray, passphrase: String, salt: ByteArray, nonce: ByteArray): ByteArray? =
        if (loaded) runCatching { nativeEncryptBackup(plaintext, passphrase, salt, nonce) }.getOrNull() else null

    fun decryptBackupOrNull(blob: ByteArray, passphrase: String): ByteArray? =
        if (loaded) runCatching { nativeDecryptBackup(blob, passphrase) }.getOrNull() else null

    fun isEncryptedBackup(blob: ByteArray): Boolean =
        if (loaded) {
            runCatching { nativeIsEncryptedBackup(blob) }.getOrDefault(false)
        } else {
            blob.size >= 72 && String(blob, 0, 8, Charsets.US_ASCII) == "LPMSENC1"
        }
}
