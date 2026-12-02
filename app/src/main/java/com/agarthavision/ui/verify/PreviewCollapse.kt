package com.agarthavision.ui.verify

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

/**
 * Target maximum height of the pinned frame preview while scrolled down (14zcqnu114u).
 * Leaves generous vertical room for the Current Detection questions while keeping the egg
 * and its bounding boxes legible (and still tappable to open the enlarged overlay).
 */
internal val COLLAPSED_PREVIEW_MAX_HEIGHT: Dp = 180.dp

/**
 * Minimum floor for the pinned frame preview so it stays visible even on compact viewports
 * with the software keyboard open.
 */
internal val MIN_PREVIEW_HEIGHT: Dp = 96.dp

/**
 * Vertical reserve for fixed sheet chrome (top bar, sample cycle row, footer) plus a usable
 * minimum findings viewport above the keyboard on compact phones (e.g. Redmi Note 11).
 */
internal val CHROME_AND_FINDINGS_RESERVE: Dp = 340.dp

/**
 * Computed expanded and collapsed height bounds for the pinned frame preview.
 */
internal data class PreviewHeightBounds(
    val expandedHeight: Dp,
    val collapsedHeight: Dp,
) {
    val collapseRange: Dp
        get() = (expandedHeight - collapsedHeight).coerceAtLeast(0.dp)
}

/**
 * Computes the pinned preview's expanded (scroll-top) and collapsed (scrolled) heights.
 *
 * At scroll top with the keyboard closed, the preview fills the available content width at
 * [aspectRatio] so the medtech sees the full-size image. When [availableViewportHeight] shrinks
 * (for example, when the software keyboard opens on a small phone), the expanded height is
 * capped so the findings column always keeps space for active inputs like remarks or egg counts.
 */
internal fun computePreviewHeightBounds(
    availableContentWidth: Dp,
    availableViewportHeight: Dp,
    aspectRatio: Float,
): PreviewHeightBounds {
    val safeRatio = aspectRatio.takeIf { it.isFinite() && it > 0f } ?: 1f
    val naturalHeight = (availableContentWidth / safeRatio).coerceAtLeast(0.dp)
    val viewportCap = (availableViewportHeight - CHROME_AND_FINDINGS_RESERVE)
        .coerceAtLeast(MIN_PREVIEW_HEIGHT)
    val expandedHeight = minOf(naturalHeight, viewportCap)
    val collapsedHeight = minOf(COLLAPSED_PREVIEW_MAX_HEIGHT, expandedHeight)
    return PreviewHeightBounds(
        expandedHeight = expandedHeight,
        collapsedHeight = collapsedHeight,
    )
}

/**
 * Resolves the current preview height given the layout [bounds], the current [collapsePx]
 * offset in pixels, and the screen [density].
 *
 * Driving height from the latched [collapsePx] rather than raw `scrollState.value` avoids a
 * layout feedback loop where shrinking the preview enlarges the findings viewport and clamps
 * `scrollState.value` downward, which would otherwise re-expand the preview over focused inputs.
 */
internal fun resolvePreviewHeight(
    bounds: PreviewHeightBounds,
    collapsePx: Float,
    density: Float,
): Dp {
    val safeDensity = density.takeIf { it.isFinite() && it > 0f } ?: 1f
    val maxCollapsePx = bounds.collapseRange.value * safeDensity
    if (maxCollapsePx <= 0f) return bounds.expandedHeight
    val effectiveCollapsePx = collapsePx.coerceIn(0f, maxCollapsePx)
    val collapsedDp = (effectiveCollapsePx / safeDensity).dp
    return (bounds.expandedHeight - collapsedDp)
        .coerceIn(bounds.collapsedHeight, bounds.expandedHeight)
}

/**
 * Intercepts vertical scroll deltas from the findings column so upward drags shrink the pinned
 * preview smoothly before inner content scrolls, and downward drags expand it back to full size
 * once the findings column reaches the top.
 */
