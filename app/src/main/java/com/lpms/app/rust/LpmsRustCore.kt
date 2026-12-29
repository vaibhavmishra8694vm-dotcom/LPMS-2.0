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

    @JvmStatic
    external fun nativeCourtFeeStatesJson(): String

    @JvmStatic
    external fun nativeCalculateCourtFeeJson(stateCode: String, suitValue: Double): String

    @JvmStatic
    external fun nativeCalculateInterestJson(
        principal: Double,
        annualRatePct: Double,
        startIso: String,
        endIso: String,
        compound: Boolean,
    ): String

    @JvmStatic
    external fun nativeCalculateArrearsJson(monthlyAmount: Double, months: Long, paid: Double): String

    @JvmStatic
    external fun nativeDetectClashesJson(hearingsTsv: String): String

    @JvmStatic
    external fun nativeSearchGlossaryJson(query: String, categoryFilter: String): String

    @JvmStatic
    external fun nativeDraftSnippetsJson(): String

    @JvmStatic
    external fun nativeGroupCauseListJson(dateDisplay: String, entriesTsv: String): String

    @JvmStatic
    external fun nativeBuildCourtSlipText(
        slipType: String,
        lang: String,
        court: String,
        caseNumber: String,
        petitioner: String,
        respondent: String,
        ourSide: String,
        hearingDate: String,
        reason: String,
        advocateName: String,
        barNo: String,
        officeAddress: String,
        mobile: String,
    ): String

    @JvmStatic
    external fun nativeAnalyzeFeesJson(entriesTsv: String): String

    @JvmStatic
    external fun nativeSuggestNextExhibit(existingMarks: String, kind: String): String

    @JvmStatic
    external fun nativeBuildWhatsAppNumber(phone: String, countryCode: String): String

    @JvmStatic
    external fun nativeFormatPhoneWithCode(countryCode: String, phone: String): String

    @JvmStatic
    external fun nativeTruncateUtf8Bytes(input: String, maxBytes: Int): String

    @JvmStatic
    external fun nativeComputeNextParagraphNumber(body: String): Int

    @JvmStatic
    external fun nativeBuildSafePdfFileName(caseNumber: String, caseId: Long): String

    @JvmStatic
    external fun nativeDaysBetweenIso(startIso: String, endIso: String): Long

    @JvmStatic
    external fun nativeFormatTableDate(isoDate: String): String

    @JvmStatic
    external fun nativeIsSafeZipEntryName(name: String): Boolean

    @JvmStatic
    external fun nativeCrc32(data: ByteArray): Long

    @JvmStatic
    external fun nativeBuildCaseReportPdf(title: String, subtitle: String, bodyText: String, footer: String): ByteArray?

    @JvmStatic
    external fun nativeEncodeQrSvg(payload: String): String

    @JvmStatic
    external fun nativeBuildGeminiRequestJson(
        systemInstruction: String,
        userPrompt: String,
        maxOutputTokens: Int,
        temperature: Float,
    ): String

    @JvmStatic
    external fun nativeClassifyGeminiErrorJson(statusCode: Int, body: String): String

    @JvmStatic
    external fun nativeValidateBackupJson(json: String): String

    @JvmStatic
    external fun nativeSummarizeTextJson(text: String, maxSentences: Int): String

    @JvmStatic
    external fun nativeListDraftTemplatesJson(): String

    @JvmStatic
    external fun nativeGetDraftTemplateSkeleton(templateType: String): String

    @JvmStatic
    external fun nativeBuildNotebookTitle(caseNumber: String, parties: String): String

    @JvmStatic
    external fun nativeBuildDocumentSourceTitle(title: String, docType: String): String

    @JvmStatic
    external fun nativeBuildPinnedNoteSourceTitle(noteText: String): String

    @JvmStatic
    external fun nativeBuildCaseSummaryText(
        caseNumber: String,
        court: String,
        caseType: String,
        parties: String,
        ourSide: String,
        clientName: String,
        filingDate: String,
        stage: String,
        status: String,
        disposalDate: String,
        notes: String,
        hearingsTsv: String,
    ): String

    @JvmStatic
    external fun nativeSearchOffencesJson(query: String, filter: String): String

    @JvmStatic
    external fun nativeSearchCpcOrdersJson(query: String): String

    @JvmStatic
    external fun nativeSearchConstitutionJson(query: String): String

    @JvmStatic
    external fun nativeSearchLimitationScheduleJson(query: String, category: String): String

    @JvmStatic
    external fun nativeAnalyzePortfolioJson(casesTsv: String, todayIso: String): String

    @JvmStatic
    external fun nativeParseCaseNumberJson(raw: String): String

    @JvmStatic
    external fun nativeExpandCourtAbbrJson(input: String): String

    @JvmStatic
    external fun nativeBuildHighlightedSnippetJson(text: String, query: String, windowChars: Int): String

    @JvmStatic
    external fun nativeRankCandidatesJson(query: String, candidatesTsv: String, limit: Int): String

    @JvmStatic
    external fun nativeTsvToSafeCsv(tsv: String): String

    @JvmStatic
    external fun nativeCountWorkingDaysJson(startIso: String, endIso: String, holidaysCsv: String): String

    @JvmStatic
    external fun nativeAddWorkingDaysIso(startIso: String, workingDays: Long, holidaysCsv: String): String

    @JvmStatic
    external fun nativeMonthGridJson(year: Int, monthZeroBased: Int): String

    @JvmStatic
    external fun nativeMarkdownToWhatsApp(markdown: String): String

    @JvmStatic
    external fun nativeMarkdownToSafeHtml(markdown: String): String

    @JvmStatic
    external fun nativeBuildAdvocateVCard(
        fullName: String,
        designation: String,
        mobile: String,
        altMobile: String,
        email: String,
        website: String,
        officeAddress: String,
        barNo: String,
        maxBytes: Int,
    ): String

    @JvmStatic
    external fun nativeFilterAndSortCasesJson(
        casesTsv: String,
        query: String,
        statusFilter: String,
        typeFilter: String,
        sortBy: String,
    ): String

    @JvmStatic
    external fun nativeSearchBnssProceduresJson(query: String): String

    @JvmStatic
    external fun nativeSearchBsaEvidenceJson(query: String): String

    @JvmStatic
    external fun nativeGetS63Checklist(): String

    @JvmStatic
    external fun nativeSearchLandmarksJson(query: String, topicFilter: String): String

    @JvmStatic
    external fun nativeSearchFamilyPropertyActsJson(query: String): String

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

    fun courtFeeStatesJsonOrNull(): String? =
        if (loaded) runCatching { nativeCourtFeeStatesJson() }.getOrNull() else null

    fun calculateCourtFeeJsonOrNull(stateCode: String, suitValue: Double): String? =
        if (loaded) runCatching { nativeCalculateCourtFeeJson(stateCode, suitValue) }.getOrNull() else null

    fun calculateInterestJsonOrNull(
        principal: Double,
        annualRatePct: Double,
        startIso: String,
        endIso: String,
        compound: Boolean,
    ): String? = if (loaded) {
        runCatching { nativeCalculateInterestJson(principal, annualRatePct, startIso, endIso, compound) }.getOrNull()
    } else {
        null
    }

    fun calculateArrearsJsonOrNull(monthlyAmount: Double, months: Long, paid: Double): String? =
        if (loaded) runCatching { nativeCalculateArrearsJson(monthlyAmount, months, paid) }.getOrNull() else null

    fun detectClashesJsonOrNull(hearingsTsv: String): String? =
        if (loaded) runCatching { nativeDetectClashesJson(hearingsTsv) }.getOrNull() else null

    fun searchGlossaryJsonOrNull(query: String, categoryFilter: String): String? =
        if (loaded) runCatching { nativeSearchGlossaryJson(query, categoryFilter) }.getOrNull() else null

    fun draftSnippetsJsonOrNull(): String? =
        if (loaded) runCatching { nativeDraftSnippetsJson() }.getOrNull() else null

    fun groupCauseListJsonOrNull(dateDisplay: String, entriesTsv: String): String? =
        if (loaded) runCatching { nativeGroupCauseListJson(dateDisplay, entriesTsv) }.getOrNull() else null

    fun buildCourtSlipTextOrNull(
        slipType: String,
        lang: String,
        court: String,
        caseNumber: String,
        petitioner: String,
        respondent: String,
        ourSide: String,
        hearingDate: String,
        reason: String,
        advocateName: String,
        barNo: String,
        officeAddress: String,
        mobile: String,
    ): String? = if (loaded) {
        runCatching {
            nativeBuildCourtSlipText(
                slipType, lang, court, caseNumber, petitioner, respondent, ourSide,
                hearingDate, reason, advocateName, barNo, officeAddress, mobile,
            )
        }.getOrNull()
    } else {
        null
    }

    fun analyzeFeesJsonOrNull(entriesTsv: String): String? =
        if (loaded) runCatching { nativeAnalyzeFeesJson(entriesTsv) }.getOrNull() else null

    fun suggestNextExhibitOrNull(existingMarks: String, kind: String): String? =
        if (loaded) runCatching { nativeSuggestNextExhibit(existingMarks, kind) }.getOrNull() else null

    fun buildWhatsAppNumberOrNull(phone: String, countryCode: String): String? =
        if (loaded) runCatching { nativeBuildWhatsAppNumber(phone, countryCode) }.getOrNull() else null

    fun formatPhoneWithCodeOrNull(countryCode: String, phone: String): String? =
        if (loaded) runCatching { nativeFormatPhoneWithCode(countryCode, phone) }.getOrNull() else null

    fun truncateUtf8BytesOrNull(input: String, maxBytes: Int): String? =
        if (loaded) runCatching { nativeTruncateUtf8Bytes(input, maxBytes) }.getOrNull() else null

    fun computeNextParagraphNumberOrNull(body: String): Int? =
        if (loaded) runCatching { nativeComputeNextParagraphNumber(body) }.getOrNull() else null

    fun buildSafePdfFileNameOrNull(caseNumber: String, caseId: Long): String? =
        if (loaded) runCatching { nativeBuildSafePdfFileName(caseNumber, caseId) }.getOrNull() else null

    fun daysBetweenIsoOrNull(startIso: String, endIso: String): Long? =
        if (loaded) runCatching { nativeDaysBetweenIso(startIso, endIso) }.getOrNull() else null

    fun formatTableDateOrNull(isoDate: String): String? =
        if (loaded) runCatching { nativeFormatTableDate(isoDate) }.getOrNull() else null

    fun isSafeZipEntryName(name: String): Boolean =
        if (loaded) {
            runCatching { nativeIsSafeZipEntryName(name) }.getOrDefault(false)
        } else {
            name.isNotEmpty() && !name.startsWith("/") && !name.startsWith("\\") &&
                !name.contains('\u0000') && !name.replace('\\', '/').split('/').contains("..")
        }

    fun crc32OrNull(data: ByteArray): Long? =
        if (loaded) runCatching { nativeCrc32(data) }.getOrNull() else null

    fun buildCaseReportPdfOrNull(title: String, subtitle: String, bodyText: String, footer: String): ByteArray? =
        if (loaded) runCatching { nativeBuildCaseReportPdf(title, subtitle, bodyText, footer) }.getOrNull() else null

    fun encodeQrSvgOrNull(payload: String): String? =
        if (loaded) runCatching { nativeEncodeQrSvg(payload) }.getOrNull()?.takeIf { it.isNotEmpty() } else null

    fun buildGeminiRequestJsonOrNull(
        systemInstruction: String,
        userPrompt: String,
        maxOutputTokens: Int,
        temperature: Float,
    ): String? = if (loaded) {
        runCatching { nativeBuildGeminiRequestJson(systemInstruction, userPrompt, maxOutputTokens, temperature) }.getOrNull()
    } else {
        null
    }

    fun classifyGeminiErrorJsonOrNull(statusCode: Int, body: String): String? =
        if (loaded) runCatching { nativeClassifyGeminiErrorJson(statusCode, body) }.getOrNull() else null

    fun validateBackupJsonOrNull(json: String): String? =
        if (loaded) runCatching { nativeValidateBackupJson(json) }.getOrNull() else null

    fun summarizeTextJsonOrNull(text: String, maxSentences: Int = 5): String? =
        if (loaded) runCatching { nativeSummarizeTextJson(text, maxSentences) }.getOrNull() else null

    fun listDraftTemplatesJsonOrNull(): String? =
        if (loaded) runCatching { nativeListDraftTemplatesJson() }.getOrNull() else null

    fun getDraftTemplateSkeletonOrNull(templateType: String): String? =
        if (loaded) runCatching { nativeGetDraftTemplateSkeleton(templateType) }.getOrNull() else null

    fun buildNotebookTitleOrNull(caseNumber: String, parties: String): String? =
        if (loaded) runCatching { nativeBuildNotebookTitle(caseNumber, parties) }.getOrNull() else null

    fun buildDocumentSourceTitleOrNull(title: String, docType: String): String? =
        if (loaded) runCatching { nativeBuildDocumentSourceTitle(title, docType) }.getOrNull() else null

    fun buildPinnedNoteSourceTitleOrNull(noteText: String): String? =
        if (loaded) runCatching { nativeBuildPinnedNoteSourceTitle(noteText) }.getOrNull() else null

    fun buildCaseSummaryTextOrNull(
        caseNumber: String,
        court: String,
        caseType: String,
        parties: String,
        ourSide: String,
        clientName: String,
        filingDate: String,
        stage: String,
        status: String,
        disposalDate: String,
        notes: String,
        hearingsTsv: String,
    ): String? = if (loaded) {
        runCatching {
            nativeBuildCaseSummaryText(
                caseNumber, court, caseType, parties, ourSide, clientName,
                filingDate, stage, status, disposalDate, notes, hearingsTsv,
            )
        }.getOrNull()
    } else {
        null
    }

    fun searchOffencesJsonOrNull(query: String, filter: String): String? =
        if (loaded) runCatching { nativeSearchOffencesJson(query, filter) }.getOrNull() else null

    fun searchCpcOrdersJsonOrNull(query: String): String? =
        if (loaded) runCatching { nativeSearchCpcOrdersJson(query) }.getOrNull() else null

    fun searchConstitutionJsonOrNull(query: String): String? =
        if (loaded) runCatching { nativeSearchConstitutionJson(query) }.getOrNull() else null

    fun searchLimitationScheduleJsonOrNull(query: String, category: String): String? =
        if (loaded) runCatching { nativeSearchLimitationScheduleJson(query, category) }.getOrNull() else null

    fun analyzePortfolioJsonOrNull(casesTsv: String, todayIso: String): String? =
        if (loaded) runCatching { nativeAnalyzePortfolioJson(casesTsv, todayIso) }.getOrNull() else null

    fun parseCaseNumberJsonOrNull(raw: String): String? =
        if (loaded) runCatching { nativeParseCaseNumberJson(raw) }.getOrNull() else null

    fun expandCourtAbbrJsonOrNull(input: String): String? =
        if (loaded) runCatching { nativeExpandCourtAbbrJson(input) }.getOrNull() else null

    fun buildHighlightedSnippetJsonOrNull(text: String, query: String, windowChars: Int = 220): String? =
        if (loaded) runCatching { nativeBuildHighlightedSnippetJson(text, query, windowChars) }.getOrNull() else null

    fun rankCandidatesJsonOrNull(query: String, candidatesTsv: String, limit: Int = 20): String? =
        if (loaded) runCatching { nativeRankCandidatesJson(query, candidatesTsv, limit) }.getOrNull() else null

    fun tsvToSafeCsvOrNull(tsv: String): String? =
        if (loaded) runCatching { nativeTsvToSafeCsv(tsv) }.getOrNull() else null

    fun countWorkingDaysJsonOrNull(startIso: String, endIso: String, holidaysCsv: String = ""): String? =
        if (loaded) runCatching { nativeCountWorkingDaysJson(startIso, endIso, holidaysCsv) }.getOrNull() else null

    fun addWorkingDaysIsoOrNull(startIso: String, workingDays: Long, holidaysCsv: String = ""): String? =
        if (loaded) runCatching { nativeAddWorkingDaysIso(startIso, workingDays, holidaysCsv) }.getOrNull() else null

    fun monthGridJsonOrNull(year: Int, monthZeroBased: Int): String? =
        if (loaded) runCatching { nativeMonthGridJson(year, monthZeroBased) }.getOrNull() else null

    fun markdownToWhatsAppOrNull(markdown: String): String? =
        if (loaded) runCatching { nativeMarkdownToWhatsApp(markdown) }.getOrNull() else null

    fun markdownToSafeHtmlOrNull(markdown: String): String? =
        if (loaded) runCatching { nativeMarkdownToSafeHtml(markdown) }.getOrNull() else null

    fun buildAdvocateVCardOrNull(
        fullName: String,
        designation: String,
        mobile: String,
        altMobile: String,
        email: String,
        website: String,
        officeAddress: String,
        barNo: String,
        maxBytes: Int = 1200,
    ): String? = if (loaded) {
        runCatching {
            nativeBuildAdvocateVCard(
                fullName, designation, mobile, altMobile, email, website, officeAddress, barNo, maxBytes,
            )
        }.getOrNull()
    } else {
        null
    }

    fun filterAndSortCasesJsonOrNull(
        casesTsv: String,
        query: String,
        statusFilter: String,
        typeFilter: String,
        sortBy: String,
    ): String? = if (loaded) {
        runCatching { nativeFilterAndSortCasesJson(casesTsv, query, statusFilter, typeFilter, sortBy) }.getOrNull()
    } else {
        null
    }

    fun searchBnssProceduresJsonOrNull(query: String): String? =
        if (loaded) runCatching { nativeSearchBnssProceduresJson(query) }.getOrNull() else null

    fun searchBsaEvidenceJsonOrNull(query: String): String? =
        if (loaded) runCatching { nativeSearchBsaEvidenceJson(query) }.getOrNull() else null

    fun getS63ChecklistOrNull(): String? =
        if (loaded) runCatching { nativeGetS63Checklist() }.getOrNull() else null

    fun searchLandmarksJsonOrNull(query: String, topicFilter: String = "all"): String? =
        if (loaded) runCatching { nativeSearchLandmarksJson(query, topicFilter) }.getOrNull() else null

    fun searchFamilyPropertyActsJsonOrNull(query: String): String? =
        if (loaded) runCatching { nativeSearchFamilyPropertyActsJson(query) }.getOrNull() else null
}
