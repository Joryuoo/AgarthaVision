package com.agarthavision.ui.verify

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM tests for scroll-driven preview collapsing and compact-viewport / IME clearance
 * (14zcqnu114u).
 */
class PreviewCollapseTest {

    @Test
    fun `square frame expands to full content width on a normal phone viewport`() {
        val bounds = computePreviewHeightBounds(
            availableContentWidth = 328.dp,
            availableViewportHeight = 760.dp,
            aspectRatio = 1f,
        )

        assertEquals(328.dp, bounds.expandedHeight)
        assertEquals(COLLAPSED_PREVIEW_MAX_HEIGHT, bounds.collapsedHeight)
        assertEquals(328.dp - COLLAPSED_PREVIEW_MAX_HEIGHT, bounds.collapseRange)
    }

    @Test
    fun `landscape frame preserves aspect ratio at full width and still shrinks when taller than collapsed target`() {
        val bounds = computePreviewHeightBounds(
            availableContentWidth = 328.dp,
            availableViewportHeight = 760.dp,
            aspectRatio = 4f / 3f,
        )

        assertEquals(246f, bounds.expandedHeight.value, 0.5f)
        assertEquals(COLLAPSED_PREVIEW_MAX_HEIGHT, bounds.collapsedHeight)
        assertTrue(bounds.collapseRange > 0.dp)
    }

    @Test
    fun `ultra-wide frame shorter than collapsed target does not grow when scrolled`() {
        val bounds = computePreviewHeightBounds(
            availableContentWidth = 328.dp,
            availableViewportHeight = 760.dp,
            aspectRatio = 3f,
        )

        assertTrue(bounds.expandedHeight < COLLAPSED_PREVIEW_MAX_HEIGHT)
        assertEquals(bounds.expandedHeight, bounds.collapsedHeight)
        assertEquals(0.dp, bounds.collapseRange)
    }

    @Test
    fun `open keyboard on a compact phone caps preview height to preserve findings clearance`() {
        // Redmi Note 11 (~800dp) minus system bars (~60dp) and software keyboard (~280dp) ≈ 460dp
        val bounds = computePreviewHeightBounds(
            availableContentWidth = 328.dp,
            availableViewportHeight = 460.dp,
            aspectRatio = 1f,
        )

        assertEquals(120.dp, bounds.expandedHeight)
        assertEquals(120.dp, bounds.collapsedHeight)
        assertEquals(0.dp, bounds.collapseRange)
    }

    @Test
    fun `extremely short viewport keeps preview visible at minimum floor`() {
        val bounds = computePreviewHeightBounds(
            availableContentWidth = 328.dp,
            availableViewportHeight = 360.dp,
            aspectRatio = 1f,
        )

        assertEquals(MIN_PREVIEW_HEIGHT, bounds.expandedHeight)
        assertEquals(MIN_PREVIEW_HEIGHT, bounds.collapsedHeight)
    }

    @Test
    fun `resolvePreviewHeight shrinks smoothly with scroll and restores at top`() {
        val bounds = PreviewHeightBounds(expandedHeight = 328.dp, collapsedHeight = 180.dp)
        val density = 3f

        // At top: full size
        assertEquals(
            328.dp,
            resolvePreviewHeight(bounds, collapsePx = 0f, density = density),
        )

        // Halfway collapsed (74dp * 3 = 222px)
        val mid = resolvePreviewHeight(bounds, collapsePx = 222f, density = density)
        assertEquals(254f, mid.value, 0.1f)

        // Fully collapsed past collapseRange
        assertEquals(
            180.dp,
            resolvePreviewHeight(bounds, collapsePx = 900f, density = density),
        )

        // Back at top: restored to full size
        assertEquals(
            328.dp,
            resolvePreviewHeight(bounds, collapsePx = 0f, density = density),
        )
    }

    @Test
    fun `nested scroll connection shrinks on upward drag and expands only on post-scroll downward drag`() {
        var collapsePx = 0f
        val maxCollapsePx = 300f
        val connection = PreviewCollapseNestedScrollConnection(
            maxCollapsePx = { maxCollapsePx },
            getCollapsePx = { collapsePx },
            setCollapsePx = { collapsePx = it },
        )

        // Upward drag shrinks preview first
        val consumed1 = connection.onPreScroll(Offset(0f, -120f), NestedScrollSource.UserInput)
        assertEquals(-120f, consumed1.y, 0.01f)
        assertEquals(120f, collapsePx, 0.01f)

        // Excess upward drag past maxCollapsePx is left unconsumed for the findings column
        val consumed2 = connection.onPreScroll(Offset(0f, -250f), NestedScrollSource.UserInput)
        assertEquals(-180f, consumed2.y, 0.01f)
        assertEquals(300f, collapsePx, 0.01f)

        // Downward drag in onPreScroll is NOT consumed (lets findings column scroll back to top first)
        val preDown = connection.onPreScroll(Offset(0f, 100f), NestedScrollSource.UserInput)
        assertEquals(Offset.Zero, preDown)
        assertEquals(300f, collapsePx, 0.01f)

        // Once findings column hits top, leftover downward drag in onPostScroll restores full size
        val postDown = connection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(0f, 400f),
            source = NestedScrollSource.UserInput,
        )
        assertEquals(300f, postDown.y, 0.01f)
        assertEquals(0f, collapsePx, 0.01f)
    }
}
