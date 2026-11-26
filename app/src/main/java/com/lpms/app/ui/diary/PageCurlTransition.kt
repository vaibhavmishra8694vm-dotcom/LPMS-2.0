package com.lpms.app.ui.diary

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DiaryPageBg
import com.lpms.app.data.DiaryDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private const val AUTO_CURL_DURATION_MS = 420
private const val FADE_FALLBACK_DURATION_MS = 180
private const val CURL_COMMIT_THRESHOLD = 0.35f
private const val CURL_FLING_VELOCITY_PX = 520f
private const val HORIZONTAL_DOMINANCE_RATIO = 1.5f
private const val AUTO_CURL_BASE_TILT = 0.58f
private const val PAPER_BACK_BLEED_ALPHA = 0.16f // ~84% DiaryPageBg paper opacity over reflected text

enum class PageCurlDirection {
    FORWARD,
    BACKWARD,
}

data class PageCurlSession(
    val id: Long,
    val direction: PageCurlDirection,
    val fromDate: String,
    val toDate: String,
    val isFadeOnly: Boolean = false,
)

/**
 * Pure 2D geometric representation of a physical 3D page curl viewed from the front.
 * Uses Sutherland-Hodgman polygon clipping and a 2D Householder reflection matrix across
 * the dynamic fold axis (no graphicsLayer rotationY / rigid door hinge).
 */
private data class PageCurlGeometry(
    val unfoldedPath: Path,
    val peeledPath: Path,
    val curledBackPath: Path,
    val foldTop: Offset,
    val foldMid: Offset,
    val normal: Offset,
    val reflectionMatrix: Matrix,
    val maxBackThickness: Float,
    val hasUnfolded: Boolean,
    val hasPeeled: Boolean,
)

private fun calculatePageCurlGeometry(
    width: Float,
    height: Float,
    progress: Float,
    tilt: Float,
): PageCurlGeometry {
    val p = progress.coerceIn(0f, 1f)
    val clampedTilt = tilt.coerceIn(-1f, 1f)
    val slant = abs(clampedTilt) * width * 0.48f

    // Sweep top & bottom fold-axis intercepts across [0..width]:
    //  - p == 0f: both intercepts >= width (100% unfolded)
    //  - p == 1f: both intercepts <= 0 (100% curled past left spine)
    //  - tilt > 0: bottom-right corner peels diagonally first
    //  - tilt == 0: straight vertical fold parallel to the spine
    //  - tilt < 0: top-right corner peels diagonally first
    val leadX = width - p * (width + slant)
    val trailX = leadX + slant

    val topFoldX: Float
    val bottomFoldX: Float
    when {
        clampedTilt > 0.001f -> {
            bottomFoldX = leadX
            topFoldX = trailX
        }
        clampedTilt < -0.001f -> {
            topFoldX = leadX
            bottomFoldX = trailX
        }
        else -> {
            topFoldX = leadX
            bottomFoldX = leadX
        }
    }

    val foldTop = Offset(topFoldX, 0f)
    val dirX = bottomFoldX - topFoldX
    val dirY = height.coerceAtLeast(1f)
    val dirLen = hypot(dirX.toDouble(), dirY.toDouble()).toFloat().coerceAtLeast(1f)

    // Unit normal pointing from spine/unfolded side (left) toward peeled/revealed side (right)
    val nx = dirY / dirLen
    val ny = -dirX / dirLen
    val normal = Offset(nx, ny)

    fun signedDist(pt: Offset): Float =
        (pt.x - foldTop.x) * nx + (pt.y - foldTop.y) * ny

    val pageRect = listOf(
        Offset(0f, 0f),
        Offset(width, 0f),
        Offset(width, height),
        Offset(0f, height),
    )

    val unfoldedPoly = clipConvexPolygon(pageRect, ::signedDist, keepNonPositive = true)
    val peeledPoly = clipConvexPolygon(pageRect, ::signedDist, keepNonPositive = false)

    var maxBackThickness = 0f
    val curledBackPoly = peeledPoly.map { pt ->
        val d = signedDist(pt).coerceAtLeast(0f)
        if (d > maxBackThickness) maxBackThickness = d
        Offset(
            x = pt.x - 2f * d * nx,
            y = pt.y - 2f * d * ny,
        )
    }

    // Exact 2D Householder reflection matrix across the fold axis:
    //   Q' = Q - 2 * ((Q - P0) · N) * N
    //   x' = (1 - 2*nx^2)*x + (-2*nx*ny)*y + 2*nx*(P0·N)
    //   y' = (-2*nx*ny)*x + (1 - 2*ny^2)*y + 2*ny*(P0·N)
    val dotP0N = foldTop.x * nx + foldTop.y * ny
    val reflectionMatrix = Matrix().apply {
        values[Matrix.ScaleX] = 1f - 2f * nx * nx
        values[Matrix.SkewY] = -2f * nx * ny
        values[Matrix.SkewX] = -2f * nx * ny
        values[Matrix.ScaleY] = 1f - 2f * ny * ny
        values[Matrix.TranslateX] = 2f * nx * dotP0N
        values[Matrix.TranslateY] = 2f * ny * dotP0N
    }

    val foldMid = Offset((topFoldX + bottomFoldX) * 0.5f, height * 0.5f)

    return PageCurlGeometry(
        unfoldedPath = buildClosedPath(unfoldedPoly),
        peeledPath = buildClosedPath(peeledPoly),
        curledBackPath = buildClosedPath(curledBackPoly),
        foldTop = foldTop,
        foldMid = foldMid,
        normal = normal,
        reflectionMatrix = reflectionMatrix,
        maxBackThickness = maxBackThickness,
        hasUnfolded = unfoldedPoly.size >= 3,
        hasPeeled = peeledPoly.size >= 3,
    )
}

