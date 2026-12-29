package com.lpms.app.data

import com.lpms.app.rust.LpmsRustCore

object CaseSummaryBuilder {

    const val CASE_SUMMARY_TITLE = "Case summary"

    fun buildNotebookTitle(caseEntity: CaseEntity): String {
        val cn = caseEntity.caseNumber.trim()
        val pt = caseEntity.displayParties.trim()
        LpmsRustCore.buildNotebookTitleOrNull(cn, pt)?.let { return it }
        return when {
            cn.isNotEmpty() && pt.isNotEmpty() -> "$cn - $pt"
            cn.isNotEmpty() -> cn
            pt.isNotEmpty() -> pt
            else -> "Case Research Notebook"
        }
    }

    fun buildDocumentSourceTitle(document: CaseDocument): String {
        val baseTitle = document.title.trim()
        val type = document.docType.trim()
        LpmsRustCore.buildDocumentSourceTitleOrNull(baseTitle, type)?.let { return it }
        val safe = baseTitle.ifBlank { "Document" }
        return if (type.isNotEmpty()) "$safe ($type)" else safe
    }

    fun buildPinnedNoteSourceTitle(note: CaseNote): String {
        LpmsRustCore.buildPinnedNoteSourceTitleOrNull(note.text)?.let { return it }
        val words = note.text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
            .orEmpty().split(Regex("\\s+")).filter { it.isNotBlank() }.take(6).joinToString(" ").take(48).trim()
        return if (words.isNotEmpty()) "Case note: $words" else "Case note"
    }

    fun buildCaseSummaryText(detail: CaseDetailData): String {
        val c = detail.caseEntity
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
        val tsv = buildString {
            chronological.forEach { h ->
                append(DiaryDate.formatFullDate(h.date)).append('\t')
                append(h.purpose.replace('\t', ' ').replace('\n', ' ')).append('\t')
                append(h.nextDate?.takeIf { it.isNotBlank() }?.let { DiaryDate.formatFullDate(it) }.orEmpty()).append('\t')
                append(h.proceedings.replace('\t', ' ').replace('\n', ' ')).append('\n')
            }
        }
        LpmsRustCore.buildCaseSummaryTextOrNull(
            caseNumber = c.caseNumber,
            court = c.court,
            caseType = c.caseType,
            parties = c.displayParties,
            ourSide = c.ourSide,
            clientName = detail.client?.name.orEmpty(),
            filingDate = c.filingDate?.takeIf { it.isNotBlank() }?.let { DiaryDate.formatFullDate(it) }.orEmpty(),
            stage = effectiveStage,
            status = c.status.ifBlank { CaseStatus.ACTIVE },
            disposalDate = c.disposalDate?.takeIf { it.isNotBlank() }?.let { DiaryDate.formatFullDate(it) }.orEmpty(),
            notes = c.notes,
            hearingsTsv = tsv,
        )?.let { return it }

        return "CASE SUMMARY\nCase Number: ${c.caseNumber.trim()}\nParties: ${c.displayParties.trim()}".trim()
    }
}
