package com.lpms.app.ui.profile

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix as AndroidMatrix
import android.graphics.Paint as AndroidPaint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.PillShape
import com.lpms.app.util.BusinessCardExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

enum class PhotoCropMode(val label: String) {
    FREE("Free"),
    SQUARE("1:1"),
    CIRCLE("Circle"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoEditorScreen(
    sourceBitmap: Bitmap,
    onSaved: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    cropOnlySquare: Boolean = false,
    titleRes: Int = R.string.photo_editor_title,
    onSaveBitmap: ((Bitmap) -> String?)? = null,
) {
    BackHandler(onBack = onCancel)

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var cropMode by remember(cropOnlySquare) {
        mutableStateOf(if (cropOnlySquare) PhotoCropMode.SQUARE else PhotoCropMode.CIRCLE)
    }
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var flippedHorizontal by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var brightness by remember { mutableFloatStateOf(0f) } // -80f..80f
    var contrast by remember { mutableFloatStateOf(1f) } // 0.5f..1.8f
    var viewportSize by remember { mutableStateOf(IntSize(1, 1)) }
    var isSaving by remember { mutableStateOf(false) }

    val imageBitmap = remember(sourceBitmap) { sourceBitmap.asImageBitmap() }

    val composeColorMatrix = remember(brightness, contrast) {
        val translate = brightness + 128f * (1f - contrast)
        ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF0E0F12),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(titleRes),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("photo_editor_cancel"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.diary_cancel),
                            tint = Color.White,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            rotationDegrees = 0
                            flippedHorizontal = false
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                            brightness = 0f
                            contrast = 1f
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("photo_editor_reset"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.photo_editor_reset),
                            tint = Color.White.copy(alpha = 0.85f),
                        )
                    }

                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            isSaving = true
                            coroutineScope.launch {
                                val savedPath = withContext(Dispatchers.IO) {
                                    val rendered = renderEditedBitmap(
                                        source = sourceBitmap,
                                        cropMode = if (cropOnlySquare) PhotoCropMode.SQUARE else cropMode,
                                        rotationDegrees = rotationDegrees,
                                        flippedHorizontal = if (cropOnlySquare) false else flippedHorizontal,
                                        scale = scale,
                                        offsetX = offsetX,
                                        offsetY = offsetY,
                                        viewportSize = viewportSize,
                                        brightness = if (cropOnlySquare) 0f else brightness,
                                        contrast = if (cropOnlySquare) 1f else contrast,
                                        maxOut = if (cropOnlySquare) 1024f else 720f,
                                    )
                                    val path = if (onSaveBitmap != null) {
                                        onSaveBitmap(rendered)
                                    } else {
                                        BusinessCardExporter.saveEditedProfileBitmap(context, rendered)
                                    }
                                    rendered.recycle()
                                    path
                                }
                                isSaving = false
                                if (savedPath != null) {
                                    onSaved(savedPath)
                                }
                            }
                        },
                        enabled = !isSaving,
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF14161A),
                        ),
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .testTag("photo_editor_done"),
                    ) {
                        Text(
                            text = stringResource(R.string.action_done),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0E0F12),
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Interactive crop / transform stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
                    .onSizeChanged { viewportSize = it }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = nextScale
                            val maxPanX = viewportSize.width * 0.6f * nextScale
                            val maxPanY = viewportSize.height * 0.6f * nextScale
                            offsetX = (offsetX + pan.x).coerceIn(-maxPanX, maxPanX)
                            offsetY = (offsetY + pan.y).coerceIn(-maxPanY, maxPanY)
                        }
                    }
                    .testTag("photo_editor_canvas"),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = stringResource(R.string.cd_profile_photo),
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.colorMatrix(composeColorMatrix),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = if (flippedHorizontal) -scale else scale
                            scaleY = scale
                            rotationZ = rotationDegrees.toFloat()
                            translationX = offsetX
                            translationY = offsetY
                        },
                )

                // Crop overlay frame
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cropRect = computeCropRect(size.width, size.height, cropMode)
                    val overlayPath = Path().apply {
                        if (cropMode == PhotoCropMode.CIRCLE) {
                            addOval(cropRect)
                        } else {
                            addRect(cropRect)
                        }
                    }
                    clipPath(overlayPath, clipOp = ClipOp.Difference) {
                        drawRect(color = Color.Black.copy(alpha = 0.56f))
                    }

                    // Clean white frame border
                    if (cropMode == PhotoCropMode.CIRCLE) {
                        drawOval(
                            color = Color.White.copy(alpha = 0.9f),
                            topLeft = cropRect.topLeft,
                            size = cropRect.size,
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    } else {
                        drawRect(
                            color = Color.White.copy(alpha = 0.9f),
                            topLeft = cropRect.topLeft,
                            size = cropRect.size,
                            style = Stroke(width = 2.dp.toPx()),
                        )
                        // Subtle rule-of-thirds guides
                        val thirdW = cropRect.width / 3f
                        val thirdH = cropRect.height / 3f
                        val gridColor = Color.White.copy(alpha = 0.3f)
                        for (i in 1..2) {
                            drawLine(
                                color = gridColor,
                                start = Offset(cropRect.left + thirdW * i, cropRect.top),
                                end = Offset(cropRect.left + thirdW * i, cropRect.bottom),
                                strokeWidth = 1.dp.toPx(),
                            )
                            drawLine(
                                color = gridColor,
                                start = Offset(cropRect.left, cropRect.top + thirdH * i),
                                end = Offset(cropRect.right, cropRect.top + thirdH * i),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                    }
                }
            }

            // Editor controls panel
            Surface(
                color = Color(0xFF181A1F),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (cropOnlySquare) {
                        Text(
                            text = stringResource(R.string.payment_qr_crop_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD5D9E2),
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            EditorActionButton(
                                icon = Icons.AutoMirrored.Rounded.RotateLeft,
                                label = stringResource(R.string.photo_rotate_left),
                                testTag = "photo_rotate_left",
                                onClick = { rotationDegrees = (rotationDegrees - 90) % 360 },
                            )
                            EditorActionButton(
                                icon = Icons.AutoMirrored.Rounded.RotateRight,
                                label = stringResource(R.string.photo_rotate_right),
                                testTag = "photo_rotate_right",
                                onClick = { rotationDegrees = (rotationDegrees + 90) % 360 },
                            )
                        }
                    } else {
                        // Crop mode pills (Free / 1:1 / Circle)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        ) {
                            PhotoCropMode.entries.forEach { mode ->
                                val selected = cropMode == mode
                                Surface(
                                    onClick = { cropMode = mode },
                                    shape = PillShape,
                                    color = if (selected) Color.White else Color(0xFF262932),
                                    modifier = Modifier.testTag("crop_mode_${mode.name.lowercase()}"),
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        color = if (selected) Color(0xFF14161A) else Color(0xFFD5D9E2),
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }

                        // Transform buttons: Rotate Left, Rotate Right, Flip Horizontal
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            EditorActionButton(
                                icon = Icons.AutoMirrored.Rounded.RotateLeft,
                                label = stringResource(R.string.photo_rotate_left),
                                testTag = "photo_rotate_left",
                                onClick = { rotationDegrees = (rotationDegrees - 90) % 360 },
                            )
                            EditorActionButton(
                                icon = Icons.AutoMirrored.Rounded.RotateRight,
                                label = stringResource(R.string.photo_rotate_right),
                                testTag = "photo_rotate_right",
                                onClick = { rotationDegrees = (rotationDegrees + 90) % 360 },
                            )
                            EditorActionButton(
                                icon = Icons.Rounded.Flip,
                                label = stringResource(R.string.photo_flip_horizontal),
                                testTag = "photo_flip_horizontal",
                                onClick = { flippedHorizontal = !flippedHorizontal },
                            )
                        }

                        // Brightness slider
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Brightness6,
                                contentDescription = stringResource(R.string.photo_brightness),
                                tint = Color(0xFFD5D9E2),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.photo_brightness),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFD5D9E2),
                                modifier = Modifier.width(72.dp),
                            )
                            Slider(
                                value = brightness,
                                onValueChange = { brightness = it },
                                valueRange = -80f..80f,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("photo_brightness_slider"),
                            )
                        }

                        // Contrast slider
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Contrast,
                                contentDescription = stringResource(R.string.photo_contrast),
                                tint = Color(0xFFD5D9E2),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.photo_contrast),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFD5D9E2),
                                modifier = Modifier.width(72.dp),
                            )
                            Slider(
                                value = contrast,
                                onValueChange = { contrast = it },
                                valueRange = 0.5f..1.8f,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("photo_contrast_slider"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorActionButton(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFD5D9E2),
        )
    }
}

