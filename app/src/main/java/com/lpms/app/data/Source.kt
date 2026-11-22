package com.lpms.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object SourceType {
    const val PDF = "PDF"
    const val NOTE = "NOTE"
    const val LINK = "LINK"
    const val TEXT_FILE = "TEXT_FILE"
    const val IMAGE = "IMAGE"
}

object SourceStatus {
    const val PROCESSING = "PROCESSING"
    const val READY = "READY"
    const val NO_TEXT = "NO_TEXT"
    const val FAILED = "FAILED"
}

/**
 * Lightweight metadata markers stored in the existing nullable `errorMessage` column
 * only when `status == SourceStatus.READY`, avoiding any database schema change.
 */
object SourceMarkers {
    const val PREFIX = "LPMS_META:"
    const val OCR_TEXT = "LPMS_META:OCR"
    const val GARBLED_TEXT = "LPMS_META:GARBLED"
}

@Entity(
    tableName = "sources",
    foreignKeys = [
        ForeignKey(
            entity = Notebook::class,
            parentColumns = ["id"],
            childColumns = ["notebookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["notebookId"]),
    ],
)
data class Source(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val notebookId: Long,
    val type: String,
    val title: String,
    val originalUri: String? = null,
    val status: String = SourceStatus.PROCESSING,
    val errorMessage: String? = null,
    val enabled: Boolean = true,
    val pageCount: Int = 0,
    val charCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

val Source.isOcrProduced: Boolean
    get() = type == SourceType.IMAGE ||
        (status == SourceStatus.READY && errorMessage == SourceMarkers.OCR_TEXT)

val Source.hasGarbledText: Boolean
    get() = type == SourceType.PDF &&
        status == SourceStatus.READY &&
        errorMessage == SourceMarkers.GARBLED_TEXT

val Source.visibleErrorMessage: String?
    get() = errorMessage?.takeIf { it.isNotBlank() && !it.startsWith(SourceMarkers.PREFIX) }
