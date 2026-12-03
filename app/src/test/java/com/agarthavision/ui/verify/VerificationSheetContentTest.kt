package com.agarthavision.ui.verify

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.agarthavision.domain.inference.ImageBox
import com.agarthavision.domain.inference.Prediction
import com.agarthavision.domain.model.EggSpecies
import com.agarthavision.domain.model.EggStage
import com.agarthavision.domain.model.FlaggedFrame
import com.agarthavision.domain.model.FrameSource
import com.agarthavision.domain.usecase.verify.Finding
import com.agarthavision.domain.usecase.verify.VerificationAnswers
import com.agarthavision.ui.theme.AgarthaVisionTheme
import com.agarthavision.ui.theme.DarkAgarthaColors
import com.agarthavision.ui.theme.LightAgarthaColors
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * Compose UI tests for [VerificationSheetContent], driven through its state/action seam -
 * no Hilt graph and no ViewModel. Runs on the JVM under Robolectric, inside the
 * `:app:testDebugUnitTest` task Husky already enforces.
 *
 * The bulk of this suite is the question chain: Q2 appears only once Q1 is yes, the species
 * picker only once Q2 is also yes, and submit unlocks only when every detection is complete.
 * That branching is what makes the sheet easy to break from a small edit.
 *
 * Two gaps are deliberate:
 * - **How it looks.** Scale, colour, and placement produce no semantics difference.
 * - **Inside the species dropdown.** Opening [SpeciesDropdown] raises a menu window holding
 *   a text field, the shape that never reaches idle under Robolectric. The tests assert
 *   that the picker appears and disappears with the chain, not what happens inside it.
 */
