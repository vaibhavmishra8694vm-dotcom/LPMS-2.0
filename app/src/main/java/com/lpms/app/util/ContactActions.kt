package com.lpms.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri

object ContactActions {

    fun dialPhone(context: Context, phone: String) {
        val cleaned = phone.trim()
        if (cleaned.isEmpty()) return
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:${Uri.encode(cleaned)}")
        }
        runCatching { context.startActivity(intent) }
    }

    fun openWhatsApp(context: Context, phone: String) {
        val digitsOnly = phone.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) return
        // Default Indian country code 91 for standard 10-digit local numbers
        val waNumber = if (digitsOnly.length == 10) "91$digitsOnly" else digitsOnly
        val uri = Uri.parse("https://wa.me/$waNumber")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        runCatching { context.startActivity(intent) }
    }
}
