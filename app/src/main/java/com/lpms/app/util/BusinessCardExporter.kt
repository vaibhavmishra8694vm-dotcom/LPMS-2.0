package com.lpms.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.data.BusinessCardTemplate
import java.io.File
import java.io.FileOutputStream

object BusinessCardExporter {

    /**
     * Copies a Photo Picker URI into app-internal storage (resized cleanly to <= 512px)
     * so it persists across restarts without requiring storage permissions.
     */
    fun copyPhotoToInternalStorage(context: Context, sourceUri: Uri): String? {
        return runCatching {
            val input = context.contentResolver.openInputStream(sourceUri) ?: return null
            val decoded = input.use { BitmapFactory.decodeStream(it) } ?: return null
            val scaled = scaleDownSquareFriendly(decoded, maxDim = 512)

            // Clean up any older advocate photos
            context.filesDir.listFiles { file ->
                file.name.startsWith("advocate_photo_") && file.name.endsWith(".jpg")
            }?.forEach { it.delete() }

            val targetFile = File(context.filesDir, "advocate_photo_${System.currentTimeMillis()}.jpg")
            FileOutputStream(targetFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            if (scaled != decoded) scaled.recycle()
            decoded.recycle()
            targetFile.absolutePath
        }.getOrNull()
    }

    fun loadProfileBitmap(photoPath: String?): Bitmap? {
        if (photoPath.isNullOrBlank()) return null
        val file = File(photoPath)
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    private fun scaleDownSquareFriendly(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    /**
     * Renders both Front & Back faces (3.5 : 2 ratio) into a crisp PNG and opens Android Share Sheet.
     */
    fun shareBusinessCardPng(context: Context, profile: AdvocateProfileEntity) {
        runCatching {
            val cardW = 1050
            val cardH = 600 // Exact 3.5 : 2 ratio
            val pad = 48
            val gap = 36
            val totalW = cardW + pad * 2
            val totalH = pad + cardH + gap + cardH + pad

            val bitmap = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.parseColor("#F4F6FA"))

            val photoBitmap = loadProfileBitmap(profile.photoPath)
            val qrMatrix = QrCodeGenerator.encode(QrCodeGenerator.buildVCard(profile))

            // Draw Front card
            canvas.save()
            canvas.translate(pad.toFloat(), pad.toFloat())
            drawCardFront(canvas, cardW.toFloat(), cardH.toFloat(), profile, photoBitmap)
            canvas.restore()

            // Draw Back card
            canvas.save()
            canvas.translate(pad.toFloat(), (pad + cardH + gap).toFloat())
            drawCardBack(canvas, cardW.toFloat(), cardH.toFloat(), profile, qrMatrix)
            canvas.restore()

            photoBitmap?.recycle()

            val cacheDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val outFile = File(cacheDir, "lpms_business_card.png")
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile,
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, profile.formattedAdvocateName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Business Card"))
        }
    }

    private data class ExportPalette(
        val frontBg: Int,
        val frontText: Int,
        val frontMuted: Int,
        val accent: Int,
        val backBg: Int,
        val backText: Int,
        val backMuted: Int,
        val borderColor: Int,
    )

    private fun paletteFor(template: BusinessCardTemplate): ExportPalette {
        return when (template) {
            BusinessCardTemplate.CLASSIC_NAVY -> ExportPalette(
                frontBg = Color.parseColor("#1A3A6B"),
                frontText = Color.WHITE,
                frontMuted = Color.parseColor("#D5E1F2"),
                accent = Color.parseColor("#D4AF5A"),
                backBg = Color.WHITE,
                backText = Color.parseColor("#141B29"),
                backMuted = Color.parseColor("#4B5563"),
                borderColor = Color.parseColor("#1A3A6B"),
            )
            BusinessCardTemplate.IVORY_GOLD -> ExportPalette(
                frontBg = Color.parseColor("#FAF6EC"),
                frontText = Color.parseColor("#1A3A6B"),
                frontMuted = Color.parseColor("#544A39"),
                accent = Color.parseColor("#B8934A"),
                backBg = Color.parseColor("#FAF6EC"),
                backText = Color.parseColor("#1A3A6B"),
                backMuted = Color.parseColor("#544A39"),
                borderColor = Color.parseColor("#B8934A"),
            )
            BusinessCardTemplate.CHAMBERS_CHARCOAL -> ExportPalette(
                frontBg = Color.parseColor("#1B2230"),
                frontText = Color.WHITE,
                frontMuted = Color.parseColor("#C7D0DF"),
                accent = Color.parseColor("#D4AF5A"),
                backBg = Color.parseColor("#1B2230"),
                backText = Color.WHITE,
                backMuted = Color.parseColor("#C7D0DF"),
                borderColor = Color.parseColor("#D4AF5A"),
            )
            BusinessCardTemplate.MINIMAL_WHITE -> ExportPalette(
                frontBg = Color.WHITE,
                frontText = Color.parseColor("#141B29"),
                frontMuted = Color.parseColor("#526075"),
                accent = Color.parseColor("#1A3A6B"),
                backBg = Color.WHITE,
                backText = Color.parseColor("#141B29"),
                backMuted = Color.parseColor("#526075"),
                borderColor = Color.parseColor("#D5DFEC"),
            )
        }
    }

    private fun drawCardFront(
        canvas: Canvas,
        w: Float,
        h: Float,
        profile: AdvocateProfileEntity,
        photo: Bitmap?,
    ) {
        val p = paletteFor(profile.template)
        val rect = RectF(0f, 0f, w, h)
        val radius = 32f

        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.frontBg }
        canvas.drawRect(rect, bgPaint)

        // Left accent strip for Minimal White, or refined gold/accent trim for others
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.accent }
        if (profile.template == BusinessCardTemplate.MINIMAL_WHITE) {
            canvas.drawRect(0f, 0f, 22f, h, accentPaint)
        } else {
            canvas.drawRect(0f, h - 14f, w, h, accentPaint)
            if (profile.template == BusinessCardTemplate.IVORY_GOLD) {
                val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = p.accent
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                }
                canvas.drawRoundRect(RectF(22f, 22f, w - 22f, h - 28f), 18f, 18f, framePaint)
            }
        }

