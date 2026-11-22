package com.lpms.app.ui.diary

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DiaryPageBg
import com.lpms.app.data.DiaryDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private const val BUTTON_FLIP_DURATION_MS = 500
private const val DRAG_COMMIT_THRESHOLD = 0.35f
private const val FLING_VELOCITY_THRESHOLD_PX = 520f
private const val HORIZONTAL_AXIS_RATIO = 1.6f
private const val CAMERA_DISTANCE_MULTIPLIER = 16f

private val PaperBackGradientColors = listOf(
    Color(0xFFE7E9EE),
    Color(0xFFF6F7F9),
    Color(0xFFFFFFFF),
    Color(0xFFF2F3F6),
    Color(0xFFE3E6EC),
)

enum class FlipDirection {
    FORWARD,
    BACKWARD,
}

data class FlipSession(
    val direction: FlipDirection,
    val fromDate: String,
    val toDate: String,
)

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

    val angle = Animatable(0f)

    internal var containerWidthPx by mutableFloatStateOf(1f)
    private var animationJob: Job? = null
    private var isDragging by mutableStateOf(false)

    val isFlipping: Boolean
        get() = activeSession != null

    /**
     * Date shown in the fixed DiaryHeader so the header reflects the destination
     * once the turning page passes 90 degrees.
     */
    val headerDate: String
        get() {
            val session = activeSession ?: return currentDate
            val absAngle = abs(angle.value)
            return when (session.direction) {
                FlipDirection.FORWARD -> if (absAngle >= 90f) session.toDate else session.fromDate
                FlipDirection.BACKWARD -> if (absAngle < 90f) session.toDate else session.fromDate
            }
        }

    fun snapToDate(targetDate: String) {
        animationJob?.cancel()
        animationJob = null
        isDragging = false
        activeSession = null
        currentDate = targetDate
        scope.launch {
            angle.snapTo(0f)
        }
    }

    fun flipToDate(
        targetDate: String,
        durationMs: Int = BUTTON_FLIP_DURATION_MS,
    ) {
        if (targetDate == currentDate && activeSession == null) return

        if (!animationEnabled) {
            animationJob?.cancel()
            animationJob = null
            isDragging = false
            activeSession = null
            currentDate = targetDate
            scope.launch {
                angle.snapTo(0f)
            }
            if (hapticEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            return
        }

        if (activeSession != null && !isDragging) {
            animationJob?.cancel()
            activeSession?.let { pending ->
                currentDate = pending.toDate
            }
            activeSession = null
        }
        if (targetDate == currentDate) {
            scope.launch { angle.snapTo(0f) }
            return
        }

        val direction = if (targetDate > currentDate) {
            FlipDirection.FORWARD
        } else {
            FlipDirection.BACKWARD
        }
        val session = FlipSession(
            direction = direction,
            fromDate = currentDate,
            toDate = targetDate,
        )
        val startAngle = if (direction == FlipDirection.FORWARD) 0f else -180f
        val endAngle = if (direction == FlipDirection.FORWARD) -180f else 0f

        animationJob?.cancel()
        isDragging = false
        activeSession = session
        animationJob = scope.launch {
            angle.snapTo(startAngle)
            angle.animateTo(
                targetValue = endAngle,
                animationSpec = tween(
                    durationMillis = durationMs,
                    easing = FastOutSlowInEasing,
                ),
            )
            // Subtle physical page-settle spring bounce at the end of the turn
            if (direction == FlipDirection.BACKWARD) {
                angle.snapTo(-4.5f)
                angle.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            } else {
                angle.snapTo(-175.5f)
                angle.animateTo(
                    targetValue = -180f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            }
            completeFlip(session.toDate)
        }
    }

    fun flipNext() {
        flipToDate(DiaryDate.addDays(currentDate, 1), durationMs = BUTTON_FLIP_DURATION_MS)
    }

    fun flipPrevious() {
        flipToDate(DiaryDate.addDays(currentDate, -1), durationMs = BUTTON_FLIP_DURATION_MS)
    }

    internal fun onDragDelta(dragAmountPx: Float) {
        if (dragAmountPx == 0f) return
        val width = containerWidthPx.coerceAtLeast(1f)

        var session = activeSession
        if (session == null) {
            animationJob?.cancel()
            val direction = if (dragAmountPx < 0f) FlipDirection.FORWARD else FlipDirection.BACKWARD
            val targetDate = if (direction == FlipDirection.FORWARD) {
                DiaryDate.addDays(currentDate, 1)
            } else {
                DiaryDate.addDays(currentDate, -1)
            }
            session = FlipSession(
                direction = direction,
                fromDate = currentDate,
                toDate = targetDate,
            )
            activeSession = session
            isDragging = true
            val initial = if (direction == FlipDirection.FORWARD) 0f else -180f
            val deltaDegrees = (dragAmountPx / width) * 180f
            val nextAngle = (initial + deltaDegrees).coerceIn(-180f, 0f)
            animationJob?.cancel()
            animationJob = scope.launch {
                angle.snapTo(nextAngle)
            }
            return
        }

        isDragging = true
        val deltaDegrees = (dragAmountPx / width) * 180f
        val nextAngle = (angle.value + deltaDegrees).coerceIn(-180f, 0f)
        animationJob?.cancel()
        animationJob = scope.launch {
            angle.snapTo(nextAngle)
        }
    }

    internal fun onDragEnd(velocityX: Float) {
        val session = activeSession ?: return
        isDragging = false
        val currentAngle = angle.value

        val progress = when (session.direction) {
            FlipDirection.FORWARD -> (-currentAngle / 180f).coerceIn(0f, 1f)
            FlipDirection.BACKWARD -> ((180f + currentAngle) / 180f).coerceIn(0f, 1f)
        }
        val isFastFlingInDirection = when (session.direction) {
            FlipDirection.FORWARD -> velocityX < -FLING_VELOCITY_THRESHOLD_PX
            FlipDirection.BACKWARD -> velocityX > FLING_VELOCITY_THRESHOLD_PX
        }
        val shouldComplete = progress > DRAG_COMMIT_THRESHOLD || isFastFlingInDirection

        if (!animationEnabled) {
            animationJob?.cancel()
            animationJob = scope.launch {
                if (shouldComplete) {
                    completeFlip(session.toDate)
                } else {
                    cancelFlip()
                }
            }
            return
        }

        val targetAngle = when {
            shouldComplete && session.direction == FlipDirection.FORWARD -> -180f
            shouldComplete && session.direction == FlipDirection.BACKWARD -> 0f
            !shouldComplete && session.direction == FlipDirection.FORWARD -> 0f
            else -> -180f
        }

        animationJob?.cancel()
        animationJob = scope.launch {
            if (shouldComplete) {
                val remainingFraction = (abs(targetAngle - currentAngle) / 180f).coerceIn(0.15f, 1f)
                val duration = (BUTTON_FLIP_DURATION_MS * remainingFraction)
                    .roundToInt()
                    .coerceIn(150, BUTTON_FLIP_DURATION_MS)
                angle.animateTo(
                    targetValue = targetAngle,
                    animationSpec = tween(
                        durationMillis = duration,
                        easing = FastOutSlowInEasing,
                    ),
                )
                // Gentle settle bounce at completion
                val bounceStart = if (targetAngle == 0f) -3.5f else -176.5f
                angle.snapTo(bounceStart)
                angle.animateTo(
                    targetValue = targetAngle,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
                completeFlip(session.toDate)
            } else {
                // Spring back smoothly when drag did not reach 35% threshold
                angle.animateTo(
                    targetValue = targetAngle,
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
        angle.snapTo(0f)
        if (hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    private suspend fun cancelFlip() {
        activeSession = null
        isDragging = false
        angle.snapTo(0f)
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
 * Horizontal drag gesture modifier for dedicated flip zones (page header and side margins).
 */
fun Modifier.bookFlipDragZone(
    state: BookFlipState,
    enabled: Boolean,
): Modifier = this.pointerInput(state, enabled) {
    if (!enabled) return@pointerInput
    val velocityTracker = VelocityTracker()
    detectHorizontalDragGestures(
        onDragStart = {
            velocityTracker.resetTracking()
        },
        onDragEnd = {
            val vx = velocityTracker.calculateVelocity().x
            state.onDragEnd(vx)
        },
        onDragCancel = {
            state.onDragCancel()
        },
        onHorizontalDrag = { change, dragAmount ->
            velocityTracker.addPosition(change.uptimeMillis, change.position)
            change.consume()
            state.onDragDelta(dragAmount)
        },
    )
}

/**
 * Table-friendly horizontal swipe detector: never blocks vertical LazyColumn scrolling
 * or cell taps/typing; only takes over when the drag is clearly horizontal.
 */
private fun Modifier.clearlyHorizontalBookSwipe(
    state: BookFlipState,
    enabled: Boolean,
): Modifier = this.pointerInput(state, enabled) {
    if (!enabled) return@pointerInput
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var totalDx = 0f
        var totalDy = 0f
        var lockedHorizontal = false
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

            val delta = change.positionChange()
            if (!lockedHorizontal) {
                totalDx += delta.x
                totalDy += delta.y
                val absDx = abs(totalDx)
                val absDy = abs(totalDy)
                if (absDy > touchSlop && absDy >= absDx) {
                    // Clearly vertical -> leave untouched for LazyColumn vertical scroll
                    break
                }
                if (absDx > touchSlop && absDx > absDy * HORIZONTAL_AXIS_RATIO) {
                    lockedHorizontal = true
                    velocityTracker.resetTracking()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    state.onDragDelta(totalDx)
                }
            } else {
                velocityTracker.addPosition(change.uptimeMillis, change.position)
                if (delta.x != 0f) {
                    change.consume()
                    state.onDragDelta(delta.x)
                }
            }
        }
    }
}

/**
 * Renders strictly ONE opaque white page when idle, and strictly TWO opaque white layers
 * during a left-hinged 3D page-turn flip (with paper-textured back side past 90 degrees).
 */
@Composable
fun BookPageFlipContainer(
    state: BookFlipState,
    gesturesEnabled: Boolean,
    modifier: Modifier = Modifier,
    pageContent: @Composable (pageDate: String) -> Unit,
) {
    val density = LocalDensity.current.density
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
            }
            .clearlyHorizontalBookSwipe(
                state = state,
                enabled = gesturesEnabled,
            ),
    ) {
        if (session == null) {
            // Idle: ONLY ONE opaque page layer — zero overlays, zero shadows, zero rotation
            key(state.currentDate) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DiaryPageBg),
                ) {
                    pageContent(state.currentDate)
                }
            }
        } else {
            val currentAngle = state.angle.value
            val absAngle = abs(currentAngle)

            // Forward: top turns away (fromDate), revealing destination (toDate) below
            // Backward: previous page (toDate) folds back from -180..0 over current page (fromDate) below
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

            // Faint cast shadow on the underneath page, peaking at 90 degrees and fading cleanly to 0
            val castStrength = sin(Math.toRadians(absAngle.toDouble())).toFloat().coerceIn(0f, 1f)

            // Layer 1 (Bottom): Opaque white destination / underneath page
            key(bottomDate) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DiaryPageBg),
                ) {
                    pageContent(bottomDate)

                    if (castStrength > 0.005f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to Color.Black.copy(alpha = 0.22f * castStrength),
                                        0.32f to Color.Black.copy(alpha = 0.08f * castStrength),
                                        0.68f to Color.Transparent,
                                    ),
                                ),
                        )
                    }
                }
            }

            // Layer 2 (Top): Turning page hinged at LEFT edge (0..90 front face, 90..180 paper back face)
            key(topDate) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationY = currentAngle
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            cameraDistance = CAMERA_DISTANCE_MULTIPLIER * density
                            clip = true
                        }
                        .background(DiaryPageBg),
                ) {
                    if (absAngle < 90f) {
                        val foldStrength = (absAngle / 90f).coerceIn(0f, 1f)
                        pageContent(topDate)

                        // Soft shadow gradient on the turning page near the left fold
                        if (foldStrength > 0.005f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            0.0f to Color.Black.copy(alpha = 0.24f * foldStrength),
                                            0.26f to Color.Black.copy(alpha = 0.09f * foldStrength),
                                            0.82f to Color.Transparent,
                                            1.0f to Color.Black.copy(alpha = 0.06f * foldStrength),
                                        ),
                                    ),
                            )
                        }
                    } else {
                        // Back side of the turning page (> 90 degrees): plain opaque white with light grey paper gradient
                        val backShade = ((180f - absAngle) / 90f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(colors = PaperBackGradientColors),
                                )
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to Color.Black.copy(alpha = 0.16f * backShade),
                                        0.35f to Color.Transparent,
                                        1.0f to Color.Black.copy(alpha = 0.06f * backShade),
                                    ),
                                ),
                        )
                    }
                }
            }
        }

        // Dedicated left and right page margin swipe zones (never interfere with table typing or vertical scroll)
        if (gesturesEnabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(16.dp)
                    .bookFlipDragZone(state = state, enabled = true),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(16.dp)
                    .bookFlipDragZone(state = state, enabled = true),
            )
        }
    }
}
