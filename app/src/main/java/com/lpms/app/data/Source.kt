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
}

object SourceStatus {
    const val PROCESSING = "PROCESSING"
    const val READY = "READY"
    const val NO_TEXT = "NO_TEXT"
    const val FAILED = "FAILED"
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
