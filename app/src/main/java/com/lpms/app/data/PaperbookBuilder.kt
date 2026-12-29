package com.lpms.app.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Builds a single court-ready PDF Paperbook bundle containing:
 * 1. Cover Page (Court, Case No., Parties, Advocate details)
 * 2. Auto-numbered Index Table (Sr., Title, Type, Page No.)
 * 3. Merged PDF pages & images (bounded resolution to prevent OOM) + Pinned Notes
 * 4. Continuous running page numbers across the entire bundle.
 *
 * Uses StaticLayout for full Hindi / Devanagari conjunct rendering.
 */
object PaperbookBuilder {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2)
    private const val MAX_RENDER_SIDE_PX = 1600

    private data class IndexEntry(
        val serial: Int,
        val title: String,
        val kind: String,
        val startPage: Int,
    )

    suspend fun buildPaperbookPdf(
        context: Context,
        caseEntity: CaseEntity,
        documents: List<CaseDocument>,
        pinnedNotes: List<CaseNote>,
        profile: AdvocateProfileEntity?,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeNo = caseEntity.caseNumber.ifBlank { "Case_${caseEntity.id}" }
            .replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .take(36)
        val outFile = File(dir, "Paperbook_${safeNo}_$stamp.pdf")

        // Pre-compute page counts so Index table can list exact starting pages
        val validDocs = documents.filter {
            DocumentFileStore.isPathInsideCaseDocuments(context, it.filePath) && File(it.filePath).exists()
        }
        val docPageCounts = validDocs.map { doc ->
            when {
                doc.mimeType == "application/pdf" || doc.filePath.endsWith(".pdf", true) -> {
                    countPdfPages(File(doc.filePath)).coerceAtLeast(1)
                }
                doc.mimeType.startsWith("image/") -> 1
                else -> 0
            }
        }

        val indexEntries = mutableListOf<IndexEntry>()
        var cursorPage = 3 // Page 1 = Cover, Page 2 = Index
        var serial = 1
        validDocs.forEachIndexed { i, doc ->
            val pages = docPageCounts[i]
            if (pages > 0) {
                val baseTitle = doc.title.ifBlank { "Document" }
                val titled = if (doc.exhibitMark.isNotBlank()) "[${doc.exhibitMark}] $baseTitle" else baseTitle
                indexEntries.add(IndexEntry(serial++, titled, doc.docType, cursorPage))
                cursorPage += pages
            }
        }
        if (pinnedNotes.isNotEmpty()) {
            indexEntries.add(IndexEntry(serial, "Pinned Case Notes (${pinnedNotes.size})", "Notes", cursorPage))
        }

        val pdf = PdfDocument()
        try {
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#141B29")
                textSize = 20f
                isFakeBoldText = true
            }
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#3B475C")
                textSize = 12f
            }
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6B768A")
                textSize = 9.5f
                textAlign = Paint.Align.CENTER
            }
            val rulePaint = Paint().apply {
                color = Color.parseColor("#D5DCE6")
                strokeWidth = 1f
            }

            fun drawWrapped(canvas: Canvas, text: String, x: Float, y: Float, width: Int, paint: TextPaint): Float {
                val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1.15f)
                    .setIncludePad(false)
                    .build()
                canvas.save()
                canvas.translate(x, y)
                layout.draw(canvas)
                canvas.restore()
                return y + layout.height
            }

            fun drawPageFooter(canvas: Canvas, pageNum: Int) {
                canvas.drawText("Page $pageNum", PAGE_WIDTH / 2f, (PAGE_HEIGHT - 18).toFloat(), footerPaint)
            }

            // PAGE 1: Cover Page
            var currentPageNum = 1
            val coverPage = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create())
            run {
                val c = coverPage.canvas
                val barPaint = Paint().apply { color = Color.parseColor("#1A3A6B") }
                c.drawRect(MARGIN.toFloat(), 60f, (PAGE_WIDTH - MARGIN).toFloat(), 68f, barPaint)
                var y = 110f
                if (caseEntity.court.isNotBlank()) {
                    y = drawWrapped(c, "IN THE ${caseEntity.court.uppercase(Locale.getDefault())}", MARGIN.toFloat(), y, CONTENT_WIDTH, titlePaint) + 28f
                } else {
                    y = drawWrapped(c, "COURT PAPERBOOK", MARGIN.toFloat(), y, CONTENT_WIDTH, titlePaint) + 28f
                }
                if (caseEntity.caseNumber.isNotBlank()) {
                    y = drawWrapped(c, "CASE NO.: ${caseEntity.caseNumber}", MARGIN.toFloat(), y, CONTENT_WIDTH, subPaint) + 18f
                }
                y = drawWrapped(c, "IN THE MATTER OF:\n\n${caseEntity.displayParties.ifBlank { "Parties" }}", MARGIN.toFloat(), y, CONTENT_WIDTH, titlePaint) + 32f
                c.drawLine(MARGIN.toFloat(), y, (PAGE_WIDTH - MARGIN).toFloat(), y, rulePaint)
                y += 24f
                y = drawWrapped(c, "Case Type: ${caseEntity.caseType}\nStatus: ${caseEntity.status}\nGenerated: ${DiaryDate.formatFullDate(DiaryDate.today())}", MARGIN.toFloat(), y, CONTENT_WIDTH, subPaint) + 36f
                if (profile != null && profile.fullName.isNotBlank()) {
                    drawWrapped(
                        c,
                        "Filed By:\n${profile.formattedAdvocateName}\n${profile.designation}\n${profile.barCouncilNo}\n${profile.fullMobile}",
                        MARGIN.toFloat(),
                        600f,
                        CONTENT_WIDTH,
                        subPaint,
                    )
                }
                drawPageFooter(c, currentPageNum)
            }
            pdf.finishPage(coverPage)

            // PAGE 2: Index Table
            currentPageNum = 2
            val indexPage = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create())
            run {
                val c = indexPage.canvas
                var y = drawWrapped(c, "INDEX", MARGIN.toFloat(), MARGIN.toFloat() + 12f, CONTENT_WIDTH, titlePaint) + 16f
                c.drawLine(MARGIN.toFloat(), y, (PAGE_WIDTH - MARGIN).toFloat(), y, rulePaint)
                y += 14f
                val headPaint = TextPaint(subPaint).apply { isFakeBoldText = true }
                c.drawText("Sr.", MARGIN.toFloat(), y + 10f, headPaint)
                c.drawText("Particulars", (MARGIN + 42).toFloat(), y + 10f, headPaint)
                c.drawText("Type", (PAGE_WIDTH - MARGIN - 155).toFloat(), y + 10f, headPaint)
                c.drawText("Page", (PAGE_WIDTH - MARGIN - 42).toFloat(), y + 10f, headPaint)
                y += 20f
                c.drawLine(MARGIN.toFloat(), y, (PAGE_WIDTH - MARGIN).toFloat(), y, rulePaint)
                y += 10f

                for (entry in indexEntries) {
                    if (y > PAGE_HEIGHT - 80) break
                    c.drawText(entry.serial.toString(), MARGIN.toFloat(), y + 12f, subPaint)
                    val endY = drawWrapped(c, entry.title, (MARGIN + 42).toFloat(), y, CONTENT_WIDTH - 210, subPaint)
                    c.drawText(entry.kind, (PAGE_WIDTH - MARGIN - 155).toFloat(), y + 12f, subPaint)
                    c.drawText(entry.startPage.toString(), (PAGE_WIDTH - MARGIN - 42).toFloat(), y + 12f, subPaint)
                    y = max(endY, y + 18f) + 8f
                    c.drawLine(MARGIN.toFloat(), y - 4f, (PAGE_WIDTH - MARGIN).toFloat(), y - 4f, rulePaint)
                }
                drawPageFooter(c, currentPageNum)
            }
            pdf.finishPage(indexPage)

            // MERGED DOCUMENTS
            validDocs.forEachIndexed { idx, doc ->
                val count = docPageCounts[idx]
                if (count <= 0) return@forEachIndexed
                val file = File(doc.filePath)
                if (doc.mimeType == "application/pdf" || file.name.endsWith(".pdf", true)) {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            for (p in 0 until renderer.pageCount) {
                                currentPageNum++
                                val outPage = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create())
                                val bmp = renderPdfPage(renderer, p)
                                try {
                                    drawBitmapFitted(outPage.canvas, bmp)
                                    drawPageFooter(outPage.canvas, currentPageNum)
                                } finally {
                                    if (!bmp.isRecycled) bmp.recycle()
                                }
                                pdf.finishPage(outPage)
                            }
                        }
                    }
                } else if (doc.mimeType.startsWith("image/")) {
                    currentPageNum++
                    val outPage = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create())
                    val bmp = DocumentFileStore.decodeOrientedSampledBitmap(file.absolutePath, MAX_RENDER_SIDE_PX)
                    if (bmp != null) {
                        try {
                            drawBitmapFitted(outPage.canvas, bmp)
                        } finally {
                            if (!bmp.isRecycled) bmp.recycle()
                        }
                    }
                    drawPageFooter(outPage.canvas, currentPageNum)
                    pdf.finishPage(outPage)
                }
            }

            // PINNED NOTES APPENDIX
            if (pinnedNotes.isNotEmpty()) {
                currentPageNum++
                var notePage = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create())
                var y = drawWrapped(notePage.canvas, "PINNED CASE NOTES", MARGIN.toFloat(), MARGIN.toFloat() + 8f, CONTENT_WIDTH, titlePaint) + 18f
                for ((nIdx, note) in pinnedNotes.withIndex()) {
                    val noteText = "${nIdx + 1}. ${note.text.trim()}"
                    val layout = StaticLayout.Builder.obtain(noteText, 0, noteText.length, subPaint, CONTENT_WIDTH)
                        .setLineSpacing(2f, 1.15f)
                        .build()
                    if (y + layout.height > PAGE_HEIGHT - 60) {
                        drawPageFooter(notePage.canvas, currentPageNum)
                        pdf.finishPage(notePage)
                        currentPageNum++
                        notePage = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create())
                        y = MARGIN.toFloat() + 8f
                    }
                    notePage.canvas.save()
                    notePage.canvas.translate(MARGIN.toFloat(), y)
                    layout.draw(notePage.canvas)
                    notePage.canvas.restore()
                    y += layout.height + 14f
                }
                drawPageFooter(notePage.canvas, currentPageNum)
                pdf.finishPage(notePage)
            }

            FileOutputStream(outFile).use { pdf.writeTo(it) }
        } catch (t: Throwable) {
            outFile.delete()
            throw t
        } finally {
            pdf.close()
        }
        outFile
    }

    private fun countPdfPages(file: File): Int {
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            }
        }.getOrDefault(0)
    }

    private fun renderPdfPage(renderer: PdfRenderer, index: Int): Bitmap {
        return renderer.openPage(index).use { page ->
            val scale = (MAX_RENDER_SIDE_PX.toFloat() / max(page.width, page.height).coerceAtLeast(1)).coerceIn(0.01f, 2f)
            val w = (page.width * scale).toInt().coerceAtLeast(1)
            val h = (page.height * scale).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            Canvas(bmp).drawColor(Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
            bmp
        }
    }

    private fun drawBitmapFitted(canvas: Canvas, bmp: Bitmap) {
        val availW = (PAGE_WIDTH - 48).toFloat()
        val availH = (PAGE_HEIGHT - 68).toFloat()
        val ratio = min(availW / bmp.width.coerceAtLeast(1), availH / bmp.height.coerceAtLeast(1))
        val drawW = bmp.width * ratio
        val drawH = bmp.height * ratio
        val left = (PAGE_WIDTH - drawW) / 2f
        val top = 24f + (availH - drawH) / 2f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    fun sharePaperbook(context: Context, pdfFile: File, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Paperbook - $title")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share Court Paperbook")) }
    }
}
