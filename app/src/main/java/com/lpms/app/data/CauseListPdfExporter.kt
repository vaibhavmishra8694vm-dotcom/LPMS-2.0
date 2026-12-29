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
import org.json.JSONArray
import org.json.JSONObject

/**
 * Generates a court-wise grouped Daily Cause List PDF (Devanagari-safe via StaticLayout)
 * using our Rust `court_slips::group_cause_list_json` engine, plus share text for WhatsApp/clerks.
 */
object CauseListPdfExporter {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 40f
    private const val CONTENT_W = (PAGE_W - 80)

    data class CauseListGroup(val court: String, val items: List<CauseListItem>)
    data class CauseListItem(val caseNumber: String, val parties: String, val stage: String, val nextDate: String)
    data class CauseListData(
        val dateDisplay: String,
        val totalCases: Int,
        val shareText: String,
        val groups: List<CauseListGroup>,
    )

    fun buildCauseListData(dateIso: String, entries: List<HearingWithCase>): CauseListData {
        val dateDisplay = DiaryDate.formatFullDate(dateIso)
        val tsv = buildString {
            entries.forEach { hwc ->
                val c = hwc.caseEntity
                append(c.caseNumber.replace('\t', ' ').replace('\n', ' ')).append('\t')
                append(c.court.replace('\t', ' ').replace('\n', ' ')).append('\t')
                append(c.displayParties.replace('\t', ' ').replace('\n', ' ')).append('\t')
                append(hwc.hearing.purpose.replace('\t', ' ').replace('\n', ' ')).append('\t')
                append(hwc.hearing.nextDate?.let { DiaryDate.formatTableDate(it) }.orEmpty()).append('\n')
            }
        }
        val rustJson = LpmsRustCore.groupCauseListJsonOrNull(dateDisplay, tsv)
        if (!rustJson.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(rustJson)
                val gArr = obj.optJSONArray("groups") ?: JSONArray()
                val groups = List(gArr.length()) { gi ->
                    val gObj = gArr.getJSONObject(gi)
                    val iArr = gObj.optJSONArray("items") ?: JSONArray()
                    val items = List(iArr.length()) { ii ->
                        val io = iArr.getJSONObject(ii)
                        CauseListItem(
                            caseNumber = io.optString("caseNumber"),
                            parties = io.optString("parties"),
                            stage = io.optString("stage"),
                            nextDate = io.optString("nextDate"),
                        )
                    }
                    CauseListGroup(gObj.optString("court"), items)
                }
                return CauseListData(
                    dateDisplay = obj.optString("date", dateDisplay),
                    totalCases = obj.optInt("totalCases", entries.size),
                    shareText = obj.optString("shareText"),
                    groups = groups,
                )
            }
        }

