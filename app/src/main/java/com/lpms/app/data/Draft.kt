package com.lpms.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object DraftTemplateType {
    const val BLANK = "Blank"
    const val LEGAL_NOTICE = "Legal Notice"
    const val REPLY_TO_NOTICE = "Reply to Notice"
    const val VAKALATNAMA = "Vakalatnama"
    const val AFFIDAVIT = "Affidavit"
    const val RENT_AGREEMENT = "Rent Agreement"
    const val BAIL_APPLICATION = "Bail Application"
    const val OTHER = "Other"

    val selectableTemplates: List<String> = listOf(
        BLANK,
        LEGAL_NOTICE,
        REPLY_TO_NOTICE,
        VAKALATNAMA,
        AFFIDAVIT,
        RENT_AGREEMENT,
        BAIL_APPLICATION,
    )

    val all: List<String> = selectableTemplates + OTHER
}

enum class DraftFilterCategory(val label: String) {
    ALL("All"),
    NOTICE("Notice"),
    PETITION("Petition"),
    AGREEMENT("Agreement"),
    AFFIDAVIT("Affidavit"),
    OTHER("Other");

    fun matches(templateType: String): Boolean = when (this) {
        ALL -> true
        NOTICE -> templateType == DraftTemplateType.LEGAL_NOTICE ||
            templateType == DraftTemplateType.REPLY_TO_NOTICE
        PETITION -> templateType == DraftTemplateType.BAIL_APPLICATION ||
            templateType == DraftTemplateType.VAKALATNAMA
        AGREEMENT -> templateType == DraftTemplateType.RENT_AGREEMENT
        AFFIDAVIT -> templateType == DraftTemplateType.AFFIDAVIT
        OTHER -> templateType == DraftTemplateType.BLANK ||
            templateType == DraftTemplateType.OTHER ||
            (
                templateType != DraftTemplateType.LEGAL_NOTICE &&
                    templateType != DraftTemplateType.REPLY_TO_NOTICE &&
                    templateType != DraftTemplateType.BAIL_APPLICATION &&
                    templateType != DraftTemplateType.VAKALATNAMA &&
                    templateType != DraftTemplateType.RENT_AGREEMENT &&
                    templateType != DraftTemplateType.AFFIDAVIT
                )
    }
}

@Entity(
    tableName = "drafts",
    foreignKeys = [
        ForeignKey(
            entity = CaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["caseId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["caseId"]),
    ],
)
data class Draft(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String = "",
    val templateType: String = DraftTemplateType.BLANK,
    val caseId: Long? = null,
    val useLetterhead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)