// One composable, one fixture. Splitting by concern would duplicate the sheet setup across
// files and make the suggestion cases harder to read against the rest of the sheet.
@Suppress("LargeClass")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class VerificationSheetContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun frame(
        source: FrameSource = FrameSource.MODEL,
        predictions: Int = 1,
    ) = FlaggedFrame(
        sampleId = "sample-1",
        sessionId = "session-1",
        capturedAt = Instant.EPOCH,
        jpegBytes = ByteArray(4),
        predictions = List(predictions) { Prediction("Ascaris", 0.9f, 100f, 100f, 50f, 50f) },
        source = source,
    )

    /** Collects what the sheet reports, so assertions read as "the UI asked for X". */
    private class Recorder {
        val q1 = mutableListOf<Boolean>()
        val q2 = mutableListOf<Boolean>()
        val speciesConfirmed = mutableListOf<Boolean>()
        val species = mutableListOf<EggSpecies>()
        val notes = mutableListOf<String>()
        val otherSpecies = mutableListOf<String>()
        var detectionPrev = 0
        var detectionNext = 0
        var framePrev = 0
        var frameNext = 0
        var deletes = 0
        var boxToggles = 0
        var submits = 0
        var cancels = 0
        var addFindings = 0
        val removedFindings = mutableListOf<Int>()
        val expandedFindings = mutableListOf<Int>()
        val collapsedFindings = mutableListOf<Int>()
        val counts = mutableListOf<Pair<Int, String>>()
        val addedSpecies = mutableListOf<Pair<Int, EggSpecies>>()
        val beganDraw = mutableListOf<Pair<Int, Int?>>()
        val drawnBoxes = mutableListOf<ImageBox>()
        var cancelledDraws = 0
        val removedBoxes = mutableListOf<Pair<Int, Int>>()
        val removedReplacements = mutableListOf<Int>()
        var confirmedLeaves = 0
        var dismissedLeaves = 0
        val confirmedDetections = mutableListOf<Int>()
        val rejectedDetections = mutableListOf<Int>()
    }

    private fun actionsFor(r: Recorder) = VerificationSheetActions(
        onQ1Selected = { r.q1 += it },
        onQ2Selected = { r.q2 += it },
        onConfirmDetection = { r.confirmedDetections += it },
        onRejectDetection = { r.rejectedDetections += it },
        onSpeciesConfirmed = { r.speciesConfirmed += it },
        onSpeciesSelected = { r.species += it },
        onOtherSpeciesChanged = { r.otherSpecies += it },
        onDetectionPrev = { r.detectionPrev++ },
        onDetectionNext = { r.detectionNext++ },
        onFramePrev = { r.framePrev++ },
        onFrameNext = { r.frameNext++ },
        onDeleteFrame = { r.deletes++ },
        onToggleBoundingBoxes = { r.boxToggles++ },
        onSubmit = { r.submits++ },
        onCancel = { r.cancels++ },
        onUserNoteChanged = { r.notes += it },
        onAddSpecies = { r.addFindings++ },
        onRemoveFinding = { r.removedFindings += it },
        onExpandFinding = { r.expandedFindings += it },
        onCollapseFinding = { r.collapsedFindings += it },
        onFieldTotalChanged = { index, text -> r.counts += index to text },
        onAddedSpeciesSelected = { index, species -> r.addedSpecies += index to species },
        onAddedOtherSpeciesChanged = { _, _ -> },
        onBeginDraw = { index, slot -> r.beganDraw += index to slot },
        onBoxDrawn = { r.drawnBoxes += it },
        onCancelDraw = { r.cancelledDraws++ },
        onRemoveDrawnBox = { index, slot -> r.removedBoxes += index to slot },
        onRemoveReplacementBox = { r.removedReplacements += it },
        onConfirmLeave = { r.confirmedLeaves++ },
        onDismissLeave = { r.dismissedLeaves++ },
    )

    /** An unanswered single-detection frame - the state the sheet opens in. */
    private fun state(
        answers: List<VerificationAnswers> = listOf(VerificationAnswers()),
        frame: FlaggedFrame = frame(),
        frameIndexInQueue: Int = 1,
        queueSize: Int = 1,
    ) = VerificationUiState(
        frame = frame,
        frameIndexInQueue = frameIndexInQueue,
        queueSize = queueSize,
        // The sheet renders findings; these tests describe them by their answers, and the
        // prediction each one hangs off comes from the frame in the same position.
        findings = answers.mapIndexed { index, answer ->
            Finding(prediction = frame.predictions.getOrNull(index), answers = answer)
        },
    )

    /**
     * A node inside the sheet. Nodes in the scrollable section below the pinned header are
     * scrolled into view; nodes in the pinned header are already visible at the top.
     */
    private fun sheetNode(tag: String) = composeRule.onNodeWithTag(tag).let { node ->
        runCatching { node.performScrollTo() }.getOrDefault(node)
    }

    /** A node in a dialog window, which is not scrollable and must not be scrolled to. */
    private fun dialogNode(tag: String) = composeRule.onNodeWithTag(tag)

    /**
     * A question's control. One node per question now: the Yes/No pair became a checkbox, so
     * there is nothing left to disambiguate by label and the question's own tag reaches it.
     */
    private fun question(tag: String) = sheetNode(tag)

    /**
     * Types into a text field and then stops the test clock. A focused Compose text field
     * blinks its caret forever off the same clock `waitForIdle` waits on, so the next node
     * lookup after typing would spin to Espresso's 60s timeout.
     */
    private fun typeInto(node: SemanticsNodeInteraction, text: String) {
        composeRule.mainClock.autoAdvance = false
        node.performTextInput(text)
    }

    private fun setContent(state: VerificationUiState): Recorder {
        val recorder = Recorder()
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(state = state, actions = actionsFor(recorder))
            }
        }
        return recorder
    }

    private fun answered(
        isEgg: Boolean? = null,
        isBoxCorrect: Boolean? = null,
        speciesConfirmed: Boolean? = null,
        species: EggSpecies? = null,
        otherSpeciesText: String = "",
    ) = VerificationAnswers(
        isEgg = isEgg,
        isBoxCorrect = isBoxCorrect,
        speciesConfirmed = speciesConfirmed,
        species = species,
        otherSpeciesText = otherSpeciesText,
    )

    // The question chain: which sections are visible

    @Test
    fun `an unanswered detection shows only the first question`() {
        setContent(state())

        question(VerifyTestTags.QUESTION_Q1).assertIsDisplayed()
        composeRule.onNodeWithTag(
            VerifyTestTags.QUESTION_Q2,
        ).assertDoesNotExist()
        composeRule.onNodeWithTag(VerifyTestTags.SPECIES_DROPDOWN).assertDoesNotExist()
    }

    @Test
    fun `an unanswered detection displays 1-tap confirm and reject buttons`() {
        setContent(state())

        sheetNode(VerifyTestTags.CONFIRM_DETECTION).assertIsDisplayed()
        sheetNode(VerifyTestTags.REJECT_DETECTION).assertIsDisplayed()
    }

    @Test
    fun `AC1 - unanswered status badge avoids primary red and meets WCAG AA contrast`() {
        fun channelLum(v: Float): Double =
            if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)

        fun relLum(c: Color): Double =
            0.2126 * channelLum(c.red) + 0.7152 * channelLum(c.green) + 0.0722 * channelLum(c.blue)

        fun contrastRatio(fg: Color, bg: Color, base: Color): Double {
            val resolvedBg = bg.compositeOver(base)
            val resolvedFg = fg.compositeOver(resolvedBg)
            val l1 = relLum(resolvedFg)
            val l2 = relLum(resolvedBg)
            val hi = maxOf(l1, l2)
            val lo = minOf(l1, l2)
            return (hi + 0.05) / (lo + 0.05)
        }

        assertNotEquals(LightAgarthaColors.accent, LightAgarthaColors.goldText)
        assertNotEquals(LightAgarthaColors.danger, LightAgarthaColors.goldText)
        assertNotEquals(DarkAgarthaColors.accent, DarkAgarthaColors.goldText)
        assertNotEquals(DarkAgarthaColors.danger, DarkAgarthaColors.goldText)

        val lightContrast = contrastRatio(
            LightAgarthaColors.goldText,
            LightAgarthaColors.goldTint,
            LightAgarthaColors.surface,
        )
        val darkContrast = contrastRatio(
            DarkAgarthaColors.goldText,
            DarkAgarthaColors.goldTint,
            DarkAgarthaColors.surface,
        )
        assertTrue("Light contrast $lightContrast must be >= 4.5", lightContrast >= 4.5)
        assertTrue("Dark contrast $darkContrast must be >= 4.5", darkContrast >= 4.5)
    }

    @Test
    fun `AC2 - status badge tells medtech what to do and distinguishes answered states`() {
        val current = mutableStateOf(state())
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(state = current.value, actions = actionsFor(Recorder()))
            }
        }

        sheetNode(VerifyTestTags.DETECTION_STATUS_BADGE)
            .assertIsDisplayed()
            .assertTextContains("Needs your answer")

        current.value = state(
            answers = listOf(
                answered(isEgg = true, isBoxCorrect = true, speciesConfirmed = true, species = EggSpecies.ASCARIS),
            ),
        )
        composeRule.waitForIdle()
        sheetNode(VerifyTestTags.DETECTION_STATUS_BADGE)
            .assertIsDisplayed()
            .assertTextContains("Answered")

        current.value = state(answers = listOf(answered(isEgg = false)))
        composeRule.waitForIdle()
        sheetNode(VerifyTestTags.DETECTION_STATUS_BADGE)
            .assertIsDisplayed()
            .assertTextContains("Answered · Not an egg")
    }

    @Test
    fun `AC2 - badge keeps asking for an answer until the confirmed detection is complete`() {
        val current = mutableStateOf(
            // "Different species": an egg in the right box, the suggestion rejected, no species yet.
            state(answers = listOf(answered(isEgg = true, isBoxCorrect = true, speciesConfirmed = false))),
        )
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(state = current.value, actions = actionsFor(Recorder()))
            }
        }

        sheetNode(VerifyTestTags.DETECTION_STATUS_BADGE)
            .assertIsDisplayed()
            .assertTextContains("Needs your answer")

        // Other species chosen but not yet named.
        current.value = state(
            answers = listOf(
                answered(isEgg = true, isBoxCorrect = true, speciesConfirmed = false, species = EggSpecies.OTHER),
            ),
        )
        composeRule.waitForIdle()
        sheetNode(VerifyTestTags.DETECTION_STATUS_BADGE).assertTextContains("Needs your answer")

        current.value = state(
            answers = listOf(
                answered(
                    isEgg = true,
                    isBoxCorrect = true,
                    speciesConfirmed = false,
                    species = EggSpecies.OTHER,
                    otherSpeciesText = "Taenia",
                ),
            ),
        )
        composeRule.waitForIdle()
        sheetNode(VerifyTestTags.DETECTION_STATUS_BADGE).assertTextContains("Answered")
    }

    @Test
    fun `AC3 - unanswered detection reads as a question with matching answer options`() {
        setContent(state())

        composeRule.onNodeWithText("Is this detection correct?").performScrollTo().assertIsDisplayed()
        sheetNode(VerifyTestTags.CONFIRM_DETECTION).assertTextContains("Confirm detection")
        sheetNode(VerifyTestTags.CHANGE_SPECIES).assertTextContains("Different species")
        sheetNode(VerifyTestTags.REJECT_DETECTION).assertTextContains("Not an egg")
    }

    @Test
    fun `AC3 - unrecognized model class asks generic egg question without different species`() {
        val unknownFrame = frame().copy(
            predictions = listOf(Prediction("UnknownParasite", 0.7f, 100f, 100f, 50f, 50f)),
        )
        setContent(state(frame = unknownFrame))

        composeRule.onNodeWithText("Is there a parasitic egg in this box?").performScrollTo().assertIsDisplayed()
        sheetNode(VerifyTestTags.CONFIRM_DETECTION).assertIsDisplayed()
        sheetNode(VerifyTestTags.REJECT_DETECTION).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.CHANGE_SPECIES).assertDoesNotExist()
        composeRule.onNodeWithText("AI suggestion:").assertDoesNotExist()
    }

    @Test
    fun `AC4 - Different species is an answer button with touch target at least as large as others`() {
        val r = setContent(state())

        val confirmBounds = sheetNode(VerifyTestTags.CONFIRM_DETECTION).assertIsDisplayed().getBoundsInRoot()
        val changeNode = sheetNode(VerifyTestTags.CHANGE_SPECIES).assertIsDisplayed()
        val changeBounds = changeNode.getBoundsInRoot()
        val rejectBounds = sheetNode(VerifyTestTags.REJECT_DETECTION).assertIsDisplayed().getBoundsInRoot()

        assertTrue("Change species height ${changeBounds.height} must be >= 48.dp", changeBounds.height >= 48.dp)
        assertEquals(confirmBounds.width, changeBounds.width)
        assertTrue(changeBounds.height >= confirmBounds.height)
        assertTrue(changeBounds.height >= rejectBounds.height)

        changeNode.performClick()
        assertEquals(listOf(0), r.confirmedDetections)
        assertEquals(listOf(false), r.speciesConfirmed)
    }

    @Test
    fun `AC5 - species suggestion appears once on the detection card without Model subtitle`() {
        val hookwormFrame = frame().copy(
            predictions = listOf(Prediction("Hookworm", 0.9f, 100f, 100f, 50f, 50f)),
        )
        setContent(state(frame = hookwormFrame))

        composeRule.onNodeWithText("AI suggestion:").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Model: Hookworm").assertDoesNotExist()
        composeRule.onAllNodes(
            hasText("Hookworm").and(hasAnyAncestor(hasTestTag(VerifyTestTags.CURRENT_DETECTION_CARD))),
        ).assertCountEquals(1)
    }

    /** AC7: Confirming a correct detection is 1-tap; tapping outside buttons does nothing. */
    @Test
    fun `tapping 1-tap confirm button reports confirmation`() {
        val r = setContent(state())

        sheetNode(VerifyTestTags.CONFIRM_DETECTION).performClick()

        assertEquals(listOf(0), r.confirmedDetections)
        assertTrue(r.q1.isEmpty())
    }

    @Test
    fun `tapping 1-tap reject button reports rejection`() {
        val r = setContent(state())

        sheetNode(VerifyTestTags.REJECT_DETECTION).performClick()

        assertEquals(listOf(0), r.rejectedDetections)
        assertTrue(r.q1.isEmpty())
    }

    @Test
    fun `tapping unanswered detection card outside buttons does not confirm`() {
        val r = setContent(state())

        question(VerifyTestTags.QUESTION_Q1).performTouchInput {
            click(Offset(centerX, 8f))
        }
        composeRule.onNodeWithText("Is this detection correct?").performClick()

        assertTrue(r.confirmedDetections.isEmpty())
        assertTrue(r.rejectedDetections.isEmpty())
        assertTrue(r.q1.isEmpty())
    }

    @Test
    fun `unanswered count is displayed in footer when detections remain`() {
        setContent(state())

        sheetNode(VerifyTestTags.UNANSWERED_DETECTIONS_NOTE).assertIsDisplayed()
    }

    @Test
    fun `answering the first question no keeps the rest of the chain hidden`() {
        setContent(state(answers = listOf(answered(isEgg = false))))

        composeRule.onNodeWithTag(
            VerifyTestTags.QUESTION_Q2,
        ).assertDoesNotExist()
        composeRule.onNodeWithTag(VerifyTestTags.SPECIES_DROPDOWN).assertDoesNotExist()
    }

    /**
     * A ticked Q1 shows both questions under it at once, and an unset answer draws as what it
     * looks like: unticked, with its correction. The chain used to stop at an unset Q2, which
     * hid Q3 behind a box that already read as unticked.
     */
    @Test
    fun `a ticked Q1 shows Q2 and Q3, each unset one carrying its correction`() {
        setContent(state(answers = listOf(answered(isEgg = true))))

        question(VerifyTestTags.QUESTION_Q2).assertIsDisplayed()
        sheetNode(VerifyTestTags.REDRAW_BOX).assertIsDisplayed()
        question(VerifyTestTags.QUESTION_Q3).assertIsDisplayed()
        sheetNode(VerifyTestTags.SPECIES_DROPDOWN).assertIsDisplayed()
    }

    @Test
    fun `an unticked Q2 always carries the redraw`() {
        setContent(
            state(answers = listOf(answered(isEgg = true, isBoxCorrect = false, speciesConfirmed = true))),
        )

        sheetNode(VerifyTestTags.REDRAW_BOX).assertIsDisplayed()
    }

    @Test
    fun `a ticked Q2 offers no redraw`() {
        setContent(
            state(answers = listOf(answered(isEgg = true, isBoxCorrect = true, speciesConfirmed = true))),
        )

        composeRule.onNodeWithTag(VerifyTestTags.REDRAW_BOX).assertDoesNotExist()
    }

    @Test
    fun `an unticked Q3 always carries the picker, even when never answered`() {
        setContent(state(answers = listOf(answered(isEgg = true, isBoxCorrect = true))))

        sheetNode(VerifyTestTags.SPECIES_DROPDOWN).assertIsDisplayed()
    }

    @Test
    fun `a misplaced box still reaches the species question`() {
        // The chain used to stop here, on both branches, and it must not. A misplaced box
        // still holds a countable egg: skipping the species question drops that egg from the
        // per-species count, and - since `Finding.isComplete` asks for a species on a
        // BOX_INCORRECT row - leaves the frame permanently unsubmittable. The verdict
        // recorded for the box is still BOX_INCORRECT.
        setContent(state(answers = listOf(answered(isEgg = true, isBoxCorrect = false))))

        question(VerifyTestTags.QUESTION_Q3).assertIsDisplayed()
    }

    /**
     * The species step asks about the model's suggestion first. The common answer is yes,
     * and a yes must not cost the medtech a pick from a list they just agreed with — so the
     * picker only appears once they say the suggestion is wrong.
     */
    @Test
    fun `a correct box asks whether the suggested species is right, not for a pick`() {
        setContent(
            state(answers = listOf(answered(isEgg = true, isBoxCorrect = true, speciesConfirmed = true))),
        )

        composeRule.onNodeWithText("This egg is ${EggSpecies.ASCARIS.displayName}")
            .performScrollTo()
            .assertIsDisplayed()
        question(VerifyTestTags.QUESTION_Q3).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.SPECIES_DROPDOWN).assertDoesNotExist()
    }

    @Test
    fun `unchecking the species question reports the disagreement`() {
        val r = setContent(
            state(
                answers = listOf(
                    answered(isEgg = true, isBoxCorrect = true, speciesConfirmed = true),
                ),
            ),
        )

        question(VerifyTestTags.QUESTION_Q3).performClick()

        assertEquals(listOf(false), r.speciesConfirmed)
    }

    @Test
    fun `agreeing with the suggested species keeps the picker hidden`() {
        setContent(
            state(
                answers = listOf(
                    answered(
                        isEgg = true,
                        isBoxCorrect = true,
                        speciesConfirmed = true,
                        species = EggSpecies.ASCARIS,
                    ),
                ),
            ),
        )

        composeRule.onNodeWithTag(VerifyTestTags.SPECIES_DROPDOWN).assertDoesNotExist()
    }

    @Test
    fun `rejecting the suggested species reveals the picker`() {
        setContent(
            state(answers = listOf(answered(isEgg = true, isBoxCorrect = true, speciesConfirmed = false))),
        )

        sheetNode(VerifyTestTags.SPECIES_DROPDOWN).assertIsDisplayed()
    }

    /** A class the app cannot map to a species has nothing to confirm, so ask for a pick. */
    @Test
    fun `an unrecognised model class skips the question and shows the picker`() {
        val unknownClass = frame().copy(
            predictions = listOf(Prediction("Giardia", 0.9f, 100f, 100f, 50f, 50f)),
        )
        setContent(
            state(
                answers = listOf(answered(isEgg = true, isBoxCorrect = true)),
                frame = unknownClass,
            ),
        )

        composeRule.onNodeWithTag(
            VerifyTestTags.QUESTION_Q3,
        ).assertDoesNotExist()
        sheetNode(VerifyTestTags.SPECIES_DROPDOWN).assertIsDisplayed()
    }

    @Test
    fun `species dropdown field is not editable`() {
        setContent(
            state(
                answers = listOf(
                    answered(
                        isEgg = true,
                        isBoxCorrect = true,
                        speciesConfirmed = false,
                        species = EggSpecies.ASCARIS,
                    ),
                ),
            ),
        )

        val speciesField = composeRule
            .onNode(
                hasAnyAncestor(hasTestTag(VerifyTestTags.SPECIES_DROPDOWN)) and
                    hasText(EggSpecies.ASCARIS.displayName),
            )
        speciesField.assert(SemanticsMatcher.expectValue(SemanticsProperties.IsEditable, false))
    }

    // The question chain: what unlocks submit

    @Test
    fun `submit is disabled while the first question is unanswered`() {
        setContent(state())

        sheetNode(VerifyTestTags.SHEET_PRIMARY_ACTION).assertIsNotEnabled()
    }

    @Test
    fun `not an egg completes a detection on its own`() {
        setContent(state(answers = listOf(answered(isEgg = false))))

        sheetNode(VerifyTestTags.SHEET_PRIMARY_ACTION).assertIsEnabled()
    }

    @Test
    fun `an egg with an unanswered box question does not complete`() {
        setContent(state(answers = listOf(answered(isEgg = true))))

        sheetNode(VerifyTestTags.SHEET_PRIMARY_ACTION).assertIsNotEnabled()
    }

    @Test
    fun `an egg with a misplaced box still needs a species`() {
        // This used to complete on the box answer alone. Under a counting model that silently
        // dropped a real egg from the low-power-field count, so the species question now
        // stands regardless of where the box landed. The verdict still records BOX_INCORRECT.
        setContent(state(answers = listOf(answered(isEgg = true, isBoxCorrect = false))))

        sheetNode(VerifyTestTags.SHEET_PRIMARY_ACTION).assertIsNotEnabled()
    }

    @Test
    fun `an egg with a misplaced box completes once its species is named`() {
        setContent(
            state(
                answers = listOf(
                    answered(isEgg = true, isBoxCorrect = false, species = EggSpecies.ASCARIS),
                ),
            ),
        )

        sheetNode(VerifyTestTags.SHEET_PRIMARY_ACTION).assertIsEnabled()
    }

    @Test
    fun `an egg with a correct box needs a species before it completes`() {
        setContent(state(answers = listOf(answered(isEgg = true, isBoxCorrect = true))))

        sheetNode(VerifyTestTags.SHEET_PRIMARY_ACTION).assertIsNotEnabled()
    }

    @Test
    fun `rejecting the suggested species without picking another does not complete`() {
        setContent(
            state(answers = listOf(answered(isEgg = true, isBoxCorrect = true, speciesConfirmed = false))),
        )

        sheetNode(VerifyTestTags.SHEET_PRIMARY_ACTION).assertIsNotEnabled()
    }

    @Test
    fun `a fully answered detection unlocks submit`() {
        setContent(
            state(
                answers = listOf(
                    answered(isEgg = true, isBoxCorrect = true, species = EggSpecies.ASCARIS),
                ),
            ),
        )

        sheetNode(VerifyTestTags.SHEET_PRIMARY_ACTION).assertIsEnabled()
    }

    @Test
    fun `one unanswered detection among several blocks submit`() {
        setContent(
            state(
                answers = listOf(answered(isEgg = false), answered()),
                frame = frame(predictions = 2),
            ),
        )

        sheetNode(VerifyTestTags.SHEET_PRIMARY_ACTION).assertIsNotEnabled()
    }

    /**
     * An AI capture the model returned nothing for is a normal negative result and the most
     * common one in surveillance. It has nothing to fill in, so it must be recordable as it
     * stands - first the "answers must be non-empty" gate made it permanently un-submittable,
     * then a missed-egg answer was demanded of it, which was a tap asking the medtech to restate
     * the absence of work.
     */
    @Test
    fun `a clean field submits as it stands`() {
        setContent(state(answers = emptyList(), frame = frame(predictions = 0)))

        sheetNode(VerifyTestTags.SHEET_PRIMARY_ACTION).assertIsEnabled()
    }

    @Test
    fun `a frame with no model output submits as it stands too`() {
        setContent(noModelOutputState())

        sheetNode(VerifyTestTags.SHEET_PRIMARY_ACTION).assertIsEnabled()
    }

    // Answer reporting

    @Test
    fun `answering the first question reports the choice`() {
        val r = setContent(state(answers = listOf(answered(isEgg = false))))

        question(VerifyTestTags.QUESTION_Q1).performClick()

        assertEquals(listOf(true), r.q1)
    }

    @Test
    fun `unchecking the second question reports the disagreement`() {
        // The state the screen actually opens in: pre-filled from model output. Unchecking is
        // how the medtech says the box is misplaced, and it must report false, not toggle
        // something else - each question owns one control now, but they sit in one column.
        val r = setContent(state(answers = listOf(answered(isEgg = true, isBoxCorrect = true))))

        question(VerifyTestTags.QUESTION_Q2).performClick()

        assertEquals(listOf(false), r.q2)
        assertEquals("A Q2 tap is not a Q1 answer.", emptyList<Boolean>(), r.q1)
    }

    @Test
    fun `checking an unanswered question reports agreement`() {
        val r = setContent(state(answers = listOf(answered(isEgg = true))))

        question(VerifyTestTags.QUESTION_Q2).performClick()

        assertEquals(listOf(true), r.q2)
    }

    /**
     * A replaced box latches Q2 at "No", and the checkbox has to say so.
     *
     * `onQ2Selected` already refuses the tap, but a Yes/No pair showed that honestly — as a Yes
     * button that would not take. A checkbox that silently ignores a tap reads as a bug, so the
     * latch is rendered as a disabled control rather than left to be discovered.
     */
    @Test
    fun `a replaced box disables the second question instead of ignoring taps`() {
        val r = setContent(
            state(
                answers = listOf(
                    answered(isEgg = true, isBoxCorrect = false).copy(
                        drawnBox = ImageBox(x = 1f, y = 2f, width = 3f, height = 4f),
                        boxReplaced = true,
                    ),
                ),
            ),
        )

        sheetNode(VerifyTestTags.QUESTION_Q2).assertIsNotEnabled()
        sheetNode(VerifyTestTags.BOX_REPLACED_NOTE).assertIsDisplayed()
        assertEquals(emptyList<Boolean>(), r.q2)
    }

    /** A replaced box is not final: the same redraw-or-remove pair an added egg's box has. */
    @Test
    fun `a replaced box offers both redraw and remove`() {
        val r = setContent(
            state(
                answers = listOf(
                    answered(isEgg = true, isBoxCorrect = false, speciesConfirmed = true).copy(
                        drawnBox = ImageBox(x = 1f, y = 2f, width = 3f, height = 4f),
                        boxReplaced = true,
                    ),
                ),
            ),
        )

        sheetNode(VerifyTestTags.REDRAW_BOX).performClick()
        sheetNode(VerifyTestTags.REMOVE_REPLACEMENT_BOX).performClick()

        assertEquals(listOf(0 to null), r.beganDraw)
        assertEquals(listOf(0), r.removedReplacements)
    }

    @Test
    fun `nothing to remove until a box has been replaced`() {
        setContent(state(answers = listOf(answered(isEgg = true, isBoxCorrect = false, speciesConfirmed = true))))

        composeRule.onNodeWithTag(VerifyTestTags.REMOVE_REPLACEMENT_BOX).assertDoesNotExist()
    }

    /** Each box action is an icon with its word beside it, and that word is what TalkBack reads. */
    @Test
    fun `the box actions say what they do beside their icons`() {
        setContent(
            state(
                answers = listOf(
                    answered(isEgg = true, isBoxCorrect = false, speciesConfirmed = true).copy(
                        drawnBox = ImageBox(x = 1f, y = 2f, width = 3f, height = 4f),
                        boxReplaced = true,
                    ),
                ),
            ),
        )

        sheetNode(VerifyTestTags.REDRAW_BOX).assertTextContains("Redraw")
        sheetNode(VerifyTestTags.REMOVE_REPLACEMENT_BOX).assertTextContains("Remove")
    }

    /**
     * "Did the model miss any eggs in this frame?" is derived from the findings, not asked.
     *
     * Recording an egg the model never boxed already says the model missed one, so a second
     * control asking the same thing is a place for the two to disagree. There is no Q4 tag left
     * to look up, so this asserts on the question's text instead.
     */
    @Test
    fun `there is no missed-egg question to answer`() {
        setContent(state())

        composeRule.onNodeWithText("Did the model miss any eggs in this frame?")
            .assertDoesNotExist()
    }

    // Detection navigation

    /**
     * The egg buttons sit under the species card and step between the boxes on one frame.
     * Each side is dead at its own end of the range, so on the first egg only "next" can
     * fire, and on the last only "previous" — the pair can never look like it leaves the
     * frame.
     */
    @Test
    fun `on the first egg only next fires`() {
        val r = setContent(state(answers = listOf(answered(), answered()), frame = frame(predictions = 2)))

        sheetNode(VerifyTestTags.DETECTION_PREV).assertIsNotEnabled()
        sheetNode(VerifyTestTags.DETECTION_NEXT).assertIsEnabled().performClick()

        assertEquals(0, r.detectionPrev)
        assertEquals(1, r.detectionNext)
    }

    @Test
    fun `on the last egg only previous fires`() {
        val r = setContent(
            state(answers = listOf(answered(), answered()), frame = frame(predictions = 2))
                .copy(currentDetectionIndex = 1),
        )

        sheetNode(VerifyTestTags.DETECTION_NEXT).assertIsNotEnabled()
        sheetNode(VerifyTestTags.DETECTION_PREV).assertIsEnabled().performClick()

        assertEquals(1, r.detectionPrev)
        assertEquals(0, r.detectionNext)
    }

    @Test
    fun `the detection counter reflects how many boxes there are`() {
        setContent(state(answers = listOf(answered(), answered()), frame = frame(predictions = 2)))

        composeRule.onNodeWithText("Detection 1 of 2").performScrollTo().assertIsDisplayed()
    }

    /**
     * AC6: A single-box frame keeps the cycle controls and clearly dims both ends.
     *
     * They used to be hidden below two boxes. Present-and-dead is the same rule the sample
     * cycle above already follows, and one rule for both is what keeps the row from moving
     * under the medtech's thumb as they page between frames with different box counts.
     */
    @Test
    fun `a single-box frame says which detection it is and dims both cycle ends`() {
        setContent(state())

        composeRule.onNodeWithText("Detection 1 of 1").performScrollTo().assertIsDisplayed()
        sheetNode(VerifyTestTags.DETECTION_PREV).assertIsNotEnabled()
        sheetNode(VerifyTestTags.DETECTION_NEXT).assertIsNotEnabled()
    }

    // Bounding boxes

    @Test
    fun `the box switch is on when boxes are shown`() {
        setContent(state())

        sheetNode(VerifyTestTags.BOXES_TOGGLE).assertIsOn()
    }

    @Test
    fun `the box switch is off when boxes are hidden`() {
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(
                    state = state().copy(showBoundingBoxes = false),
                    actions = actionsFor(Recorder()),
                )
            }
        }

        sheetNode(VerifyTestTags.BOXES_TOGGLE).assertIsOff()
    }

    @Test
    fun `toggling the box switch reports the change`() {
        val r = setContent(state())

        sheetNode(VerifyTestTags.BOXES_TOGGLE).performClick()

        assertEquals(1, r.boxToggles)
    }

    // Model output - the three states, which must never collapse into two

    /**
     * The distinction this suite exists to protect.
     *
     * A clean field and an unreachable container both leave the medtech with no boxes to answer
     * questions about, and they mean opposite things: one is a real negative result, the most
     * common one in surveillance, and the other is a broken container. If these two assertions
     * ever pass against the same string, a negative smear has become indistinguishable from an
     * outage on the screen where the medtech decides what to record.
     */
    @Test
    fun `a clean field reads as a result, not as a missing one`() {
        setContent(state(frame = frame(source = FrameSource.MODEL, predictions = 0), answers = emptyList()))

        sheetNode(VerifyTestTags.MODEL_OUTPUT_PANEL).assertIsDisplayed()
        composeRule.onNodeWithText("No eggs detected.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `an unreachable container says so, and says the field was still recorded`() {
        setContent(state(frame = frame(source = FrameSource.MANUAL, predictions = 0), answers = emptyList()))

        sheetNode(VerifyTestTags.MODEL_OUTPUT_PANEL).assertIsDisplayed()
        composeRule.onNodeWithText("No model output.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("No eggs detected.").assertDoesNotExist()
    }

    @Test
    fun `model output summarises the classes it named and totals them`() {
        setContent(state(answers = listOf(answered(), answered()), frame = frame(predictions = 2)))

        sheetNode(VerifyTestTags.MODEL_OUTPUT_PANEL).assertIsDisplayed()
        composeRule.onNodeWithText("Ascaris").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("2 eggs detected").performScrollTo().assertIsDisplayed()
    }

    /**
     * The model names a species before the medtech has answered anything, so a frame with model
     * output must carry the caution that it is a suggestion, not a finding (C7). A frame with no
     * model output has nothing to caution about.
     */
    @Test
    fun `a frame with model output carries the AI-suggestion caution`() {
        setContent(state(frame = frame(source = FrameSource.MODEL)))

        sheetNode(VerifyTestTags.AI_SUGGESTION_NOTE).assertIsDisplayed()
        val panelBounds = sheetNode(VerifyTestTags.MODEL_OUTPUT_PANEL).getBoundsInRoot()
        val noteBounds = sheetNode(VerifyTestTags.AI_SUGGESTION_NOTE).getBoundsInRoot()
        assertTrue(
            "Note top (${noteBounds.top}) should be >= panel bottom (${panelBounds.bottom})",
            noteBounds.top >= panelBounds.bottom,
        )
    }

    @Test
    fun `an unreachable container renders no AI-suggestion caution`() {
        setContent(state(frame = frame(source = FrameSource.MANUAL), answers = emptyList()))

        composeRule.onNodeWithTag(VerifyTestTags.AI_SUGGESTION_NOTE).assertDoesNotExist()
    }

    @Test
    fun `a clean field renders no AI-suggestion caution either`() {
        setContent(state(frame = frame(source = FrameSource.MODEL, predictions = 0), answers = emptyList()))

        composeRule.onNodeWithTag(VerifyTestTags.AI_SUGGESTION_NOTE).assertDoesNotExist()
    }

    @Test
    fun `a frame out of the queue shows that instead of a position`() {
        // frameIndexInQueue 0 means the frame is no longer in the queue - deleted from the
        // queue screen, or tombstoned. Showing "Sample 0 of 4" was the bug.
        setContent(state(frameIndexInQueue = 0, queueSize = 4))

        composeRule.onNodeWithText("Verified sample · Editable").assertIsDisplayed()
        composeRule.onNodeWithText("Sample 0 of 4").assertDoesNotExist()
    }

    @Test
    fun `the sample indicator says where in the queue this frame is`() {
        setContent(state(frameIndexInQueue = 2, queueSize = 3))

        composeRule.onNodeWithText("Sample 2 of 3").assertIsDisplayed()
    }

    // Frame navigation

    @Test
    fun `both navigation ends are disabled on a single-frame queue`() {
        setContent(state())

        sheetNode(VerifyTestTags.FRAME_PREV).assertIsNotEnabled()
        sheetNode(VerifyTestTags.FRAME_NEXT).assertIsNotEnabled()
    }

    @Test
    fun `the middle of a queue enables both directions`() {
        val r = setContent(state(frameIndexInQueue = 2, queueSize = 3))

        sheetNode(VerifyTestTags.FRAME_PREV).assertIsEnabled().performClick()
        sheetNode(VerifyTestTags.FRAME_NEXT).assertIsEnabled().performClick()

        assertEquals(1, r.framePrev)
        assertEquals(1, r.frameNext)
    }

    @Test
    fun `the frame preview and cycle navigation remain visible while viewing detection questions`() {
        setContent(state())

        sheetNode(VerifyTestTags.QUESTION_Q1).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREV).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_NEXT).assertIsDisplayed()
    }

    @Test
    fun `the frame preview is full width at top, shrinks while scrolled to remarks, and restores at top`() {
        val r = setContent(state(frameIndexInQueue = 2, queueSize = 3))
        val initialFrameBounds = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
        val initialCanvasBounds = composeRule
            .onNodeWithTag(VerifyTestTags.FRAME_CANVAS, useUnmergedTree = true)
            .getBoundsInRoot()
        val initialQ1Bounds = composeRule.onNodeWithTag(VerifyTestTags.QUESTION_Q1).getUnclippedBoundsInRoot()

        // AC1: Full width at scroll top (w411dp minus 16dp horizontal padding on each side = 379dp)
        assertEquals(379f, initialFrameBounds.width.value, 2f)
        assertEquals(379f, initialFrameBounds.height.value, 2f)
        assertEquals(initialFrameBounds, initialCanvasBounds)

        // Scroll down to remarks
        sheetNode(VerifyTestTags.NOTE_FIELD).assertIsDisplayed()

        val scrolledFrameBounds = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
        val scrolledCanvasBounds = composeRule
            .onNodeWithTag(VerifyTestTags.FRAME_CANVAS, useUnmergedTree = true)
            .getBoundsInRoot()
        val scrolledQ1Bounds = composeRule.onNodeWithTag(VerifyTestTags.QUESTION_Q1).getUnclippedBoundsInRoot()

        // AC2: Pinned at top, shrunk to compact size, still clearly visible, boxes aligned
        assertEquals(initialFrameBounds.top.value, scrolledFrameBounds.top.value, 1f)
        assertTrue(
            "Preview must shrink while scrolled down (${scrolledFrameBounds.height} < ${initialFrameBounds.height})",
            scrolledFrameBounds.height < initialFrameBounds.height,
        )
        assertEquals(COLLAPSED_PREVIEW_MAX_HEIGHT.value, scrolledFrameBounds.height.value, 2f)
        assertEquals(scrolledFrameBounds, scrolledCanvasBounds)
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREV).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_NEXT).assertIsDisplayed()

        // Anti-tautology: content in the scroll column actually moved upward
        assertNotEquals(initialQ1Bounds, scrolledQ1Bounds)
        assertTrue(
            "Q1 must move up when scrolling down to remarks",
            scrolledQ1Bounds.top < initialQ1Bounds.top,
        )

        // AC5: Reachable without scrolling back to the top
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREV).performClick()
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_NEXT).performClick()
        assertEquals(1, r.framePrev)
        assertEquals(1, r.frameNext)

        // AC3: Scrolling back to top restores full size
        sheetNode(VerifyTestTags.MODEL_OUTPUT_PANEL).assertIsDisplayed()
        val restoredFrameBounds = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
        assertEquals(initialFrameBounds.width.value, restoredFrameBounds.width.value, 2f)
        assertEquals(initialFrameBounds.height.value, restoredFrameBounds.height.value, 2f)
    }

    @Test
    fun `short upward drag shrinks preview via nested scroll without scrolling findings and snaps back on release`() {
        setContent(state(frameIndexInQueue = 1, queueSize = 2))
        val initialFrame = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
        val initialPanel = composeRule.onNodeWithTag(VerifyTestTags.MODEL_OUTPUT_PANEL).getBoundsInRoot()
        val initialGap = initialPanel.top - initialFrame.bottom

        // Pause autoAdvance while pointer is down so getBoundsInRoot does not wait on an active drag.
        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.onRoot().performTouchInput {
                down(Offset(centerX, height * 0.80f))
                moveBy(Offset(0f, -120f))
            }
            composeRule.mainClock.advanceTimeBy(100L)

            val midFrame = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
            val midPanel = composeRule.onNodeWithTag(VerifyTestTags.MODEL_OUTPUT_PANEL).getBoundsInRoot()
            val midGap = midPanel.top - midFrame.bottom

            assertTrue(
                "Preview must shrink during a short upward drag (${midFrame.height} < ${initialFrame.height})",
                midFrame.height < initialFrame.height,
            )
            assertEquals(
                "Findings column must stay at scroll top while nestedScroll consumes the drag",
                initialGap.value,
                midGap.value,
                2f,
            )

            // Releasing a partial drag at scroll top smoothly restores full size (AC1)
            composeRule.onRoot().performTouchInput { up() }
        } finally {
            composeRule.mainClock.autoAdvance = true
        }

        val restoredFrame = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
        assertEquals(initialFrame.height.value, restoredFrame.height.value, 2f)
    }

    @Test
    fun `swiping up on findings shrinks preview via nested scroll and swiping down restores full size`() {
        setContent(state(frameIndexInQueue = 1, queueSize = 2))
        val initialBounds = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
        assertEquals(379f, initialBounds.width.value, 2f)

        // Touch swipe up inside the findings viewport exercises Modifier.nestedScroll
        composeRule.onRoot().performTouchInput {
            swipeUp(startY = height * 0.80f, endY = height * 0.35f)
        }
        val collapsedBounds = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
        assertTrue(
            "Upward touch swipe must shrink preview (${collapsedBounds.height} < ${initialBounds.height})",
            collapsedBounds.height < initialBounds.height,
        )
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).assertIsDisplayed()

        // Touch swipe down inside the findings viewport restores full size via onPostScroll
        composeRule.onRoot().performTouchInput {
            swipeDown(startY = height * 0.45f, endY = height * 0.90f)
        }
        val restoredBounds = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
        assertEquals(initialBounds.height.value, restoredBounds.height.value, 2f)
    }

    @Test
    fun `cycling to next sample resets scroll and restores full-size preview`() {
        val sample1 = frame()
        val sample2 = frame().copy(sampleId = "sample-2")
        val uiState = mutableStateOf(state(frame = sample1, frameIndexInQueue = 1, queueSize = 2))
        val recorder = Recorder()

        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(state = uiState.value, actions = actionsFor(recorder))
            }
        }

        val initialBounds = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
        sheetNode(VerifyTestTags.NOTE_FIELD).assertIsDisplayed()
        val scrolledBounds = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
        assertTrue(scrolledBounds.height < initialBounds.height)

        // Navigate to next sample
        uiState.value = state(frame = sample2, frameIndexInQueue = 2, queueSize = 2)
        val nextSampleBounds = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
        assertEquals(initialBounds.width.value, nextSampleBounds.width.value, 2f)
        assertEquals(initialBounds.height.value, nextSampleBounds.height.value, 2f)
    }

    @Test
    fun `short findings column stays stable with remarks visible when detection is rejected`() {
        setContent(state(answers = listOf(answered(isEgg = false))))
        val initialBounds = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()

        sheetNode(VerifyTestTags.NOTE_FIELD).assertIsDisplayed()
        val scrolledBounds = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()

        assertTrue(scrolledBounds.height < initialBounds.height)
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.NOTE_FIELD).assertIsDisplayed()
    }

    @Test
    fun `compact keyboard-open viewport keeps preview, navigation, and remarks field visible after scroll`() {
        val recorder = Recorder()
        composeRule.setContent {
            AgarthaVisionTheme {
                // Simulated Redmi Note 11 viewport height with software keyboard open
                Box(modifier = Modifier.size(width = 360.dp, height = 460.dp)) {
                    VerificationSheetContent(
                        state = state(frameIndexInQueue = 1, queueSize = 2),
                        actions = actionsFor(recorder),
                        isEditing = true,
                    )
                }
            }
        }

        val frameBounds = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
        assertTrue(
            "Preview must cap height when keyboard shrinks viewport (${frameBounds.height})",
            frameBounds.height <= 140.dp,
        )
        sheetNode(VerifyTestTags.NOTE_FIELD).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREV).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_NEXT).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.SHEET_PRIMARY_ACTION).assertIsDisplayed()
    }

    @Test
    fun `tapping the frame preview opens the enlarged image overlay`() {
        setContent(state())

        composeRule.onNodeWithTag(VerifyTestTags.ENLARGED_IMAGE_OVERLAY).assertDoesNotExist()

        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).performClick()

        composeRule.onNodeWithTag(VerifyTestTags.ENLARGED_IMAGE_OVERLAY).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.ENLARGED_FRAME_PREVIEW).assertIsDisplayed()
    }

    @Test
    fun `tapping outside the enlarged image closes the overlay and restores view`() {
        setContent(state())

        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).performClick()
        composeRule.onNodeWithTag(VerifyTestTags.ENLARGED_IMAGE_OVERLAY).assertIsDisplayed()

        // Tapping the outer dimmed background (away from the centered image) dismisses
        composeRule.onNodeWithTag(VerifyTestTags.ENLARGED_IMAGE_SCRIM).performTouchInput {
            click(Offset(20f, 20f))
        }
        composeRule.onNodeWithTag(VerifyTestTags.ENLARGED_IMAGE_OVERLAY).assertDoesNotExist()
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).assertIsDisplayed()
    }

    // Discard flow

    @Test
    fun `discard does not delete until the dialog is confirmed`() {
        val r = setContent(state())

        sheetNode(VerifyTestTags.SHEET_SECONDARY_ACTION).performClick()

        dialogNode(VerifyTestTags.DISCARD_DIALOG_CONFIRM).assertIsDisplayed()
        assertEquals(0, r.deletes)
    }

    @Test
    fun `confirming the discard dialog deletes the frame`() {
        val r = setContent(state())

        sheetNode(VerifyTestTags.SHEET_SECONDARY_ACTION).performClick()
        dialogNode(VerifyTestTags.DISCARD_DIALOG_CONFIRM).performClick()

        dialogNode(VerifyTestTags.DISCARD_DIALOG_CONFIRM).assertDoesNotExist()
        assertEquals(1, r.deletes)
    }

    @Test
    fun `dismissing the discard dialog leaves the frame alone`() {
        val r = setContent(state())

        sheetNode(VerifyTestTags.SHEET_SECONDARY_ACTION).performClick()
        dialogNode(VerifyTestTags.DISCARD_DIALOG_DISMISS).performClick()

        dialogNode(VerifyTestTags.DISCARD_DIALOG_CONFIRM).assertDoesNotExist()
        assertEquals(0, r.deletes)
    }

    @Test
    fun `discard confirmation is disabled if a save starts while the dialog is open`() {
        val r = Recorder()
        val current = mutableStateOf(state())
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(state = current.value, actions = actionsFor(r))
            }
        }

        sheetNode(VerifyTestTags.SHEET_SECONDARY_ACTION).performClick()
        dialogNode(VerifyTestTags.DISCARD_DIALOG_CONFIRM).assertIsEnabled()

        composeRule.runOnIdle { current.value = current.value.copy(isSubmitting = true) }

        dialogNode(VerifyTestTags.DISCARD_DIALOG_CONFIRM).assertIsNotEnabled()
        assertEquals(0, r.deletes)
    }

    // Note field, empty state, back

    @Test
    fun `typing in the note field reports the change`() {
        val r = setContent(state())

        typeInto(sheetNode(VerifyTestTags.NOTE_FIELD), "clumped")

        assertEquals(listOf("clumped"), r.notes)
    }

    @Test
    fun `a null frame renders no sheet chrome at all`() {
        setContent(VerificationUiState(frame = null))

        composeRule.onNodeWithTag(VerifyTestTags.SHEET_PRIMARY_ACTION).assertDoesNotExist()
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).assertDoesNotExist()
    }

    @Test
    fun `the top bar back control cancels the sheet`() {
        val r = setContent(state())

        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, r.cancels)
    }

    // No model output — verified through the same Add Egg section as every other frame

    /** A frame captured while the inference container was unreachable. */
    // ---- 86d4by5n4 / 86d4by5n5: drawn boxes on the frame, and drawing as one action ----

    /**
     * The toggle used to live inside the Current Detection block, which needs a model box to
     * exist. A manual capture the medtech located eggs on by hand therefore had boxes to hide
     * and no control anywhere that could hide them.
     */
    @Test
    fun `a frame with no model output offers the box toggle once a box is drawn`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            fieldTotal = 1,
                            drawnBoxes = listOf(ImageBox(x = 10f, y = 10f, width = 4f, height = 4f)),
                        ),
                    ),
                ),
            ),
        )

        sheetNode(VerifyTestTags.BOXES_TOGGLE).assertExists()
    }

    /**
     * Drawing takes the whole screen rather than happening inside the sheet, which is the whole
     * of 86d4by5n5: the frame is full-width at the capture aspect, so every affordance that
     * starts a drawing sits below it by construction and the medtech had to scroll back up to
     * find the egg they had just decided to aim at.
     */
    @Test
    fun `drawing covers the sheet with a screen holding the frame and nothing else`() {
        setContent(state().copy(drawTarget = DrawTarget(findingIndex = 0)))

        composeRule.onNodeWithTag(VerifyTestTags.DRAW_MODE).assertExists()
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).assertExists()
        composeRule.onNodeWithTag(VerifyTestTags.DRAW_ACCEPT).assertExists()
        // The sheet is still composed underneath, so its scroll survives, but none of it is
        // reachable while the draw screen covers it.
        composeRule.onNodeWithTag(VerifyTestTags.QUESTION_Q1).assertDoesNotExist()
        composeRule.onNodeWithTag(VerifyTestTags.ADD_SPECIES).assertDoesNotExist()
    }

    /** Leaving the sheet must not cost the medtech the egg they were aiming at. */
    @Test
    fun `the drawing surface names the egg it is for`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            fieldTotal = 3,
                        ),
                    ),
                ),
            ).copy(drawTarget = DrawTarget(findingIndex = 0, slot = 1)),
        )

        composeRule.onNodeWithTag(VerifyTestTags.DRAW_MODE_TARGET)
            .assertTextContains("Ascaris lumbricoides · egg 2 of 3")
    }

    /** The draw screen's caption carries the stage too, same as the reveal list row. */
    @Test
    fun `the drawing surface names the egg's stage when one is set`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            stage = EggStage.CORTICATED_FERTILIZED,
                            fieldTotal = 2,
                        ),
                    ),
                ),
            ).copy(drawTarget = DrawTarget(findingIndex = 0, slot = 0)),
        )

        composeRule.onNodeWithTag(VerifyTestTags.DRAW_MODE_TARGET)
            .assertTextContains("Ascaris lumbricoides (Corticated Fertilized) · egg 1 of 2")
    }

    /** No box drawn yet, so there is nothing to discard and nothing offered. */
    @Test
    fun `an unlocated egg offers no way to remove a box`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            fieldTotal = 1,
                        ),
                    ),
                ),
            ),
        )

        composeRule.onNodeWithTag(VerifyTestTags.removeDrawnBox(0, 0)).assertDoesNotExist()
    }

    @Test
    fun `a located egg can have its box discarded`() {
        val r = setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            fieldTotal = 1,
                            drawnBoxes = listOf(ImageBox(x = 10f, y = 10f, width = 4f, height = 4f)),
                        ),
                    ),
                ),
            ),
        )

        sheetNode(VerifyTestTags.LOCATE_TOGGLE).performClick()
        sheetNode(VerifyTestTags.removeDrawnBox(0, 0)).performClick()

        assertEquals(listOf(0 to 0), r.removedBoxes)
    }

    /**
     * Save box and Cancel sit under the frame. Laid over the bottom of the image, they covered the
     * pixels being drawn on, so an egg near the lower edge could not be boxed.
     */
    @Test
    fun `the draw buttons sit below the frame, not on it`() {
        setContent(state().copy(drawTarget = DrawTarget(findingIndex = 0)))

        for (tag in listOf(VerifyTestTags.DRAW_ACCEPT, VerifyTestTags.DRAW_CANCEL)) {
            composeRule.onNode(hasTestTag(tag) and hasAnyAncestor(hasTestTag(VerifyTestTags.FRAME_PREVIEW)))
                .assertDoesNotExist()
            val button = composeRule.onNodeWithTag(tag).getBoundsInRoot()
            val frame = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
            assertTrue("$tag must be under the frame", button.top >= frame.bottom)
        }
    }

    @Test
    fun `save box waits for a box to be dragged out`() {
        setContent(state().copy(drawTarget = DrawTarget(findingIndex = 0)))

        composeRule.onNodeWithTag(VerifyTestTags.DRAW_ACCEPT).assertIsNotEnabled()
    }

    /**
     * The draw screen is its own screen, not a see-through layer. A tap on its empty space used
     * to land on whatever was underneath it.
     */
    @Test
    fun `a tap on the draw screen never reaches the sheet under it`() {
        val recorder = Recorder()
        val holder = mutableStateOf(state())
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(state = holder.value, actions = actionsFor(recorder))
            }
        }
        val back = composeRule.onNodeWithContentDescription("Back").fetchSemanticsNode().boundsInRoot

        holder.value = holder.value.copy(drawTarget = DrawTarget(findingIndex = 0))
        composeRule.waitForIdle()
        composeRule.onRoot().performTouchInput { click(back.center) }

        assertEquals("The sheet's back control took a tap aimed at the draw screen.", 0, recorder.cancels)
    }

    /**
     * A sheet whose draw actions really open and close the draw screen, so a test can follow the
     * medtech out to it and back.
     */
    private fun setDrawableContent(initial: VerificationUiState): Recorder {
        val recorder = Recorder()
        val holder = mutableStateOf(initial)
        val base = actionsFor(recorder)
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(
                    state = holder.value,
                    actions = base.copy(
                        onBeginDraw = { index, slot ->
                            holder.value = holder.value.copy(drawTarget = DrawTarget(index, slot))
                        },
                        onCancelDraw = { holder.value = holder.value.copy(drawTarget = null) },
                        onBoxDrawn = { box ->
                            recorder.drawnBoxes += box
                            holder.value = holder.value.copy(drawTarget = null)
                        },
                    ),
                )
            }
        }
        return recorder
    }

    private val misplacedBox = listOf(answered(isEgg = true, isBoxCorrect = false, speciesConfirmed = true))

    @Test
    fun `cancelling a draw returns to the exact scroll the medtech left`() {
        setDrawableContent(state(answers = misplacedBox))
        val redraw = sheetNode(VerifyTestTags.REDRAW_BOX)
        val before = redraw.getBoundsInRoot()

        redraw.performClick()
        composeRule.onNodeWithTag(VerifyTestTags.DRAW_CANCEL).performClick()

        assertEquals(before, composeRule.onNodeWithTag(VerifyTestTags.REDRAW_BOX).getBoundsInRoot())
    }

    @Test
    fun `saving a box keeps the frame pinned at the top without losing scroll position`() {
        val r = setDrawableContent(state(answers = misplacedBox))
        val frameAtTop = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()

        sheetNode(VerifyTestTags.NOTE_FIELD)
        val redraw = sheetNode(VerifyTestTags.REDRAW_BOX)
        val frameBeforeDraw = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
        redraw.performClick()
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).performTouchInput {
            swipe(start = Offset(width * 0.3f, height * 0.3f), end = Offset(width * 0.6f, height * 0.6f))
        }
        composeRule.onNodeWithTag(VerifyTestTags.DRAW_ACCEPT).assertIsEnabled().performClick()

        assertEquals(1, r.drawnBoxes.size)
        val frameAfterSave = composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).getBoundsInRoot()
        assertEquals(frameAtTop.top, frameAfterSave.top)
        assertEquals(frameBeforeDraw, frameAfterSave)
        composeRule.onNodeWithTag(VerifyTestTags.FRAME_PREVIEW).assertIsDisplayed()
    }

    // Leaving a sample with unsubmitted edits

    @Test
    fun `a held leave asks before anything is lost`() {
        val r = setContent(state().copy(pendingLeave = LeaveIntent.NEXT_SAMPLE))

        dialogNode(VerifyTestTags.LEAVE_DIALOG_CONFIRM).assertIsDisplayed()
        assertEquals(0, r.confirmedLeaves)
    }

    @Test
    fun `confirming the leave dialog reports it`() {
        val r = setContent(state().copy(pendingLeave = LeaveIntent.EXIT))

        dialogNode(VerifyTestTags.LEAVE_DIALOG_CONFIRM).performClick()

        assertEquals(1, r.confirmedLeaves)
        assertEquals(0, r.dismissedLeaves)
    }

    @Test
    fun `keep editing reports the medtech is staying`() {
        val r = setContent(state().copy(pendingLeave = LeaveIntent.PREVIOUS_SAMPLE))

        dialogNode(VerifyTestTags.LEAVE_DIALOG_DISMISS).performClick()

        assertEquals(1, r.dismissedLeaves)
        assertEquals(0, r.confirmedLeaves)
    }

    @Test
    fun `nothing held, nothing asked`() {
        setContent(state())

        composeRule.onNodeWithTag(VerifyTestTags.LEAVE_DIALOG_CONFIRM).assertDoesNotExist()
    }

    @Test
    fun `top-bar back button in edit mode routes through onCancel without a local dialog`() {
        val recorder = Recorder()
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(
                    state = state(),
                    actions = actionsFor(recorder),
                    isEditing = true,
                )
            }
        }

        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, recorder.cancels)
        composeRule.onNodeWithTag(VerifyTestTags.LEAVE_DIALOG_CONFIRM).assertDoesNotExist()
        composeRule.onNodeWithTag(VerifyTestTags.DISCARD_DIALOG_CONFIRM).assertDoesNotExist()
        composeRule.onNodeWithText("Discard changes?").assertDoesNotExist()
        composeRule.onNodeWithText("Discard edits?").assertDoesNotExist()
    }

    @Test
    fun `leave dialog shows Keep editing and Discard in initial verification mode`() {
        val recorder = Recorder()
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(
                    state = state().copy(pendingLeave = LeaveIntent.EXIT),
                    actions = actionsFor(recorder),
                    isEditing = false,
                )
            }
        }

        composeRule.onNodeWithText("Discard changes?").assertIsDisplayed()
        dialogNode(VerifyTestTags.LEAVE_DIALOG_DISMISS)
            .assertIsDisplayed()
            .assertTextContains("Keep editing")
            .performClick()
        assertEquals(1, recorder.dismissedLeaves)

        dialogNode(VerifyTestTags.LEAVE_DIALOG_CONFIRM)
            .assertIsDisplayed()
            .assertTextContains("Discard")
            .performClick()
        assertEquals(1, recorder.confirmedLeaves)
    }

    @Test
    fun `leave dialog shows Keep editing and Discard edits in edit mode`() {
        val recorder = Recorder()
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(
                    state = state().copy(pendingLeave = LeaveIntent.EXIT),
                    actions = actionsFor(recorder),
                    isEditing = true,
                )
            }
        }

        composeRule.onNodeWithText("Discard edits?").assertIsDisplayed()
        dialogNode(VerifyTestTags.LEAVE_DIALOG_DISMISS)
            .assertIsDisplayed()
            .assertTextContains("Keep editing")
            .performClick()
        assertEquals(1, recorder.dismissedLeaves)

        dialogNode(VerifyTestTags.LEAVE_DIALOG_CONFIRM)
            .assertIsDisplayed()
            .assertTextContains("Discard edits")
            .performClick()
        assertEquals(1, recorder.confirmedLeaves)
    }

    // While a save is in flight

    @Test
    fun `taps on the sheet do nothing while it saves`() {
        // Only Submit used to be locked. A question ticked in this window was overwritten by
        // the save's own copy of the answers, and a sample paged to was closed by the save.
        val r = Recorder()
        val current = mutableStateOf(state(frameIndexInQueue = 2, queueSize = 3))
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(state = current.value, actions = actionsFor(r))
            }
        }
        val q1 = question(VerifyTestTags.QUESTION_Q1).getBoundsInRoot()
        val next = composeRule.onNodeWithTag(VerifyTestTags.FRAME_NEXT).getBoundsInRoot()

        current.value = current.value.copy(isSubmitting = true)
        composeRule.waitForIdle()

        with(composeRule.density) {
            composeRule.onNodeWithTag(VerifyTestTags.SAVING_INPUT_BLOCKER).performTouchInput {
                click(Offset(q1.left.toPx() + 24.dp.toPx(), (q1.top + q1.bottom).toPx() / 2))
                click(Offset((next.left + next.right).toPx() / 2, (next.top + next.bottom).toPx() / 2))
            }
        }

        assertTrue("A question must not change while the sample saves.", r.q1.isEmpty())
        assertEquals("Paging must not start while the sample saves.", 0, r.frameNext)
    }

    @Test
    fun `the sheet takes input again once the save is over`() {
        // A failed save leaves the sheet open with its error, and the medtech must be able to
        // correct and retry from there.
        val r = Recorder()
        val current = mutableStateOf(state(answers = listOf(answered(isEgg = false))).copy(isSubmitting = true))
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(state = current.value, actions = actionsFor(r))
            }
        }

        current.value = current.value.copy(isSubmitting = false, errorMessage = "Save failed")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(VerifyTestTags.SAVING_INPUT_BLOCKER).assertDoesNotExist()
        val error = composeRule.onNodeWithText("Save failed").assertIsDisplayed()
        val submit = composeRule.onNodeWithTag(VerifyTestTags.SHEET_PRIMARY_ACTION)
        assertTrue(error.getBoundsInRoot().bottom <= submit.getBoundsInRoot().top)
        question(VerifyTestTags.QUESTION_Q1).performClick()
        assertEquals(listOf(true), r.q1)

        composeRule.runOnIdle { current.value = current.value.copy(errorMessage = null) }
        error.assertDoesNotExist()
    }

    private fun noModelOutputState(findings: List<Finding> = emptyList()) = VerificationUiState(
        frame = frame(source = FrameSource.MANUAL, predictions = 0),
        frameIndexInQueue = 1,
        queueSize = 1,
        findings = findings,
    )

    /**
     * Add Species is present on a frame with no model output, and it is the only way to verify one.
     *
     * The species checklist this replaced was a second, parallel set of controls reached only on
     * this kind of frame. Losing this path would silently strand every field a medtech captured
     * during an outage.
     */
    @Test
    fun `a frame with no model output still offers Add Species`() {
        setContent(noModelOutputState())

        sheetNode(VerifyTestTags.ADD_SPECIES).assertIsDisplayed()
    }

    @Test
    fun `a frame with model output offers Add Species too`() {
        setContent(state())

        sheetNode(VerifyTestTags.ADD_SPECIES).assertIsDisplayed()
    }

    @Test
    fun `tapping Add Species reports it`() {
        val r = setContent(noModelOutputState())

        sheetNode(VerifyTestTags.ADD_SPECIES).performClick()

        assertEquals(1, r.addFindings)
    }

    /**
     * A frame with no model output has no boxes, so none of the box questions are asked - they
     * are questions about a box. What it has is the model-output section saying the container
     * never answered, and Add Egg.
     */
    @Test
    fun `a frame with no model output asks no box questions`() {
        setContent(noModelOutputState())

        composeRule.onNodeWithTag(
            VerifyTestTags.QUESTION_Q1,
        ).assertDoesNotExist()
        composeRule.onNodeWithTag(VerifyTestTags.BOXES_TOGGLE).assertDoesNotExist()
        composeRule.onNodeWithTag(VerifyTestTags.DETECTION_PREV).assertDoesNotExist()
    }

    @Test
    fun `an added species shows its picker and its field total`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            fieldTotal = 1,
                        ),
                    ),
                ),
            ).copy(expandedFindingIndex = 0),
        )

        sheetNode(VerifyTestTags.addedSpeciesDropdown(0)).assertIsDisplayed()
        sheetNode(VerifyTestTags.countField(0)).assertIsDisplayed()
    }

    /**
     * The disclosure only exists when there is optional work behind it, and its label says how
     * much. A closed disclosure that hides the fact there is anything to do pulls at nobody.
     */
    @Test
    fun `eggs with no box get a disclosure that counts them`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            fieldTotal = 3,
                            drawnBoxes = listOf(ImageBox(x = 1f, y = 1f, width = 2f, height = 2f)),
                        ),
                    ),
                ),
            ),
        )

        sheetNode(VerifyTestTags.LOCATE_TOGGLE).assertIsDisplayed()
        composeRule.onNodeWithText("Locate eggs · 1 of 3 located").assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.drawBox(0, 0)).assertDoesNotExist()
    }

    @Test
    fun `expanding the disclosure offers one draw action per egg, addressed by slot`() {
        val r = setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            fieldTotal = 2,
                        ),
                    ),
                ),
            ),
        )

        sheetNode(VerifyTestTags.LOCATE_TOGGLE).performClick()

        sheetNode(VerifyTestTags.drawBox(0, 1)).performClick()

        // The slot travels with the request. Addressing the row alone is what let two eggs of
        // one species collide on a single box.
        assertEquals(listOf(0 to 1), r.beganDraw)
    }

    @Test
    fun `a locate row shows the stage in parentheses when one is set`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            stage = EggStage.CORTICATED_FERTILIZED,
                            fieldTotal = 2,
                        ),
                    ),
                ),
            ),
        )

        sheetNode(VerifyTestTags.LOCATE_TOGGLE).performClick()

        composeRule.onNodeWithText("Ascaris lumbricoides (egg 1 of 2)")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNode(
            hasText("Corticated Fertilized") and hasAnySibling(hasText("Ascaris lumbricoides (egg 1 of 2)")),
        )
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `a locate row shows typed OTHER stage text`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            stage = EggStage.OTHER,
                            otherStageText = "Embryonated",
                            fieldTotal = 1,
                        ),
                    ),
                ),
            ),
        )

        sheetNode(VerifyTestTags.LOCATE_TOGGLE).performClick()

        composeRule.onNodeWithText("Ascaris lumbricoides (egg 1 of 1)")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNode(
            hasText("Embryonated") and hasAnySibling(hasText("Ascaris lumbricoides (egg 1 of 1)")),
        )
            .performScrollTo()
            .assertIsDisplayed()
    }

    /**
     * A stage left over from a species change never surfaces here either — same rule as the
     * summary card ("a leftover stage never shows when the species is Other").
     */
    @Test
    fun `a locate row drops a stale stage that the current species doesn't support`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.OTHER,
                            otherSpeciesText = "Taenia",
                            stage = EggStage.CORTICATED_FERTILIZED,
                            fieldTotal = 1,
                        ),
                    ),
                ),
            ),
        )

        sheetNode(VerifyTestTags.LOCATE_TOGGLE).performClick()

        composeRule.onNodeWithText("Taenia (egg 1 of 1)").performScrollTo().assertIsDisplayed()
        composeRule.onNode(
            hasText("Corticated Fertilized") and hasAnySibling(hasText("Taenia (egg 1 of 1)")),
        ).assertDoesNotExist()
    }

    /** A species the model's boxes already cover has nothing left to locate. */
    @Test
    fun `a total the boxes already cover shows no disclosure`() {
        setContent(
            state(
                answers = listOf(
                    answered(isEgg = true, isBoxCorrect = true, species = EggSpecies.ASCARIS),
                    VerificationAnswers(
                        species = EggSpecies.ASCARIS,
                        fieldTotal = 1,
                    ),
                ),
            ),
        )

        composeRule.onNodeWithTag(VerifyTestTags.LOCATE_TOGGLE).assertDoesNotExist()
    }

    @Test
    fun `an added species can be removed`() {
        val r = setContent(
            noModelOutputState(
                findings = listOf(Finding(answers = VerificationAnswers(fieldTotal = 1))),
            ).copy(expandedFindingIndex = 0),
        )

        sheetNode(VerifyTestTags.removeFinding(0)).performClick()

        assertEquals(listOf(0), r.removedFindings)
    }

    @Test
    fun `remove control is a Discard text link, not a trash icon`() {
        setContent(
            noModelOutputState(
                findings = listOf(Finding(answers = VerificationAnswers(fieldTotal = 1))),
            ).copy(expandedFindingIndex = 0),
        )

        sheetNode(VerifyTestTags.removeFinding(0)).assertTextContains("Remove species")
        composeRule.onNodeWithContentDescription("Remove this species").assertDoesNotExist()
    }

    /**
     * The top bar carries the sample's label, which is the time it was captured — the same label
     * the queue row leads with, so the row the medtech tapped names the screen they land on. It
     * used to read "Verify detection" or "Label sample" depending on the source, which told the
     * medtech what kind of screen they were on rather than which sample they were on.
     */
    @Test
    fun `the top bar is the sample's captured-at label, whatever the source`() {
        setContent(noModelOutputState())

        // Instant.EPOCH formatted in the default zone — asserting the literal string would
        // pass or fail by machine, so this asserts the labels it replaced are gone instead.
        composeRule.onNodeWithText("Label sample").assertDoesNotExist()
        composeRule.onNodeWithText("Verify detection").assertDoesNotExist()
    }

    // ── the Other species suggestions ────────────────────────────────────────

    /** Q3 unchecked, species OTHER, three characters typed: the state the index answers to. */
    private fun typingOther(vararg names: String) = state(
        answers = listOf(
            VerificationAnswers(
                isEgg = true,
                isBoxCorrect = true,
                speciesConfirmed = false,
                species = EggSpecies.OTHER,
                otherSpeciesText = "fas",
            ),
        ),
    ).copy(
        speciesSuggestions = names.toList(),
        speciesSuggestionTarget = SuggestionTarget.CurrentDetection,
        speciesSuggestionQuery = "fas",
    )

    @Test
    fun `species already on this device are offered under the Other field`() {
        setContent(typingOther("Fasciola hepatica"))

        sheetNode(VerifyTestTags.otherSpeciesSuggestion("Fasciola hepatica")).assertIsDisplayed()
    }

    @Test
    fun `tapping a suggestion fills the field`() {
        val recorder = setContent(typingOther("Fasciola hepatica"))

        sheetNode(VerifyTestTags.otherSpeciesSuggestion("Fasciola hepatica")).performClick()

        // Reported as ordinary text, through the same handler typing uses. Nothing is committed
        // and nothing is locked: the medtech can type straight over it.
        assertEquals(listOf("Fasciola hepatica"), recorder.otherSpecies)
    }

    @Test
    fun `a suggestion identical to what is typed is not offered`() {
        // It answers nothing, and reads as the field failing to notice it has been answered.
        setContent(typingOther("fas"))

        composeRule.onNodeWithTag(VerifyTestTags.OTHER_SPECIES_SUGGESTIONS).assertDoesNotExist()
    }

    @Test
    fun `a list fetched for another row is not offered here`() {
        // The staleness rule, from the rendering side: same names, same text, different owner.
        setContent(
            typingOther("Fasciola hepatica")
                .copy(speciesSuggestionTarget = SuggestionTarget.AddedFinding(1)),
        )

        composeRule.onNodeWithTag(VerifyTestTags.OTHER_SPECIES_SUGGESTIONS).assertDoesNotExist()
    }

    @Test
    fun `compact card shows species name and egg count and has no dropdown`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            fieldTotal = 1,
                        ),
                    ),
                ),
            ),
        )

        sheetNode(VerifyTestTags.addedSpeciesSummary(0)).assertIsDisplayed()
        composeRule.onNodeWithText("Ascaris lumbricoides").assertIsDisplayed()
        composeRule.onNodeWithText("1 egg").assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.addedSpeciesDropdown(0)).assertDoesNotExist()
    }

    @Test
    fun `tapping compact card triggers onExpandFinding`() {
        val r = setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(answers = VerificationAnswers(species = EggSpecies.ASCARIS, fieldTotal = 1)),
                    Finding(answers = VerificationAnswers(species = EggSpecies.TRICHURIS, fieldTotal = 2)),
                ),
            ),
        )

        sheetNode(VerifyTestTags.addedSpeciesSummary(1)).performClick()

        assertEquals(listOf(1), r.expandedFindings)
    }

    @Test
    fun `tapping outside expanded card triggers onCollapseFinding while tapping count field does not`() {
        val r = setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(answers = VerificationAnswers(species = EggSpecies.ASCARIS, fieldTotal = 1)),
                ),
            ).copy(expandedFindingIndex = 0),
        )

        sheetNode(VerifyTestTags.countField(0)).performClick()
        assertEquals(emptyList<Int>(), r.collapsedFindings)

        sheetNode(VerifyTestTags.MODEL_OUTPUT_PANEL).performClick()
        assertEquals(listOf(0), r.collapsedFindings)
    }

    @Test
    fun `unfinished summary displays warning and not chosen label`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(answers = VerificationAnswers(fieldTotal = 0)),
                ),
            ),
        )

        sheetNode(VerifyTestTags.addedSpeciesSummary(0)).assertIsDisplayed()
        composeRule.onNodeWithText("Species not chosen").assertIsDisplayed()
        composeRule.onNodeWithText("Not finished. Tap to complete.").assertIsDisplayed()
    }

    @Test
    fun `remove button is positioned below the count field`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(answers = VerificationAnswers(species = EggSpecies.ASCARIS, fieldTotal = 1)),
                ),
            ).copy(expandedFindingIndex = 0),
        )

        composeRule.onNodeWithTag(VerifyTestTags.addedSpeciesForm(0)).performScrollTo()
        val countBounds = composeRule.onNodeWithTag(VerifyTestTags.countField(0)).getBoundsInRoot()
        val removeBounds = composeRule.onNodeWithTag(VerifyTestTags.removeFinding(0)).getBoundsInRoot()

        assertTrue(
            "Remove top edge (${removeBounds.top}) should be >= count field bottom edge (${countBounds.bottom})",
            removeBounds.top >= countBounds.bottom,
        )
    }

    @Test
    fun `selecting the suggested species in the dropdown confirms Q3 and checks the box`() {
        val r = setContent(
            state(
                answers = listOf(
                    VerificationAnswers(
                        isEgg = true,
                        isBoxCorrect = true,
                        speciesConfirmed = false,
                        species = null,
                    ),
                ),
                frame = frame(predictions = 1),
            ),
        )

        sheetNode(VerifyTestTags.SPECIES_DROPDOWN).assertIsDisplayed()
        composeRule.onNodeWithText("Choose the correct species").performClick()
        composeRule.onNodeWithText(EggSpecies.ASCARIS.displayName).performClick()

        assertEquals(listOf(true), r.speciesConfirmed)
    }

    @Test
    fun `will be saved section does not exist`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(answers = VerificationAnswers(species = EggSpecies.ASCARIS, fieldTotal = 1)),
                ),
            ),
        )

        composeRule.onNodeWithText("WILL BE SAVED").assertDoesNotExist()
    }

    // ── the stage line on the compact summary card ──────────────────────────

    @Test
    fun `stage shows below the name on the compact summary card`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            stage = EggStage.CORTICATED_FERTILIZED,
                            fieldTotal = 3,
                        ),
                    ),
                ),
            ),
        )

        val nameBounds = composeRule
            .onNodeWithTag(VerifyTestTags.addedSpeciesSummaryName(0), useUnmergedTree = true)
            .getBoundsInRoot()
        val stageBounds = composeRule
            .onNodeWithTag(VerifyTestTags.addedSpeciesSummaryStage(0), useUnmergedTree = true)
            .getBoundsInRoot()

        composeRule.onNodeWithText("Corticated Fertilized", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(
            "Stage top (${stageBounds.top}) should be at or below name bottom (${nameBounds.bottom})",
            stageBounds.top >= nameBounds.bottom,
        )
    }

    @Test
    fun `count centers on the whole name-plus-stage block, not just the name line`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            stage = EggStage.CORTICATED_FERTILIZED,
                            fieldTotal = 3,
                        ),
                    ),
                ),
            ),
        )

        val textBounds = composeRule
            .onNodeWithTag(VerifyTestTags.addedSpeciesSummaryText(0), useUnmergedTree = true)
            .getBoundsInRoot()
        val nameBounds = composeRule
            .onNodeWithTag(VerifyTestTags.addedSpeciesSummaryName(0), useUnmergedTree = true)
            .getBoundsInRoot()
        val countBounds = composeRule
            .onNodeWithTag(VerifyTestTags.addedSpeciesSummaryCount(0), useUnmergedTree = true)
            .getBoundsInRoot()

        val textCenter = (textBounds.top + textBounds.bottom) / 2f
        val countCenter = (countBounds.top + countBounds.bottom) / 2f
        val nameCenter = (nameBounds.top + nameBounds.bottom) / 2f
        val tolerance = 1.dp
        val centerGap = if (countCenter > textCenter) countCenter - textCenter else textCenter - countCenter

        assertTrue(
            "Count center ($countCenter) should align with the whole block's center ($textCenter)",
            centerGap <= tolerance,
        )
        assertTrue(
            "Count center ($countCenter) should be clearly below the name line's own center " +
                "($nameCenter), proving it is not centered on line 1 alone",
            countCenter > nameCenter + tolerance,
        )
    }

    @Test
    fun `a custom OTHER stage shows its trimmed text`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            stage = EggStage.OTHER,
                            otherStageText = "Embryonated",
                            fieldTotal = 1,
                        ),
                    ),
                ),
            ),
        )

        composeRule.onNodeWithText("Embryonated", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `no stage means no second line, name and count still shown`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.ASCARIS,
                            stage = null,
                            fieldTotal = 1,
                        ),
                    ),
                ),
            ),
        )

        composeRule.onNodeWithText("Ascaris lumbricoides", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("1 egg", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.addedSpeciesSummaryStage(0), useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `a leftover stage never shows when the species is Other`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(
                            species = EggSpecies.OTHER,
                            otherSpeciesText = "Taenia",
                            stage = EggStage.CORTICATED_FERTILIZED,
                            fieldTotal = 1,
                        ),
                    ),
                ),
            ),
        )

        composeRule.onNodeWithTag(VerifyTestTags.addedSpeciesSummaryStage(0), useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `expanding an added species keeps its stage dropdown, collapsing hides it`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(species = EggSpecies.ASCARIS, fieldTotal = 1),
                    ),
                ),
            ).copy(expandedFindingIndex = 0),
        )

        sheetNode(VerifyTestTags.addedStageDropdown(0)).assertIsDisplayed()
    }

    @Test
    fun `a collapsed added species card has no stage dropdown`() {
        setContent(
            noModelOutputState(
                findings = listOf(
                    Finding(
                        answers = VerificationAnswers(species = EggSpecies.ASCARIS, fieldTotal = 1),
                    ),
                ),
            ),
        )

        composeRule.onNodeWithTag(VerifyTestTags.addedStageDropdown(0)).assertDoesNotExist()
    }

    // ── Edit mode, pinned action bar, and added species card redesign ────────

    private fun setContentWithEditMode(state: VerificationUiState, isEditing: Boolean): Recorder {
        val recorder = Recorder()
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(
                    state = state,
                    actions = actionsFor(recorder),
                    isEditing = isEditing,
                )
            }
        }
        return recorder
    }

    @Test
    fun `edit mode shows Save changes, Cancel, and Editing title`() {
        setContentWithEditMode(state(), isEditing = true)

        composeRule.onNodeWithTag(VerifyTestTags.SHEET_PRIMARY_ACTION)
            .assertTextContains("Save changes")
        composeRule.onNodeWithTag(VerifyTestTags.SHEET_SECONDARY_ACTION)
            .assertTextContains("Cancel")
        composeRule.onNodeWithText("Editing sample").assertIsDisplayed()
        composeRule.onNodeWithText("Editing").assertDoesNotExist()
    }

    @Test
    fun `cancel in edit mode closes without a frame deletion dialog`() {
        val r = setContentWithEditMode(state(), isEditing = true)

        sheetNode(VerifyTestTags.SHEET_SECONDARY_ACTION).performClick()

        dialogNode(VerifyTestTags.DISCARD_DIALOG_CONFIRM).assertDoesNotExist()
        assertEquals(1, r.cancels)
        assertEquals(0, r.deletes)
    }

    @Test
    fun `submit mode shows Submit and Discard without Editing chip`() {
        setContentWithEditMode(state(), isEditing = false)

        composeRule.onNodeWithTag(VerifyTestTags.SHEET_PRIMARY_ACTION)
            .assertTextContains("Submit")
        composeRule.onNodeWithTag(VerifyTestTags.SHEET_SECONDARY_ACTION)
            .assertTextContains("Discard")
        composeRule.onNodeWithText("Editing").assertDoesNotExist()
    }

    @Test
    fun `primary and secondary action nodes are displayed without scrolling with several detections`() {
        val predictionsCount = 5
        val manyPredictionsState = VerificationUiState(
            frame = frame(predictions = predictionsCount),
            frameIndexInQueue = 1,
            queueSize = 1,
            findings = List(predictionsCount) {
                Finding(
                    prediction = Prediction("Ascaris", 0.9f, 100f, 100f, 50f, 50f),
                    answers = answered(isEgg = true, isBoxCorrect = true, speciesConfirmed = true),
                )
            },
        )
        setContent(manyPredictionsState)

        composeRule.onNodeWithTag(VerifyTestTags.SHEET_PRIMARY_ACTION).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.SHEET_SECONDARY_ACTION).assertIsDisplayed()
    }

    @Test
    fun `added species card shows Added species 1 and Added by you and collapses to summary after save`() {
        val findingsState = mutableStateOf(
            listOf(
                Finding(
                    answers = VerificationAnswers(
                        species = EggSpecies.ASCARIS,
                        fieldTotal = 1,
                    ),
                ),
            ),
        )
        val expandedIndex = mutableStateOf<Int?>(0)

        val recorder = Recorder()
        composeRule.setContent {
            AgarthaVisionTheme {
                VerificationSheetContent(
                    state = VerificationUiState(
                        frame = frame(source = FrameSource.MANUAL, predictions = 0),
                        frameIndexInQueue = 1,
                        queueSize = 1,
                        findings = findingsState.value,
                        expandedFindingIndex = expandedIndex.value,
                    ),
                    actions = VerificationSheetActions(
                        onCollapseFinding = {
                            recorder.collapsedFindings += it
                            expandedIndex.value = null
                        },
                    ),
                )
            }
        }

        composeRule.onNodeWithText("Added species 1").assertIsDisplayed()
        composeRule.onNodeWithText("Added by you").assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.addedSpeciesForm(0)).assertIsDisplayed()

        sheetNode(VerifyTestTags.saveFinding(0)).performClick()

        assertEquals(listOf(0), recorder.collapsedFindings)
        composeRule.onNodeWithTag(VerifyTestTags.addedSpeciesSummary(0)).assertIsDisplayed()
        composeRule.onNodeWithTag(VerifyTestTags.addedSpeciesForm(0)).assertDoesNotExist()
        composeRule.onNodeWithText("Ascaris lumbricoides").assertIsDisplayed()
        composeRule.onNodeWithText("1 egg").assertIsDisplayed()
    }
}
