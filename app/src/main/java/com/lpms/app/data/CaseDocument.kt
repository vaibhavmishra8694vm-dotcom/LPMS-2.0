package com.lpms.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object CaseDocumentType {
    const val PETITION = "Petition"
    const val WRITTEN_STATEMENT = "Written Statement"
    const val ORDER = "Order"
    const val JUDGMENT = "Judgment"
    const val VAKALATNAMA = "Vakalatnama"
    const val NOTICE = "Notice"
    const val EVIDENCE = "Evidence"
    const val AFFIDAVIT = "Affidavit"
    const val ID_PROOF = "ID Proof"
    const val OTHER = "Other"

    val all: List<String> = listOf(
        PETITION,
        WRITTEN_STATEMENT,
        ORDER,
        JUDGMENT,
        VAKALATNAMA,
        NOTICE,
        EVIDENCE,
        AFFIDAVIT,
        ID_PROOF,
        OTHER,
    )
}

@Entity(
    tableName = "case_documents",
    foreignKeys = [
        ForeignKey(
            entity = CaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["caseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["caseId"]),
    ],
)
data class CaseDocument(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val caseId: Long,
    val title: String,
    val docType: String = CaseDocumentType.OTHER,
    val filePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val pageCount: Int? = null,
    val addedAt: Long = System.currentTimeMillis(),
    val note: String? = null,
    val exhibitMark: String = "",
    val exhibitDate: String = "",
    val admissibility: String = "",
)
