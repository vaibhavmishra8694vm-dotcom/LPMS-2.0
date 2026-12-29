package com.lpms.app.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Generates a numbered, Devanagari-safe (StaticLayout) Advocate Fee Receipt PDF
 * and shares it via FileProvider.
 */
object FeeReceiptPdfExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 44
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2)

    fun formatInr(amount: Long): String {
        val nf = NumberFormat.getIntegerInstance(Locale("en", "IN"))
        return "₹${nf.format(amount)}"
    }

    suspend fun exportReceiptPdf(
        context: Context,
        entry: FeeEntry,
        caseEntity: CaseEntity,
        client: ClientEntity?,
        profile: AdvocateProfileEntity?,
        upiId: String = "",
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val receiptNo = entry.receiptNumber.ifBlank { "LPMS-${caseEntity.id}-${entry.id}" }
        val safeNo = receiptNo.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val outFile = File(dir, "Fee_Receipt_${safeNo}_$stamp.pdf")

        val doc = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            var y = MARGIN.toFloat()

            // Header bar
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1A3A6B") }
            canvas.drawRect(MARGIN.toFloat(), y, (PAGE_WIDTH - MARGIN).toFloat(), y + 6f, headerPaint)
            y += 22f

            val advName = profile?.formattedAdvocateName?.takeIf { it.isNotBlank() } ?: "Advocate"
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#141B29")
                textSize = 18f
                isFakeBoldText = true
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2A3446")
                textSize = 11.5f
            }
            val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#5B6678")
                textSize = 10f
            }
            val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#141B29")
                textSize = 13f
                isFakeBoldText = true
            }

            fun drawWrapped(text: String, paint: TextPaint, spacing: Float = 6f) {
                val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, CONTENT_WIDTH)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1.15f)
                    .setIncludePad(false)
                    .build()
                canvas.save()
                canvas.translate(MARGIN.toFloat(), y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + spacing
            }

            drawWrapped(advName, titlePaint, 4f)
            val subHeader = buildList {
                profile?.designation?.takeIf { it.isNotBlank() }?.let(::add)
                profile?.barCouncilNo?.takeIf { it.isNotBlank() }?.let { add("Enrolment: $it") }
                profile?.fullMobile?.takeIf { it.isNotBlank() }?.let(::add)
                profile?.officeAddress?.takeIf { it.isNotBlank() }?.let { add(it.replace("\n", ", ")) }
            }.joinToString("  |  ")
            if (subHeader.isNotBlank()) drawWrapped(subHeader, mutedPaint, 16f)

            val linePaint = Paint().apply {
                color = Color.parseColor("#D9DFE8")
                strokeWidth = 1f
            }
            canvas.drawLine(MARGIN.toFloat(), y, (PAGE_WIDTH - MARGIN).toFloat(), y, linePaint)
            y += 18f

            val heading = when (entry.kind) {
                FeeEntryKind.PAYMENT -> "FEE RECEIPT"
                FeeEntryKind.EXPENSE -> "CASE EXPENSE VOUCHER"
                else -> "FEE MEMO"
            }
            drawWrapped(heading, boldPaint, 12f)
            drawWrapped("Receipt No.: $receiptNo", bodyPaint, 6f)
            drawWrapped("Date: ${DiaryDate.formatFullDate(entry.date)}", bodyPaint, 12f)

            val clientName = client?.name?.takeIf { it.isNotBlank() } ?: caseEntity.displayParties
            drawWrapped("Received From / Client: $clientName", bodyPaint, 6f)
            drawWrapped("Case No.: ${caseEntity.caseNumber.ifBlank { "—" }}", bodyPaint, 6f)
            if (caseEntity.court.isNotBlank()) drawWrapped("Court: ${caseEntity.court}", bodyPaint, 6f)
            if (caseEntity.displayParties.isNotBlank()) drawWrapped("Title: ${caseEntity.displayParties}", bodyPaint, 14f)

            // Amount box
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5FB") }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1A3A6B")
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            }
            canvas.drawRoundRect(
                MARGIN.toFloat(),
                y,
                (PAGE_WIDTH - MARGIN).toFloat(),
                y + 58f,
                8f,
                8f,
                boxPaint,
            )
            canvas.drawRoundRect(
                MARGIN.toFloat(),
                y,
                (PAGE_WIDTH - MARGIN).toFloat(),
                y + 58f,
                8f,
                8f,
                borderPaint,
            )
            y += 18f
            val amtPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1A3A6B")
                textSize = 20f
                isFakeBoldText = true
            }
            val amtLayout = StaticLayout.Builder.obtain(
                "Amount: ${formatInr(entry.amountRupees)}  (${entry.paymentMode.ifBlank { "Cash" }})",
                0,
                "Amount: ${formatInr(entry.amountRupees)}  (${entry.paymentMode.ifBlank { "Cash" }})".length,
                amtPaint,
                CONTENT_WIDTH - 24,
            ).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
            canvas.save()
            canvas.translate(MARGIN + 12f, y)
            amtLayout.draw(canvas)
            canvas.restore()
            y += 58f

            if (entry.description.isNotBlank()) {
                drawWrapped("Particulars: ${entry.description.trim()}", bodyPaint, 16f)
            }
            if (upiId.isNotBlank()) {
                drawWrapped("UPI ID: $upiId", mutedPaint, 16f)
            }

            y = (PAGE_HEIGHT - MARGIN - 48).toFloat()
            canvas.drawLine(MARGIN.toFloat(), y, (PAGE_WIDTH - MARGIN).toFloat(), y, linePaint)
            y += 10f
            drawWrapped("Authorised Signature — $advName", mutedPaint, 4f)
            drawWrapped("Generated by LPMS Legal Practice Management System", mutedPaint, 0f)

            doc.finishPage(page)
            FileOutputStream(outFile).use { out -> doc.writeTo(out) }
        } catch (t: Throwable) {
            outFile.delete()
            throw t
        } finally {
            doc.close()
        }
        outFile
    }

    fun shareReceiptPdf(context: Context, pdfFile: File, receiptNo: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Fee Receipt $receiptNo")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share Fee Receipt")) }
    }
}
