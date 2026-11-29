package com.lpms.app.ui.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CardInkDark
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.LpmsWhite
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.data.BusinessCardTemplate
import com.lpms.app.data.CardQrMode
import com.lpms.app.data.PaymentQrConfig
import com.lpms.app.util.BusinessCardExporter
import com.lpms.app.util.QrCodeGenerator
import com.lpms.app.util.QrMatrix

internal data class BusinessCardPalette(
    val bgStart: Color,
    val bgEnd: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val useSerifBody: Boolean = false,
)

internal fun businessCardPalette(template: BusinessCardTemplate): BusinessCardPalette {
    return when (template) {
        BusinessCardTemplate.CLASSIC_NAVY -> BusinessCardPalette(
            bgStart = Color(0xFF1A3A6B),
            bgEnd = Color(0xFF0F2547),
            textPrimary = Color(0xFFFFFFFF),
            textMuted = Color(0xFFD2E0F5),
            accent = Color(0xFFD8B35C),
            accentSoft = Color(0x33D8B35C),
        )
        BusinessCardTemplate.IVORY_GOLD -> BusinessCardPalette(
            bgStart = Color(0xFFFAF6EC),
            bgEnd = Color(0xFFF3EAD7),
            textPrimary = Color(0xFF1A3A6B),
            textMuted = Color(0xFF5A4E3B),
            accent = Color(0xFFB89143),
            accentSoft = Color(0x28B89143),
            useSerifBody = true,
        )
        BusinessCardTemplate.CHAMBERS_CHARCOAL -> BusinessCardPalette(
            bgStart = Color(0xFF1E2430),
            bgEnd = Color(0xFF11151D),
            textPrimary = Color(0xFFFFFFFF),
            textMuted = Color(0xFFC4CDDC),
            accent = Color(0xFFD6B25E),
            accentSoft = Color(0x2AD6B25E),
        )
        BusinessCardTemplate.MINIMAL_WHITE -> BusinessCardPalette(
            bgStart = Color(0xFFFFFFFF),
            bgEnd = Color(0xFFF6F8FB),
            textPrimary = Color(0xFF141B29),
            textMuted = Color(0xFF546176),
            accent = Color(0xFF1A3A6B),
            accentSoft = Color(0x1C1A3A6B),
        )
        BusinessCardTemplate.EMERALD_GOLD -> BusinessCardPalette(
            bgStart = Color(0xFF0B3B2E),
            bgEnd = Color(0xFF155846),
            textPrimary = Color(0xFFFDFBF5),
            textMuted = Color(0xFFC5E3D8),
            accent = Color(0xFFE0BA63),
            accentSoft = Color(0x33E0BA63),
        )
        BusinessCardTemplate.ROYAL_PURPLE -> BusinessCardPalette(
            bgStart = Color(0xFF2C184A),
            bgEnd = Color(0xFF4D297D),
            textPrimary = Color(0xFFFFFFFF),
            textMuted = Color(0xFFDDCFF2),
            accent = Color(0xFFE9C46A),
            accentSoft = Color(0x33E9C46A),
        )
        BusinessCardTemplate.CHARCOAL_MINIMAL -> BusinessCardPalette(
            bgStart = Color(0xFF1A1C20),
            bgEnd = Color(0xFF131417),
            textPrimary = Color(0xFFF4F6F9),
            textMuted = Color(0xFFA2AAB8),
            accent = Color(0xFFC4CCD9),
            accentSoft = Color(0x24C4CCD9),
        )
        BusinessCardTemplate.SUNSET_GRADIENT -> BusinessCardPalette(
            bgStart = Color(0xFFB63747),
            bgEnd = Color(0xFFE88D4F),
            textPrimary = Color(0xFFFFFFFF),
            textMuted = Color(0xFFFFE7DB),
            accent = Color(0xFFFFE1A8),
            accentSoft = Color(0x36FFFFFF),
        )
        BusinessCardTemplate.OCEAN_TEAL -> BusinessCardPalette(
            bgStart = Color(0xFF0A4A57),
            bgEnd = Color(0xFF157D8C),
            textPrimary = Color(0xFFFFFFFF),
            textMuted = Color(0xFFC8EFF4),
            accent = Color(0xFF83EBE4),
            accentSoft = Color(0x2B83EBE4),
        )
        BusinessCardTemplate.CLASSIC_CREAM_SERIF -> BusinessCardPalette(
            bgStart = Color(0xFFF8F2E4),
            bgEnd = Color(0xFFEFE5D0),
            textPrimary = Color(0xFF2D1E19),
            textMuted = Color(0xFF6B5348),
            accent = Color(0xFF7D2E32),
            accentSoft = Color(0x227D2E32),
            useSerifBody = true,
        )
        BusinessCardTemplate.BOLD_BLACK_WHITE -> BusinessCardPalette(
            bgStart = Color(0xFF0E0E10),
            bgEnd = Color(0xFF18181B),
            textPrimary = Color(0xFFFFFFFF),
            textMuted = Color(0xFFB8BCC6),
            accent = Color(0xFFFFFFFF),
            accentSoft = Color(0x24FFFFFF),
        )
        BusinessCardTemplate.ROSE_GOLD -> BusinessCardPalette(
            bgStart = Color(0xFF2E1E24),
            bgEnd = Color(0xFF4C3039),
            textPrimary = Color(0xFFFFF7F5),
            textMuted = Color(0xFFE8CDD1),
            accent = Color(0xFFEBB0A6),
            accentSoft = Color(0x36EBB0A6),
        )
    }
}

