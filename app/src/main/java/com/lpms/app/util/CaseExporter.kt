package com.lpms.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.R
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.data.CaseDetailData
import com.lpms.app.data.DiaryDate
import com.lpms.app.data.HearingEntity
import java.io.File
import java.io.FileOutputStream

object CaseExporter {

    private const val PAGE_WIDTH = 595 // A4 width in PostScript points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 height in PostScript points
    private const val MARGIN_H = 40f
    private const val MARGIN_BOTTOM = 44f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_H * 2

    fun buildCaseSummaryText(detail: CaseDetailData): String {
        val c = detail.caseEntity
        val sb = StringBuilder()
        sb.appendLine("CASE FILE SUMMARY")
        sb.appendLine("------------------------------")
        sb.appendLine("Case No.: ${c.caseNumber.ifBlank { "Untitled Case" }}")
        if (c.court.isNotBlank()) sb.appendLine("Court: ${c.court}")
        if (c.displayParties.isNotBlank()) sb.appendLine("Parties: ${c.displayParties}")
        sb.appendLine("Type: ${c.caseType} | Side: ${c.ourSide}")
        sb.appendLine("Status: ${c.status}")
        val stage = c.currentStage.ifBlank {
            detail.hearings.lastOrNull { it.purpose.isNotBlank() }?.purpose.orEmpty()
        }
        if (stage.isNotBlank()) sb.appendLine("Stage: $stage")
        detail.client?.let { client ->
            val phoneSuffix = client.phone.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            sb.appendLine("Client: ${client.name}$phoneSuffix")
        }
        c.filingDate?.takeIf { it.isNotBlank() }?.let {
            sb.appendLine("Filing Date: ${DiaryDate.formatFullDate(it)}")
        }
        if (c.isDisposed) {
            c.disposalDate?.takeIf { it.isNotBlank() }?.let {
                sb.appendLine("Disposal Date: ${DiaryDate.formatFullDate(it)}")
            }
        } else {
            detail.nextHearing?.let { nh ->
                sb.appendLine("Next Hearing: ${DiaryDate.formatFullDate(nh.date)}")
            }
        }
        if (c.notes.isNotBlank()) {
            sb.appendLine("Notes: ${c.notes}")
        }
        if (detail.hearings.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Recent Hearings:")
            detail.hearings.takeLast(3).forEach { h ->
                val dateLabel = DiaryDate.formatTableDate(h.date)
                val purposeLabel = h.purpose.ifBlank { "Scheduled" }
                val nextLabel = h.nextDate?.takeIf { it.isNotBlank() }
                    ?.let { " -> Next: ${DiaryDate.formatTableDate(it)}" }
                    .orEmpty()
                sb.appendLine("• $dateLabel: $purposeLabel$nextLabel")
            }
        }
        if (detail.documents.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Documents (${detail.documents.size}):")
            detail.documents.forEach { doc ->
                sb.appendLine("• ${doc.title} (${doc.docType})")
            }
        }
        val pinnedNotes = detail.notes.filter { it.pinned && it.text.isNotBlank() }
        if (pinnedNotes.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Pinned Notes:")
            pinnedNotes.forEach { note ->
                sb.appendLine("• ${note.text.trim()}")
            }
        }
        return sb.toString().trim()
    }

    fun shareCaseSummary(context: Context, detail: CaseDetailData) {
        runCatching {
            val text = buildCaseSummaryText(detail)
            val subject = detail.caseEntity.caseNumber.ifBlank { "Case File Summary" }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(
                Intent.createChooser(
                    sendIntent,
                    context.getString(R.string.case_share_chooser_title),
                )
            )
        }
    }

    fun buildSafePdfFileName(caseNumber: String, caseId: Long): String {
        com.lpms.app.rust.LpmsRustCore.buildSafePdfFileNameOrNull(caseNumber, caseId)
            ?.let { return it }
        val safeName = caseNumber
            .ifBlank { "case_$caseId" }
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .take(48)
        return "LPMS_${safeName}.pdf"
    }

