package com.agarthavision.ui.capture

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.agarthavision.R
import com.agarthavision.ui.theme.AgarthaVisionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Compose tests for [CapturePhotoPreview]; no camera and no Hilt graph. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class CapturePhotoPreviewTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val photoDesc get() = context.getString(R.string.capture_photo_preview_desc)
    private val closeDesc get() = context.getString(R.string.capture_photo_preview_close)

    private fun photo(id: String = "sample-1", bytes: ByteArray = ByteArray(4)) = CapturedPhoto(id, bytes)

    @Test
    fun `tapping the preview opens it with its id`() {
        val opened = mutableListOf<String>()
        composeRule.setContent {
            AgarthaVisionTheme {
                CapturePhotoPreview(photo(), onOpen = { opened += it }, onDismiss = {})
            }
        }

        composeRule.onNodeWithContentDescription(photoDesc).performClick()

        assertEquals(listOf("sample-1"), opened)
    }

    @Test
    fun `the close button dismisses with the id`() {
        val dismissed = mutableListOf<String>()
        composeRule.setContent {
            AgarthaVisionTheme {
                CapturePhotoPreview(photo(), onOpen = {}, onDismiss = { dismissed += it })
            }
        }

        composeRule.onNodeWithContentDescription(closeDesc).performClick()

        assertEquals(listOf("sample-1"), dismissed)
    }

    @Test
    fun `the preview dismisses itself after the timeout`() {
        composeRule.mainClock.autoAdvance = false
        val dismissed = mutableListOf<String>()
        composeRule.setContent {
            AgarthaVisionTheme {
                CapturePhotoPreview(photo(), onOpen = {}, onDismiss = { dismissed += it })
            }
        }

        composeRule.mainClock.advanceTimeBy(3_000)
        assertEquals(emptyList<String>(), dismissed)
        composeRule.mainClock.advanceTimeBy(2_000)

        assertEquals(listOf("sample-1"), dismissed)
    }

    @Test
    fun `nothing is shown for a null photo or empty bytes`() {
        val shown = mutableStateOf<CapturedPhoto?>(null)
        composeRule.setContent {
            AgarthaVisionTheme {
                CapturePhotoPreview(shown.value, onOpen = {}, onDismiss = {})
            }
        }
        composeRule.onAllNodesWithContentDescription(photoDesc).assertCountEquals(0)

        shown.value = photo(bytes = ByteArray(0))
        composeRule.waitForIdle()

        composeRule.onAllNodesWithContentDescription(photoDesc).assertCountEquals(0)
    }
}
