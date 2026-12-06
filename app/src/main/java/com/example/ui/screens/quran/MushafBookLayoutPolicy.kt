package com.example.ui.screens.quran

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.example.domain.model.QuranCatalog
import kotlin.math.max

/**
 * Device-independent representation of a Jetpack WindowManager [FoldingFeature] mapped
 * into the Mushaf Book container's local coordinate space.
 */
data class MushafHingeMetrics(
    val isSeparating: Boolean,
    val isVertical: Boolean,
    val isBookPosture: Boolean,
    val isTabletopPosture: Boolean,
    val isOccluding: Boolean,
    val hingeStartPx: Int,
    val hingeEndPx: Int,
    val hingeWidthPx: Int
)

/**
 * Resolved adaptive layout specification for the Mushaf Book reader.
 */
data class MushafBookLayoutSpec(
    val isDualPage: Boolean,
    val leftPaneWeight: Float,
    val rightPaneWeight: Float,
    val centerHingeGapDp: Float,
    val spineShadowWidthDp: Float,
    val isFoldableBookPosture: Boolean
)

/**
 * Pure, deterministic adaptive layout & 604-page RTL spread calculator for VELICHAM Mushaf Book Mode.
 *
 * Handles:
 * - Unfolded foldable devices with vertical hinges (Samsung Galaxy Z Fold, Google Pixel Fold)
 * - Tablets in portrait and landscape
 * - Landscape phones when sufficient width and height are available
 * - Regular phones in portrait (single-page view)
 * - Exact authentic 604-page Madani Mushaf spread pairing (Right = odd page, Left = even page)
 */
object MushafBookLayoutPolicy {

    const val TOTAL_PAGES: Int = QuranCatalog.TOTAL_MUSHAF_PAGES
    const val DUAL_SPREAD_COUNT: Int = TOTAL_PAGES / 2 // 302 spreads for 604 pages

    private const val MIN_FOLDABLE_DUAL_WIDTH_DP = 520f
    private const val MIN_TABLET_DUAL_WIDTH_DP = 600f
    private const val MIN_TABLET_DUAL_HEIGHT_DP = 400f
    private const val MIN_LANDSCAPE_DUAL_WIDTH_DP = 640f
    private const val MIN_LANDSCAPE_DUAL_HEIGHT_DP = 320f

    fun resolveLayoutSpec(
        containerWidthDp: Float,
        containerHeightDp: Float,
        containerWidthPx: Int,
        density: Float,
        hinge: MushafHingeMetrics?
    ): MushafBookLayoutSpec {
        val safeDensity = if (density > 0f) density else 1f
        val safeWidthPx = containerWidthPx.coerceAtLeast(1)

        // 1. Unfolded foldable device with a vertical FoldingFeature (Galaxy Z Fold, Pixel Fold, dual-screen)
        if (hinge != null && hinge.isVertical && containerWidthDp >= MIN_FOLDABLE_DUAL_WIDTH_DP) {
            val hingeStart = hinge.hingeStartPx.coerceIn(0, safeWidthPx)
            val hingeEnd = hinge.hingeEndPx.coerceIn(hingeStart, safeWidthPx)
            val leftSpacePx = hingeStart
            val rightSpacePx = (safeWidthPx - hingeEnd).coerceAtLeast(0)
            val totalUsablePx = (leftSpacePx + rightSpacePx).coerceAtLeast(1)

            val rawLeftWeight = leftSpacePx.toFloat() / totalUsablePx.toFloat()
            val hasMeaningfulHingePosition = leftSpacePx > safeWidthPx * 0.25f && rightSpacePx > safeWidthPx * 0.25f
            val leftWeight = if (hasMeaningfulHingePosition) {
                rawLeftWeight.coerceIn(0.35f, 0.65f)
            } else {
                0.5f
            }
            val rightWeight = 1f - leftWeight

            val physicalHingeDp = hinge.hingeWidthPx.toFloat() / safeDensity
            val minSafetyGap = if (hinge.isBookPosture || hinge.isOccluding) 22f else 16f
            val centerGapDp = max(physicalHingeDp + 8f, minSafetyGap)
            val spineWidthDp = max(centerGapDp + 18f, 34f)

            return MushafBookLayoutSpec(
                isDualPage = true,
                leftPaneWeight = leftWeight,
                rightPaneWeight = rightWeight,
                centerHingeGapDp = centerGapDp,
                spineShadowWidthDp = spineWidthDp,
                isFoldableBookPosture = hinge.isBookPosture
            )
        }

        // 2. Tablets & large unfolded displays without an active vertical FoldingFeature
        if (containerWidthDp >= MIN_TABLET_DUAL_WIDTH_DP && containerHeightDp >= MIN_TABLET_DUAL_HEIGHT_DP) {
            return MushafBookLayoutSpec(
                isDualPage = true,
                leftPaneWeight = 0.5f,
                rightPaneWeight = 0.5f,
                centerHingeGapDp = 16f,
                spineShadowWidthDp = 32f,
                isFoldableBookPosture = false
            )
        }

        // 3. Landscape phones / wide phablets with sufficient screen space for two readable pages
        if (containerWidthDp > containerHeightDp &&
            containerWidthDp >= MIN_LANDSCAPE_DUAL_WIDTH_DP &&
            containerHeightDp >= MIN_LANDSCAPE_DUAL_HEIGHT_DP
        ) {
            return MushafBookLayoutSpec(
                isDualPage = true,
                leftPaneWeight = 0.5f,
                rightPaneWeight = 0.5f,
                centerHingeGapDp = 12f,
                spineShadowWidthDp = 26f,
                isFoldableBookPosture = false
            )
        }

        // 4. Portrait phones and compact windows -> single authentic Mushaf page
        return MushafBookLayoutSpec(
            isDualPage = false,
            leftPaneWeight = 0f,
            rightPaneWeight = 1f,
            centerHingeGapDp = 0f,
            spineShadowWidthDp = 0f,
            isFoldableBookPosture = false
        )
    }

