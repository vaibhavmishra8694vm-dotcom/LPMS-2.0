package com.lpms.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object CaseStatus {
    const val ACTIVE = "Active"
    const val DISPOSED = "Disposed"
}

object CaseType {
    const val CIVIL = "Civil"
    const val CRIMINAL = "Criminal"
    const val FAMILY = "Family"
    const val PROPERTY = "Property"
    const val CONSUMER = "Consumer"
    const val WRIT = "Writ"
    const val OTHER = "Other"

    val all: List<String> = listOf(CIVIL, CRIMINAL, FAMILY, PROPERTY, CONSUMER, WRIT, OTHER)
}

object OurSide {
    const val PETITIONER = "Petitioner"
    const val RESPONDENT = "Respondent"

    val all: List<String> = listOf(PETITIONER, RESPONDENT)
}

object HearingStage {
    const val FILED = "Filed"
    const val DISPOSED = "Disposed"

    val commonStages: List<String> = listOf(
        "Filed",
        "Notice",
        "Reply",
        "Evidence",
        "Arguments",
        "Orders",
        "Judgment",
        "Disposed",
    )
}

@Entity(
    tableName = "cases",
    foreignKeys = [
        ForeignKey(
            entity = ClientEntity::class,
            parentColumns = ["id"],
            childColumns = ["clientId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["clientId"]),
    ],
)
data class CaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val clientId: Long? = null,
    val caseNumber: String = "",
    val court: String = "",
    val caseType: String = CaseType.CIVIL,
    val petitioner: String = "",
    val respondent: String = "",
    val parties: String = "",
    val ourSide: String = OurSide.PETITIONER,
    val filingDate: String? = null,
    val currentStage: String = "",
    val status: String = CaseStatus.ACTIVE,
    val disposalDate: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
) {
    val isDisposed: Boolean
        get() = status == CaseStatus.DISPOSED

    val displayParties: String
        get() = when {
            petitioner.isNotBlank() && respondent.isNotBlank() -> "$petitioner vs $respondent"
            petitioner.isNotBlank() -> petitioner
            respondent.isNotBlank() -> respondent
            else -> parties
        }
}

internal fun splitPartiesText(parties: String): Pair<String, String> {
    val trimmed = parties.trim()
    if (trimmed.isEmpty()) return "" to ""
    val primaryRegex = Regex("\\s+(?:vs\\.?|v/s|versus)\\s+", RegexOption.IGNORE_CASE)
    val fallbackRegex = Regex("\\s+v\\.?\\s+", RegexOption.IGNORE_CASE)
    val match = primaryRegex.find(trimmed) ?: fallbackRegex.find(trimmed)
    return if (match != null) {
        val left = trimmed.substring(0, match.range.first).trim()
        val right = trimmed.substring(match.range.last + 1).trim()
        left to right
    } else {
        trimmed to ""
    }
}

internal fun combinePartiesText(petitioner: String, respondent: String): String {
    val p = petitioner.trim()
    val r = respondent.trim()
    return when {
        p.isNotEmpty() && r.isNotEmpty() -> "$p vs $r"
        p.isNotEmpty() -> p
        r.isNotEmpty() -> r
        else -> ""
    }
}