    fun generateCasePdfFile(
        context: Context,
        detail: CaseDetailData,
        advocateProfile: AdvocateProfileEntity? = null,
    ): File {
        val pdfDocument = PdfDocument()
        try {
        val navyColor = Color.parseColor("#1A3A6B")
        val slateBg = Color.parseColor("#F4F6FB")
        val borderColor = Color.parseColor("#D5DBE8")
        val textPrimary = Color.parseColor("#111827")
        val textSecondary = Color.parseColor("#4B5563")
        val activeBg = Color.parseColor("#E8F5EC")
        val activeText = Color.parseColor("#1B6B3A")
        val disposedBg = Color.parseColor("#EEF0F4")
        val disposedText = Color.parseColor("#4B5563")

        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navyColor }
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateBg }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D5E1F2")
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navyColor
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val valueBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navyColor
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val c = detail.caseEntity
        var pageNumber = 1
        var currentPage = pdfDocument.startPage(
            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        )
        var canvas = currentPage.canvas

        fun drawFooter(targetCanvas: Canvas, num: Int) {
            targetCanvas.drawLine(
                MARGIN_H,
                PAGE_HEIGHT - 30f,
                PAGE_WIDTH - MARGIN_H,
                PAGE_HEIGHT - 30f,
                borderPaint,
            )
            val advocateLine = advocateProfile?.takeIf { !it.isEmpty }?.let {
                listOf(it.formattedAdvocateName, it.barCouncilNo.takeIf { b -> b.isNotBlank() }?.let { b -> "Bar No. $b" })
                    .filterNotNull()
                    .joinToString(" · ")
            } ?: "LPMS — Legal Practice Management System"
            targetCanvas.drawText(advocateLine, MARGIN_H, PAGE_HEIGHT - 16f, footerPaint)
            val pageText = "Page $num"
            val pageTextW = footerPaint.measureText(pageText)
            targetCanvas.drawText(pageText, PAGE_WIDTH - MARGIN_H - pageTextW, PAGE_HEIGHT - 16f, footerPaint)
        }