    fun spreadCount(isDualPage: Boolean): Int =
        if (isDualPage) DUAL_SPREAD_COUNT else TOTAL_PAGES

    /**
     * Converts a 1-based Madani Mushaf page (1..604) to its 0-based pager index.
     * In dual-page mode:
     * - Pages 1 & 2 -> spread index 0
     * - Pages 579 & 580 -> spread index 289
     * - Pages 603 & 604 -> spread index 301
     */
    fun pageToPagerIndex(pageNumber: Int, isDualPage: Boolean): Int {
        val safePage = pageNumber.coerceIn(1, TOTAL_PAGES)
        return if (isDualPage) {
            ((safePage - 1) / 2).coerceIn(0, DUAL_SPREAD_COUNT - 1)
        } else {
            (safePage - 1).coerceIn(0, TOTAL_PAGES - 1)
        }
    }

    /**
     * Returns the primary (right-hand in Arabic RTL book reading order) page for a pager index.
     * In dual-page mode, this is always the odd page (1, 3, 5, ..., 579, ..., 603).
     * In single-page mode, this is the displayed page (1..604).
     */
    fun pagerIndexToRightPage(pagerIndex: Int, isDualPage: Boolean): Int {
        val maxIndex = spreadCount(isDualPage) - 1
        val safeIdx = pagerIndex.coerceIn(0, maxIndex)
        return if (isDualPage) {
            (safeIdx * 2 + 1).coerceIn(1, TOTAL_PAGES - 1)
        } else {
            (safeIdx + 1).coerceIn(1, TOTAL_PAGES)
        }
    }

    /**
     * Returns the secondary (left-hand in Arabic RTL book reading order) page for a pager index.
     * In dual-page mode, this is always the even page (2, 4, 6, ..., 580, ..., 604).
     * In single-page mode, returns null.
     */
    fun pagerIndexToLeftPage(pagerIndex: Int, isDualPage: Boolean): Int? {
        if (!isDualPage) return null
        val safeIdx = pagerIndex.coerceIn(0, DUAL_SPREAD_COUNT - 1)
        return (safeIdx * 2 + 2).coerceIn(2, TOTAL_PAGES)
    }

    fun spreadContainsPage(pagerIndex: Int, pageNumber: Int, isDualPage: Boolean): Boolean {
        val rightPage = pagerIndexToRightPage(pagerIndex, isDualPage)
        val leftPage = pagerIndexToLeftPage(pagerIndex, isDualPage)
        return pageNumber == rightPage || pageNumber == leftPage
    }

    /**
     * Maps a Jetpack WindowManager [FoldingFeature] into [MushafHingeMetrics] relative to the
     * container's on-screen horizontal offset.
     */
    fun fromFoldingFeature(
        feature: FoldingFeature,
        containerLeftOnScreenPx: Int = 0
    ): MushafHingeMetrics {
        val isVertical = feature.orientation == FoldingFeature.Orientation.VERTICAL
        val isHalfOpened = feature.state == FoldingFeature.State.HALF_OPENED
        val bounds = feature.bounds
        val startPx = (bounds.left - containerLeftOnScreenPx).coerceAtLeast(0)
        val endPx = (bounds.right - containerLeftOnScreenPx).coerceAtLeast(startPx)
        return MushafHingeMetrics(
            isSeparating = feature.isSeparating,
            isVertical = isVertical,
            isBookPosture = isVertical && isHalfOpened,
            isTabletopPosture = !isVertical && isHalfOpened,
            isOccluding = feature.occlusionType == FoldingFeature.OcclusionType.FULL,
            hingeStartPx = startPx,
            hingeEndPx = endPx,
            hingeWidthPx = bounds.width().coerceAtLeast(0)
        )
    }
}

/**
 * Observes Jetpack WindowManager [WindowInfoTracker.windowLayoutInfo] for foldable device
 * posture and hinge geometry updates across fold/unfold and rotation events.
 */
@Composable
fun rememberMushafHingeMetrics(): State<MushafHingeMetrics?> {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context.findActivity()

    return produceState<MushafHingeMetrics?>(initialValue = null, key1 = activity) {
        if (activity == null) {
            value = null
            return@produceState
        }
        runCatching {
            WindowInfoTracker.getOrCreate(activity)
                .windowLayoutInfo(activity)
                .collect { layoutInfo ->
                    val foldingFeature = layoutInfo.displayFeatures
                        .filterIsInstance<FoldingFeature>()
                        .firstOrNull()
                    value = if (foldingFeature != null) {
                        val loc = IntArray(2)
                        view.getLocationOnScreen(loc)
                        MushafBookLayoutPolicy.fromFoldingFeature(
                            feature = foldingFeature,
                            containerLeftOnScreenPx = loc[0]
                        )
                    } else {
                        null
                    }
                }
        }.onFailure {
            value = null
        }
    }
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
