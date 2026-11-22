package com.lpms.app.ui.profile

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CardBackMuted
import com.example.ui.theme.CardCharcoalBg
import com.example.ui.theme.CardCharcoalMuted
import com.example.ui.theme.CardGoldAccent
import com.example.ui.theme.CardInkDark
import com.example.ui.theme.CardIvoryBg
import com.example.ui.theme.CardIvoryGold
import com.example.ui.theme.CardIvoryMuted
import com.example.ui.theme.CardNavyMuted
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.LpmsNavy
import com.example.ui.theme.LpmsOnSurfaceVariant
import com.example.ui.theme.LpmsOutline
import com.example.ui.theme.LpmsWhite
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.data.BusinessCardTemplate
import com.lpms.app.util.BusinessCardExporter
import com.lpms.app.util.QrCodeGenerator
import com.lpms.app.util.QrMatrix

internal data class BusinessCardPalette(
    val frontBg: Color,
    val frontText: Color,
    val frontMuted: Color,
    val accent: Color,
    val backBg: Color,
    val backText: Color,
    val backMuted: Color,
    val borderColor: Color,
)

internal fun businessCardPalette(template: BusinessCardTemplate): BusinessCardPalette {
    return when (template) {
        BusinessCardTemplate.CLASSIC_NAVY -> BusinessCardPalette(
            frontBg = LpmsNavy,
            frontText = LpmsWhite,
            frontMuted = CardNavyMuted,
            accent = CardGoldAccent,
            backBg = LpmsWhite,
            backText = CardInkDark,
            backMuted = CardBackMuted,
            borderColor = LpmsNavy,
        )
        BusinessCardTemplate.IVORY_GOLD -> BusinessCardPalette(
            frontBg = CardIvoryBg,
            frontText = LpmsNavy,
            frontMuted = CardIvoryMuted,
            accent = CardIvoryGold,
            backBg = CardIvoryBg,
            backText = LpmsNavy,
            backMuted = CardIvoryMuted,
            borderColor = CardIvoryGold,
        )
        BusinessCardTemplate.CHAMBERS_CHARCOAL -> BusinessCardPalette(
            frontBg = CardCharcoalBg,
            frontText = LpmsWhite,
            frontMuted = CardCharcoalMuted,
            accent = CardGoldAccent,
            backBg = CardCharcoalBg,
            backText = LpmsWhite,
            backMuted = CardCharcoalMuted,
            borderColor = CardGoldAccent,
        )
        BusinessCardTemplate.MINIMAL_WHITE -> BusinessCardPalette(
            frontBg = LpmsWhite,
            frontText = CardInkDark,
            frontMuted = LpmsOnSurfaceVariant,
            accent = LpmsNavy,
            backBg = LpmsWhite,
            backText = CardInkDark,
            backMuted = LpmsOnSurfaceVariant,
            borderColor = LpmsOutline,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BusinessCardView(
    profile: AdvocateProfileEntity,
    isFlipped: Boolean,
    onToggleFlip: () -> Unit,
    modifier: Modifier = Modifier,
    template: BusinessCardTemplate = profile.template,
    onLongPress: (() -> Unit)? = null,
) {
    val palette = remember(template) { businessCardPalette(template) }
    val density = LocalDensity.current.density

    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "business_card_flip_rotation",
    )

    val showingFront = rotation <= 90f

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (showingFront) palette.frontBg else palette.backBg,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        border = BorderStroke(1.dp, palette.borderColor.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(3.5f / 2f)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .combinedClickable(
                    onClick = onToggleFlip,
                    onLongClick = onLongPress,
                ),
        ) {
            if (showingFront) {
                BusinessCardFront(
                    profile = profile,
                    template = template,
                    palette = palette,
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationY = 180f },
                ) {
                    BusinessCardBack(
                        profile = profile,
                        palette = palette,
                    )
                }
            }
        }
    }
}

