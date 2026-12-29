package com.lpms.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "clients")
data class ClientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val phoneCountryCode: String = "+91",
    val alternatePhone: String = "",
    val alternatePhoneCountryCode: String = "+91",
    val email: String = "",
    val address: String = "",
    val notes: String = "",
    val createdDate: String = DiaryDate.today(),
) {
    val fullPhone: String
        get() = formatPhoneWithCountryCode(phoneCountryCode, phone)

    val fullAlternatePhone: String
        get() = formatPhoneWithCountryCode(alternatePhoneCountryCode, alternatePhone)
}

fun formatPhoneWithCountryCode(countryCode: String, rawNumber: String): String {
    com.lpms.app.rust.LpmsRustCore.formatPhoneWithCodeOrNull(countryCode, rawNumber)
        ?.let { return it }
    val trimmed = rawNumber.trim()
    if (trimmed.isEmpty()) return ""
    if (trimmed.startsWith("+")) return trimmed
    val code = countryCode.trim().ifEmpty { "+91" }
    return "$code $trimmed"
}

fun extractTenDigitLocalNumber(rawNumber: String): String {
    val digits = rawNumber.filter { it.isDigit() }
    return when {
        digits.length == 12 && digits.startsWith("91") -> digits.substring(2)
        digits.length > 10 -> digits.takeLast(10)
        else -> digits
    }
}
