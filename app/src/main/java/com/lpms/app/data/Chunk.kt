package com.lpms.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chunks",
    foreignKeys = [
        ForeignKey(
            entity = Source::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Notebook::class,
            parentColumns = ["id"],
            childColumns = ["notebookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["sourceId"]),
        Index(value = ["notebookId"]),
        Index(value = ["sourceId", "chunkIndex"]),
    ],
)
data class Chunk(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: Long,
    val notebookId: Long,
    val chunkIndex: Int,
    val pageNumber: Int? = null,
    val text: String,
)