private fun clipConvexPolygon(
    poly: List<Offset>,
    signedDist: (Offset) -> Float,
    keepNonPositive: Boolean,
): List<Offset> {
    if (poly.isEmpty()) return emptyList()
    val out = ArrayList<Offset>(poly.size + 2)
    val count = poly.size
    for (i in 0 until count) {
        val a = poly[i]
        val b = poly[(i + 1) % count]
        val dA = signedDist(a)
        val dB = signedDist(b)
        val inA = if (keepNonPositive) dA <= 0f else dA >= 0f
        val inB = if (keepNonPositive) dB <= 0f else dB >= 0f

        when {
            inA && inB -> out.add(b)
            inA && !inB -> {
                val denom = dA - dB
                if (abs(denom) > 1e-5f) {
                    val t = (dA / denom).coerceIn(0f, 1f)
                    out.add(Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t))
                }
            }
            !inA && inB -> {
                val denom = dA - dB
                if (abs(denom) > 1e-5f) {
                    val t = (dA / denom).coerceIn(0f, 1f)
                    out.add(Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t))
                }
                out.add(b)
            }
        }
    }
    return out
}

private fun buildClosedPath(points: List<Offset>): Path {
    val path = Path()
    if (points.size >= 3) {
        path.moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) {
            path.lineTo(points[i].x, points[i].y)
        }
        path.close()
    }
    return path
}

/**
 * Computes diagonal fold tilt from touch Y fraction [0..1]:
 *  - Middle band (0.38..0.62): near-vertical curl (0f)
 *  - Bottom band (> 0.62): smooth ramp to +1f (bottom-right corner peel)
 *  - Top band (< 0.38): smooth ramp to -1f (top-right corner peel)
 */
private fun tiltFromTouchYFraction(yFraction: Float): Float {
    val y = yFraction.coerceIn(0f, 1f)
    return when {
        y > 0.62f -> ((y - 0.62f) / 0.30f).coerceIn(0f, 1f)
        y < 0.38f -> -((0.38f - y) / 0.30f).coerceIn(0f, 1f)
        else -> 0f
    }
}

