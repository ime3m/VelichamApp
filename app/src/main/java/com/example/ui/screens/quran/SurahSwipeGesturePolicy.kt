package com.example.ui.screens.quran

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.example.domain.model.QuranCatalog
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Physical screen-space direction of a horizontal Surah navigation swipe.
 *
 * Strictly independent of RTL Arabic text rendering:
 * - Swiping left (finger moving right-to-left, negative dx) advances to the NEXT Surah.
 * - Swiping right (finger moving left-to-right, positive dx) returns to the PREVIOUS Surah.
 */
enum class SurahSwipeDirection {
    NEXT,
    PREVIOUS
}

/**
 * Pure, deterministic gesture disambiguation and boundary rules for Surah horizontal swiping.
 */
object SurahSwipeGesturePolicy {

    const val MIN_SWIPE_DISTANCE_DP = 56f
    const val MAX_SWIPE_DISTANCE_DP = 76f
    const val CONTAINER_WIDTH_FRACTION = 0.22f
    const val MIN_FLING_DISTANCE_DP = 30f
    const val MIN_FLING_VELOCITY_DP_PER_SEC = 520f
    const val AXIS_LOCK_HORIZONTAL_RATIO = 1.6f
    const val AXIS_LOCK_VERTICAL_RATIO = 1.15f
    const val RELEASE_HORIZONTAL_RATIO = 1.4f
    const val NAVIGATION_COOLDOWN_MS = 180L

    /**
     * Evaluates whether a completed horizontal drag should trigger a Surah change.
     *
     * Returns [SurahSwipeDirection.NEXT] on left swipe (`totalDxPx < 0`),
     * [SurahSwipeDirection.PREVIOUS] on right swipe (`totalDxPx > 0`),
     * or `null` if the gesture was vertical, diagonal, too short, or cancelled by direction reversal.
     */
    fun evaluateSwipe(
        totalDxPx: Float,
        totalDyPx: Float,
        velocityXPxPerSec: Float,
        containerWidthPx: Float,
        density: Float
    ): SurahSwipeDirection? {
        val safeDensity = density.coerceAtLeast(0.5f)
        val absDx = abs(totalDxPx)
        val absDy = abs(totalDyPx)

        // Never trigger during vertical or diagonal scrolling
        if (absDx <= absDy * RELEASE_HORIZONTAL_RATIO) {
            return null
        }

        val minDistPx = MIN_SWIPE_DISTANCE_DP * safeDensity
        val maxDistPx = MAX_SWIPE_DISTANCE_DP * safeDensity
        val widthBasedDistPx = if (containerWidthPx > 0f) {
            (containerWidthPx * CONTAINER_WIDTH_FRACTION).coerceIn(minDistPx, maxDistPx)
        } else {
            minDistPx
        }

        val minFlingDistPx = MIN_FLING_DISTANCE_DP * safeDensity
        val minFlingVelocityPx = MIN_FLING_VELOCITY_DP_PER_SEC * safeDensity

        val distanceTriggered = absDx >= widthBasedDistPx
        val velocityMatchesDirection =
            (totalDxPx < 0f && velocityXPxPerSec <= -minFlingVelocityPx) ||
                (totalDxPx > 0f && velocityXPxPerSec >= minFlingVelocityPx)
        val flingTriggered = absDx >= minFlingDistPx && velocityMatchesDirection

        if (!distanceTriggered && !flingTriggered) {
            return null
        }

        // Prevent misfire if user reversed direction sharply right before lifting finger
        if (distanceTriggered && abs(velocityXPxPerSec) > minFlingVelocityPx * 0.75f) {
            val reversed = (totalDxPx < 0f && velocityXPxPerSec > 0f) ||
                (totalDxPx > 0f && velocityXPxPerSec < 0f)
            if (reversed) return null
        }

        return if (totalDxPx < 0f) {
            SurahSwipeDirection.NEXT
        } else {
            SurahSwipeDirection.PREVIOUS
        }
    }

    /**
     * Resolves the next valid Surah number within `1..114`, returning `null` at boundaries.
     */
    fun resolveTargetSurah(
        currentSurahNumber: Int,
        direction: SurahSwipeDirection
    ): Int? {
        val safeCurrent = currentSurahNumber.coerceIn(1, QuranCatalog.TOTAL_SURAHS)
        return when (direction) {
            SurahSwipeDirection.NEXT -> if (safeCurrent < QuranCatalog.TOTAL_SURAHS) safeCurrent + 1 else null
            SurahSwipeDirection.PREVIOUS -> if (safeCurrent > 1) safeCurrent - 1 else null
        }
    }