@Composable
private fun BusinessCardFront(
    profile: AdvocateProfileEntity,
    template: BusinessCardTemplate,
    palette: BusinessCardPalette,
) {
    val photoImage = remember(profile.photoPath) {
        BusinessCardExporter.loadProfileBitmap(profile.photoPath)?.asImageBitmap()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.frontBg),
    ) {
        // Template-specific accent bar / frame
        if (template == BusinessCardTemplate.MINIMAL_WHITE) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(7.dp)
                    .background(palette.accent)
                    .align(Alignment.CenterStart),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(palette.accent)
                    .align(Alignment.BottomCenter),
            )
            if (template == BusinessCardTemplate.IVORY_GOLD) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 11.dp)
                        .border(
                            width = 1.dp,
                            color = palette.accent.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(11.dp),
                        ),
                )
            }
        }

        // Subtle LPMS mark top-right
        Text(
            text = stringResource(R.string.app_name),
            fontFamily = LoraFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            letterSpacing = 1.4.sp,
            color = palette.frontMuted.copy(alpha = 0.65f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 14.dp, end = 16.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (template == BusinessCardTemplate.MINIMAL_WHITE) 24.dp else 20.dp,
                    end = 18.dp,
                    top = 16.dp,
                    bottom = 18.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Circular portrait or serif monogram
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .border(2.dp, palette.accent, CircleShape)
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.18f)),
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
                        fontSize = 28.sp,
                        color = palette.frontText,
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = profile.formattedAdvocateName.ifBlank {
                        stringResource(R.string.greeting_default_advocate)
                    },
                    fontFamily = LoraFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    lineHeight = 22.sp,
                    color = palette.frontText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(2.dp)
                        .background(palette.accent),
                )

                if (profile.designation.isNotBlank()) {
                    Spacer(modifier = Modifier.height(7.dp))
                    Text(
                        text = profile.designation,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = palette.frontMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (profile.barCouncilNo.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${stringResource(R.string.card_bar_council_prefix)} ${profile.barCouncilNo}",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 0.2.sp,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun BusinessCardBack(
    profile: AdvocateProfileEntity,
    palette: BusinessCardPalette,
) {
    val qrMatrix = remember(
        profile.fullName,
        profile.designation,
        profile.barCouncilNo,
        profile.mobile,
        profile.email,
        profile.officeAddress,
    ) {
        QrCodeGenerator.encode(QrCodeGenerator.buildVCard(profile))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backBg),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(palette.accent)
                .align(Alignment.TopCenter),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Contact details
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = profile.formattedAdvocateName.ifBlank {
                        stringResource(R.string.greeting_default_advocate)
                    },
                    fontFamily = LoraFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = palette.backText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (profile.mobile.isNotBlank()) {
                    BackContactRow(
                        icon = Icons.Rounded.Phone,
                        text = profile.mobile,
                        accent = palette.accent,
                        textColor = palette.backText,
                        maxLines = 1,
                    )
                }

                if (profile.email.isNotBlank()) {
                    BackContactRow(
                        icon = Icons.Rounded.Email,
                        text = profile.email,
                        accent = palette.accent,
                        textColor = palette.backText,
                        maxLines = 1,
                    )
                }

                if (profile.officeAddress.isNotBlank()) {
                    BackContactRow(
                        icon = Icons.Rounded.LocationOn,
                        text = profile.officeAddress,
                        accent = palette.accent,
                        textColor = palette.backMuted,
                        maxLines = 3,
                    )
                }
            }

            // QR Code column
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                val qrCd = stringResource(R.string.cd_business_card_qr)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = LpmsWhite,
                    border = BorderStroke(1.dp, LpmsOutline),
                ) {
                    QrCodeCanvas(
                        matrix = qrMatrix,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(84.dp)
                            .semantics { contentDescription = qrCd },
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.card_scan_qr),
                    fontFamily = InterFontFamily,
                    fontSize = 8.5.sp,
                    color = palette.backMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BackContactRow(
    icon: ImageVector,
    text: String,
    accent: Color,
    textColor: Color,
    maxLines: Int,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(14.dp),
        )
        Text(
            text = text,
            fontFamily = InterFontFamily,
            fontSize = 11.sp,
            lineHeight = 14.5.sp,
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