@Stable
class PageCurlState(
    initialDate: String,
    private val scope: CoroutineScope,
    private val haptic: HapticFeedback,
    animationEnabled: Boolean = true,
    hapticEnabled: Boolean = true,
) {
    var currentDate by mutableStateOf(initialDate)
        private set

    var activeSession by mutableStateOf<PageCurlSession?>(null)
        private set

    var animationEnabled: Boolean = animationEnabled
    var hapticEnabled: Boolean = hapticEnabled

    /**
     * Normalized state of the top turning page [0f..1f]:
     *  - 0f: top page lies flat (100% visible)
     *  - 1f: top page is completely curled off past the left spine (underneath page 100% visible)
     * For fade-only mode: 0f -> 1f fades fromDate out to reveal toDate.
     */
    val curlProgress = Animatable(0f)

    /**
     * Fold axis tilt in [-1f..1f]: 0 = vertical, +1 = bottom-right corner, -1 = top-right corner.
     */
    val curlTilt = Animatable(0f)

    internal var containerWidthPx by mutableFloatStateOf(1f)
    internal var containerHeightPx by mutableFloatStateOf(1f)

    private var animationJob: Job? = null
    private var isDragging by mutableStateOf(false)
    private var nextSessionId = 1L

    val isCurling: Boolean
        get() = activeSession != null

    fun curlToDate(
        targetDate: String,
        durationMs: Int = AUTO_CURL_DURATION_MS,
    ) {
        if (targetDate == currentDate && activeSession == null) return

        // Commit any already-running automatic curl before chaining a new target date
        if (activeSession != null && !isDragging) {
            animationJob?.cancel()
            activeSession?.let { pending ->
                currentDate = pending.toDate
            }
            activeSession = null
        }
        if (targetDate == currentDate) {
            scope.launch {
                curlProgress.snapTo(0f)
                curlTilt.snapTo(0f)
            }
            return
        }

        val direction = if (targetDate > currentDate) {
            PageCurlDirection.FORWARD
        } else {
            PageCurlDirection.BACKWARD
        }

        if (!animationEnabled) {
            val session = PageCurlSession(
                id = nextSessionId++,
                direction = direction,
                fromDate = currentDate,
                toDate = targetDate,
                isFadeOnly = true,
            )
            animationJob?.cancel()
            isDragging = false
            activeSession = session
            animationJob = scope.launch {
                curlProgress.snapTo(0f)
                curlTilt.snapTo(0f)
                curlProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = FADE_FALLBACK_DURATION_MS,
                        easing = FastOutSlowInEasing,
                    ),
                )
                completeCurl(session.toDate)
            }
            return
        }

        val session = PageCurlSession(
            id = nextSessionId++,
            direction = direction,
            fromDate = currentDate,
            toDate = targetDate,
            isFadeOnly = false,
        )
        val startProgress = if (direction == PageCurlDirection.FORWARD) 0f else 1f
        val endProgress = if (direction == PageCurlDirection.FORWARD) 1f else 0f

        animationJob?.cancel()
        isDragging = false
        activeSession = session
        animationJob = scope.launch {
            curlProgress.snapTo(startProgress)
            curlTilt.snapTo(AUTO_CURL_BASE_TILT)
            curlProgress.animateTo(
                targetValue = endProgress,
                animationSpec = tween(
                    durationMillis = durationMs,
                    easing = FastOutSlowInEasing,
                ),
            )
            completeCurl(session.toDate)
        }
    }

    fun curlNext() {
        curlToDate(DiaryDate.addDays(currentDate, 1), durationMs = AUTO_CURL_DURATION_MS)
    }

    fun curlPrevious() {
        curlToDate(DiaryDate.addDays(currentDate, -1), durationMs = AUTO_CURL_DURATION_MS)
    }

    internal fun onDragDelta(
        dragAmountPx: Float,
        touchYFraction: Float,
    ) {
        if (dragAmountPx == 0f) return
        val width = containerWidthPx.coerceAtLeast(1f)
        val desiredTilt = tiltFromTouchYFraction(touchYFraction)

        var session = activeSession
        if (session == null) {
            animationJob?.cancel()
            val direction = if (dragAmountPx < 0f) {
                PageCurlDirection.FORWARD
            } else {
                PageCurlDirection.BACKWARD
            }
            val targetDate = if (direction == PageCurlDirection.FORWARD) {
                DiaryDate.addDays(currentDate, 1)
            } else {
                DiaryDate.addDays(currentDate, -1)
            }
            val fadeOnly = !animationEnabled
            session = PageCurlSession(
                id = nextSessionId++,
                direction = direction,
                fromDate = currentDate,
                toDate = targetDate,
                isFadeOnly = fadeOnly,
            )
            activeSession = session
            isDragging = true

            val initial = when {
                fadeOnly -> 0f
                direction == PageCurlDirection.FORWARD -> 0f
                else -> 1f
            }
            val deltaProgress = if (fadeOnly) {
                val signed = if (direction == PageCurlDirection.FORWARD) -dragAmountPx else dragAmountPx
                signed / width
            } else {
                -dragAmountPx / width
            }
            val nextProgress = (initial + deltaProgress).coerceIn(0f, 1f)
            animationJob?.cancel()
            animationJob = scope.launch {
                curlTilt.snapTo(if (fadeOnly) 0f else desiredTilt)
                curlProgress.snapTo(nextProgress)
            }
            return
        }

        isDragging = true
        val deltaProgress = if (session.isFadeOnly) {
            val signed = if (session.direction == PageCurlDirection.FORWARD) -dragAmountPx else dragAmountPx
            signed / width
        } else {
            -dragAmountPx / width
        }
        val nextProgress = (curlProgress.value + deltaProgress).coerceIn(0f, 1f)
        val blendedTilt = if (session.isFadeOnly) {
            0f
        } else {
            curlTilt.value * 0.72f + desiredTilt * 0.28f
        }
        animationJob?.cancel()
        animationJob = scope.launch {
            curlTilt.snapTo(blendedTilt)
            curlProgress.snapTo(nextProgress)
        }
    }

    internal fun onDragEnd(velocityX: Float) {
        val session = activeSession ?: return
        isDragging = false
        val currentP = curlProgress.value

        val completionFraction = when {
            session.isFadeOnly -> currentP
            session.direction == PageCurlDirection.FORWARD -> currentP
            else -> 1f - currentP
        }.coerceIn(0f, 1f)

        val isFastFlingInDirection = when (session.direction) {
            PageCurlDirection.FORWARD -> velocityX < -CURL_FLING_VELOCITY_PX
            PageCurlDirection.BACKWARD -> velocityX > CURL_FLING_VELOCITY_PX
        }
        val shouldComplete = completionFraction > CURL_COMMIT_THRESHOLD || isFastFlingInDirection

        if (session.isFadeOnly) {
            val targetP = if (shouldComplete) 1f else 0f
            animationJob?.cancel()
            animationJob = scope.launch {
                curlProgress.animateTo(
                    targetValue = targetP,
                    animationSpec = tween(
                        durationMillis = FADE_FALLBACK_DURATION_MS,
                        easing = FastOutSlowInEasing,
                    ),
                )
                if (shouldComplete) {
                    completeCurl(session.toDate)
                } else {
                    cancelCurl()
                }
            }
            return
        }

        val targetP = when {
            shouldComplete && session.direction == PageCurlDirection.FORWARD -> 1f
            shouldComplete && session.direction == PageCurlDirection.BACKWARD -> 0f
            !shouldComplete && session.direction == PageCurlDirection.FORWARD -> 0f
            else -> 1f
        }

        animationJob?.cancel()
        animationJob = scope.launch {
            if (shouldComplete) {
                val remaining = abs(targetP - currentP).coerceIn(0.14f, 1f)
                val duration = (AUTO_CURL_DURATION_MS * remaining)
                    .roundToInt()
                    .coerceIn(140, AUTO_CURL_DURATION_MS)
                curlProgress.animateTo(
                    targetValue = targetP,
                    animationSpec = tween(
                        durationMillis = duration,
                        easing = FastOutSlowInEasing,
                    ),
                )
                completeCurl(session.toDate)
            } else {
                curlProgress.animateTo(
                    targetValue = targetP,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
                cancelCurl()
            }
        }
    }

    internal fun onDragCancel() {
        onDragEnd(velocityX = 0f)
    }

    private suspend fun completeCurl(newDate: String) {
        currentDate = newDate
        activeSession = null
        isDragging = false
        curlProgress.snapTo(0f)
        curlTilt.snapTo(0f)
        if (hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    private suspend fun cancelCurl() {
        activeSession = null
        isDragging = false
        curlProgress.snapTo(0f)
        curlTilt.snapTo(0f)
    }
}

@Composable
fun rememberPageCurlState(
    initialDate: String,
    animationEnabled: Boolean = true,
    hapticEnabled: Boolean = true,
): PageCurlState {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val state = remember(scope, haptic) {
        PageCurlState(
            initialDate = initialDate,
            scope = scope,
            haptic = haptic,
            animationEnabled = animationEnabled,
            hapticEnabled = hapticEnabled,
        )
    }
    SideEffect {
        state.animationEnabled = animationEnabled
        state.hapticEnabled = hapticEnabled
    }
    return state
}

/**
 * Horizontal-dominant swipe detector that never interferes with vertical LazyColumn scrolling,
 * tapping cells to edit, or long-pressing rows. Disabled when keyboard or drawer is open.
 */
private fun Modifier.pageCurlDragGesture(
    state: PageCurlState,
    enabled: Boolean,
    onBeforeDragStart: () -> Unit,
): Modifier = this.pointerInput(state, enabled) {
    if (!enabled) return@pointerInput
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var totalDx = 0f
        var totalDy = 0f
        var lockedHorizontal = false
        val initialYFraction = if (state.containerHeightPx > 1f) {
            (down.position.y / state.containerHeightPx).coerceIn(0f, 1f)
        } else {
            0.5f
        }
        val velocityTracker = VelocityTracker()
        velocityTracker.addPosition(down.uptimeMillis, down.position)

        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                if (lockedHorizontal) {
                    val vx = velocityTracker.calculateVelocity().x
                    state.onDragEnd(vx)
                }
                break
            }

            if (!lockedHorizontal && change.isConsumed) {
                break
            }

            val delta = change.positionChange()
            val currentYFraction = if (state.containerHeightPx > 1f) {
                (change.position.y / state.containerHeightPx).coerceIn(0f, 1f)
            } else {
                initialYFraction
            }
            val effectiveY = initialYFraction * 0.65f + currentYFraction * 0.35f

            if (!lockedHorizontal) {
                totalDx += delta.x
                totalDy += delta.y
                val absDx = abs(totalDx)
                val absDy = abs(totalDy)
                if (absDy > touchSlop && absDy >= absDx) {
                    // Vertical scroll dominates -> leave untouched for LazyColumn
                    break
                }
                if (absDx > touchSlop && absDx > absDy * HORIZONTAL_DOMINANCE_RATIO) {
                    lockedHorizontal = true
                    onBeforeDragStart()
                    velocityTracker.resetTracking()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    state.onDragDelta(totalDx, effectiveY)
                }
            } else {
                velocityTracker.addPosition(change.uptimeMillis, change.position)
                if (delta.x != 0f || delta.y != 0f) {
                    change.consume()
                    state.onDragDelta(delta.x, effectiveY)
                }
            }
        }
    }
}