    /**
     * Classifies axis lock once pointer movement exceeds touch slop.
     * Returns +1 for horizontal lock, -1 for vertical lock, or 0 if still undecided.
     */
    fun classifyAxisLock(
        totalDxPx: Float,
        totalDyPx: Float,
        touchSlopPx: Float
    ): Int {
        val absDx = abs(totalDxPx)
        val absDy = abs(totalDyPx)
        if (absDy > touchSlopPx && absDy * AXIS_LOCK_VERTICAL_RATIO >= absDx) {
            return -1
        }
        if (absDx > touchSlopPx && absDx > absDy * AXIS_LOCK_HORIZONTAL_RATIO) {
            return 1
        }
        return 0
    }
}

/**
 * Conflict-free horizontal Surah swipe modifier for Continuous Scrolling Mode.
 *
 * - Never intercepts vertical scrolling in LazyColumn or child clicks / text selection.
 * - Uses physical screen coordinates so RTL Arabic text never reverses swipe direction.
 * - Produces zero colored overlays or flashes; applies only a subtle damped horizontal shift.
 * - Fires at most ONE navigation callback per completed swipe gesture.
 */
fun Modifier.surahSwipeNavigation(
    enabled: Boolean,
    canSwipePrevious: Boolean,
    canSwipeNext: Boolean,
    onNavigateNext: () -> Unit,
    onNavigatePrevious: () -> Unit
): Modifier = composed {
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val dragOffsetX = remember { Animatable(0f) }
    var containerWidthPx by remember { mutableLongStateOf(0L) }
    var lastNavigationTimeMs by remember { mutableLongStateOf(0L) }

    val latestEnabled by rememberUpdatedState(enabled)
    val latestCanPrev by rememberUpdatedState(canSwipePrevious)
    val latestCanNext by rememberUpdatedState(canSwipeNext)
    val latestOnNext by rememberUpdatedState(onNavigateNext)
    val latestOnPrev by rememberUpdatedState(onNavigatePrevious)

    this
        .onSizeChanged { size -> containerWidthPx = size.width.toLong() }
        .graphicsLayer {
            translationX = dragOffsetX.value
        }
        .pointerInput(Unit) {
            val touchSlopPx = viewConfiguration.touchSlop
            val maxVisualOffsetPx = 42f * density
            val boundaryVisualOffsetPx = 10f * density

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!latestEnabled) return@awaitEachGesture

                val pointerId = down.id
                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, down.position)

                var totalDx = 0f
                var totalDy = 0f
                var axisLock = 0 // 0 = undecided, 1 = horizontal, -1 = vertical
                var aborted = false

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)

                    // Cancel on multi-touch (e.g. pinch/zoom)
                    val pressedCount = event.changes.count { it.pressed }
                    if (pressedCount > 1) {
                        aborted = true
                        break
                    }

                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break

                    if (!change.pressed) {
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        if (axisLock == 1) {
                            change.consume()
                        }
                        break
                    }

                    // Respect child gestures (e.g., text selection handles or inner horizontal sliders)
                    if (change.isConsumed && axisLock != 1) {
                        aborted = true
                        break
                    }

                    val delta = change.positionChange()
                    totalDx += delta.x
                    totalDy += delta.y
                    velocityTracker.addPosition(change.uptimeMillis, change.position)

                    if (axisLock == 0) {
                        axisLock = SurahSwipeGesturePolicy.classifyAxisLock(
                            totalDxPx = totalDx,
                            totalDyPx = totalDy,
                            touchSlopPx = touchSlopPx
                        )
                        if (axisLock == -1) {
                            // Vertical scroll won — yield immediately to LazyColumn
                            aborted = true
                            break
                        }
                    }

                    if (axisLock == 1) {
                        change.consume()
                        val allowedInDir = if (totalDx < 0f) latestCanNext else latestCanPrev
                        val limit = if (allowedInDir) maxVisualOffsetPx else boundaryVisualOffsetPx
                        val damped = (totalDx * 0.24f).coerceIn(-limit, limit)
                        scope.launch {
                            dragOffsetX.snapTo(damped)
                        }
                    }
                }

                if (!aborted && axisLock == 1 && latestEnabled) {
                    val velocityX = runCatching { velocityTracker.calculateVelocity().x }.getOrDefault(0f)
                    val direction = SurahSwipeGesturePolicy.evaluateSwipe(
                        totalDxPx = totalDx,
                        totalDyPx = totalDy,
                        velocityXPxPerSec = velocityX,
                        containerWidthPx = containerWidthPx.toFloat(),
                        density = density
                    )
                    val now = android.os.SystemClock.uptimeMillis()
                    if (direction != null &&
                        (now - lastNavigationTimeMs) >= SurahSwipeGesturePolicy.NAVIGATION_COOLDOWN_MS
                    ) {
                        when (direction) {
                            SurahSwipeDirection.NEXT -> if (latestCanNext) {
                                lastNavigationTimeMs = now
                                latestOnNext()
                            }
                            SurahSwipeDirection.PREVIOUS -> if (latestCanPrev) {
                                lastNavigationTimeMs = now
                                latestOnPrev()
                            }
                        }
                    }
                }

                if (dragOffsetX.value != 0f) {
                    scope.launch {
                        dragOffsetX.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    }
                }
            }
        }
}
