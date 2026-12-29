package com.lpms.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.data.BusinessCardTemplate
import com.lpms.app.data.CardQrMode
import com.lpms.app.data.PaymentQrConfig
import java.io.File
import java.io.FileOutputStream

object BusinessCardExporter {

    /**
     * Decodes a gallery or camera URI downsampled cleanly to <= 1600px for smooth editing.
     */
    fun decodeBitmapFromUri(context: Context, sourceUri: Uri): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sampleSize = 1
            val maxEdge = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxEdge > 0 && maxEdge / sampleSize > 1600) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
    }

    /**
     * Saves an already-edited Bitmap into app-internal storage as a timestamped JPEG
     * and cleans up any older advocate photos.
     */
    fun saveEditedProfileBitmap(context: Context, bitmap: Bitmap): String? {
        return runCatching {
            val scaled = scaleDownSquareFriendly(bitmap, maxDim = 720)
            val targetFile = File(context.filesDir, "advocate_photo_${System.currentTimeMillis()}.jpg")
            try {
                FileOutputStream(targetFile).use { out ->
                    check(scaled.compress(Bitmap.CompressFormat.JPEG, 92, out)) {
                        "JPEG compression failed"
                    }
                }
            } catch (t: Throwable) {
                if (targetFile.exists()) targetFile.delete()
                throw t
            } finally {
                if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
            }

            context.filesDir.listFiles { file ->
                file.name.startsWith("advocate_photo_") &&
                    file.name.endsWith(".jpg") &&
                    file.absolutePath != targetFile.absolutePath
            }?.forEach { it.delete() }

            targetFile.absolutePath
        }.getOrNull()
    }

    /**
     * Copies a Photo Picker URI into app-internal storage (resized cleanly to <= 512px).
     */
    fun copyPhotoToInternalStorage(context: Context, sourceUri: Uri): String? {
        val decoded = decodeBitmapFromUri(context, sourceUri) ?: return null
        return try {
            saveEditedProfileBitmap(context, decoded)
        } finally {
            if (!decoded.isRecycled) decoded.recycle()
        }
    }

    fun loadProfileBitmap(photoPath: String?): Bitmap? {
        if (photoPath.isNullOrBlank()) return null
        val file = File(photoPath)
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun loadPaymentQrBitmap(qrPath: String?): Bitmap? {
        if (qrPath.isNullOrBlank()) return null
        val file = File(qrPath)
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
     * Renders a single-face 3.5 : 2 Business Card PNG and launches Android Share Sheet.
     */
    fun shareBusinessCardPng(
        context: Context,
        profile: AdvocateProfileEntity,
        paymentQr: PaymentQrConfig = PaymentQrConfig(),
    ) {
        runCatching {
            val cardW = 1260
            val cardH = 720 // Exact 3.5 : 2 ratio
            val pad = 48
            val totalW = cardW + pad * 2
            val totalH = cardH + pad * 2

            val bitmap = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.parseColor("#F4F6FA"))

            val photoBitmap = loadProfileBitmap(profile.photoPath)
            val paymentQrBitmap = if (paymentQr.isConfigured) loadPaymentQrBitmap(paymentQr.qrImagePath) else null
            val qrMatrix = QrCodeGenerator.encode(QrCodeGenerator.buildVCard(profile))

            canvas.save()
            canvas.translate(pad.toFloat(), pad.toFloat())
            drawSingleFaceCard(
                canvas = canvas,
                w = cardW.toFloat(),
                h = cardH.toFloat(),
                profile = profile,
                photo = photoBitmap,
                qrMatrix = qrMatrix,
                paymentQr = paymentQr,
                paymentQrBitmap = paymentQrBitmap,
            )
            canvas.restore()

            photoBitmap?.recycle()
            paymentQrBitmap?.recycle()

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
            context.startActivity(Intent.createChooser(shareIntent, "Share Business Card PNG"))
        }
    }

    /**
     * Renders a crisp single-face 3.5 : 2 Business Card PDF and launches Android Share Sheet.
     */
    fun shareBusinessCardPdf(
        context: Context,
        profile: AdvocateProfileEntity,
        paymentQr: PaymentQrConfig = PaymentQrConfig(),
    ) {
        runCatching {
            val cardW = 1050
            val cardH = 600
            val margin = 48
            val pageW = cardW + margin * 2
            val pageH = cardH + margin * 2

            val pdf = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val photoBitmap = loadProfileBitmap(profile.photoPath)
            val paymentQrBitmap = if (paymentQr.isConfigured) loadPaymentQrBitmap(paymentQr.qrImagePath) else null
            val qrMatrix = QrCodeGenerator.encode(QrCodeGenerator.buildVCard(profile))

            canvas.save()
            canvas.translate(margin.toFloat(), margin.toFloat())
            drawSingleFaceCard(
                canvas = canvas,
                w = cardW.toFloat(),
                h = cardH.toFloat(),
                profile = profile,
                photo = photoBitmap,
                qrMatrix = qrMatrix,
                paymentQr = paymentQr,
                paymentQrBitmap = paymentQrBitmap,
            )
            canvas.restore()

            photoBitmap?.recycle()
            paymentQrBitmap?.recycle()
            pdf.finishPage(page)

            val cacheDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val outFile = File(cacheDir, "lpms_business_card.pdf")
            FileOutputStream(outFile).use { out ->
                pdf.writeTo(out)
            }
            pdf.close()

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile,
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, profile.formattedAdvocateName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Business Card PDF"))
        }
    }

    /**
     * Renders a crisp, high-contrast standalone Payment QR card PNG and launches Android Share Sheet.
     */
    fun sharePaymentQrPng(
        context: Context,
        profile: AdvocateProfileEntity?,
        paymentQr: PaymentQrConfig,
    ) {
        if (!paymentQr.isConfigured) return
        runCatching {
            val qrBitmap = loadPaymentQrBitmap(paymentQr.qrImagePath) ?: return
            val w = 1080
            val h = 1360
            val outBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBitmap)
            canvas.drawColor(Color.parseColor("#F5F6F8"))

            val cardMargin = 64f
            val cardRect = RectF(cardMargin, cardMargin, w - cardMargin, h - cardMargin)
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawRoundRect(cardRect, 44f, 44f, cardPaint)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E3E7EE")
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            canvas.drawRoundRect(cardRect, 44f, 44f, borderPaint)

            val displayName = paymentQr.payeeName.trim()
                .ifBlank { profile?.formattedAdvocateName.orEmpty() }
                .ifBlank { "Advocate" }

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#141B29")
                textSize = 54f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#546176")
                textSize = 34f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val upiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1A3A6B")
                textSize = 38f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }

            val centerX = w / 2f
            canvas.drawText(ellipsize(displayName, titlePaint, cardRect.width() - 96f), centerX, 190f, titlePaint)
            canvas.drawText("Scan to Pay via UPI", centerX, 246f, subPaint)

            val qrSize = 720f
            val qrLeft = (w - qrSize) / 2f
            val qrTop = 300f
            val qrDst = RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize)
            val qrSrc = centerSquareRect(qrBitmap)
            canvas.drawBitmap(qrBitmap, qrSrc, qrDst, Paint(Paint.FILTER_BITMAP_FLAG))

            var footerY = qrTop + qrSize + 84f
            if (paymentQr.upiId.isNotBlank()) {
                canvas.drawText(
                    ellipsize("UPI ID: ${paymentQr.upiId}", upiPaint, cardRect.width() - 96f),
                    centerX,
                    footerY,
                    upiPaint,
                )
                footerY += 56f
            }
            canvas.drawText("Works with GPay, PhonePe, Paytm & all UPI apps", centerX, footerY, subPaint)

            qrBitmap.recycle()

            val cacheDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val outFile = File(cacheDir, "lpms_payment_qr.png")
            FileOutputStream(outFile).use { out ->
                outBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            outBitmap.recycle()

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile,
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "Payment QR - $displayName")
                if (paymentQr.upiId.isNotBlank()) {
                    putExtra(Intent.EXTRA_TEXT, "Pay $displayName via UPI: ${paymentQr.upiId}")
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Payment QR"))
        }
    }

    private fun centerSquareRect(bitmap: Bitmap): Rect {
        val side = minOf(bitmap.width, bitmap.height)
        val left = (bitmap.width - side) / 2
        val top = (bitmap.height - side) / 2
        return Rect(left, top, left + side, top + side)
    }

    private data class ExportPalette(
        val bgStart: Int,
        val bgEnd: Int,
        val textPrimary: Int,
        val textMuted: Int,
        val accent: Int,
        val serifBody: Boolean = false,
    )

    private fun paletteFor(template: BusinessCardTemplate): ExportPalette {
        return when (template) {
            BusinessCardTemplate.CLASSIC_NAVY -> ExportPalette(
                bgStart = Color.parseColor("#1A3A6B"),
                bgEnd = Color.parseColor("#0F2547"),
                textPrimary = Color.WHITE,
                textMuted = Color.parseColor("#D2E0F5"),
                accent = Color.parseColor("#D8B35C"),
            )
            BusinessCardTemplate.IVORY_GOLD -> ExportPalette(
                bgStart = Color.parseColor("#FAF6EC"),
                bgEnd = Color.parseColor("#F3EAD7"),
                textPrimary = Color.parseColor("#1A3A6B"),
                textMuted = Color.parseColor("#5A4E3B"),
                accent = Color.parseColor("#B89143"),
                serifBody = true,
            )
            BusinessCardTemplate.CHAMBERS_CHARCOAL -> ExportPalette(
                bgStart = Color.parseColor("#1E2430"),
                bgEnd = Color.parseColor("#11151D"),
                textPrimary = Color.WHITE,
                textMuted = Color.parseColor("#C4CDDC"),
                accent = Color.parseColor("#D6B25E"),
            )
            BusinessCardTemplate.MINIMAL_WHITE -> ExportPalette(
                bgStart = Color.WHITE,
                bgEnd = Color.parseColor("#F6F8FB"),
                textPrimary = Color.parseColor("#141B29"),
                textMuted = Color.parseColor("#546176"),
                accent = Color.parseColor("#1A3A6B"),
            )
            BusinessCardTemplate.EMERALD_GOLD -> ExportPalette(
                bgStart = Color.parseColor("#0B3B2E"),
                bgEnd = Color.parseColor("#155846"),
                textPrimary = Color.parseColor("#FDFBF5"),
                textMuted = Color.parseColor("#C5E3D8"),
                accent = Color.parseColor("#E0BA63"),
            )
            BusinessCardTemplate.ROYAL_PURPLE -> ExportPalette(
                bgStart = Color.parseColor("#2C184A"),
                bgEnd = Color.parseColor("#4D297D"),
                textPrimary = Color.WHITE,
                textMuted = Color.parseColor("#DDCFF2"),
                accent = Color.parseColor("#E9C46A"),
            )
            BusinessCardTemplate.CHARCOAL_MINIMAL -> ExportPalette(
                bgStart = Color.parseColor("#1A1C20"),
                bgEnd = Color.parseColor("#131417"),
                textPrimary = Color.parseColor("#F4F6F9"),
                textMuted = Color.parseColor("#A2AAB8"),
                accent = Color.parseColor("#C4CCD9"),
            )
            BusinessCardTemplate.SUNSET_GRADIENT -> ExportPalette(
                bgStart = Color.parseColor("#B63747"),
                bgEnd = Color.parseColor("#E88D4F"),
                textPrimary = Color.WHITE,
                textMuted = Color.parseColor("#FFE7DB"),
                accent = Color.parseColor("#FFE1A8"),
            )
            BusinessCardTemplate.OCEAN_TEAL -> ExportPalette(
                bgStart = Color.parseColor("#0A4A57"),
                bgEnd = Color.parseColor("#157D8C"),
                textPrimary = Color.WHITE,
                textMuted = Color.parseColor("#C8EFF4"),
                accent = Color.parseColor("#83EBE4"),
            )
            BusinessCardTemplate.CLASSIC_CREAM_SERIF -> ExportPalette(
                bgStart = Color.parseColor("#F8F2E4"),
                bgEnd = Color.parseColor("#EFE5D0"),
                textPrimary = Color.parseColor("#2D1E19"),
                textMuted = Color.parseColor("#6B5348"),
                accent = Color.parseColor("#7D2E32"),
                serifBody = true,
            )
            BusinessCardTemplate.BOLD_BLACK_WHITE -> ExportPalette(
                bgStart = Color.parseColor("#0E0E10"),
                bgEnd = Color.parseColor("#18181B"),
                textPrimary = Color.WHITE,
                textMuted = Color.parseColor("#B8BCC6"),
                accent = Color.WHITE,
            )
            BusinessCardTemplate.ROSE_GOLD -> ExportPalette(
                bgStart = Color.parseColor("#2E1E24"),
                bgEnd = Color.parseColor("#4C3039"),
                textPrimary = Color.parseColor("#FFF7F5"),
                textMuted = Color.parseColor("#E8CDD1"),
                accent = Color.parseColor("#EBB0A6"),
            )
        }
    }

    private fun drawSingleFaceCard(
        canvas: Canvas,
        w: Float,
        h: Float,
        profile: AdvocateProfileEntity,
        photo: Bitmap?,
        qrMatrix: QrMatrix,
        paymentQr: PaymentQrConfig = PaymentQrConfig(),
        paymentQrBitmap: Bitmap? = null,
    ) {
        val effectiveQrMode = if (paymentQr.isConfigured && paymentQrBitmap != null) {
            paymentQr.cardQrMode
        } else {
            CardQrMode.CONTACT
        }
        val showUpiLine = effectiveQrMode != CardQrMode.CONTACT &&
            paymentQr.showUpiIdOnCard &&
            paymentQr.upiId.isNotBlank()

        val p = paletteFor(profile.template)
        val rect = RectF(0f, 0f, w, h)
        val radius = h * 0.06f

        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)

        // Base gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w, h, p.bgStart, p.bgEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(rect, bgPaint)

        // Template-specific Canvas artwork
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.accent }
        when (profile.template) {
            BusinessCardTemplate.MINIMAL_WHITE -> {
                canvas.drawRect(0f, 0f, w * 0.018f, h, accentPaint)
            }
            BusinessCardTemplate.IVORY_GOLD -> {
                val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = p.accent
                    alpha = 140
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                }
                canvas.drawRoundRect(RectF(22f, 22f, w - 22f, h - 22f), 22f, 22f, frame)
                canvas.drawRect(0f, h - 10f, w, h, accentPaint)
            }
            BusinessCardTemplate.CHAMBERS_CHARCOAL -> {
                canvas.drawRect(0f, 0f, w, 12f, accentPaint)
            }
            BusinessCardTemplate.EMERALD_GOLD -> {
                val diag = Path().apply {
                    moveTo(w * 0.68f, 0f)
                    lineTo(w * 0.74f, 0f)
                    lineTo(w * 0.56f, h)
                    lineTo(w * 0.50f, h)
                    close()
                }
                canvas.drawPath(diag, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.accent; alpha = 36 })
                canvas.drawRect(0f, h - 12f, w, h, accentPaint)
            }
            BusinessCardTemplate.BOLD_BLACK_WHITE -> {
                canvas.drawRect(0f, 0f, w * 0.016f, h, accentPaint)
            }
            BusinessCardTemplate.CLASSIC_CREAM_SERIF -> {
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = p.accent
                    strokeWidth = 4f
                }
                val pad = 26f
                val arm = 48f
                canvas.drawLine(pad, pad, pad + arm, pad, stroke)
                canvas.drawLine(pad, pad, pad, pad + arm, stroke)
                canvas.drawLine(w - pad, pad, w - pad - arm, pad, stroke)
                canvas.drawLine(w - pad, pad, w - pad, pad + arm, stroke)
                canvas.drawLine(pad, h - pad, pad + arm, h - pad, stroke)
                canvas.drawLine(pad, h - pad, pad, h - pad - arm, stroke)
                canvas.drawLine(w - pad, h - pad, w - pad - arm, h - pad, stroke)
                canvas.drawLine(w - pad, h - pad, w - pad, h - pad - arm, stroke)
            }
            else -> {
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.accent; alpha = 28 }
                canvas.drawCircle(w * 0.90f, h * 0.14f, h * 0.62f, glow)
                canvas.drawRect(0f, h - 12f, w, h, accentPaint)
            }
        }

        val leftPad = if (profile.template == BusinessCardTemplate.MINIMAL_WHITE) w * 0.06f else w * 0.05f
        val bodyFamily = if (p.serifBody) Typeface.SERIF else Typeface.SANS_SERIF

        // Avatar circle top-left
        val avatarRadius = h * 0.135f
        val cx = leftPad + avatarRadius
        val cy = h * 0.24f
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.accent
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        canvas.drawCircle(cx, cy, avatarRadius + 3f, ringPaint)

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
                alpha = 52
            }
            canvas.drawCircle(cx, cy, avatarRadius, circleFill)
            val initPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.textPrimary
                textSize = avatarRadius * 0.9f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val initial = profile.fullName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
            val baseline = cy - (initPaint.descent() + initPaint.ascent()) / 2f
            canvas.drawText(initial, cx, baseline, initPaint)
        }
        canvas.restore()

        // Name, Designation, Bar Council next to avatar
        val titleX = cx + avatarRadius + w * 0.028f
        val leftColumnLimit = if (effectiveQrMode == CardQrMode.BOTH) w * 0.56f else w * 0.68f
        val maxIdentityW = (leftColumnLimit - titleX).coerceAtLeast(w * 0.22f)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textPrimary
            textSize = h * 0.072f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val nameText = ellipsize(profile.formattedAdvocateName.ifBlank { "Advocate" }, namePaint, maxIdentityW)
        canvas.drawText(nameText, titleX, cy - avatarRadius * 0.18f, namePaint)

        if (profile.designation.isNotBlank()) {
            val desigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.textMuted
                textSize = h * 0.044f
                typeface = Typeface.create(bodyFamily, Typeface.NORMAL)
            }
            canvas.drawText(ellipsize(profile.designation, desigPaint, maxIdentityW), titleX, cy + avatarRadius * 0.36f, desigPaint)
        }

        if (profile.barCouncilNo.isNotBlank()) {
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.accent
                textSize = h * 0.038f
                typeface = Typeface.create(bodyFamily, Typeface.BOLD)
            }
            canvas.drawText(
                ellipsize("Bar No. ${profile.barCouncilNo}", barPaint, maxIdentityW),
                titleX,
                cy + avatarRadius * 0.85f,
                barPaint,
            )
        }

        // Accent rule separating identity and contact block
        val ruleY = h * 0.45f
        canvas.drawRect(leftPad, ruleY, leftPad + w * 0.13f, ruleY + 4f, accentPaint)

        // Contact details block (lower-left)
        val contactMaxW = if (effectiveQrMode == CardQrMode.BOTH) w * 0.50f else w * 0.62f
        val compactLines = showUpiLine &&
            profile.fullMobile.isNotBlank() &&
            profile.email.isNotBlank() &&
            profile.website.isNotBlank() &&
            profile.officeAddress.isNotBlank()

        val contactPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textPrimary
            textSize = h * if (compactLines) 0.037f else 0.042f
            typeface = Typeface.create(bodyFamily, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textMuted
            textSize = h * if (compactLines) 0.035f else 0.039f
            typeface = Typeface.create(bodyFamily, Typeface.NORMAL)
        }
        val upiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.accent
            textSize = h * if (compactLines) 0.036f else 0.039f
            typeface = Typeface.create(bodyFamily, Typeface.BOLD)
        }

        var y = ruleY + h * if (compactLines) 0.070f else 0.085f
        val lineStep = h * if (compactLines) 0.062f else 0.072f

        if (profile.fullMobile.isNotBlank()) {
            canvas.drawText(ellipsize("Tel: ${profile.fullMobile}", contactPaint, contactMaxW), leftPad, y, contactPaint)
            y += lineStep
        }
        if (profile.email.isNotBlank()) {
            canvas.drawText(ellipsize("Email: ${profile.email}", contactPaint, contactMaxW), leftPad, y, contactPaint)
            y += lineStep
        }
        if (profile.website.isNotBlank()) {
            canvas.drawText(ellipsize("Web: ${profile.website}", mutedPaint, contactMaxW), leftPad, y, mutedPaint)
            y += lineStep
        }
        if (profile.officeAddress.isNotBlank()) {
            val addr = profile.officeAddress.replace("\n", ", ")
            val maxAddrLines = if (showUpiLine) 1 else 2
            val words = addr.split(Regex("\\s+"))
            var line = ""
            var linesDrawn = 0
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (mutedPaint.measureText(candidate) > contactMaxW && line.isNotEmpty()) {
                    canvas.drawText(ellipsize(line, mutedPaint, contactMaxW), leftPad, y, mutedPaint)
                    y += lineStep * 0.88f
                    linesDrawn++
                    if (linesDrawn >= maxAddrLines) {
                        line = ""
                        break
                    }
                    line = word
                } else {
                    line = candidate
                }
            }
            if (line.isNotEmpty() && linesDrawn < maxAddrLines) {
                canvas.drawText(ellipsize(line, mutedPaint, contactMaxW), leftPad, y, mutedPaint)
                y += lineStep * 0.94f
            }
        }
        if (showUpiLine) {
            canvas.drawText(ellipsize("UPI: ${paymentQr.upiId}", upiPaint, contactMaxW), leftPad, y, upiPaint)
        }

        // Right side: LPMS label + QR code tile(s)
        val qrBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.accent
            textSize = h * 0.036f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val scanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.textMuted
            textSize = h * 0.030f
            typeface = Typeface.create(bodyFamily, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        if (effectiveQrMode == CardQrMode.BOTH && paymentQrBitmap != null) {
            val tileSize = h * 0.27f
            val tilePad = h * 0.018f
            val gap = w * 0.022f
            val totalBlockW = (tileSize + tilePad * 2) * 2 + gap
            val blockLeft = w - leftPad - totalBlockW
            val qrTop = (h - tileSize) * 0.56f

            canvas.drawText("LPMS", blockLeft + totalBlockW / 2f, qrTop - h * 0.09f, brandPaint)

            // Left tile: Contact QR
            val leftQrX = blockLeft + tilePad
            canvas.drawRoundRect(
                RectF(leftQrX - tilePad, qrTop - tilePad, leftQrX + tileSize + tilePad, qrTop + tileSize + tilePad),
                h * 0.025f,
                h * 0.025f,
                qrBgPaint,
            )
            drawQrMatrix(canvas, qrMatrix, leftQrX, qrTop, tileSize)
            canvas.drawText("Contact", leftQrX + tileSize / 2f, qrTop + tileSize + tilePad + h * 0.055f, scanPaint)

            // Right tile: Payment QR
            val rightQrX = leftQrX + tileSize + tilePad * 2 + gap
            canvas.drawRoundRect(
                RectF(rightQrX - tilePad, qrTop - tilePad, rightQrX + tileSize + tilePad, qrTop + tileSize + tilePad),
                h * 0.025f,
                h * 0.025f,
                qrBgPaint,
            )
            canvas.drawBitmap(
                paymentQrBitmap,
                centerSquareRect(paymentQrBitmap),
                RectF(rightQrX, qrTop, rightQrX + tileSize, qrTop + tileSize),
                Paint(Paint.FILTER_BITMAP_FLAG),
            )
            canvas.drawText("Pay UPI", rightQrX + tileSize / 2f, qrTop + tileSize + tilePad + h * 0.055f, scanPaint)
        } else {
            val qrSize = h * 0.38f
            val qrLeft = w - leftPad - qrSize
            val qrTop = (h - qrSize) * 0.54f
            val qrPad = h * 0.025f

            canvas.drawText("LPMS", qrLeft + qrSize / 2f, qrTop - h * 0.07f, brandPaint)

            canvas.drawRoundRect(
                RectF(qrLeft - qrPad, qrTop - qrPad, qrLeft + qrSize + qrPad, qrTop + qrSize + qrPad),
                h * 0.03f,
                h * 0.03f,
                qrBgPaint,
            )

            if (effectiveQrMode == CardQrMode.PAYMENT && paymentQrBitmap != null) {
                canvas.drawBitmap(
                    paymentQrBitmap,
                    centerSquareRect(paymentQrBitmap),
                    RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize),
                    Paint(Paint.FILTER_BITMAP_FLAG),
                )
                canvas.drawText("Scan to Pay", qrLeft + qrSize / 2f, qrTop + qrSize + qrPad + h * 0.055f, scanPaint)
            } else {
                drawQrMatrix(canvas, qrMatrix, qrLeft, qrTop, qrSize)
                canvas.drawText("Scan to save", qrLeft + qrSize / 2f, qrTop + qrSize + qrPad + h * 0.055f, scanPaint)
            }
        }

        canvas.restore()
    }

    private fun drawQrMatrix(
        canvas: Canvas,
        qrMatrix: QrMatrix,
        qrLeft: Float,
        qrTop: Float,
        qrSize: Float,
    ) {
        val moduleSize = qrSize / qrMatrix.size.toFloat()
        val modulePaint = Paint().apply { color = Color.parseColor("#141B29") }
        for (r in 0 until qrMatrix.size) {
            for (c in 0 until qrMatrix.size) {
                if (qrMatrix.get(r, c)) {
                    val ml = qrLeft + c * moduleSize
                    val mt = qrTop + r * moduleSize
                    canvas.drawRect(ml, mt, ml + moduleSize + 0.5f, mt + moduleSize + 0.5f, modulePaint)
                }
            }
        }
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}
