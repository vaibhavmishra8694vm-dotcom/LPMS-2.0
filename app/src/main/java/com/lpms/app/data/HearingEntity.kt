package com.lpms.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "hearings",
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
        Index(value = ["date"]),
        Index(value = ["carriedFromHearingId"]),
    ],
)
data class HearingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val caseId: Long,
    val date: String,
    val rowIndex: Int = 0,
    val previousDate: String? = null,
    val purpose: String = "",
    val proceedings: String = "",
    val nextDate: String? = null,
    val carriedFromHearingId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