        fun startNextPage(continuationTitle: String = "Hearing History (cont.)"): Float {
            drawFooter(canvas, pageNumber)
            pdfDocument.finishPage(currentPage)
            pageNumber++
            currentPage = pdfDocument.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            canvas = currentPage.canvas
            // Compact continuation header
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 44f, headerBgPaint)
            canvas.drawText(
                "${c.caseNumber.ifBlank { "Case File" }} — $continuationTitle",
                MARGIN_H,
                27f,
                subtitlePaint.apply { color = Color.WHITE; textSize = 11f },
            )
            subtitlePaint.color = Color.parseColor("#D5E1F2")
            subtitlePaint.textSize = 10f
            return 64f
        }

        fun buildStaticLayout(text: String, paint: Paint, widthPx: Int): StaticLayout {
            val tp = TextPaint(paint)
            val safeW = widthPx.coerceAtLeast(16)
            return StaticLayout.Builder.obtain(text, 0, text.length, tp, safeW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .setLineSpacing(2f, 1.0f)
                .build()
        }

        fun drawStaticText(target: Canvas, text: String, x: Float, yTop: Float, paint: Paint, widthPx: Int): Float {
            val sl = buildStaticLayout(text, paint, widthPx)
            target.save()
            target.translate(x, yTop)
            sl.draw(target)
            target.restore()
            return sl.height.toFloat()
        }

        fun drawSingleLineEllipsized(target: Canvas, text: String, x: Float, baselineY: Float, paint: Paint, maxW: Float) {
            val safe = TextUtils.ellipsize(text, TextPaint(paint), maxW.coerceAtLeast(16f), TextUtils.TruncateAt.END).toString()
            target.drawText(safe, x, baselineY, paint)
        }

        // Page 1 Header banner
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 84f, headerBgPaint)
        canvas.drawText("CASE FILE", MARGIN_H, 28f, subtitlePaint)
        val pillText = c.status
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (c.isDisposed) disposedBg else activeBg
        }
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (c.isDisposed) disposedText else activeText
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val pillW = pillTextPaint.measureText(pillText) + 22f
        val titleMaxW = (CONTENT_WIDTH - pillW - 14f).coerceAtLeast(120f)
        drawSingleLineEllipsized(
            canvas,
            c.caseNumber.ifBlank { "Untitled Case" },
            MARGIN_H,
            54f,
            titlePaint,
            titleMaxW,
        )
        if (c.court.isNotBlank()) {
            drawSingleLineEllipsized(canvas, c.court, MARGIN_H, 71f, subtitlePaint, titleMaxW)
        }

        // Status pill top-right inside header
        val pillRect = RectF(PAGE_WIDTH - MARGIN_H - pillW, 34f, PAGE_WIDTH - MARGIN_H, 56f)
        canvas.drawRoundRect(pillRect, 11f, 11f, pillPaint)
        canvas.drawText(pillText, pillRect.left + 11f, pillRect.top + 14.5f, pillTextPaint)

        var y = 108f

        // Section 1: Case Details
        canvas.drawText("CASE DETAILS", MARGIN_H, y, sectionPaint)
        y += 10f

        val detailRows = buildList {
            if (c.displayParties.isNotBlank()) add("Parties" to c.displayParties)
            if (c.court.isNotBlank()) add("Court" to c.court)
            add("Case Type" to c.caseType)
            add("Our Side" to c.ourSide)
            val effectiveStage = c.currentStage.ifBlank {
                detail.hearings.lastOrNull { it.purpose.isNotBlank() }?.purpose.orEmpty()
            }
            if (effectiveStage.isNotBlank()) add("Current Stage" to effectiveStage)
            detail.client?.let { cl ->
                val contact = listOf(cl.phone, cl.email).filter { it.isNotBlank() }.joinToString(" · ")
                add("Client" to if (contact.isNotBlank()) "${cl.name} ($contact)" else cl.name)
            }
            c.filingDate?.takeIf { it.isNotBlank() }?.let {
                add("Filing Date" to DiaryDate.formatFullDate(it))
            }
            if (c.isDisposed) {
                c.disposalDate?.takeIf { it.isNotBlank() }?.let {
                    add("Disposal Date" to DiaryDate.formatFullDate(it))
                }
            } else {
                detail.nextHearing?.let { nh ->
                    add("Next Hearing" to DiaryDate.formatFullDate(nh.date))
                }
            }
            if (c.notes.isNotBlank()) add("Notes" to c.notes)
        }

        val labelColW = 110f
        val valueColW = CONTENT_WIDTH - labelColW - 24f

        // Pre-measure details box height using StaticLayout (Devanagari-safe)
        val detailLayouts = detailRows.map { (k, v) ->
            val paintToUse = if (k == "Parties") valueBoldPaint else valuePaint
            Triple(k, paintToUse, buildStaticLayout(v.trim().ifEmpty { "—" }, paintToUse, valueColW.toInt()))
        }
        val cardContentHeight = detailLayouts.sumOf { (_, _, sl) ->
            sl.height + 10
        }.toFloat() + 18f

        val detailsRect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + cardContentHeight)
        canvas.drawRoundRect(detailsRect, 10f, 10f, cardFillPaint)
        canvas.drawRoundRect(detailsRect, 10f, 10f, borderPaint)

        var dy = y + 12f
        detailLayouts.forEach { (label, _, sl) ->
            canvas.drawText(label, MARGIN_H + 12f, dy + 10f, labelPaint)
            canvas.save()
            canvas.translate(MARGIN_H + 12f + labelColW, dy)
            sl.draw(canvas)
            canvas.restore()
            dy += sl.height + 10f
        }

        y = detailsRect.bottom + 24f

        // Section 2: Hearing History
        if (y > PAGE_HEIGHT - MARGIN_BOTTOM - 80f) {
            y = startNextPage()
        }

        canvas.drawText("HEARING HISTORY (${detail.hearings.size})", MARGIN_H, y, sectionPaint)
        y += 10f

        val colWidths = floatArrayOf(72f, 72f, 100f, 199f, 72f) // sums to 515 (CONTENT_WIDTH)
        val colTitles = listOf("Date", "Prev. Date", "Stage", "Proceedings / Notes", "Next Date")

        fun drawHearingTableHeader(topY: Float): Float {
            val rowH = 24f
            val headerRect = RectF(MARGIN_H, topY, PAGE_WIDTH - MARGIN_H, topY + rowH)
            canvas.drawRect(headerRect, cardFillPaint)
            canvas.drawRect(headerRect, borderPaint)
            var cx = MARGIN_H
            colTitles.forEachIndexed { i, title ->
                canvas.drawText(title, cx + 6f, topY + 15.5f, tableHeaderPaint)
                cx += colWidths[i]
                if (i < colTitles.lastIndex) {
                    canvas.drawLine(cx, topY, cx, topY + rowH, borderPaint)
                }
            }
            return topY + rowH
        }

        if (detail.hearings.isEmpty()) {
            val emptyRect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 36f)
            canvas.drawRoundRect(emptyRect, 8f, 8f, cardFillPaint)
            canvas.drawRoundRect(emptyRect, 8f, 8f, borderPaint)
            canvas.drawText("No hearings recorded yet.", MARGIN_H + 12f, y + 22f, valuePaint)
            y = emptyRect.bottom + 20f
        } else {
            y = drawHearingTableHeader(y)
            detail.hearings.forEach { hearing: HearingEntity ->
                val colTexts = listOf(
                    DiaryDate.formatTableDate(hearing.date),
                    hearing.previousDate?.let { DiaryDate.formatTableDate(it) } ?: "—",
                    hearing.purpose.ifBlank { "Scheduled" },
                    hearing.proceedings.ifBlank { "—" },
                    hearing.nextDate?.let { DiaryDate.formatTableDate(it) } ?: "—",
                )
                val colLayouts = colTexts.mapIndexed { idx, txt ->
                    buildStaticLayout(txt, cellPaint, (colWidths[idx] - 12f).toInt())
                }
                val maxH = colLayouts.maxOf { it.height }.toFloat()
                val rowH = maxOf(24f, maxH + 12f)

                if (y + rowH > PAGE_HEIGHT - MARGIN_BOTTOM) {
                    y = startNextPage("Hearing History (cont.)")
                    y = drawHearingTableHeader(y)
                }

                val rowRect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + rowH)
                canvas.drawRect(rowRect, borderPaint)

                var cx = MARGIN_H
                colLayouts.forEachIndexed { colIdx, sl ->
                    canvas.save()
                    canvas.translate(cx + 6f, y + 6f)
                    sl.draw(canvas)
                    canvas.restore()
                    cx += colWidths[colIdx]
                    if (colIdx < colLayouts.lastIndex) {
                        canvas.drawLine(cx, y, cx, y + rowH, borderPaint)
                    }
                }
                y += rowH
            }
            y += 20f
        }

        // Section 3: Documents
        if (detail.documents.isNotEmpty()) {
            if (y > PAGE_HEIGHT - MARGIN_BOTTOM - 70f) {
                y = startNextPage("Documents")
            }
            canvas.drawText("DOCUMENTS (${detail.documents.size})", MARGIN_H, y, sectionPaint)
            y += 10f

            detail.documents.forEach { doc ->
                val sl = buildStaticLayout("• ${doc.title} (${doc.docType})", valuePaint, (CONTENT_WIDTH - 24f).toInt())
                val itemH = sl.height + 16f
                if (y + itemH > PAGE_HEIGHT - MARGIN_BOTTOM) {
                    y = startNextPage("Documents (cont.)")
                }
                val itemRect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + itemH)
                canvas.drawRoundRect(itemRect, 8f, 8f, cardFillPaint)
                canvas.drawRoundRect(itemRect, 8f, 8f, borderPaint)
                drawStaticText(canvas, "• ${doc.title} (${doc.docType})", MARGIN_H + 12f, y + 8f, valuePaint, (CONTENT_WIDTH - 24f).toInt())
                y += itemH + 6f
            }
            y += 14f
        }

        // Section 4: Pinned Notes
        val pinnedNotes = detail.notes.filter { it.pinned && it.text.isNotBlank() }
        if (pinnedNotes.isNotEmpty()) {
            if (y > PAGE_HEIGHT - MARGIN_BOTTOM - 70f) {
                y = startNextPage("Pinned Notes")
            }
            canvas.drawText("PINNED NOTES (${pinnedNotes.size})", MARGIN_H, y, sectionPaint)
            y += 10f

            pinnedNotes.forEach { note ->
                val text = "• ${note.text.trim()}"
                val sl = buildStaticLayout(text, valuePaint, (CONTENT_WIDTH - 24f).toInt())
                val itemH = sl.height + 16f
                if (y + itemH > PAGE_HEIGHT - MARGIN_BOTTOM) {
                    y = startNextPage("Pinned Notes (cont.)")
                }
                val itemRect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + itemH)
                canvas.drawRoundRect(itemRect, 8f, 8f, cardFillPaint)
                canvas.drawRoundRect(itemRect, 8f, 8f, borderPaint)
                canvas.save()
                canvas.translate(MARGIN_H + 12f, y + 8f)
                sl.draw(canvas)
                canvas.restore()
                y += itemH + 6f
            }
        }

        drawFooter(canvas, pageNumber)
        pdfDocument.finishPage(currentPage)

        val outDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val outFile = File(outDir, buildSafePdfFileName(c.caseNumber, c.id))
        try {
            FileOutputStream(outFile).use { out ->
                pdfDocument.writeTo(out)
            }
        } catch (t: Throwable) {
            outFile.delete()
            throw t
        }
        return outFile
        } finally {
            pdfDocument.close()
        }
    }

    fun sharePdfFile(
        context: Context,
        pdfFile: File,
        caseNumber: String,
    ) {
        runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile,
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "${caseNumber.ifBlank { "Case File" }} - LPMS",
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(
                    shareIntent,
                    context.getString(R.string.case_pdf_chooser_title),
                )
            )
        }
    }

    fun exportAndShareCasePdf(
        context: Context,
        detail: CaseDetailData,
        advocateProfile: AdvocateProfileEntity? = null,
    ) {
        runCatching {
            val outFile = generateCasePdfFile(context, detail, advocateProfile)
            sharePdfFile(context, outFile, detail.caseEntity.caseNumber)
        }
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return listOf("—")
        val result = mutableListOf<String>()
        cleaned.split("\n").forEach { paragraph ->
            val words = paragraph.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) {
                result.add("")
                return@forEach
            }
            var current = ""
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = candidate
                } else {
                    if (current.isNotEmpty()) {
                        result.add(current)
                        current = word
                    } else {
                        // Word itself exceeds maxWidth; break cleanly
                        var chunk = ""
                        for (ch in word) {
                            if (paint.measureText(chunk + ch) > maxWidth && chunk.isNotEmpty()) {
                                result.add(chunk)
                                chunk = ch.toString()
                            } else {
                                chunk += ch
                            }
                        }
                        current = chunk
                    }
                }
            }
            if (current.isNotEmpty()) result.add(current)
        }
        return result.ifEmpty { listOf("—") }
    }
}
