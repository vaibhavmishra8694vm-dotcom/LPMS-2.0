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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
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

private const val PAGE_CURL_DURATION_MS = 450
private const val FADE_FALLBACK_DURATION_MS = 180
private const val DRAG_COMMIT_THRESHOLD = 0.35f
private const val FLING_VELOCITY_THRESHOLD_PX = 520f
private const val HORIZONTAL_AXIS_RATIO = 1.6f
private const val DEFAULT_AUTO_CURL_TILT = 0.52f

enum class FlipDirection {
    FORWARD,
    BACKWARD,
}

data class FlipSession(
    val direction: FlipDirection,
    val fromDate: String,
    val toDate: String,
    val isFadeOnly: Boolean = false,
)

/**
 * Pure 2D geometric representation of a book page curled across a fold line [topFoldX, bottomFoldX]
 * viewed straight from the front (flat, top-down, zero rotationY / 3D perspective).
 */
private data class CurlGeometry(
    val unfoldedPath: Path,
    val peeledPath: Path,
    val curledBackPath: Path,
    val foldMid: Offset,
    val normal: Offset,
    val maxBackThickness: Float,
    val hasUnfolded: Boolean,
    val hasPeeled: Boolean,
)

private fun computeCurlGeometry(
    width: Float,
    height: Float,
    progress: Float,
    tilt: Float,
): CurlGeometry {
    val p = progress.coerceIn(0f, 1f)
    val clampedTilt = tilt.coerceIn(-1f, 1f)
    val slant = abs(clampedTilt) * width * 0.46f

    // Sweep both top & bottom fold intercepts so:
    //  - at p = 0: both >= width (entire page flat/unfolded)
    //  - at p = 1: both <= 0 (entire page curled past the left binding)
    //  - tilt > 0: bottom-right corner lifts first (diagonal curl)
    //  - tilt == 0: straight vertical curl
    //  - tilt < 0: top-right corner lifts first (top-diagonal curl)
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
    // Unit normal pointing from unfolded (left) side toward peeled/revealed (right) side
    val normal = Offset(dirY / dirLen, -dirX / dirLen)

    fun signedDist(pt: Offset): Float =
        (pt.x - foldTop.x) * normal.x + (pt.y - foldTop.y) * normal.y

    val rect = listOf(
        Offset(0f, 0f),
        Offset(width, 0f),
        Offset(width, height),
        Offset(0f, height),
    )

    val unfoldedPoly = clipPolygonHalfPlane(rect, ::signedDist, keepNonPositive = true)
    val peeledPoly = clipPolygonHalfPlane(rect, ::signedDist, keepNonPositive = false)

    // Reflect the lifted right portion across the fold line to form the curled back-of-paper flap
    var maxBackThickness = 0f
    val curledBackPoly = peeledPoly.map { pt ->
        val d = signedDist(pt).coerceAtLeast(0f)
        if (d > maxBackThickness) maxBackThickness = d
        Offset(
            x = pt.x - 2f * d * normal.x,
            y = pt.y - 2f * d * normal.y,
        )
    }

    val foldMid = Offset((topFoldX + bottomFoldX) * 0.5f, height * 0.5f)

    return CurlGeometry(
        unfoldedPath = polygonToPath(unfoldedPoly),
        peeledPath = polygonToPath(peeledPoly),
        curledBackPath = polygonToPath(curledBackPoly),
        foldMid = foldMid,
        normal = normal,
        maxBackThickness = maxBackThickness,
        hasUnfolded = unfoldedPoly.size >= 3,
        hasPeeled = peeledPoly.size >= 3,
    )
}

/**
 * Sutherland-Hodgman clipping of a convex polygon against a single linear half-plane.
 */
