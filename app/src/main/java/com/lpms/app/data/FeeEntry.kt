package com.lpms.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object FeeEntryKind {
    /** Total fee agreed for the case (or additional milestone fee billed). */
    const val AGREED_FEE = "AGREED_FEE"
    /** Payment received from the client. */
    const val PAYMENT = "PAYMENT"
    /** Out-of-pocket legal expense (court fee, stamp duty, clerkage, typing). */
    const val EXPENSE = "EXPENSE"
}

@Entity(
    tableName = "fee_entries",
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
    ],
)
data class FeeEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val caseId: Long,
    val kind: String = FeeEntryKind.PAYMENT,
    val amountRupees: Long,
    val date: String,
    val description: String = "",
    val paymentMode: String = "UPI",
    val receiptNumber: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

data class FeeSummary(
    val agreedTotal: Long = 0L,
    val receivedTotal: Long = 0L,
    val expensesTotal: Long = 0L,
) {
    val balanceDue: Long
        get() = (agreedTotal + expensesTotal - receivedTotal).coerceAtLeast(0L)
}
