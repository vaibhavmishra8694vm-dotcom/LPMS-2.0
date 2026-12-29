package com.lpms.app.data

/**
 * Fills known double-brace placeholders ({{key}}) from the selected Case, Client,
 * AdvocateProfile, and current date. Any placeholder whose value is blank or unknown
 * is left untouched so it stays highlighted in the editor.
 */
object PlaceholderFiller {

    val PLACEHOLDER_REGEX = Regex("\\{\\{[^{}\\n]+\\}\\}")

    fun fill(
        templateText: String,
        caseEntity: CaseEntity? = null,
        client: ClientEntity? = null,
        profile: AdvocateProfileEntity? = null,
        dateText: String = DiaryDate.formatFullDate(DiaryDate.today()),
        place: String = "",
    ): String {
        val resolvedClientName = resolveClientName(caseEntity, client)
        val resolvedOppositeParty = resolveOppositeParty(caseEntity)
        val resolvedPlace = place.trim().ifBlank { extractPlaceHint(profile?.officeAddress.orEmpty()) }

        val replacements = mapOf(
            "{{client_name}}" to resolvedClientName,
            "{{client_address}}" to client?.address.orEmpty().trim(),
            "{{opposite_party}}" to resolvedOppositeParty,
            "{{case_number}}" to caseEntity?.caseNumber.orEmpty().trim(),
            "{{court}}" to caseEntity?.court.orEmpty().trim(),
            "{{advocate_name}}" to profile?.formattedAdvocateName.orEmpty().trim(),
            "{{enrolment_no}}" to profile?.barCouncilNo.orEmpty().trim(),
            "{{office_address}}" to profile?.officeAddress.orEmpty().trim(),
            "{{date}}" to dateText.trim(),
            "{{place}}" to resolvedPlace,
        )

        return PLACEHOLDER_REGEX.replace(templateText) { match ->
            val key = "{{${match.value.removeSurrounding("{{", "}}").trim().lowercase()}}}"
            val value = replacements[key]
            if (!value.isNullOrBlank()) value else match.value
        }
    }

    fun findPlaceholders(text: String): List<IntRange> {
        return PLACEHOLDER_REGEX.findAll(text).map { it.range }.toList()
    }

    fun countPlaceholders(text: String): Int {
        return PLACEHOLDER_REGEX.findAll(text).count()
    }

    private fun resolveClientName(caseEntity: CaseEntity?, client: ClientEntity?): String {
        val fromClient = client?.name.orEmpty().trim()
        if (fromClient.isNotBlank()) return fromClient
        if (caseEntity == null) return ""
        return when (caseEntity.ourSide) {
            OurSide.RESPONDENT -> caseEntity.respondent.trim()
            else -> caseEntity.petitioner.trim()
        }
    }

    private fun resolveOppositeParty(caseEntity: CaseEntity?): String {
        if (caseEntity == null) return ""
        return when (caseEntity.ourSide) {
            OurSide.RESPONDENT -> caseEntity.petitioner.trim()
            else -> caseEntity.respondent.trim()
        }
    }

    private fun extractPlaceHint(officeAddress: String): String {
        val trimmed = officeAddress.trim()
        if (trimmed.isEmpty()) return ""
        val parts = trimmed.split(",", "\n").map { it.trim() }.filter { it.isNotEmpty() }
        // Avoid guessing if address has only one segment or ends with a numeric PIN code
        val candidate = parts.lastOrNull { segment ->
            segment.any { it.isLetter() } && !segment.all { it.isDigit() || it == '-' || it == ' ' }
        }.orEmpty()
        return candidate.takeIf { it.length in 2..36 && parts.size >= 2 }.orEmpty()
    }
}
