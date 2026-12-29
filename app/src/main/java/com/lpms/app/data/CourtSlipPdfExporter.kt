package com.lpms.app.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.lpms.app.rust.LpmsRustCore
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Generates printable Hindi/English Court Slips (`appearance_memo`, `adjournment`, `inspection_slip`)
 * powered by Rust `court_slips::build_court_slip_text` and rendered via Devanagari-safe StaticLayout.
 */
object CourtSlipPdfExporter {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 48

    fun buildSlipText(
        slipType: String,
        lang: String,
        caseEntity: CaseEntity,
        hearingDateDisplay: String,
        reason: String,
        profile: AdvocateProfileEntity?,
    ): String {
        val advName = profile?.formattedAdvocateName.orEmpty()
        val barNo = profile?.barCouncilNo.orEmpty()
        val addr = profile?.officeAddress.orEmpty()
        val mob = profile?.mobile.orEmpty()
        LpmsRustCore.buildCourtSlipTextOrNull(
            slipType = slipType,
            lang = lang,
            court = caseEntity.court,
            caseNumber = caseEntity.caseNumber,
            petitioner = caseEntity.petitioner,
            respondent = caseEntity.respondent,
            ourSide = caseEntity.ourSide,
            hearingDate = hearingDateDisplay,
            reason = reason,
            advocateName = advName,
            barNo = barNo,
            officeAddress = addr,
            mobile = mob,
        )?.let { return it }

        val label = when (slipType) {
            "adjournment" -> "APPLICATION FOR ADJOURNMENT"
            "inspection_slip" -> "FILE INSPECTION APPLICATION"
            else -> "MEMO OF APPEARANCE"
        }
        return buildString {
            appendLine("BEFORE THE HON'BLE COURT: ${caseEntity.court.ifBlank { "Hon'ble Court" }}")
            appendLine()
            appendLine(label)
            appendLine()
            appendLine("Case No.: ${caseEntity.caseNumber.ifBlank { "____________" }}")
            appendLine("${caseEntity.petitioner} vs ${caseEntity.respondent}")
            appendLine("Date: $hearingDateDisplay")
            if (reason.isNotBlank()) appendLine("Reason: $reason")
            appendLine()
            appendLine("Submitted by: ${advName.ifBlank { "Advocate" }}")
            if (barNo.isNotBlank()) appendLine("Bar No.: $barNo")
            if (mob.isNotBlank()) appendLine("Mob.: $mob")
        }.trim()
    }

    suspend fun exportSlipPdf(
        context: Context,
        slipType: String,
        bodyText: String,
        caseNumber: String,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val safeCase = LpmsRustCore.buildSafePdfFileNameOrNull(caseNumber, 0L)
            ?.removePrefix("LPMS_")?.removeSuffix(".pdf")
            ?: caseNumber.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "case" }
        val outFile = File(dir, "LPMS_Slip_${slipType}_${safeCase}.pdf")
        val pdf = PdfDocument()
        try {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
            val canvas = page.canvas
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1A3A6B")
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }
            canvas.drawRect(RectF(28f, 28f, (PAGE_W - 28).toFloat(), (PAGE_H - 28).toFloat()), border)

            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                textSize = 12f
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            }
            val sl = StaticLayout.Builder.obtain(bodyText, 0, bodyText.length, tp, PAGE_W - MARGIN * 2)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(true)
                .setLineSpacing(5f, 1.15f)
                .build()
            canvas.save()
            canvas.translate(MARGIN.toFloat(), 58f)
            sl.draw(canvas)
            canvas.restore()
            pdf.finishPage(page)
            FileOutputStream(outFile).use { pdf.writeTo(it) }
        } catch (t: Throwable) {
            outFile.delete()
            throw t
        } finally {
            pdf.close()
        }
        outFile
    }

    fun sharePdf(context: Context, pdfFile: File, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share Court Slip PDF")) }
    }
}
