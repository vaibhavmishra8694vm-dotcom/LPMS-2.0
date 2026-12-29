package com.lpms.app.data

/**
 * Strips phone numbers and email addresses from user text locally before sending to Gemini.
 * Preserves legal numbers such as years (2024), section numbers (Section 482),
 * and case numbers with slashes (12345/2024).
 */
object QuestionSanitizer {

    private const val EMAIL_PLACEHOLDER = "[email removed]"
    private const val PHONE_PLACEHOLDER = "[phone removed]"

    private val EMAIL_REGEX = Regex(
        pattern = "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}",
    )

    // Matches common Indian and international mobile/landline phone formats while
    // avoiding slash-delimited case numbers or dates (e.g. 12345/2024 or 12/05/2024).
    private val PHONE_CANDIDATE_REGEX = Regex(
        pattern = "(?<![\\w/])(?:\\+[\\d०-९]{1,3}[ \\t\\u00A0.-]?)?(?:\\(?[\\d०-९]{2,5}\\)?[ \\t\\u00A0.-]?)[\\d०-९]{2,5}(?:[ \\t\\u00A0.-]?[\\d०-९]{2,6}){1,3}(?![\\w/])",
    )

    fun sanitize(text: String, enabled: Boolean = true): String {
        if (!enabled || text.isBlank()) return text
        com.lpms.app.rust.LpmsRustCore.sanitizeQuestionOrNull(text, enabled)?.let { return it }
        val withoutEmails = EMAIL_REGEX.replace(text, EMAIL_PLACEHOLDER)
        return PHONE_CANDIDATE_REGEX.replace(withoutEmails) { match ->
            val raw = match.value
            val digitCount = raw.count { it.isDigit() }
            val hasPlusPrefix = raw.startsWith("+")
            if (digitCount in 10..15 || (hasPlusPrefix && digitCount in 8..15)) {
                PHONE_PLACEHOLDER
            } else {
                raw
            }
        }
    }
}
