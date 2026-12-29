package com.lpms.app.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Exports a legal Draft to a clean A4 PDF (595 x 842 pt, 72 pt margins, serif font,
 * 1.5 line spacing, page numbers in footer, optional advocate letterhead on page 1,
 * no watermark or disclaimer). Renders Hindi (Devanagari) and English via StaticLayout.
 */
object DraftPdfExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 72f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - MARGIN * 2).toInt() // 451 pt
    private const val FOOTER_RESERVED = 28f
    private const val CONTENT_BOTTOM = PAGE_HEIGHT - MARGIN - FOOTER_RESERVED

    private sealed class DrawBlock {
        data class TextSlice(
            val layout: StaticLayout,
            val startLine: Int,
            val endLine: Int,
            val y: Float,
        ) : DrawBlock()

        data class Divider(val y: Float) : DrawBlock()
    }

    suspend fun createPdfInCache(
        context: Context,
        draft: Draft,
        profile: AdvocateProfileEntity?,
        useLetterhead: Boolean = draft.useLetterhead,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val fileName = buildSafeFileName(draft.title)
        val outFile = File(dir, fileName)
        try {
            FileOutputStream(outFile).use { out ->
                writeDraftPdf(
                    draft = draft,
                    profile = profile,
                    useLetterhead = useLetterhead,
                    outStream = out,
                )
            }
        } catch (t: Throwable) {
            outFile.delete()
            throw t
        }
        outFile
    }

    fun sharePdf(context: Context, pdfFile: File, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title.ifBlank { pdfFile.nameWithoutExtension })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share Draft PDF"))
        }
    }

    fun shareText(context: Context, draft: Draft) {
        val shareBody = buildString {
            if (draft.title.isNotBlank()) {
                append(draft.title.trim())
                if (draft.body.isNotBlank()) {
                    append("\n\n")
                }
            }
            append(draft.body)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, draft.title.ifBlank { "Draft" })
            putExtra(Intent.EXTRA_TEXT, shareBody)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share Draft"))
        }
    }

    suspend fun savePdfToDownloads(
        context: Context,
        draft: Draft,
        profile: AdvocateProfileEntity?,
        useLetterhead: Boolean = draft.useLetterhead,
    ): String = withContext(Dispatchers.IO) {
        val fileName = buildSafeFileName(draft.title)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create PDF file in Downloads.")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    writeDraftPdf(
                        draft = draft,
                        profile = profile,
                        useLetterhead = useLetterhead,
                        outStream = out,
                    )
                } ?: throw IllegalStateException("Could not open Downloads output stream.")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            }
            fileName
        } else {
            val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
            if (!targetDir.exists()) targetDir.mkdirs()
            val outFile = File(targetDir, fileName)
            try {
                FileOutputStream(outFile).use { out ->
                    writeDraftPdf(
                        draft = draft,
                        profile = profile,
                        useLetterhead = useLetterhead,
                        outStream = out,
                    )
                }
            } catch (t: Throwable) {
                outFile.delete()
                throw t
            }
            outFile.name
        }
    }

    private fun writeDraftPdf(
        draft: Draft,
        profile: AdvocateProfileEntity?,
        useLetterhead: Boolean,
        outStream: OutputStream,
    ) {
        val letterheadNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 24, 31)
            textSize = 15f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val letterheadSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(68, 74, 84)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(22, 24, 28)
            textSize = 11.5f
            typeface = Typeface.SERIF
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(95, 102, 112)
            textSize = 9f
            typeface = Typeface.SERIF
        }
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(160, 166, 174)
            strokeWidth = 0.9f
        }

        val pages = mutableListOf<MutableList<DrawBlock>>()
        var currentPage = mutableListOf<DrawBlock>()
        pages.add(currentPage)
        var cursorY = MARGIN

        fun startNewPage() {
            currentPage = mutableListOf()
            pages.add(currentPage)
            cursorY = MARGIN
        }

        fun addLayoutPaginated(layout: StaticLayout, spacingAfter: Float) {
            var lineStart = 0
            val totalLines = layout.lineCount
            while (lineStart < totalLines) {
                val firstLineTop = layout.getLineTop(lineStart).toFloat()
                val available = CONTENT_BOTTOM - cursorY
                val firstLineHeight =
                    (layout.getLineBottom(lineStart) - layout.getLineTop(lineStart)).toFloat()
                if (firstLineHeight > available && currentPage.isNotEmpty()) {
                    startNewPage()
                    continue
                }

                var lineEnd = lineStart + 1
                while (lineEnd < totalLines) {
                    val sliceHeight = layout.getLineBottom(lineEnd - 1) - firstLineTop
                    val nextLineHeight = layout.getLineBottom(lineEnd) - layout.getLineTop(lineEnd)
                    if (sliceHeight + nextLineHeight > CONTENT_BOTTOM - cursorY) {
                        break
                    }
                    lineEnd++
                }

                val sliceHeight = (layout.getLineBottom(lineEnd - 1) - firstLineTop).coerceAtLeast(0f)
                currentPage.add(
                    DrawBlock.TextSlice(
                        layout = layout,
                        startLine = lineStart,
                        endLine = lineEnd,
                        y = cursorY,
                    ),
                )
                cursorY += sliceHeight
                lineStart = lineEnd
                if (lineStart < totalLines) {
                    startNewPage()
                }
            }
            cursorY += spacingAfter
        }

        // Optional Advocate Letterhead on Page 1
        if (useLetterhead && profile != null && !profile.isEmpty) {
            val advName = profile.formattedAdvocateName.ifBlank { profile.fullName.trim() }
            if (advName.isNotBlank()) {
                val nameLayout = makeLayout(
                    text = advName,
                    paint = letterheadNamePaint,
                    alignment = Layout.Alignment.ALIGN_CENTER,
                    lineSpacingMultiplier = 1.2f,
                )
                addLayoutPaginated(nameLayout, spacingAfter = 3f)
            }

            val subLines = buildList {
                val roleAndBar = buildList {
                    if (profile.designation.isNotBlank()) add(profile.designation.trim())
                    if (profile.barCouncilNo.isNotBlank()) add("Enrolment No.: ${profile.barCouncilNo.trim()}")
                }.joinToString("  |  ")
                if (roleAndBar.isNotBlank()) add(roleAndBar)
                if (profile.officeAddress.isNotBlank()) add(profile.officeAddress.trim())
                val contact = buildList {
                    if (profile.fullMobile.isNotBlank()) add(profile.fullMobile)
                    if (profile.email.isNotBlank()) add(profile.email.trim())
                }.joinToString("  |  ")
                if (contact.isNotBlank()) add(contact)
            }
            if (subLines.isNotEmpty()) {
                val subLayout = makeLayout(
                    text = subLines.joinToString("\n"),
                    paint = letterheadSubPaint,
                    alignment = Layout.Alignment.ALIGN_CENTER,
                    lineSpacingMultiplier = 1.25f,
                )
                addLayoutPaginated(subLayout, spacingAfter = 8f)
            }

            currentPage.add(DrawBlock.Divider(cursorY))
            cursorY += 16f
        }

        // Draft Body (1.5 line spacing, serif font, clean pagination)
        val rawBody = draft.body.replace("\r\n", "\n")
        val lines = rawBody.split("\n")
        val blankLineAdvance = bodyPaint.fontSpacing * 1.15f

        for (line in lines) {
            if (line.isBlank()) {
                cursorY += blankLineAdvance
                if (cursorY > CONTENT_BOTTOM) {
                    startNewPage()
                }
            } else {
                val paraLayout = makeLayout(
                    text = line,
                    paint = bodyPaint,
                    alignment = Layout.Alignment.ALIGN_NORMAL,
                    lineSpacingMultiplier = 1.5f,
                )
                addLayoutPaginated(paraLayout, spacingAfter = 2f)
            }
        }

        // Render all pages with clean page number footer only
        val totalPages = pages.size.coerceAtLeast(1)
        val document = PdfDocument()
        try {
            pages.forEachIndexed { pageIndex, blocks ->
                val pageInfo = PdfDocument.PageInfo.Builder(
                    PAGE_WIDTH,
                    PAGE_HEIGHT,
                    pageIndex + 1,
                ).create()
                val page = document.startPage(pageInfo)
                val canvas = page.canvas

                canvas.drawColor(Color.WHITE)

                for (block in blocks) {
                    when (block) {
                        is DrawBlock.Divider -> {
                            canvas.drawLine(
                                MARGIN,
                                block.y,
                                PAGE_WIDTH - MARGIN,
                                block.y,
                                rulePaint,
                            )
                        }

                        is DrawBlock.TextSlice -> {
                            val topOffset = block.layout.getLineTop(block.startLine).toFloat()
                            val sliceHeight =
                                (block.layout.getLineBottom(block.endLine - 1) - topOffset)
                                    .coerceAtLeast(0f)
                            canvas.save()
                            canvas.translate(MARGIN, block.y)
                            canvas.clipRect(0f, 0f, CONTENT_WIDTH.toFloat(), sliceHeight + 2f)
                            canvas.translate(0f, -topOffset)
                            block.layout.draw(canvas)
                            canvas.restore()
                        }
                    }
                }

                // Centered page number in footer — no watermark or disclaimer
                val pageNumText = "Page ${pageIndex + 1} of $totalPages"
                val pageNumWidth = footerPaint.measureText(pageNumText)
                val footerY = PAGE_HEIGHT - MARGIN + 18f
                canvas.drawText(
                    pageNumText,
                    (PAGE_WIDTH - pageNumWidth) / 2f,
                    footerY,
                    footerPaint,
                )

                document.finishPage(page)
            }

            outStream.use { stream ->
                document.writeTo(stream)
                stream.flush()
            }
        } finally {
            document.close()
        }
    }

    private fun makeLayout(
        text: String,
        paint: TextPaint,
        alignment: Layout.Alignment,
        lineSpacingMultiplier: Float,
    ): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, CONTENT_WIDTH)
            .setAlignment(alignment)
            .setLineSpacing(0f, lineSpacingMultiplier)
            .setIncludePad(false)
            .build()
    }

    private fun buildSafeFileName(title: String): String {
        val safe = title
            .replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "Draft" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "${safe}_${stamp}.pdf"
    }
}