        // Photo avatar circle on the left
        val cx = 170f
        val cy = h / 2f
        val avatarRadius = 96f
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.accent
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawCircle(cx, cy, avatarRadius + 4f, ringPaint)

        val avatarClip = Path().apply { addCircle(cx, cy, avatarRadius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(avatarClip)
        if (photo != null) {
            val srcSize = minOf(photo.width, photo.height)
            val srcLeft = (photo.width - srcSize) / 2
            val srcTop = (photo.height - srcSize) / 2
            val srcRect = Rect(srcLeft, srcTop, srcLeft + srcSize, srcTop + srcSize)
            val dstRect = RectF(cx - avatarRadius, cy - avatarRadius, cx + avatarRadius, cy + avatarRadius)
            canvas.drawBitmap(photo, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            val circleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.accent
                alpha = 46
            }
            canvas.drawCircle(cx, cy, avatarRadius, circleFill)
            val initialsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.frontText
                textSize = 72f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val initial = profile.fullName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
            val baseline = cy - (initialsPaint.descent() + initialsPaint.ascent()) / 2f
            canvas.drawText(initial, cx, baseline, initialsPaint)
        }
        canvas.restore()

        // Text details on right
        val textX = 320f
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.frontText
            textSize = 54f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText(profile.formattedAdvocateName.ifBlank { "Advocate" }, textX, 235f, namePaint)

        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.accent
            strokeWidth = 4f
        }
        canvas.drawLine(textX, 262f, textX + 140f, 262f, rulePaint)

        val desigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.frontMuted
            textSize = 32f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        if (profile.designation.isNotBlank()) {
            canvas.drawText(profile.designation, textX, 322f, desigPaint)
        }

        if (profile.barCouncilNo.isNotBlank()) {
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.accent
                textSize = 26f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("Bar Council No. ${profile.barCouncilNo}", textX, 395f, barPaint)
        }

        // Subtle LPMS chamber mark top right
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.frontMuted
            alpha = 140
            textSize = 22f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("LPMS", w - 48f, 64f, brandPaint)

        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.borderColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)
    }

    private fun drawCardBack(
        canvas: Canvas,
        w: Float,
        h: Float,
        profile: AdvocateProfileEntity,
        qrMatrix: QrMatrix,
    ) {
        val p = paletteFor(profile.template)
        val rect = RectF(0f, 0f, w, h)
        val radius = 32f

        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.backBg }
        canvas.drawRect(rect, bgPaint)

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.accent }
        canvas.drawRect(0f, 0f, w, 14f, accentPaint)

        val leftX = 64f
        var y = 130f

        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.backText
            textSize = 36f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText(profile.formattedAdvocateName.ifBlank { "Advocate" }, leftX, y, headingPaint)
        y += 66f

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.backMuted
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.backText
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        if (profile.mobile.isNotBlank()) {
            canvas.drawText("MOBILE", leftX, y, labelPaint)
            y += 34f
            canvas.drawText(profile.mobile, leftX, y, valuePaint)
            y += 56f
        }

        if (profile.email.isNotBlank()) {
            canvas.drawText("EMAIL", leftX, y, labelPaint)
            y += 34f
            canvas.drawText(profile.email, leftX, y, valuePaint)
            y += 56f
        }

        if (profile.officeAddress.isNotBlank()) {
            canvas.drawText("CHAMBER / OFFICE", leftX, y, labelPaint)
            y += 34f
            val maxLineWidth = w - 410f
            val words = profile.officeAddress.replace("\n", " ").split(Regex("\\s+"))
            var line = ""
            var linesDrawn = 0
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (valuePaint.measureText(candidate) > maxLineWidth && line.isNotEmpty()) {
                    canvas.drawText(line, leftX, y, valuePaint)
                    y += 36f
                    linesDrawn++
                    if (linesDrawn >= 3) break
                    line = word
                } else {
                    line = candidate
                }
            }
            if (line.isNotEmpty() && linesDrawn < 3) {
                canvas.drawText(line, leftX, y, valuePaint)
            }
        }

        // QR Code box on the right
        val qrBoxSize = 280f
        val qrLeft = w - qrBoxSize - 64f
        val qrTop = (h - qrBoxSize) / 2f - 10f
        val qrBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(
            RectF(qrLeft - 14f, qrTop - 14f, qrLeft + qrBoxSize + 14f, qrTop + qrBoxSize + 14f),
            18f,
            18f,
            qrBgPaint,
        )

        val moduleSize = qrBoxSize / qrMatrix.size.toFloat()
        val modulePaint = Paint().apply { color = Color.parseColor("#141B29") }
        for (r in 0 until qrMatrix.size) {
            for (c in 0 until qrMatrix.size) {
                if (qrMatrix.get(r, c)) {
                    val left = qrLeft + c * moduleSize
                    val top = qrTop + r * moduleSize
                    canvas.drawRect(left, top, left + moduleSize + 0.5f, top + moduleSize + 0.5f, modulePaint)
                }
            }
        }

        val scanCaption = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.backMuted
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Scan to save contact", qrLeft + qrBoxSize / 2f, qrTop + qrBoxSize + 44f, scanCaption)

        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.borderColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)
    }
}