/**
 * Single-face Digital Business Card in 3.5 : 2 aspect ratio.
 * Displays photo/monogram, name, designation, Bar Council no., mobile, email, website,
 * office address, and scannable vCard QR code on one unified face across 12 Canvas designs.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BusinessCardView(
    profile: AdvocateProfileEntity,
    modifier: Modifier = Modifier,
    template: BusinessCardTemplate = profile.template,
    paymentQr: PaymentQrConfig = PaymentQrConfig(),
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
) {
    val palette = remember(template) { businessCardPalette(template) }
    val photoImage = remember(profile.photoPath) {
        BusinessCardExporter.loadProfileBitmap(profile.photoPath)?.asImageBitmap()
    }
    val paymentQrImage = remember(paymentQr.qrImagePath, paymentQr.imageVersion) {
        if (paymentQr.isConfigured) {
            BusinessCardExporter.loadPaymentQrBitmap(paymentQr.qrImagePath)?.asImageBitmap()
        } else {
            null
        }
    }
    val effectiveQrMode = if (paymentQr.isConfigured && paymentQrImage != null) {
        paymentQr.cardQrMode
    } else {
        CardQrMode.CONTACT
    }
    val showUpiLine = effectiveQrMode != CardQrMode.CONTACT &&
        paymentQr.showUpiIdOnCard &&
        paymentQr.upiId.isNotBlank()

    val qrMatrix = remember(
        profile.fullName,
        profile.designation,
        profile.barCouncilNo,
        profile.mobile,
        profile.mobileCountryCode,
        profile.alternateMobile,
        profile.alternateMobileCountryCode,
        profile.email,
        profile.website,
        profile.officeAddress,
    ) {
        QrCodeGenerator.encode(QrCodeGenerator.buildVCard(profile))
    }

    val bodyFont = if (palette.useSerifBody) LoraFontFamily else InterFontFamily

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.bgStart),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(3.5f / 2f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (onClick != null || onLongPress != null) {
                        Modifier.combinedClickable(
                            onClick = { onClick?.invoke() },
                            onLongClick = onLongPress,
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            // Template-specific Canvas background artwork (no external assets)
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawTemplateBackground(template = template, palette = palette)
            }

            // Content layout: left info + right QR code
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (template == BusinessCardTemplate.MINIMAL_WHITE) 18.dp else 14.dp,
                        end = 14.dp,
                        top = 12.dp,
                        bottom = 12.dp,
                    ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left column: identity header + contact details
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Identity Row: Avatar + Name / Designation / Bar Council
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .border(1.5.dp, palette.accent, CircleShape)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(palette.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (photoImage != null) {
                                Image(
                                    bitmap = photoImage,
                                    contentDescription = stringResource(R.string.cd_profile_photo),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                val initial = profile.fullName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
                                Text(
                                    text = initial,
                                    fontFamily = LoraFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = palette.textPrimary,
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.formattedAdvocateName.ifBlank {
                                    stringResource(R.string.greeting_default_advocate)
                                },
                                fontFamily = LoraFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                lineHeight = 17.sp,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (profile.designation.isNotBlank()) {
                                Text(
                                    text = profile.designation,
                                    fontFamily = bodyFont,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (profile.barCouncilNo.isNotBlank()) {
                                Text(
                                    text = "Bar No. ${profile.barCouncilNo}",
                                    fontFamily = bodyFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 9.sp,
                                    lineHeight = 12.sp,
                                    color = palette.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Accent hairline divider
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(1.5.dp)
                            .background(palette.accent),
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Contact lines (Phone, Email, Website, Office Address, optional UPI ID)
                    Column(verticalArrangement = Arrangement.spacedBy(if (showUpiLine) 2.dp else 3.dp)) {
                        if (profile.fullMobile.isNotBlank()) {
                            SingleFaceContactRow(
                                icon = Icons.Rounded.Phone,
                                text = profile.fullMobile,
                                accent = palette.accent,
                                textColor = palette.textPrimary,
                                fontFamily = bodyFont,
                                maxLines = 1,
                            )
                        }
                        if (profile.email.isNotBlank()) {
                            SingleFaceContactRow(
                                icon = Icons.Rounded.Email,
                                text = profile.email,
                                accent = palette.accent,
                                textColor = palette.textPrimary,
                                fontFamily = bodyFont,
                                maxLines = 1,
                            )
                        }
                        if (profile.website.isNotBlank()) {
                            SingleFaceContactRow(
                                icon = Icons.Rounded.Language,
                                text = profile.website,
                                accent = palette.accent,
                                textColor = palette.textMuted,
                                fontFamily = bodyFont,
                                maxLines = 1,
                            )
                        }
                        if (profile.officeAddress.isNotBlank()) {
                            SingleFaceContactRow(
                                icon = Icons.Rounded.LocationOn,
                                text = profile.officeAddress.replace("\n", ", "),
                                accent = palette.accent,
                                textColor = palette.textMuted,
                                fontFamily = bodyFont,
                                maxLines = if (showUpiLine) 1 else 2,
                            )
                        }
                        if (showUpiLine) {
                            SingleFaceContactRow(
                                icon = Icons.Rounded.AccountBalanceWallet,
                                text = "UPI: ${paymentQr.upiId}",
                                accent = palette.accent,
                                textColor = palette.accent,
                                fontFamily = bodyFont,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Right column: LPMS monogram + scannable QR code(s)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(vertical = 2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontFamily = LoraFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        letterSpacing = 1.4.sp,
                        color = palette.accent.copy(alpha = 0.85f),
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    val contactQrCd = stringResource(R.string.cd_business_card_qr)
                    val payQrCd = stringResource(R.string.cd_payment_qr_image)

                    when (effectiveQrMode) {
                        CardQrMode.BOTH -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = LpmsWhite,
                                    ) {
                                        QrCodeCanvas(
                                            matrix = qrMatrix,
                                            modifier = Modifier
                                                .padding(3.dp)
                                                .size(46.dp)
                                                .semantics { contentDescription = contactQrCd },
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = stringResource(R.string.card_qr_caption_contact),
                                        fontFamily = bodyFont,
                                        fontSize = 7.sp,
                                        color = palette.textMuted.copy(alpha = 0.88f),
                                        maxLines = 1,
                                    )
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = LpmsWhite,
                                    ) {
                                        if (paymentQrImage != null) {
                                            Image(
                                                bitmap = paymentQrImage,
                                                contentDescription = payQrCd,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .padding(3.dp)
                                                    .size(46.dp),
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = stringResource(R.string.card_qr_caption_pay_upi),
                                        fontFamily = bodyFont,
                                        fontSize = 7.sp,
                                        color = palette.textMuted.copy(alpha = 0.88f),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        CardQrMode.PAYMENT -> {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = LpmsWhite,
                            ) {
                                if (paymentQrImage != null) {
                                    Image(
                                        bitmap = paymentQrImage,
                                        contentDescription = payQrCd,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .padding(4.dp)
                                            .size(62.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.card_qr_caption_scan_to_pay),
                                fontFamily = bodyFont,
                                fontSize = 7.5.sp,
                                color = palette.textMuted.copy(alpha = 0.85f),
                                maxLines = 1,
                            )
                        }

                        CardQrMode.CONTACT -> {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = LpmsWhite,
                            ) {
                                QrCodeCanvas(
                                    matrix = qrMatrix,
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(62.dp)
                                        .semantics { contentDescription = contactQrCd },
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.card_scan_qr_short),
                                fontFamily = bodyFont,
                                fontSize = 7.5.sp,
                                color = palette.textMuted.copy(alpha = 0.85f),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun DrawScope.drawTemplateBackground(
    template: BusinessCardTemplate,
    palette: BusinessCardPalette,
) {
    // Base linear gradient
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(palette.bgStart, palette.bgEnd),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
    )

    when (template) {
        BusinessCardTemplate.CLASSIC_NAVY -> {
            drawCircle(
                color = palette.accent.copy(alpha = 0.08f),
                radius = size.height * 0.82f,
                center = Offset(size.width * 0.92f, size.height * 0.12f),
            )
            drawRect(
                color = palette.accent,
                topLeft = Offset(0f, size.height - 4.dp.toPx()),
                size = Size(size.width, 4.dp.toPx()),
            )
        }

        BusinessCardTemplate.IVORY_GOLD -> {
            val inset = 7.dp.toPx()
            drawRoundRect(
                color = palette.accent.copy(alpha = 0.55f),
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2, size.height - inset * 2),
                cornerRadius = CornerRadius(12.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )
            drawRect(
                color = palette.accent,
                topLeft = Offset(0f, size.height - 3.dp.toPx()),
                size = Size(size.width, 3.dp.toPx()),
            )
        }

        BusinessCardTemplate.CHAMBERS_CHARCOAL -> {
            val stripe = Path().apply {
                moveTo(size.width * 0.62f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width, size.height)
                lineTo(size.width * 0.44f, size.height)
                close()
            }
            drawPath(stripe, color = Color.White.copy(alpha = 0.04f))
            drawRect(
                color = palette.accent,
                topLeft = Offset.Zero,
                size = Size(size.width, 3.5.dp.toPx()),
            )
        }

        BusinessCardTemplate.MINIMAL_WHITE -> {
            drawRect(
                color = palette.accent,
                topLeft = Offset.Zero,
                size = Size(6.dp.toPx(), size.height),
            )
            drawCircle(
                color = palette.accent.copy(alpha = 0.05f),
                radius = size.height * 0.7f,
                center = Offset(size.width * 0.96f, size.height * 0.95f),
            )
        }

        BusinessCardTemplate.EMERALD_GOLD -> {
            val diag = Path().apply {
                moveTo(size.width * 0.68f, 0f)
                lineTo(size.width * 0.74f, 0f)
                lineTo(size.width * 0.56f, size.height)
                lineTo(size.width * 0.50f, size.height)
                close()
            }
            drawPath(diag, color = palette.accent.copy(alpha = 0.14f))
            drawLine(
                color = palette.accent.copy(alpha = 0.65f),
                start = Offset(size.width * 0.74f, 0f),
                end = Offset(size.width * 0.56f, size.height),
                strokeWidth = 1.2.dp.toPx(),
            )
            drawRect(
                color = palette.accent,
                topLeft = Offset(0f, size.height - 4.dp.toPx()),
                size = Size(size.width, 4.dp.toPx()),
            )
        }

        BusinessCardTemplate.ROYAL_PURPLE -> {
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.height * 0.72f,
                center = Offset(size.width * 0.88f, size.height * 0.88f),
            )
            drawCircle(
                color = palette.accent.copy(alpha = 0.10f),
                radius = size.height * 0.45f,
                center = Offset(size.width * 0.10f, size.height * 0.06f),
            )
            drawRect(
                color = palette.accent,
                topLeft = Offset(0f, size.height - 3.5.dp.toPx()),
                size = Size(size.width, 3.5.dp.toPx()),
            )
        }

        BusinessCardTemplate.CHARCOAL_MINIMAL -> {
            drawLine(
                color = palette.accent.copy(alpha = 0.35f),
                start = Offset(14.dp.toPx(), size.height - 8.dp.toPx()),
                end = Offset(size.width - 14.dp.toPx(), size.height - 8.dp.toPx()),
                strokeWidth = 0.8.dp.toPx(),
            )
            drawRect(
                color = palette.accent.copy(alpha = 0.7f),
                topLeft = Offset(14.dp.toPx(), 0f),
                size = Size(38.dp.toPx(), 3.dp.toPx()),
            )
        }

        BusinessCardTemplate.SUNSET_GRADIENT -> {
            val wave = Path().apply {
                moveTo(0f, size.height * 0.72f)
                cubicTo(
                    size.width * 0.3f, size.height * 0.56f,
                    size.width * 0.65f, size.height * 0.94f,
                    size.width, size.height * 0.64f,
                )
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(wave, color = Color.White.copy(alpha = 0.11f))
            drawCircle(
                color = Color(0x28FFE1A8),
                radius = size.height * 0.55f,
                center = Offset(size.width * 0.88f, size.height * 0.15f),
            )
        }

        BusinessCardTemplate.OCEAN_TEAL -> {
            val wave1 = Path().apply {
                moveTo(0f, size.height * 0.80f)
                cubicTo(
                    size.width * 0.32f, size.height * 0.62f,
                    size.width * 0.68f, size.height * 0.98f,
                    size.width, size.height * 0.70f,
                )
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(wave1, color = palette.accent.copy(alpha = 0.14f))
            drawCircle(
                color = palette.accent.copy(alpha = 0.09f),
                radius = size.height * 0.6f,
                center = Offset(size.width * 0.92f, size.height * 0.10f),
            )
        }

        BusinessCardTemplate.CLASSIC_CREAM_SERIF -> {
            val pad = 8.dp.toPx()
            val arm = 16.dp.toPx()
            val stroke = 1.5.dp.toPx()
            val c = palette.accent
            // Four engraved corner brackets
            drawLine(c, Offset(pad, pad), Offset(pad + arm, pad), stroke)
            drawLine(c, Offset(pad, pad), Offset(pad, pad + arm), stroke)
            drawLine(c, Offset(size.width - pad, pad), Offset(size.width - pad - arm, pad), stroke)
            drawLine(c, Offset(size.width - pad, pad), Offset(size.width - pad, pad + arm), stroke)
            drawLine(c, Offset(pad, size.height - pad), Offset(pad + arm, size.height - pad), stroke)
            drawLine(c, Offset(pad, size.height - pad), Offset(pad, size.height - pad - arm), stroke)
            drawLine(c, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - arm, size.height - pad), stroke)
            drawLine(c, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - arm), stroke)
        }

        BusinessCardTemplate.BOLD_BLACK_WHITE -> {
            val corner = Path().apply {
                moveTo(size.width * 0.72f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width, size.height * 0.24f)
                close()
            }
            drawPath(corner, color = Color.White.copy(alpha = 0.12f))
            drawRect(
                color = Color.White,
                topLeft = Offset(0f, 0f),
                size = Size(5.dp.toPx(), size.height),
            )
        }

        BusinessCardTemplate.ROSE_GOLD -> {
            val glow = Path().apply {
                moveTo(size.width * 0.54f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width, size.height * 0.55f)
                close()
            }
            drawPath(glow, color = palette.accent.copy(alpha = 0.12f))
            drawCircle(
                color = palette.accent.copy(alpha = 0.08f),
                radius = size.height * 0.6f,
                center = Offset(size.width * 0.08f, size.height * 0.92f),
            )
            drawRect(
                color = palette.accent,
                topLeft = Offset(0f, size.height - 3.5.dp.toPx()),
                size = Size(size.width, 3.5.dp.toPx()),
            )
        }
    }
}

@Composable
private fun SingleFaceContactRow(
    icon: ImageVector,
    text: String,
    accent: Color,
    textColor: Color,
    fontFamily: FontFamily,
    maxLines: Int,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(11.dp),
        )
        Text(
            text = text,
            fontFamily = fontFamily,
            fontSize = 9.5.sp,
            lineHeight = 12.sp,
            color = textColor,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QrCodeCanvas(
    matrix: QrMatrix,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val count = matrix.size
        if (count <= 0) return@Canvas
        val cell = minOf(size.width, size.height) / count.toFloat()
        val offsetX = (size.width - cell * count) / 2f
        val offsetY = (size.height - cell * count) / 2f

        for (r in 0 until count) {
            for (c in 0 until count) {
                if (matrix.get(r, c)) {
                    drawRect(
                        color = CardInkDark,
                        topLeft = Offset(offsetX + c * cell, offsetY + r * cell),
                        size = Size(cell + 0.5f, cell + 0.5f),
                    )
                }
            }
        }
    }
}