        // Kotlin fallback when native lib is unavailable
        val grouped = entries.groupBy { it.caseEntity.court.ifBlank { "Other / Unspecified Court" } }
            .toSortedMap()
        val groups = grouped.map { (court, list) ->
            CauseListGroup(
                court = court,
                items = list.map { hwc ->
                    CauseListItem(
                        caseNumber = hwc.caseEntity.caseNumber.ifBlank { "Untitled" },
                        parties = hwc.caseEntity.displayParties,
                        stage = hwc.hearing.purpose.ifBlank { "Scheduled" },
                        nextDate = hwc.hearing.nextDate?.let { DiaryDate.formatTableDate(it) }.orEmpty(),
                    )
                },
            )
        }
        val text = buildString {
            appendLine("CAUSE LIST — $dateDisplay (${entries.size} cases)")
            groups.forEach { g ->
                appendLine("\n[${g.court}] (${g.items.size})")
                g.items.forEachIndexed { idx, it ->
                    val nx = if (it.nextDate.isNotBlank()) " -> ${it.nextDate}" else ""
                    appendLine("${idx + 1}. ${it.caseNumber} — ${it.parties} (${it.stage})$nx")
                }
            }
        }.trim()
        return CauseListData(dateDisplay, entries.size, text, groups)
    }

    suspend fun exportCauseListPdf(
        context: Context,
        dateIso: String,
        entries: List<HearingWithCase>,
        profile: AdvocateProfileEntity?,
    ): File = withContext(Dispatchers.IO) {
        val data = buildCauseListData(dateIso, entries)
        val outDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val outFile = File(outDir, "LPMS_Cause_List_${dateIso}.pdf")
        val pdf = PdfDocument()
        try {
            val navy = Color.parseColor("#1A3A6B")
            val bgSoft = Color.parseColor("#F4F6FB")
            val border = Color.parseColor("#CBD5E1")
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy }
            val softPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgSoft }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = border
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            val titleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 17f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#DCE6F5")
                textSize = 10f
            }
            val courtTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navy
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                textSize = 9.5f
            }
            val mutedTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#4B5563")
                textSize = 8.5f
            }

            var pageNo = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
            var canvas = page.canvas

            fun drawFooter() {
                canvas.drawLine(MARGIN, PAGE_H - 28f, PAGE_W - MARGIN, PAGE_H - 28f, borderPaint)
                val adv = profile?.formattedAdvocateName?.takeIf { it.isNotBlank() } ?: "LPMS Cause List"
                canvas.drawText(adv, MARGIN, PAGE_H - 14f, mutedTp)
                val pTxt = "Page $pageNo"
                canvas.drawText(pTxt, PAGE_W - MARGIN - mutedTp.measureText(pTxt), PAGE_H - 14f, mutedTp)
            }

            fun newPage(): Float {
                drawFooter()
                pdf.finishPage(page)
                pageNo++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
                canvas = page.canvas
                canvas.drawRect(0f, 0f, PAGE_W.toFloat(), 44f, headerPaint)
                canvas.drawText("DAILY CAUSE LIST — ${data.dateDisplay} (cont.)", MARGIN, 27f, subTp)
                return 60f
            }

            fun layout(text: String, tp: TextPaint, width: Int): StaticLayout =
                StaticLayout.Builder.obtain(text, 0, text.length, tp, width.coerceAtLeast(16))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setIncludePad(false)
                    .setLineSpacing(2f, 1.0f)
                    .build()

            canvas.drawRect(0f, 0f, PAGE_W.toFloat(), 76f, headerPaint)
            canvas.drawText("DAILY CAUSE LIST", MARGIN, 32f, titleTp)
            canvas.drawText(
                "${data.dateDisplay}  ·  ${data.totalCases} Hearing(s)  ·  ${data.groups.size} Court(s)",
                MARGIN,
                54f,
                subTp,
            )

            var y = 96f
            if (data.groups.isEmpty()) {
                canvas.drawText("No hearings scheduled for this date.", MARGIN, y + 16f, bodyTp)
            } else {
                data.groups.forEach { group ->
                    if (y > PAGE_H - 90f) y = newPage()
                    val gRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 24f)
                    canvas.drawRect(gRect, softPaint)
                    canvas.drawRect(gRect, borderPaint)
                    canvas.drawText("${group.court} (${group.items.size})", MARGIN + 8f, y + 15.5f, courtTp)
                    y += 24f

                    group.items.forEachIndexed { idx, item ->
                        val text = buildString {
                            append("${idx + 1}. ${item.caseNumber} — ${item.parties}")
                            append("\n    Stage: ${item.stage}")
                            if (item.nextDate.isNotBlank()) append("  |  Next: ${item.nextDate}")
                        }
                        val sl = layout(text, bodyTp, CONTENT_W - 16)
                        val rowH = sl.height + 12f
                        if (y + rowH > PAGE_H - 40f) y = newPage()
                        val rRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + rowH)
                        canvas.drawRect(rRect, borderPaint)
                        canvas.save()
                        canvas.translate(MARGIN + 8f, y + 6f)
                        sl.draw(canvas)
                        canvas.restore()
                        y += rowH
                    }
                    y += 14f
                }
            }
            drawFooter()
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

    fun sharePdf(context: Context, pdfFile: File, dateDisplay: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Daily Cause List - $dateDisplay")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share Cause List PDF")) }
    }

    fun shareText(context: Context, shareText: String, dateDisplay: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Cause List - $dateDisplay")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share Cause List")) }
    }
}