private fun clipPolygonHalfPlane(
    poly: List<Offset>,
    signedDist: (Offset) -> Float,
    keepNonPositive: Boolean,
): List<Offset> {
    if (poly.isEmpty()) return emptyList()
    val result = ArrayList<Offset>(poly.size + 2)
    val count = poly.size
    for (i in 0 until count) {
        val a = poly[i]
        val b = poly[(i + 1) % count]
        val dA = signedDist(a)
        val dB = signedDist(b)
        val inA = if (keepNonPositive) dA <= 0f else dA >= 0f
        val inB = if (keepNonPositive) dB <= 0f else dB >= 0f

        when {
            inA && inB -> result.add(b)
            inA && !inB -> {
                val denom = dA - dB
                if (abs(denom) > 1e-5f) {
                    val t = (dA / denom).coerceIn(0f, 1f)
                    result.add(Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t))
                }
            }
            !inA && inB -> {
                val denom = dA - dB
                if (abs(denom) > 1e-5f) {
                    val t = (dA / denom).coerceIn(0f, 1f)
                    result.add(Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t))
                }
                result.add(b)
            }
        }
    }
    return result
}

private fun polygonToPath(points: List<Offset>): Path {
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
 * Maps a touch vertical fraction [0..1] to a smooth curl tilt in [-1..1]:
 *  - middle band (0.36..0.64): 0f -> straight vertical curl
 *  - bottom band (> 0.64): ramps smoothly to +1f -> bottom-right diagonal corner curl
 *  - top band (< 0.36): ramps smoothly to -1f -> top-right diagonal corner curl
 */
private fun computeTiltFromTouchY(touchYFraction: Float): Float {
    val y = touchYFraction.coerceIn(0f, 1f)
    return when {
        y > 0.62f -> ((y - 0.62f) / 0.30f).coerceIn(0f, 1f)
        y < 0.38f -> -((0.38f - y) / 0.30f).coerceIn(0f, 1f)
        else -> 0f
    }
}

@Stable
class BookFlipState(
    initialDate: String,
    private val scope: CoroutineScope,
    private val haptic: HapticFeedback,
    animationEnabled: Boolean = true,
    hapticEnabled: Boolean = true,
) {
    var currentDate by mutableStateOf(initialDate)
        private set

    var activeSession by mutableStateOf<FlipSession?>(null)
        private set

    var animationEnabled: Boolean = animationEnabled
    var hapticEnabled: Boolean = hapticEnabled

    /**
     * Normalized state of the TOP page layer in [0f..1f]:
     *  - 0f: top page lies 100% flat on screen
     *  - 1f: top page is 100% curled past the left binding, revealing bottom page
     * For fade-only mode (animationEnabled == false): 0f -> 1f fades fromDate out to reveal toDate.
     */
    val curlProgress = Animatable(0f)

    /**
     * Diagonal tilt in [-1f..1f]: 0 = vertical curl, +1 = bottom-right corner curl, -1 = top-right curl.
     */
    val curlTilt = Animatable(0f)

    internal var containerWidthPx by mutableFloatStateOf(1f)
    internal var containerHeightPx by mutableFloatStateOf(1f)

    private var animationJob: Job? = null
    private var isDragging by mutableStateOf(false)

    val isFlipping: Boolean
        get() = activeSession != null

    /**
     * Date displayed in the fixed DiaryHeader; updates once the curl passes midpoint.
     */
    val headerDate: String
        get() {
            val session = activeSession ?: return currentDate
            val p = curlProgress.value
            if (session.isFadeOnly) {
                return if (p >= 0.5f) session.toDate else session.fromDate
            }
            return when (session.direction) {
                FlipDirection.FORWARD -> if (p >= 0.5f) session.toDate else session.fromDate
                FlipDirection.BACKWARD -> if (p < 0.5f) session.toDate else session.fromDate
            }
        }

    fun snapToDate(targetDate: String) {
        animationJob?.cancel()
        animationJob = null
        isDragging = false
        activeSession = null
        currentDate = targetDate
        scope.launch {
            curlProgress.snapTo(0f)
            curlTilt.snapTo(0f)
        }
    }

    fun flipToDate(
        targetDate: String,
        durationMs: Int = PAGE_CURL_DURATION_MS,
    ) {
        if (targetDate == currentDate && activeSession == null) return

        // If an automated transition is already running, commit its target first so rapid taps chain cleanly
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
            FlipDirection.FORWARD
        } else {
            FlipDirection.BACKWARD
        }

        if (!animationEnabled) {
            // Settings toggle Off -> clean simple fade fallback
            val session = FlipSession(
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
                completeFlip(session.toDate)
            }
            return
        }

        val session = FlipSession(
            direction = direction,
            fromDate = currentDate,
            toDate = targetDate,
            isFadeOnly = false,
        )
        val startProgress = if (direction == FlipDirection.FORWARD) 0f else 1f
        val endProgress = if (direction == FlipDirection.FORWARD) 1f else 0f
        val mainDuration = (durationMs * 0.88f).roundToInt().coerceAtLeast(140)
        val preSettleTarget = if (direction == FlipDirection.FORWARD) 0.985f else 0.015f

        animationJob?.cancel()
        isDragging = false
        activeSession = session
        animationJob = scope.launch {
            curlProgress.snapTo(startProgress)
            curlTilt.snapTo(DEFAULT_AUTO_CURL_TILT)
            curlProgress.animateTo(
                targetValue = preSettleTarget,
                animationSpec = tween(
                    durationMillis = mainDuration,
                    easing = FastOutSlowInEasing,
                ),
            )
            // Tiny gentle paper-settle finish without overshooting or flashing a ghost sliver
            curlProgress.animateTo(
                targetValue = endProgress,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
            completeFlip(session.toDate)
        }
    }

    fun flipNext() {
        flipToDate(DiaryDate.addDays(currentDate, 1), durationMs = PAGE_CURL_DURATION_MS)
    }

    fun flipPrevious() {
        flipToDate(DiaryDate.addDays(currentDate, -1), durationMs = PAGE_CURL_DURATION_MS)
    }

    internal fun onDragDelta(
        dragAmountPx: Float,
        touchYFraction: Float?,
    ) {
        if (dragAmountPx == 0f) return
        val width = containerWidthPx.coerceAtLeast(1f)
        val desiredTilt = touchYFraction?.let(::computeTiltFromTouchY) ?: 0f

        var session = activeSession
        if (session == null) {
            animationJob?.cancel()
            val direction = if (dragAmountPx < 0f) FlipDirection.FORWARD else FlipDirection.BACKWARD
            val targetDate = if (direction == FlipDirection.FORWARD) {
                DiaryDate.addDays(currentDate, 1)
            } else {
                DiaryDate.addDays(currentDate, -1)
            }
            val fadeOnly = !animationEnabled
            session = FlipSession(
                direction = direction,
                fromDate = currentDate,
                toDate = targetDate,
                isFadeOnly = fadeOnly,
            )
            activeSession = session
            isDragging = true

            val initial = when {
                fadeOnly -> 0f
                direction == FlipDirection.FORWARD -> 0f
                else -> 1f
            }
            val deltaProgress = if (fadeOnly) {
                val signed = if (direction == FlipDirection.FORWARD) -dragAmountPx else dragAmountPx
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
            val signed = if (session.direction == FlipDirection.FORWARD) -dragAmountPx else dragAmountPx
            signed / width
        } else {
            -dragAmountPx / width
        }
        val nextProgress = (curlProgress.value + deltaProgress).coerceIn(0f, 1f)
        // Smoothly follow vertical finger movement while dragging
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
            session.direction == FlipDirection.FORWARD -> currentP
            else -> 1f - currentP
        }.coerceIn(0f, 1f)

        val isFastFlingInDirection = when (session.direction) {
            FlipDirection.FORWARD -> velocityX < -FLING_VELOCITY_THRESHOLD_PX
            FlipDirection.BACKWARD -> velocityX > FLING_VELOCITY_THRESHOLD_PX
        }
        val shouldComplete = completionFraction > DRAG_COMMIT_THRESHOLD || isFastFlingInDirection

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
                    completeFlip(session.toDate)
                } else {
                    cancelFlip()
                }
            }
            return
        }

        val targetP = when {
            shouldComplete && session.direction == FlipDirection.FORWARD -> 1f
            shouldComplete && session.direction == FlipDirection.BACKWARD -> 0f
            !shouldComplete && session.direction == FlipDirection.FORWARD -> 0f
            else -> 1f
        }

        animationJob?.cancel()
        animationJob = scope.launch {
            if (shouldComplete) {
                val remaining = abs(targetP - currentP).coerceIn(0.12f, 1f)
                val mainDuration = (PAGE_CURL_DURATION_MS * remaining * 0.88f)
                    .roundToInt()
                    .coerceIn(120, PAGE_CURL_DURATION_MS)
                val preSettle = if (targetP == 1f) {
                    maxOf(currentP, 0.985f)
                } else {
                    minOf(currentP, 0.015f)
                }
                curlProgress.animateTo(
                    targetValue = preSettle,
                    animationSpec = tween(
                        durationMillis = mainDuration,
                        easing = FastOutSlowInEasing,
                    ),
                )
                curlProgress.animateTo(
                    targetValue = targetP,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
                completeFlip(session.toDate)
            } else {
                // Spring back smoothly when drag did not reach ~35% threshold
                curlProgress.animateTo(
                    targetValue = targetP,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
                cancelFlip()
            }
        }
    }

    internal fun onDragCancel() {
        onDragEnd(velocityX = 0f)
    }

    private suspend fun completeFlip(newDate: String) {
        currentDate = newDate
        activeSession = null
        isDragging = false
        curlProgress.snapTo(0f)
        curlTilt.snapTo(0f)
        if (hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    private suspend fun cancelFlip() {
        activeSession = null
        isDragging = false
        curlProgress.snapTo(0f)
        curlTilt.snapTo(0f)
    }
}

@Composable
fun rememberBookFlipState(
    initialDate: String,
    animationEnabled: Boolean = true,
    hapticEnabled: Boolean = true,
): BookFlipState {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val state = remember(scope, haptic) {
        BookFlipState(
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
 * Horizontal drag gesture modifier for dedicated curl zones (fixed DiaryHeader and page margins).
 * Only locks onto clearly horizontal drags so taps on header arrows/calendar dates still work.
 */
fun Modifier.bookFlipDragZone(
    state: BookFlipState,
    enabled: Boolean,
    useVerticalTouchForTilt: Boolean = false,
    horizontalAxisRatio: Float = HORIZONTAL_AXIS_RATIO,
    onDragFlipStart: () -> Unit = {},
): Modifier = this.pointerInput(state, enabled, useVerticalTouchForTilt, horizontalAxisRatio) {
    if (!enabled) return@pointerInput
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var totalDx = 0f
        var totalDy = 0f
        var lockedHorizontal = false
        val initialYFraction = if (useVerticalTouchForTilt && state.containerHeightPx > 1f) {
            (down.position.y / state.containerHeightPx).coerceIn(0f, 1f)
        } else {
            null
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
                // Another drag zone (e.g., edge margin) already claimed this horizontal drag
                break
            }

            val delta = change.positionChange()
            val currentYFraction = if (useVerticalTouchForTilt && state.containerHeightPx > 1f) {
                (change.position.y / state.containerHeightPx).coerceIn(0f, 1f)
            } else {
                null
            }
            val effectiveYFraction = if (initialYFraction != null && currentYFraction != null) {
                initialYFraction * 0.65f + currentYFraction * 0.35f
            } else {
                currentYFraction ?: initialYFraction
            }

            if (!lockedHorizontal) {
                totalDx += delta.x
                totalDy += delta.y
                val absDx = abs(totalDx)
                val absDy = abs(totalDy)
                if (absDy > touchSlop && absDy >= absDx) {
                    // Clearly vertical -> leave untouched for LazyColumn scrolling
                    break
                }
                if (absDx > touchSlop && absDx > absDy * horizontalAxisRatio) {
                    lockedHorizontal = true
                    onDragFlipStart()
                    velocityTracker.resetTracking()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    state.onDragDelta(totalDx, effectiveYFraction)
                }
            } else {
                velocityTracker.addPosition(change.uptimeMillis, change.position)
                if (delta.x != 0f || (useVerticalTouchForTilt && delta.y != 0f)) {
                    change.consume()
                    state.onDragDelta(delta.x, effectiveYFraction)
                }
            }
        }
    }
}

/**
 * Table-friendly horizontal swipe detector: never blocks vertical LazyColumn scrolling
 * or cell taps/typing; only engages when the drag is clearly horizontal.
 */
private fun Modifier.clearlyHorizontalBookCurl(
    state: BookFlipState,
    enabled: Boolean,
    onDragFlipStart: () -> Unit,
): Modifier = this.bookFlipDragZone(
    state = state,
    enabled = enabled,
    useVerticalTouchForTilt = true,
    onDragFlipStart = onDragFlipStart,
)

/**
 * Renders strictly ONE opaque white page when idle, and strictly TWO opaque white layers
 * during a flat front-view realistic geometric page curl (or simple fade when disabled).
 * Zero graphicsLayer rotationY — real paper fold geometry, back-of-paper gradient, curved fold
 * highlight/shadow, and cast shadow on the revealed page underneath.
 */
@Composable
fun BookPageFlipContainer(
    state: BookFlipState,
    gesturesEnabled: Boolean,
    modifier: Modifier = Modifier,
    onBeforeDragStart: () -> Unit = {},
    pageContent: @Composable (pageDate: String) -> Unit,
) {
    val session = state.activeSession

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DiaryPageBg)
            .clipToBounds()
            .onSizeChanged { size ->
                if (size.width > 0) {
                    state.containerWidthPx = size.width.toFloat()
                }
                if (size.height > 0) {
                    state.containerHeightPx = size.height.toFloat()
                }
            }
            .clearlyHorizontalBookCurl(
                state = state,
                enabled = gesturesEnabled,
                onDragFlipStart = onBeforeDragStart,
            ),
    ) {
        if (session == null) {
            // Idle: ONLY ONE opaque page layer — zero overlays, zero shadows, zero ghosts
            key(state.currentDate) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DiaryPageBg),
                ) {
                    pageContent(state.currentDate)
                }
            }
        } else if (session.isFadeOnly) {
            // Settings toggle Off: simple, clean 2-layer crossfade
            val fadeProgress = state.curlProgress.value.coerceIn(0f, 1f)

            // Layer 1 (Bottom): Opaque destination page
            key(session.toDate) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DiaryPageBg),
                ) {
                    pageContent(session.toDate)
                }
            }

            // Layer 2 (Top): Opaque outgoing page fading out smoothly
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
            // Active realistic flat front-view geometric PAGE CURL (strictly 2 opaque white layers)
            val progress = state.curlProgress.value.coerceIn(0f, 1f)
            val tilt = state.curlTilt.value.coerceIn(-1f, 1f)

            // Forward: current page (fromDate) lifts & curls right->left revealing destination (toDate) below
            // Backward: previous page (toDate) curls back left->right onto current page (fromDate) below
            val bottomDate = if (session.direction == FlipDirection.FORWARD) {
                session.toDate
            } else {
                session.fromDate
            }
            val topDate = if (session.direction == FlipDirection.FORWARD) {
                session.fromDate
            } else {
                session.toDate
            }

            // Smooth shadow envelope: 0 at both ends (0f and 1f), full strength during curl
            val sinFactor = sin(PI * progress).toFloat().coerceIn(0f, 1f)
            val shadowEnvelope = if (sinFactor > 0.001f) sinFactor.pow(0.65f) else 0f

            // Layer 1 (Bottom): Opaque white underneath page
            key(bottomDate) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DiaryPageBg),
                ) {
                    pageContent(bottomDate)
                }
            }

            // Layer 2 (Top): Opaque white curling page, clipped to the exact unfolded polygon
            key(topDate) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            if (size.width <= 0f || size.height <= 0f) return@drawWithContent
                            val geom = computeCurlGeometry(
                                width = size.width,
                                height = size.height,
                                progress = progress,
                                tilt = tilt,
                            )
                            if (geom.hasUnfolded) {
                                clipPath(geom.unfoldedPath) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                        }
                        .background(DiaryPageBg),
                ) {
                    pageContent(topDate)
                }
            }

            // Canvas overlay rendering ONLY the paper curl physics:
            //  1) Soft cast shadow on the revealed bottom page beside the fold
            //  2) Subtle crease shadow on the unfolded top page near the fold
            //  3) Soft drop shadow under the lifted flap onto the unfolded page
            //  4) Reflected curled paper-back polygon with curved roundness gradient & edge
            if (shadowEnvelope > 0.002f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (size.width <= 0f || size.height <= 0f) return@Canvas
                    val geom = computeCurlGeometry(
                        width = size.width,
                        height = size.height,
                        progress = progress,
                        tilt = tilt,
                    )
                    val n = geom.normal
                    val foldMid = geom.foldMid

                    // 1. Soft cast shadow on the underneath page (peeled side: +normal from fold)
                    if (geom.hasPeeled) {
                        val castWidth = 52.dp.toPx() * (0.35f + 0.65f * shadowEnvelope)
                        clipPath(geom.peeledPath) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    0.00f to Color.Black.copy(alpha = 0.28f * shadowEnvelope),
                                    0.22f to Color.Black.copy(alpha = 0.13f * shadowEnvelope),
                                    0.58f to Color.Black.copy(alpha = 0.04f * shadowEnvelope),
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

                    // 2. Small crease shadow on the unfolded page right along the fold (-normal)
                    if (geom.hasUnfolded) {
                        val creaseWidth = 14.dp.toPx()
                        clipPath(geom.unfoldedPath) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    0.00f to Color.Black.copy(alpha = 0.10f * shadowEnvelope),
                                    0.45f to Color.Black.copy(alpha = 0.03f * shadowEnvelope),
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

                    // 3 & 4. Curled back-of-paper flap + soft floating shadow underneath it
                    if (geom.hasPeeled && geom.maxBackThickness > 1f) {
                        val backWidth = geom.maxBackThickness.coerceAtLeast(12.dp.toPx())

                        // Soft multi-pass drop shadow cast by the lifted flap onto the unfolded page
                        val shadowOffsets = floatArrayOf(10.dp.toPx(), 6.dp.toPx(), 2.5.dp.toPx())
                        val shadowAlphas = floatArrayOf(0.035f, 0.06f, 0.09f)
                        for (idx in shadowOffsets.indices) {
                            val shift = shadowOffsets[idx] * shadowEnvelope
                            val shadowPath = Path().apply {
                                addPath(
                                    geom.curledBackPath,
                                    Offset(-n.x * shift, -n.y * shift + shift * 0.18f),
                                )
                            }
                            drawPath(
                                path = shadowPath,
                                color = Color.Black.copy(alpha = shadowAlphas[idx] * shadowEnvelope),
                            )
                        }

                        // Curled back of the paper: opaque white with light grey gradient + dark-to-light fold roundness
                        val backEnd = Offset(
                            foldMid.x - n.x * backWidth,
                            foldMid.y - n.y * backWidth,
                        )
                        drawPath(
                            path = geom.curledBackPath,
                            brush = Brush.linearGradient(
                                0.00f to Color(0xFFC2C7D1), // dark crease inside the curved fold
                                0.06f to Color(0xFFE3E6EC), // shadow fading into paper curve
                                0.18f to Color(0xFFFFFFFF), // bright curved ridge highlight
                                0.44f to Color(0xFFF9FAFC), // crisp plain white paper back
                                0.78f to Color(0xFFF0F2F6), // gentle light grey paper tone
                                1.00f to Color(0xFFE3E6ED), // subtle shaded paper edge
                                start = foldMid,
                                end = backEnd,
                            ),
                        )

                        // Subtle curved-roundness shading band right along the fold ridge
                        val ridgeWidth = minOf(backWidth, 28.dp.toPx())
                        clipPath(geom.curledBackPath) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    0.00f to Color.Black.copy(alpha = 0.16f * shadowEnvelope),
                                    0.28f to Color.Black.copy(alpha = 0.04f * shadowEnvelope),
                                    0.60f to Color.White.copy(alpha = 0.35f * shadowEnvelope),
                                    1.00f to Color.Transparent,
                                    start = foldMid,
                                    end = Offset(
                                        foldMid.x - n.x * ridgeWidth,
                                        foldMid.y - n.y * ridgeWidth,
                                    ),
                                ),
                            )
                        }

                        // Crisp subtle paper edge outline on the curled flap
                        drawPath(
                            path = geom.curledBackPath,
                            color = Color(0xFFCBD0DA).copy(alpha = 0.85f * shadowEnvelope),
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

        // Dedicated left and right page margin drag zones (never interfere with typing or vertical scroll)
        if (gesturesEnabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(16.dp)
                    .bookFlipDragZone(
                        state = state,
                        enabled = true,
                        useVerticalTouchForTilt = true,
                        horizontalAxisRatio = 1.2f,
                        onDragFlipStart = onBeforeDragStart,
                    ),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(16.dp)
                    .bookFlipDragZone(
                        state = state,
                        enabled = true,
                        useVerticalTouchForTilt = true,
                        horizontalAxisRatio = 1.2f,
                        onDragFlipStart = onBeforeDragStart,
                    ),
            )
        }
    }
}
