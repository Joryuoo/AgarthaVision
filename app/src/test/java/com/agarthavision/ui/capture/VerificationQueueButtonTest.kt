package com.agarthavision.ui.capture

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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

/** Compose tests for [VerificationQueueButton]; no camera and no Hilt graph. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class VerificationQueueButtonTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val desc get() = context.getString(R.string.capture_verify_action_desc)

    private fun setButton(count: Int, thumbnail: ByteArray? = null, onClick: () -> Unit = {}) {
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationQueueButton(count = count, thumbnail = thumbnail, onClick = onClick)
            }
        }
    }

    @Test
    fun `button has the content description and a pluralised state description`() {
        setButton(count = 3)

        val node = composeRule.onNodeWithContentDescription(desc)
        node.assertExists()
        val state = node.fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        assertEquals("3 frames awaiting review", state)
    }

    @Test
    fun `state description is singular for one frame`() {
        setButton(count = 1)

        val state = composeRule.onNodeWithContentDescription(desc)
            .fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        assertEquals("1 frame awaiting review", state)
    }

    @Test
    fun `badge shows the count when frames are waiting`() {
        setButton(count = 4)

        composeRule.onAllNodesWithText("4", useUnmergedTree = true)[0].assertTextEquals("4")
    }

    @Test
    fun `badge is hidden at zero`() {
        setButton(count = 0)

        composeRule.onAllNodesWithText("0", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `clicking the button invokes onClick`() {
        var clicks = 0
        setButton(count = 2, onClick = { clicks++ })

        composeRule.onNodeWithContentDescription(desc).performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun `empty state renders without a thumbnail and stays clickable`() {
        var clicks = 0
        setButton(count = 0, thumbnail = null, onClick = { clicks++ })

        // No image child: the only description in the tree is the button's own.
        composeRule.onNodeWithContentDescription(desc).performClick()
        assertEquals(1, clicks)
    }
}