/**
 * Interactive 3-layer physical 3D Page Curl container (pure Compose Canvas + GraphicsLayer / ImageBitmap).
 *
 * - Idle: renders strictly ONE live page while recording it into an offscreen [GraphicsLayer].
 * - Active Curl:
 *   1. Underneath target page (next or previous day)
 *   2. Front face of the turning page clipped to the spine side of the dynamic fold axis
 *   3. Curled-over backside showing the reflected turning page blended with [DiaryPageBg]
 *      at ~84% opacity, cylindrical specular highlight & inner crease shadow, plus a dynamic
 *      drop shadow cast onto the underneath page.
 * - Fade fallback: when [PageCurlState.animationEnabled] is false, performs a clean crossfade.
 */
@Composable
fun PageCurlTransition(
    state: PageCurlState,
    gesturesEnabled: Boolean,
    modifier: Modifier = Modifier,
    onBeforeDragStart: () -> Unit = {},
    pageContent: @Composable (pageDate: String) -> Unit,
) {
    val session = state.activeSession

    // Offscreen GraphicsLayers for capturing turning pages into smooth 60fps ImageBitmaps
    val currentPageLayer = rememberGraphicsLayer()
    val incomingPageLayer = rememberGraphicsLayer()

    var hasCurrentLayerFrame by remember { mutableStateOf(false) }
    var hasIncomingLayerFrame by remember { mutableStateOf(false) }
    var capturedTurningBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    // Freeze the turning page into an ImageBitmap as soon as a 3D curl session begins
    LaunchedEffect(session?.id) {
        if (session == null || session.isFadeOnly) {
            capturedTurningBitmap = null
            hasIncomingLayerFrame = false
            return@LaunchedEffect
        }
        capturedTurningBitmap = null
        if (session.direction == PageCurlDirection.FORWARD) {
            if (hasCurrentLayerFrame) {
                capturedTurningBitmap = runCatching {
                    currentPageLayer.toImageBitmap()
                }.getOrNull()
            }
        } else {
            // Wait until the incoming previous-day page has recorded at least one frame
            repeat(3) {
                if (hasIncomingLayerFrame) return@repeat
                withFrameNanos { }
            }
            if (hasIncomingLayerFrame) {
                capturedTurningBitmap = runCatching {
                    incomingPageLayer.toImageBitmap()
                }.getOrNull()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DiaryPageBg)
            .clipToBounds()
            .onSizeChanged { size ->
                if (size.width > 0) state.containerWidthPx = size.width.toFloat()
                if (size.height > 0) state.containerHeightPx = size.height.toFloat()
            }
            .pageCurlDragGesture(
                state = state,
                enabled = gesturesEnabled,
                onBeforeDragStart = onBeforeDragStart,
            ),
    ) {
        if (session == null) {
            // Idle: ONLY ONE live interactive page, continuously recorded into currentPageLayer
            key(state.currentDate) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            if (size.width > 0f && size.height > 0f) {
                                currentPageLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                hasCurrentLayerFrame = true
                                drawLayer(currentPageLayer)
                            } else {
                                drawContent()
                            }
                        }
                        .background(DiaryPageBg),
                ) {
                    pageContent(state.currentDate)
                }
            }
        } else if (session.isFadeOnly) {
            // Settings toggle Off: simple 2-layer crossfade
            val fadeProgress = state.curlProgress.value.coerceIn(0f, 1f)

            key(session.toDate) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DiaryPageBg),
                ) {
                    pageContent(session.toDate)
                }
            }

            key(session.fromDate) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = (1f - fadeProgress).coerceIn(0f, 1f)
                        }
                        .background(DiaryPageBg),
                ) {
                    pageContent(session.fromDate)
                }
            }
        } else {
            val progress = state.curlProgress.value.coerceIn(0f, 1f)
            val tilt = state.curlTilt.value.coerceIn(-1f, 1f)

            val isForward = session.direction == PageCurlDirection.FORWARD
            val bottomDate = if (isForward) session.toDate else session.fromDate
            val topDate = if (isForward) session.fromDate else session.toDate

            // Layer 1 (Underneath): Target / resting opaque white page
            key(bottomDate) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DiaryPageBg),
                ) {
                    pageContent(bottomDate)
                }
            }

            // For BACKWARD curls, record the incoming previous-day page offscreen (never drawn unclipped)
            if (!isForward && capturedTurningBitmap == null) {
                key(topDate) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                if (size.width > 0f && size.height > 0f) {
                                    incomingPageLayer.record {
                                        this@drawWithContent.drawContent()
                                    }
                                    hasIncomingLayerFrame = true
                                }
                            }
                            .background(DiaryPageBg),
                    ) {
                        pageContent(topDate)
                    }
                }
            }

            // Layer 2 & 3 (Pure Compose Canvas):
            //  - Dynamic drop shadow on revealed underneath page
            //  - Clipped front face of turning page (from captured ImageBitmap / GraphicsLayer)
            //  - Curled-over backside with reflected content blended with DiaryPageBg (~84% opacity)
            //    + cylindrical 3D highlight & inner crease shadow
            val fallbackLayer: GraphicsLayer? = when {
                isForward && hasCurrentLayerFrame -> currentPageLayer
                !isForward && hasIncomingLayerFrame -> incomingPageLayer
                else -> null
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 0f || size.height <= 0f) return@Canvas
                val geom = calculatePageCurlGeometry(
                    width = size.width,
                    height = size.height,
                    progress = progress,
                    tilt = tilt,
                )

                val sinFactor = sin(PI * progress).toFloat().coerceIn(0f, 1f)
                val shadowEnvelope = if (sinFactor > 0.001f) sinFactor.pow(0.65f) else 0f
                val n = geom.normal
                val foldMid = geom.foldMid

                // 1. Dynamic drop shadow cast onto the revealed underneath page (+normal from fold)
                if (geom.hasPeeled && shadowEnvelope > 0.002f) {
                    val castWidth = (56.dp.toPx() * (0.25f + 0.75f * shadowEnvelope)).coerceAtLeast(1f)
                    clipPath(geom.peeledPath) {
                        drawRect(
                            brush = Brush.linearGradient(
                                0.00f to Color.Black.copy(alpha = 0.28f * shadowEnvelope),
                                0.24f to Color.Black.copy(alpha = 0.13f * shadowEnvelope),
                                0.60f to Color.Black.copy(alpha = 0.04f * shadowEnvelope),
                                1.00f to Color.Transparent,
                                start = foldMid,
                                end = Offset(
                                    foldMid.x + n.x * castWidth,
                                    foldMid.y + n.y * castWidth,
                                ),
                            ),
                        )
                    }
                }

                // 2. Front face of the turning page, clipped to the spine side of the fold axis
                if (geom.hasUnfolded) {
                    clipPath(geom.unfoldedPath) {
                        drawRect(color = DiaryPageBg)
                        drawCapturedPage(
                            bitmap = capturedTurningBitmap,
                            fallbackLayer = fallbackLayer,
                            alpha = 1f,
                        )

                        // Subtle crease shadow along the fold edge on the front face
                        if (shadowEnvelope > 0.002f) {
                            val creaseWidth = (16.dp.toPx() * (0.4f + 0.6f * shadowEnvelope))
                                .coerceAtLeast(1f)
                            drawRect(
                                brush = Brush.linearGradient(
                                    0.00f to Color.Black.copy(alpha = 0.12f * shadowEnvelope),
                                    0.45f to Color.Black.copy(alpha = 0.035f * shadowEnvelope),
                                    1.00f to Color.Transparent,
                                    start = foldMid,
                                    end = Offset(
                                        foldMid.x - n.x * creaseWidth,
                                        foldMid.y - n.y * creaseWidth,
                                    ),
                                ),
                            )
                        }
                    }
                }

                // 3. Curled-over backside face + soft floating drop shadow onto the unfolded page
                if (geom.hasPeeled && geom.maxBackThickness > 1f && shadowEnvelope > 0.002f) {
                    val backWidth = geom.maxBackThickness.coerceAtLeast(14.dp.toPx())

                    // Soft multi-pass shadow beneath the lifted curled-over flap
                    val shadowOffsets = floatArrayOf(11.dp.toPx(), 6.dp.toPx(), 2.5.dp.toPx())
                    val shadowAlphas = floatArrayOf(0.035f, 0.06f, 0.095f)
                    for (i in shadowOffsets.indices) {
                        val shift = shadowOffsets[i] * shadowEnvelope
                        val shadowPath = Path().apply {
                            addPath(
                                geom.curledBackPath,
                                Offset(-n.x * shift, -n.y * shift + shift * 0.16f),
                            )
                        }
                        drawPath(
                            path = shadowPath,
                            color = Color.Black.copy(alpha = shadowAlphas[i] * shadowEnvelope),
                        )
                    }

                    // Draw reflected backside content blended with DiaryPageBg (~84% paper opacity)
                    clipPath(geom.curledBackPath) {
                        // Opaque paper base
                        drawRect(color = DiaryPageBg)

                        // Reflected turning page faintly bleeding through the paper backside (~16%)
                        val bitmap = capturedTurningBitmap
                        if (bitmap != null) {
                            withTransform({
                                transform(geom.reflectionMatrix)
                            }) {
                                drawImage(
                                    image = bitmap,
                                    dstSize = IntSize(
                                        size.width.roundToInt().coerceAtLeast(1),
                                        size.height.roundToInt().coerceAtLeast(1),
                                    ),
                                    alpha = PAPER_BACK_BLEED_ALPHA,
                                )
                            }
                        }

                        // Cylindrical 3D shading gradient perpendicular to the fold axis:
                        // darker inner crease -> bright specular paper ridge -> gentle outer edge shade
                        val backEnd = Offset(
                            foldMid.x - n.x * backWidth,
                            foldMid.y - n.y * backWidth,
                        )
                        drawRect(
                            brush = Brush.linearGradient(
                                0.00f to Color(0xFF9BA2AE).copy(alpha = 0.44f * shadowEnvelope),
                                0.07f to Color(0xFFDCE0E8).copy(alpha = 0.24f * shadowEnvelope),
                                0.20f to Color.White.copy(alpha = 0.62f * shadowEnvelope),
                                0.44f to Color(0xFFF6F7FA).copy(alpha = 0.25f * shadowEnvelope),
                                0.80f to Color(0xFFE4E7EE).copy(alpha = 0.48f * shadowEnvelope),
                                1.00f to Color(0xFFCFD4DE).copy(alpha = 0.62f * shadowEnvelope),
                                start = foldMid,
                                end = backEnd,
                            ),
                        )

                        // Tight curved-ridge specular band along the fold bend for cylindrical 3D depth
                        val ridgeWidth = minOf(backWidth, 30.dp.toPx()).coerceAtLeast(1f)
                        drawRect(
                            brush = Brush.linearGradient(
                                0.00f to Color.Black.copy(alpha = 0.18f * shadowEnvelope),
                                0.26f to Color.Black.copy(alpha = 0.04f * shadowEnvelope),
                                0.56f to Color.White.copy(alpha = 0.42f * shadowEnvelope),
                                1.00f to Color.Transparent,
                                start = foldMid,
                                end = Offset(
                                    foldMid.x - n.x * ridgeWidth,
                                    foldMid.y - n.y * ridgeWidth,
                                ),
                            ),
                        )
                    }

                    // Crisp subtle paper edge outline around the curled flap
                    drawPath(
                        path = geom.curledBackPath,
                        color = Color(0xFFC5CBD6).copy(alpha = 0.85f * shadowEnvelope),
                        style = Stroke(
                            width = 0.9.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawCapturedPage(
    bitmap: ImageBitmap?,
    fallbackLayer: GraphicsLayer?,
    alpha: Float,
) {
    if (bitmap != null) {
        drawImage(
            image = bitmap,
            dstSize = IntSize(
                size.width.roundToInt().coerceAtLeast(1),
                size.height.roundToInt().coerceAtLeast(1),
            ),
            alpha = alpha,
        )
    } else if (fallbackLayer != null) {
        drawLayer(fallbackLayer)
    }
}
