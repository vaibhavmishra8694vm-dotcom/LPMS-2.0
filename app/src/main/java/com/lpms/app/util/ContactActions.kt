package com.lpms.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.lpms.app.data.formatPhoneWithCountryCode

object ContactActions {

    fun dialPhone(context: Context, phone: String, countryCode: String = "+91") {
        val formatted = formatPhoneWithCountryCode(countryCode, phone).replace(" ", "")
        if (formatted.isEmpty()) return
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:${Uri.encode(formatted)}")
        }
        runCatching { context.startActivity(intent) }
    }

    fun openWhatsApp(context: Context, phone: String, countryCode: String = "+91") {
        val ccDigits = countryCode.filter { it.isDigit() }.ifBlank { "91" }
        val localDigits = phone.filter { it.isDigit() }.trimStart('0')
        if (localDigits.isEmpty()) return
        val waNumber = if (phone.trim().startsWith("+")) {
            phone.filter { it.isDigit() }
        } else if (localDigits.length == 10 && ccDigits == "91") {
            "91$localDigits"
        } else if (localDigits.startsWith(ccDigits) && localDigits.length > 10) {
            localDigits
        } else {
            "$ccDigits$localDigits"
        }
        val uri = Uri.parse("https://wa.me/$waNumber")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        runCatching { context.startActivity(intent) }
    }

    fun openWhatsAppWithMessage(
        context: Context,
        phone: String,
        message: String,
        countryCode: String = "+91",
    ) {
        val ccDigits = countryCode.filter { it.isDigit() }.ifBlank { "91" }
        val localDigits = phone.filter { it.isDigit() }.trimStart('0')
        val encoded = Uri.encode(message)
        val url = if (localDigits.isEmpty()) {
            "https://wa.me/?text=$encoded"
        } else {
            val waNumber = when {
                phone.trim().startsWith("+") -> phone.filter { it.isDigit() }
                localDigits.length == 10 && ccDigits == "91" -> "91$localDigits"
                localDigits.startsWith(ccDigits) && localDigits.length > 10 -> localDigits
                else -> "$ccDigits$localDigits"
            }
            "https://wa.me/$waNumber?text=$encoded"
        }
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    fun buildWhatsAppUpdateMessage(
        templateId: String,
        lang: String,
        clientName: String,
        caseNumber: String,
        court: String,
        hearingDate: String,
        stage: String,
        amountDue: String = "",
        advocateName: String = "",
    ): String {
        com.lpms.app.rust.LpmsRustCore.buildWhatsAppMessageOrNull(
            templateId, lang, clientName, caseNumber, court, hearingDate, stage, amountDue, advocateName,
        )?.let { return it }
        val hi = lang.equals("hi", ignoreCase = true)
        val cName = clientName.ifBlank { if (hi) "महोदय/महोदया" else "Sir/Madam" }
        val cNo = caseNumber.ifBlank { if (hi) "आपका प्रकरण" else "your matter" }
        return if (hi) {
            "नमस्ते $cName,\n\nप्रकरण $cNo की अगली सुनवाई ${hearingDate.ifBlank { "शीघ्र" }} को ${court.ifBlank { "न्यायालय" }} में (${stage.ifBlank { "कार्यवाही" }}) निर्धारित है।${if (advocateName.isNotBlank()) "\n\nसादर,\n$advocateName" else ""}"
        } else {
            "Hello $cName,\n\nReminder: Case $cNo is listed on ${hearingDate.ifBlank { "the upcoming date" }} before ${court.ifBlank { "the Court" }} (Stage: ${stage.ifBlank { "hearing" }}).${if (advocateName.isNotBlank()) "\n\nRegards,\n$advocateName" else ""}"
        }
    }
}
