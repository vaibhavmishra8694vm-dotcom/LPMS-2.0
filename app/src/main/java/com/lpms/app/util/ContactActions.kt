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
        val formatted = formatPhoneWithCountryCode(countryCode, phone)
        val digitsOnly = formatted.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) return
        val waNumber = if (digitsOnly.length == 10) "91$digitsOnly" else digitsOnly
        val uri = Uri.parse("https://wa.me/$waNumber")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        runCatching { context.startActivity(intent) }
    }
}
