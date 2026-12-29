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
}
