package com.lpms.app.data

object CaseSummaryBuilder {

    const val CASE_SUMMARY_TITLE = "Case summary"

    fun buildNotebookTitle(caseEntity: CaseEntity): String {
        val caseNo = caseEntity.caseNumber.trim()
        val parties = caseEntity.displayParties.trim()
        return when {
            caseNo.isNotEmpty() && parties.isNotEmpty() -> "$caseNo - $parties"
            caseNo.isNotEmpty() -> caseNo
            parties.isNotEmpty() -> parties
            else -> "Case Research Notebook"
        }
    }

    fun buildDocumentSourceTitle(document: CaseDocument): String {
        val baseTitle = document.title.trim().ifBlank { "Document" }
        val type = document.docType.trim()
        return if (type.isNotEmpty()) "$baseTitle ($type)" else baseTitle
    }

    fun buildPinnedNoteSourceTitle(note: CaseNote): String {
        val firstLine = note.text
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
        val words = firstLine
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(6)
            .joinToString(" ")
            .take(48)
            .trim()
        return if (words.isNotEmpty()) "Case note: $words" else "Case note"
    }

    fun buildCaseSummaryText(detail: CaseDetailData): String {
        val c = detail.caseEntity
        val sb = StringBuilder()

        sb.append("CASE SUMMARY\n")
        if (c.caseNumber.isNotBlank()) {
            sb.append("Case Number: ").append(c.caseNumber.trim()).append('\n')
        }
        if (c.court.isNotBlank()) {
            sb.append("Court: ").append(c.court.trim()).append('\n')
        }
        if (c.caseType.isNotBlank()) {
            sb.append("Case Type: ").append(c.caseType.trim()).append('\n')
        }
        if (c.displayParties.isNotBlank()) {
            sb.append("Parties: ").append(c.displayParties.trim()).append('\n')
        }
        if (c.ourSide.isNotBlank()) {
            sb.append("Our Side: ").append(c.ourSide.trim()).append('\n')
        }
        detail.client?.name?.trim()?.takeIf { it.isNotEmpty() }?.let { clientName ->
            sb.append("Client: ").append(clientName).append('\n')
        }
        c.filingDate?.takeIf { it.isNotBlank() }?.let { filing ->
            sb.append("Filing Date: ").append(DiaryDate.formatFullDate(filing)).append('\n')
        }
        val chronological = detail.hearings.sortedWith(
            compareBy<HearingEntity> { it.date }
                .thenBy {
                    when (it.purpose.trim().lowercase()) {
                        "filed" -> 0
                        "disposed" -> 2
                        else -> 1
                    }
                }
                .thenBy { it.id },
        )
        val effectiveStage = c.currentStage.trim().ifBlank {
            chronological.lastOrNull { it.purpose.isNotBlank() }?.purpose?.trim().orEmpty()
        }
        if (effectiveStage.isNotBlank()) {
            sb.append("Current Stage: ").append(effectiveStage).append('\n')
        }
        sb.append("Status: ").append(c.status.ifBlank { CaseStatus.ACTIVE }).append('\n')
        if (c.isDisposed && !c.disposalDate.isNullOrBlank()) {
            sb.append("Disposal Date: ").append(DiaryDate.formatFullDate(c.disposalDate)).append('\n')
        }
        if (c.notes.isNotBlank()) {
            sb.append("\nCase Notes:\n").append(c.notes.trim()).append('\n')
        }

        if (chronological.isNotEmpty()) {
            sb.append("\nHearing History:\n")
            chronological.forEach { hearing ->
                sb.append("- Date: ").append(DiaryDate.formatFullDate(hearing.date))
                val stage = hearing.purpose.trim()
                if (stage.isNotEmpty()) {
                    sb.append(" | Stage: ").append(stage)
                }
                val next = hearing.nextDate?.trim().orEmpty()
                if (next.isNotEmpty()) {
                    sb.append(" | Next Date: ").append(DiaryDate.formatFullDate(next))
                }
                val proceedings = hearing.proceedings.trim()
                if (proceedings.isNotEmpty()) {
                    sb.append(" | Proceedings: ").append(proceedings)
                }
                sb.append('\n')
            }
        }

        return sb.toString().trim()
    }
}