private fun computeCropRect(width: Float, height: Float, mode: PhotoCropMode): Rect {
    val margin = min(width, height) * 0.08f
    return when (mode) {
        PhotoCropMode.SQUARE, PhotoCropMode.CIRCLE -> {
            val side = (min(width, height) - margin * 2f).coerceAtLeast(1f)
            val left = (width - side) / 2f
            val top = (height - side) / 2f
            Rect(offset = Offset(left, top), size = Size(side, side))
        }
        PhotoCropMode.FREE -> {
            val w = (width - margin * 2f).coerceAtLeast(1f)
            val h = (height - margin * 2f).coerceAtLeast(1f)
            Rect(offset = Offset(margin, margin), size = Size(w, h))
        }
    }
}

private fun renderEditedBitmap(
    source: Bitmap,
    cropMode: PhotoCropMode,
    rotationDegrees: Int,
    flippedHorizontal: Boolean,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    viewportSize: IntSize,
    brightness: Float,
    contrast: Float,
    maxOut: Float = 720f,
): Bitmap {
    val vw = viewportSize.width.coerceAtLeast(1).toFloat()
    val vh = viewportSize.height.coerceAtLeast(1).toFloat()
    val cropRect = computeCropRect(vw, vh, cropMode)

    // Output resolution capped cleanly to maxOut px on the longest edge
    val outScale = maxOut / maxOf(cropRect.width, cropRect.height).coerceAtLeast(1f)
    val outW = (cropRect.width * outScale).roundToInt().coerceAtLeast(64)
    val outH = (cropRect.height * outScale).roundToInt().coerceAtLeast(64)

    val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(outBitmap)
    canvas.drawColor(android.graphics.Color.WHITE)

    // Compute how ContentScale.Fit lays out the source bitmap inside viewport (vw x vh)
    val fitScale = min(vw / source.width.toFloat(), vh / source.height.toFloat())

    val matrix = AndroidMatrix().apply {
        // Center source at origin
        postTranslate(-source.width / 2f, -source.height / 2f)
        // Fit into viewport
        postScale(fitScale, fitScale)
        // Apply flip, zoom, rotation, and pan around viewport center (matches Compose graphicsLayer order)
        postScale(if (flippedHorizontal) -scale else scale, scale)
        postRotate(rotationDegrees.toFloat())
        postTranslate(vw / 2f + offsetX, vh / 2f + offsetY)
        // Shift cropRect top-left to (0, 0) and scale to output dimensions
        postTranslate(-cropRect.left, -cropRect.top)
        postScale(outScale, outScale)
    }

    val translate = brightness + 128f * (1f - contrast)
    val colorMatrix = AndroidColorMatrix(
        floatArrayOf(
            contrast, 0f, 0f, 0f, translate,
            0f, contrast, 0f, 0f, translate,
            0f, 0f, contrast, 0f, translate,
            0f, 0f, 0f, 1f, 0f,
        ),
    )

    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(colorMatrix)
    }
    canvas.drawBitmap(source, matrix, paint)
    return outBitmap
}
