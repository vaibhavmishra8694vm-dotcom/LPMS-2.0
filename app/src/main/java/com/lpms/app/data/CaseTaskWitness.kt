package com.lpms.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "case_tasks",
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
        Index(value = ["dueDate"]),
    ],
)
data class CaseTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val caseId: Long,
    val title: String,
    val done: Boolean = false,
    val dueDate: String = "",
    val assignee: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

object WitnessStatus {
    const val SUMMONED = "Summoned"
    const val PENDING = "Pending"
    const val EXAMINED = "Examined"
    const val HOSTILE = "Hostile"
    const val DROPPED = "Dropped"

    val all = listOf(PENDING, SUMMONED, EXAMINED, HOSTILE, DROPPED)
}

@Entity(
    tableName = "case_witnesses",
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
data class CaseWitness(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val caseId: Long,
    val name: String,
    val phone: String = "",
    val role: String = "Prosecution / Plaintiff Witness",
    val status: String = WitnessStatus.PENDING,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)
