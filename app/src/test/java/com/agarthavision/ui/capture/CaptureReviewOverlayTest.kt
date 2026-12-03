package com.agarthavision.ui.capture

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import com.agarthavision.R
import com.agarthavision.ui.theme.AgarthaVisionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Compose tests for [CaptureReviewOverlay] (14zcqnu1eg2); no camera and no Hilt graph. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class CaptureReviewOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private fun string(id: Int) = context.getString(id)

    private class Calls {
        var kept = 0
        var retaken = 0
        var behind = 0
    }

    private fun setContent(withShutterBehind: Boolean = false): Calls {
        val calls = Calls()
        composeRule.setContent {
            AgarthaVisionTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (withShutterBehind) {
                        Button(onClick = { calls.behind++ }, modifier = Modifier.testTag("behind")) {
                            Text("Shutter")
                        }
                    }
                    CaptureReviewOverlay(
                        photo = CapturedPhoto("sample-1", ByteArray(4)),
                        onKeep = { calls.kept++ },
                        onRetake = { calls.retaken++ },
                        notices = { Text("Cloud model unreachable") },
                    )
                }
            }
        }
        return calls
    }

    @Test
    fun `AC3 Keep is one tap`() {
        val calls = setContent()

        composeRule.onNodeWithTag(CaptureReviewTags.KEEP).performClick()

        assertEquals(1, calls.kept)
        assertEquals(0, calls.retaken)
    }

    @Test
    fun `AC2 Retake deletes only after the confirm dialog`() {
        val calls = setContent()

        composeRule.onNodeWithTag(CaptureReviewTags.RETAKE).performClick()
        assertEquals(0, calls.retaken)
        composeRule.onNodeWithText(string(R.string.capture_review_retake_title)).assertIsDisplayed()

        composeRule.onNodeWithText(string(R.string.capture_review_retake_confirm)).performClick()

        assertEquals(1, calls.retaken)
        assertEquals(0, calls.kept)
    }

    @Test
    fun `AC2 cancelling the retake dialog keeps the photo under review`() {
        val calls = setContent()

        composeRule.onNodeWithTag(CaptureReviewTags.RETAKE).performClick()
        composeRule.onNodeWithText(string(R.string.capture_review_retake_cancel)).performClick()

        assertEquals(0, calls.retaken)
        composeRule.onNodeWithTag(CaptureReviewTags.PHOTO).assertIsDisplayed()
        composeRule.onNodeWithTag(CaptureReviewTags.KEEP).assertIsDisplayed()
    }

    @Test
    fun `AC4 the review has no timeout`() {
        setContent()
        composeRule.mainClock.autoAdvance = false

        // Far past the old 4-second thumbnail, and any accessibility-extended timeout.
        composeRule.mainClock.advanceTimeBy(60_000L)

        composeRule.onNodeWithTag(CaptureReviewTags.PHOTO).assertIsDisplayed()
        composeRule.onNodeWithTag(CaptureReviewTags.KEEP).assertIsDisplayed()
        composeRule.onNodeWithTag(CaptureReviewTags.RETAKE).assertIsDisplayed()
    }

    @Test
    fun `AC6 nothing behind the review, the shutter included, can be tapped`() {
        val calls = setContent(withShutterBehind = true)

        composeRule.onNodeWithTag("behind").performClick()

        assertEquals(0, calls.behind)
    }

    @Test
    fun `AC7 the capture screen's banner stays visible over the review`() {
        setContent()

        composeRule.onNodeWithText("Cloud model unreachable").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp", fontScale = 1.5f)
    fun `AC8 a small phone at large text keeps the photo and both answers on screen`() {
        setContent()
        val rootBottom = composeRule.onRoot().getBoundsInRoot().bottom

        composeRule.onNodeWithTag(CaptureReviewTags.PHOTO).assertIsDisplayed()
        listOf(CaptureReviewTags.KEEP, CaptureReviewTags.RETAKE).forEach { tag ->
            val bounds = composeRule.onNodeWithTag(tag).assertIsDisplayed().getBoundsInRoot()
            assertTrue("$tag must sit fully on screen", bounds.bottom <= rootBottom)
            assertTrue("$tag must keep a 48dp touch target", bounds.height.value >= 48f)
        }
    }
}