internal class PreviewCollapseNestedScrollConnection(
    private val maxCollapsePx: () -> Float,
    private val getCollapsePx: () -> Float,
    private val setCollapsePx: (Float) -> Unit,
    private val isAtScrollTop: () -> Boolean = { true },
) : NestedScrollConnection {

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        // Only consume upward drags (scrolling down into questions) to shrink the preview.
        val maxCollapse = maxCollapsePx().coerceAtLeast(0f)
        val consumed = if (available.y < 0f && maxCollapse > 0f) {
            val current = getCollapsePx().coerceIn(0f, maxCollapse)
            val next = (current - available.y).coerceIn(0f, maxCollapse)
            if (next > current) {
                setCollapsePx(next)
                next - current
            } else {
                0f
            }
        } else {
            0f
        }
        return if (consumed > 0f) Offset(x = 0f, y = -consumed) else Offset.Zero
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        // Expand only after the findings column has scrolled all the way back to the top.
        val maxCollapse = maxCollapsePx().coerceAtLeast(0f)
        val restored = if (available.y > 0f && maxCollapse > 0f) {
            val current = getCollapsePx().coerceIn(0f, maxCollapse)
            val next = (current - available.y).coerceIn(0f, maxCollapse)
            if (next < current) {
                setCollapsePx(next)
                current - next
            } else {
                0f
            }
        } else {
            0f
        }
        return if (restored > 0f) Offset(x = 0f, y = restored) else Offset.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        // If a user drag/fling finishes at scroll top while the preview is only partly collapsed,
        // restore full size so the image never gets stuck half-shrunk at the top (AC1).
        val maxCollapse = maxCollapsePx().coerceAtLeast(0f)
        val current = getCollapsePx()
        if (isAtScrollTop() && current > 0f && current < maxCollapse) {
            setCollapsePx(0f)
        }
        return Velocity.Zero
    }
}

/**
 * Snapshot of the collapsible preview's current max height and the [NestedScrollConnection]
 * driving its scroll-linked collapse.
 */
internal data class CollapsiblePreviewState(
    val previewMaxHeight: Dp,
    val nestedScrollConnection: NestedScrollConnection,
)

/**
 * Remembers and updates the scroll-driven collapsible preview state for [VerificationSheetContent].
 *
 * Keyed on [resetKey] (the sample ID) so cycling to another sample starts at full size while
 * preserving exact scroll and collapse state across overlays, config changes, and in-place updates
 * on the same sample.
 */
@Composable
internal fun rememberCollapsiblePreview(
    resetKey: Any,
    scrollState: ScrollState,
    availableContentWidth: Dp,
    availableViewportHeight: Dp,
    aspectRatio: Float,
): CollapsiblePreviewState {
    val density = LocalDensity.current
    val previewCollapsePx = rememberSaveable(resetKey) { mutableFloatStateOf(0f) }
    var hadInnerScroll by rememberSaveable(resetKey) { mutableStateOf(false) }

    val previewBounds = computePreviewHeightBounds(
        availableContentWidth = availableContentWidth,
        availableViewportHeight = availableViewportHeight,
        aspectRatio = aspectRatio,
    )
    val maxCollapsePxState = rememberUpdatedState(
        with(density) { previewBounds.collapseRange.toPx() },
    )
    LaunchedEffect(resetKey, maxCollapsePxState.value) {
        previewCollapsePx.floatValue = previewCollapsePx.floatValue.coerceIn(0f, maxCollapsePxState.value)
    }

    LaunchedEffect(resetKey, scrollState.value, scrollState.isScrollInProgress, scrollState.maxValue) {
        val maxCollapse = maxCollapsePxState.value
        if (scrollState.value > 0) {
            hadInnerScroll = true
            // Latch collapse from programmatic/BringIntoView scrolls so viewport growth clamping
            // scrollState.value cannot bounce the preview back open over the focused field.
            previewCollapsePx.floatValue = maxOf(
                previewCollapsePx.floatValue,
                scrollState.value.toFloat(),
            ).coerceIn(0f, maxCollapse)
        } else if (hadInnerScroll && !scrollState.isScrollInProgress && scrollState.maxValue > 0) {
            // Only restore when a non-dragging scroll finishes at the top of a scrollable column;
            // during active downward drags, onPostScroll expands smoothly 1:1 with the finger.
            hadInnerScroll = false
            previewCollapsePx.floatValue = 0f
        }
    }

    val connection = remember(resetKey) {
        PreviewCollapseNestedScrollConnection(
            maxCollapsePx = { maxCollapsePxState.value },
            getCollapsePx = { previewCollapsePx.floatValue },
            setCollapsePx = { previewCollapsePx.floatValue = it },
            isAtScrollTop = { scrollState.value == 0 },
        )
    }

    val previewMaxHeight = resolvePreviewHeight(
        bounds = previewBounds,
        collapsePx = previewCollapsePx.floatValue,
        density = density.density,
    )
    return CollapsiblePreviewState(
        previewMaxHeight = previewMaxHeight,
        nestedScrollConnection = connection,
    )
}
