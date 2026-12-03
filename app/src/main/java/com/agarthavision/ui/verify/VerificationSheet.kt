@file:Suppress("FunctionNaming", "LongMethod", "LongParameterList", "TooManyFunctions")

package com.agarthavision.ui.verify

import androidx.activity.compose.BackHandler
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.request.ImageRequest
import com.agarthavision.R
import com.agarthavision.domain.inference.InferenceState
import com.agarthavision.domain.inference.Prediction
import com.agarthavision.domain.model.EggSpecies
import com.agarthavision.domain.model.EggStage
import com.agarthavision.domain.model.FlaggedFrame
import com.agarthavision.domain.model.FrameSource
import com.agarthavision.domain.usecase.records.SampleImageSource
import com.agarthavision.domain.usecase.records.SampleImageUnavailableReason
import com.agarthavision.domain.usecase.verify.Finding
import com.agarthavision.domain.usecase.verify.VerificationAnswers
import com.agarthavision.domain.usecase.verify.VerificationTarget
import com.agarthavision.ui.components.AgarthaButton
import com.agarthavision.ui.components.AgarthaButtonVariant
import com.agarthavision.ui.components.AgarthaToastHost
import com.agarthavision.ui.components.LocalAppLocked
import com.agarthavision.ui.components.ResizeForKeyboard
import com.agarthavision.ui.components.rememberAgarthaToastState
import com.agarthavision.ui.records.isBinomial
import com.agarthavision.ui.theme.AgarthaTheme
import com.agarthavision.ui.theme.AgarthaVisionTheme
import com.agarthavision.ui.theme.AppColors
import com.agarthavision.ui.theme.DialogShape
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun VerificationSheet(
    frame: FlaggedFrame,
    onDismiss: () -> Unit,
    viewModel: VerificationViewModel = hiltViewModel(),
    /**
     * What the medtech already said about this sample, when it has been verified before.
     *
     * Empty for a sample opened from capture, which has no history yet. Supplied by the queue,
     * which loads it through `OpenVerificationTargetUseCase` - without it, reopening a verified
     * sample would show a blank questionnaire and the edit would be a re-review.
     */
    prior: VerificationTarget? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val toastState = rememberAgarthaToastState()
    val finishFirst = stringResource(R.string.verify_add_species_blocked)

    // Keyed on the id and prior target: FlaggedFrame equality covers mutable fields
    // such as the answers already given, so keying on the frame would re-seed it — and wipe
    // the in-progress answers — every time the store re-emits.
    LaunchedEffect(frame.sampleId, prior) {
        viewModel.setFrame(frame, prior)
    }

    LaunchedEffect(viewModel, toastState) {
        viewModel.events.collect { event ->
            when (event) {
                is VerificationEvent.Dismiss -> onDismiss()
                is VerificationEvent.ShowError -> Unit
                VerificationEvent.FinishCurrentSpeciesFirst -> toastState.show(finishFirst)
            }
        }
    }

    BackHandler(enabled = !LocalAppLocked.current, onBack = viewModel::onCancel)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AgarthaTheme.colors.background)
            .systemBarsPadding(),
    ) {
        VerificationSheetContent(
            state = state,
            actions = VerificationSheetActions(
                onQ1Selected = viewModel::onQ1Selected,
                onQ2Selected = viewModel::onQ2Selected,
                onSpeciesConfirmed = viewModel::onSpeciesConfirmed,
                onConfirmDetection = viewModel::onConfirmDetection,
                onRejectDetection = viewModel::onRejectDetection,
                onSpeciesSelected = viewModel::onSpeciesSelected,
                onStageSelected = viewModel::onStageSelected,
                onOtherStageChanged = viewModel::onOtherStageChanged,
                onOtherSpeciesChanged = viewModel::onOtherSpeciesChanged,
                onDetectionPrev = viewModel::onDetectionPrev,
                onDetectionNext = viewModel::onDetectionNext,
                onFramePrev = viewModel::onFramePrev,
                onFrameNext = viewModel::onFrameNext,
                onDeleteFrame = viewModel::onDeleteFrame,
                onToggleBoundingBoxes = viewModel::onToggleBoundingBoxes,
                onSubmit = viewModel::onSubmit,
                onCancel = viewModel::onCancel,
                onUserNoteChanged = viewModel::onUserNoteChanged,
                onAddSpecies = viewModel::onAddSpecies,
                onRemoveFinding = viewModel::onRemoveFinding,
                onExpandFinding = viewModel::onExpandFinding,
                onCollapseFinding = viewModel::onCollapseFinding,
                onFieldTotalChanged = viewModel::onFieldTotalChanged,
                onAddedSpeciesSelected = viewModel::onAddedSpeciesSelected,
                onAddedStageSelected = viewModel::onAddedStageSelected,
                onAddedOtherSpeciesChanged = viewModel::onAddedOtherSpeciesChanged,
                onAddedOtherStageChanged = viewModel::onAddedOtherStageChanged,
                onBeginDraw = viewModel::onBeginDraw,
                onBoxDrawn = viewModel::onBoxDrawn,
                onCancelDraw = viewModel::onCancelDraw,
                onRemoveDrawnBox = viewModel::onRemoveDrawnBox,
                onRemoveReplacementBox = viewModel::onRemoveReplacementBox,
                onConfirmLeave = viewModel::onConfirmLeave,
                onDismissLeave = viewModel::onDismissLeave,
                onCancelInferenceRequested = viewModel::onCancelInferenceRequested,
                onCancelInferenceConfirmed = viewModel::onCancelInferenceConfirmed,
                onCancelInferenceDismissed = viewModel::onCancelInferenceDismissed,
            ),
            isEditing = prior != null,
        )
        AgarthaToastHost(
            state = toastState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp),
        )
    }
}

@VisibleForTesting
@Composable
internal fun VerificationSheetContent(
    state: VerificationUiState,
    actions: VerificationSheetActions,
    isEditing: Boolean = false,
) {
    val frame = state.frame ?: return

    ResizeForKeyboard()

    // Hoisted above the draw screen and keyed on sampleId: cancelling a draw or surviving a
    // configuration change keeps the medtech's scroll position, while cycling to another sample
    // starts at the top with a full-size preview (14zcqnu114u).
    val scrollState = rememberSaveable(frame.sampleId, saver = ScrollState.Saver) {
        ScrollState(initial = 0)
    }
    val showDiscardConfirm = remember { mutableStateOf(false) }
    val showEnlargedImage = remember { mutableStateOf(false) }
    val imageModel = rememberFrameImageModel(frame, state.imageSource)
    // The sample's label is the moment it was captured. The same label the queue row carries,
    // so the row the medtech tapped names the screen they land on.
    val capturedAtLabel = remember(frame.capturedAt) {
        DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault())
            .format(frame.capturedAt)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            val collapsiblePreview = rememberCollapsiblePreview(
                resetKey = frame.sampleId,
                scrollState = scrollState,
                availableContentWidth = (maxWidth - 32.dp).coerceAtLeast(0.dp),
                availableViewportHeight = maxHeight,
                aspectRatio = frame.previewAspectRatio(),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(collapsiblePreview.nestedScrollConnection)
                    // Saving too: TalkBack activates a node through its semantics, not a touch, so the
                    // input blocker over the sheet would not stop it.
                    .then(
                        if (state.isDrawing || state.isSubmitting) Modifier.clearAndSetSemantics {} else Modifier,
                    ),
            ) {
                // 1. Top bar: back, and the sample's label. Pinned at top, not scrollable.
                ScreenTopBar(
                    title = if (isEditing) stringResource(R.string.verify_editing_title) else capturedAtLabel,
                    metaText = if (isEditing) stringResource(R.string.verify_captured_at, capturedAtLabel) else "",
                    onBack = actions.onCancel,
                )

                // 2. Frame section: image preview and sample cycle row.
                //    Full-size at scroll top; shrinks smoothly while scrolling so questions get room
                //    while the sample stays in view (14zcqnthuab, 14zcqnu114u).
                VerificationFrameSection(
                    state = state,
                    actions = actions,
                    frame = frame,
                    imageModel = imageModel,
                    previewMaxHeight = collapsiblePreview.previewMaxHeight,
                    onEnlarge = { showEnlargedImage.value = true },
                )

                VerificationFindingsColumn(
                    state = state,
                    actions = actions,
                    frame = frame,
                    scrollState = scrollState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
                VerificationSheetFooter(
                    state = state,
                    isEditing = isEditing,
                    onSubmit = actions.onSubmit,
                    onDiscard = {
                        if (isEditing) {
                            actions.onCancel()
                        } else {
                            showDiscardConfirm.value = true
                        }
                    },
                )
            }
        }

        // Over the whole sheet while a save is in flight. The Submit button alone used to be
        // locked, so anything else tapped in that window either vanished - the save had already
        // copied the answers, and wrote that copy back over the edit when it landed - or paged
        // to another sample the finished save then closed. Transparent, because the save is
        // a local write and over in a blink: a scrim would only flash.
        if (state.isSubmitting) {
            SavingInputBlocker()
        }

        if (showDiscardConfirm.value) {
            DiscardFrameDialog(
                isSubmitting = state.isSubmitting,
                onConfirm = {
                    showDiscardConfirm.value = false
                    actions.onDeleteFrame()
                },
                onDismiss = { showDiscardConfirm.value = false },
            )
        }

        if (state.showCancelInferenceConfirm) {
            CancelInferenceDialog(actions)
        }

        if (state.pendingLeave != null) {
            LeaveUnsavedChangesDialog(
                isEditing = isEditing,
                onConfirm = actions.onConfirmLeave,
                onDismiss = actions.onDismissLeave,
            )
        }

        // Drawing covers the sheet rather than replacing it, so the sheet - and its scroll - is
        // still there to come back to. See DrawModeScreen for why drawing gets a screen at all. No
        // section of the sheet moved, so PB-13a's ordering (86d4bk51n) is untouched.
        if (state.isDrawing) {
            DrawModeScreen(
                state = state,
                actions = actions,
                // The frame preview is permanently pinned at the top (14zcqnthuab), so the box just
                // drawn is immediately visible without scrolling. Saving leaves the medtech at the
                // finding they were editing.
                onSaved = actions.onBoxDrawn,
            )
        }

        if (showEnlargedImage.value && imageModel != null) {
            EnlargedImageOverlay(
                frame = frame,
                imageModel = imageModel,
                state = state,
                onDismiss = { showEnlargedImage.value = false },
            )
        }
    }
}

/**
 * Scrollable verification findings containing model output, current detection questions,
 * added findings, and remarks. The frame preview sits pinned above this column.
 */
@Composable
private fun VerificationFindingsColumn(
    state: VerificationUiState,
    actions: VerificationSheetActions,
    frame: FlaggedFrame,
    scrollState: ScrollState,
    modifier: Modifier,
) {
    val boxCount = frame.predictions.size
    val anchor = remember { ExpandedCardAnchor() }
    val expandedIndexState = rememberUpdatedState(state.expandedFindingIndex)
    Column(
        modifier = modifier
            .onGloballyPositioned { anchor.sheet = it }
            .collapseOnOutsideTap(
                anchor = anchor,
                expandedIndex = { expandedIndexState.value },
                onOutsideTap = actions.onCollapseFinding,
            )
            .verticalScroll(scrollState),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            // 3. Model output: what the container said, or that it said nothing, or that it has
            //    not answered yet. Always present, never collapsed to two states.
            val showBoxesToggle = boxCount > 0 || state.findings.any { it.answers.drawnBoxes.isNotEmpty() }
            ModelOutputSection(
                output = frame.modelOutput(),
                onCancelInference = actions.onCancelInferenceRequested
                    .takeIf { state.isAwaitingInference },
                isInferenceRunning = frame.inferenceState == InferenceState.IN_INFERENCE,
                footer = if (showBoxesToggle) {
                    {
                        BoundingBoxesToggle(
                            checked = state.showBoundingBoxes,
                            onToggle = actions.onToggleBoundingBoxes,
                        )
                    }
                } else {
                    null
                },
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 4. Current detection. Only when there is model output with at least one box -
            //    every question in here is a question about a box.
            if (boxCount > 0) {
                VerificationCurrentDetection(state, actions, frame)
                Spacer(modifier = Modifier.height(12.dp))
            }

            // 5. Add Species. Always present, with or without model output - it is the only
            //    path by which a frame captured with the container unreachable can be verified
            //    at all, and a frame with model output still needs it for eggs the model missed.
            AddedFindings(
                findings = state.findings,
                boxCount = boxCount,
                actions = actions,
                // Locked while the model output is pending: the model pre-fills the
                // species, so anything added now would collide with it when it lands.
                enabled = !state.isAwaitingInference,
                expandedIndex = state.expandedFindingIndex,
                onExpandedCardPositioned = { anchor.card = it },
                suggestionsFor = { index ->
                    state.suggestionsFor(
                        SuggestionTarget.AddedFinding(index),
                        state.findings.getOrNull(index)?.answers?.otherSpeciesText.orEmpty(),
                    )
                },
            )

            // No Q4 section. "Did the model miss any eggs in this frame?" is derived from the
            // findings, not asked - see VerificationUiState.missedEgg. Claiming more eggs of a
            // species than the model boxed already answers it, and asking again lets the two
            // disagree.

            // 6. Remarks
            SheetSectionLabel(
                text = stringResource(R.string.verify_remarks_label),
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
            )
            NoteField(
                value = state.userNote,
                onValueChange = actions.onUserNoteChanged,
                placeholder = stringResource(R.string.verify_remarks_placeholder),
                enabled = !state.isAwaitingInference,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
    }
}

/**
 * Pinned frame section: the sample image preview and sample cycle row stay anchored
 * in view while the medtech answers questions in the scrollable findings column below.
 * Displays full-width at scroll top and shrinks smoothly to [previewMaxHeight] while scrolling.
 * Tapping the preview opens the enlarged overlay (14zcqnthuab, 14zcqnu114u).
 */
@Composable
private fun VerificationFrameSection(
    state: VerificationUiState,
    actions: VerificationSheetActions,
    frame: FlaggedFrame,
    imageModel: Any?,
    previewMaxHeight: Dp,
    onEnlarge: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val frameModifier = Modifier
            .heightIn(max = previewMaxHeight)
            .aspectRatio(frame.previewAspectRatio(), matchHeightConstraintsFirst = true)
            .clip(RoundedCornerShape(16.dp))
            .background(AgarthaTheme.colors.surfaceVariant)
            .border(0.5.dp, AgarthaTheme.colors.border, RoundedCornerShape(16.dp))

        if (imageModel == null) {
            FrameUnavailable(
                reason = state.imageSource,
                modifier = frameModifier.testTag(VerifyTestTags.FRAME_UNAVAILABLE),
            )
        } else {
            FrameWithBoxes(
                imageModel = imageModel,
                boxes = state.findings.frameBoxes(
                    active = DrawTarget(state.currentDetectionIndex),
                ),
                showBoxes = state.showBoundingBoxes,
                inferenceImageWidth = frame.imageWidth,
                inferenceImageHeight = frame.imageHeight,
                modifier = frameModifier
                    .testTag(VerifyTestTags.FRAME_PREVIEW)
                    .clickable(
                        onClickLabel = stringResource(R.string.verify_enlarge_image),
                        onClick = onEnlarge,
                    ),
            )
        }

        CycleRow(
            indicator = if (state.frameIndexInQueue > 0) {
                stringResource(
                    R.string.verify_sample_indicator,
                    state.frameIndexInQueue,
                    state.queueSize,
                )
            } else {
                stringResource(R.string.verify_sample_out_of_queue)
            },
            prevDescription = stringResource(R.string.verify_prev_frame),
            nextDescription = stringResource(R.string.verify_next_frame),
            prevTag = VerifyTestTags.FRAME_PREV,
            nextTag = VerifyTestTags.FRAME_NEXT,
            canGoPrev = state.canGoPrev,
            canGoNext = state.canGoNext,
            onPrev = actions.onFramePrev,
            onNext = actions.onFrameNext,
            centered = true,
            modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
        )
    }
}

/**
 * Full-width enlarged image overlay with dimmed background (14zcqnthuab).
 * Allows the medtech to inspect egg morphology at maximum screen width without
 * losing their questionnaire scroll position. Supports pinch-to-zoom.
 */
@Composable
private fun EnlargedImageOverlay(
    frame: FlaggedFrame,
    imageModel: Any,
    state: VerificationUiState,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 5f)
        if (scale == 1f) {
            offset = Offset.Zero
        } else {
            offset += panChange
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag(VerifyTestTags.ENLARGED_IMAGE_OVERLAY),
        contentAlignment = Alignment.Center,
    ) {
        // Scrim: tapping the dimmed background outside the image dismisses the overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.82f))
                .testTag(VerifyTestTags.ENLARGED_IMAGE_SCRIM)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .aspectRatio(frame.previewAspectRatio())
                .clip(RoundedCornerShape(12.dp))
                .background(AgarthaTheme.colors.surfaceVariant),
        ) {
            FrameWithBoxes(
                imageModel = imageModel,
                boxes = state.findings.frameBoxes(
                    active = DrawTarget(state.currentDetectionIndex),
                ),
                showBoxes = state.showBoundingBoxes,
                inferenceImageWidth = frame.imageWidth,
                inferenceImageHeight = frame.imageHeight,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(VerifyTestTags.ENLARGED_FRAME_PREVIEW)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                    .transformable(state = transformableState),
            )
        }
    }
}

@VisibleForTesting
@Composable
internal fun VerificationCurrentDetection(
    state: VerificationUiState,
    actions: VerificationSheetActions,
    frame: FlaggedFrame,
) {
    val currentPrediction = frame.predictions.getOrNull(state.currentDetectionIndex)
    val currentFinding = state.findings.getOrNull(state.currentDetectionIndex)
    val currentAnswers = currentFinding?.answers
    val boxCount = frame.predictions.size
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(VerifyTestTags.CURRENT_DETECTION_CARD)
            .background(AgarthaTheme.colors.surface, RoundedCornerShape(16.dp))
            .border(1.dp, AgarthaTheme.colors.border, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        CycleRow(
            indicator = stringResource(
                R.string.verify_detection_counter,
                state.currentDetectionIndex + 1,
                boxCount,
            ),
            subtitle = stringResource(R.string.verify_detection_subtitle),
            prevDescription = stringResource(R.string.verify_prev_egg),
            nextDescription = stringResource(R.string.verify_next_egg),
            prevTag = VerifyTestTags.DETECTION_PREV,
            nextTag = VerifyTestTags.DETECTION_NEXT,
            // Counted from frame.predictions, never from the answer list: the medtech
            // can append a species the model never boxed, so the answer list is the
            // longer of the two and paging by it would walk off the end of the boxes.
            canGoPrev = state.currentDetectionIndex > 0,
            canGoNext = state.currentDetectionIndex < boxCount - 1,
            onPrev = actions.onDetectionPrev,
            onNext = actions.onDetectionNext,
            modifier = Modifier.padding(bottom = 12.dp),
        )

        DetectionStatusBadge(
            isEgg = currentAnswers?.isEgg,
            isComplete = currentFinding?.isComplete == true,
            modifier = Modifier.padding(bottom = 10.dp),
        )

        BoxQuestionChain(
            answers = currentAnswers,
            suggestedSpecies = currentPrediction
                ?.let { EggSpecies.fromClassLabel(it.classLabel) },
            detectionIndex = state.currentDetectionIndex,
            actions = actions,
            // Derived against this field's own text, so a list fetched for another row
            // - or for a keystroke since typed over - simply does not come back.
            suggestions = state.suggestionsFor(
                SuggestionTarget.CurrentDetection,
                currentAnswers?.otherSpeciesText.orEmpty(),
            ),
        )
    }
}

@Composable
private fun VerificationSheetFooter(
    state: VerificationUiState,
    isEditing: Boolean,
    onSubmit: () -> Unit,
    onDiscard: () -> Unit,
) {
    val colors = AgarthaTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 16.dp),
    ) {
        state.errorMessage?.let {
            Text(
                text = it,
                color = colors.danger,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        if (!state.canSubmit && state.unansweredCount > 0) {
            Text(
                text = pluralStringResource(
                    R.plurals.verify_unanswered_remaining,
                    state.unansweredCount,
                    state.unansweredCount,
                ),
                color = colors.textSecondary,
                fontSize = 12.sp,
                modifier = Modifier
                    .testTag(VerifyTestTags.UNANSWERED_DETECTIONS_NOTE)
                    .padding(bottom = 8.dp),
            )
        }

        val primaryLabel = if (isEditing) {
            stringResource(R.string.verify_action_save_changes)
        } else {
            stringResource(R.string.verify_action_submit)
        }

        SheetActionRow(
            SheetActionRowState(
                primaryLabel = primaryLabel,
                secondaryLabel = stringResource(
                    if (isEditing) R.string.verify_cancel else R.string.verify_action_discard,
                ),
                onPrimaryClick = onSubmit,
                onSecondaryClick = onDiscard,
                primaryLoading = state.isSubmitting,
                primaryEnabled = state.canSubmit,
            ),
        )
    }
}

@Composable
private fun DiscardFrameDialog(
    isSubmitting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (LocalAppLocked.current) return
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DialogShape,
        title = { Text(stringResource(R.string.verify_discard_frame_title)) },
        text = { Text(stringResource(R.string.verify_discard_frame_body)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !isSubmitting,
                modifier = Modifier.testTag(VerifyTestTags.DISCARD_DIALOG_CONFIRM),
            ) {
                Text(stringResource(R.string.verify_discard_frame_confirm), color = AgarthaTheme.colors.danger)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag(VerifyTestTags.DISCARD_DIALOG_DISMISS),
            ) {
                Text(stringResource(R.string.verify_cancel))
            }
        },
    )
}

@Composable
private fun LeaveUnsavedChangesDialog(
    isEditing: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (LocalAppLocked.current) return
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DialogShape,
        containerColor = AgarthaTheme.colors.surfaceHigh,
        titleContentColor = AgarthaTheme.colors.textPrimary,
        textContentColor = AgarthaTheme.colors.textPrimary,
        title = {
            Text(
                stringResource(
                    if (isEditing) {
                        R.string.verify_edit_discard_title
                    } else {
                        R.string.verify_leave_title
                    },
                )
            )
        },
        text = {
            Text(
                stringResource(
                    if (isEditing) {
                        R.string.verify_edit_discard_body
                    } else {
                        R.string.verify_leave_body
                    },
                )
            )
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AgarthaButton(
                    onClick = onDismiss,
                    variant = AgarthaButtonVariant.Secondary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(VerifyTestTags.LEAVE_DIALOG_DISMISS),
                ) {
                    Text(
                        text = stringResource(R.string.verify_leave_dismiss),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 13.sp,
                    )
                }
                AgarthaButton(
                    onClick = onConfirm,
                    variant = AgarthaButtonVariant.Destructive,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(VerifyTestTags.LEAVE_DIALOG_CONFIRM),
                ) {
                    Text(
                        text = stringResource(
                            if (isEditing) {
                                R.string.verify_edit_discard_confirm
                            } else {
                                R.string.verify_leave_confirm
                            },
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 13.sp,
                    )
                }
            }
        },
        dismissButton = null,
    )
}

/**
 * Show / hide the model's boxes on the preview. Sits directly above the first question
 * because that question is about the highlighted box.
 */
@Composable
private fun BoundingBoxesToggle(checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.verify_show_boxes),
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Switch(
            modifier = Modifier.testTag(VerifyTestTags.BOXES_TOGGLE),
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = AppColors.Maroon,
                checkedTrackColor = AppColors.White,
                uncheckedThumbColor = AppColors.White.copy(alpha = 0.7f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.25f),
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

/**
 * The current detection's state, matching the footer's "needs an answer" count: a detection
 * confirmed as an egg still needs its answer until its species (and any stage or free text)
 * is filled in, so it only reads "Answered" once [isComplete] holds (14zcqntz9jj).
 */
@Composable
private fun DetectionStatusBadge(
    isEgg: Boolean?,
    isComplete: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = AgarthaTheme.colors
    val spec = when {
        isEgg == null || (isEgg && !isComplete) -> StatusBadgeSpec(
            containerColor = colors.goldTint,
            contentColor = colors.goldText,
            icon = Icons.Outlined.Schedule,
            labelRes = R.string.verify_unanswered_badge,
        )
        isEgg -> StatusBadgeSpec(
            containerColor = colors.successTint,
            contentColor = colors.successText,
            icon = Icons.Outlined.CheckCircle,
            labelRes = R.string.verify_answered_badge,
        )
        else -> StatusBadgeSpec(
            containerColor = colors.surfaceMuted,
            contentColor = colors.textPrimary,
            icon = Icons.Outlined.Block,
            labelRes = R.string.verify_not_egg_badge,
        )
    }
    Surface(
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .testTag(VerifyTestTags.DETECTION_STATUS_BADGE),
        shape = RoundedCornerShape(999.dp),
        color = spec.containerColor,
        contentColor = spec.contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = spec.icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(spec.labelRes),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private data class StatusBadgeSpec(
    val containerColor: Color,
    val contentColor: Color,
    val icon: ImageVector,
    val labelRes: Int,
)

@Composable
private fun UnansweredDetectionPrompt(
    suggestedSpecies: EggSpecies?,
    detectionIndex: Int,
    actions: VerificationSheetActions,
) {
    val colors = AgarthaTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(VerifyTestTags.QUESTION_Q1),
    ) {
        if (suggestedSpecies != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 6.dp),
            ) {
                Text(
                    text = stringResource(R.string.verify_suggested_species_label),
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = suggestedSpecies.displayName,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontStyle = if (suggestedSpecies != EggSpecies.OTHER &&
                        suggestedSpecies.displayName.isBinomial()
                    ) {
                        FontStyle.Italic
                    } else {
                        FontStyle.Normal
                    },
                    modifier = Modifier.testTag(VerifyTestTags.DETECTION_SUGGESTED_SPECIES),
                )
            }
        }
        Text(
            text = stringResource(
                if (suggestedSpecies != null) {
                    R.string.verify_unanswered_question_suggested
                } else {
                    R.string.verify_unanswered_question_generic
                },
            ),
            color = colors.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DetectionAnswerButton(
                label = stringResource(R.string.verify_confirm_detection),
                tag = VerifyTestTags.CONFIRM_DETECTION,
                onClick = { actions.onConfirmDetection(detectionIndex) },
            )
            if (suggestedSpecies != null) {
                DetectionAnswerButton(
                    label = stringResource(R.string.verify_action_change_species),
                    tag = VerifyTestTags.CHANGE_SPECIES,
                    onClick = {
                        actions.onConfirmDetection(detectionIndex)
                        actions.onSpeciesConfirmed(false)
                    },
                )
            }
            DetectionAnswerButton(
                label = stringResource(R.string.verify_not_an_egg),
                tag = VerifyTestTags.REJECT_DETECTION,
                onClick = { actions.onRejectDetection(detectionIndex) },
            )
        }
    }
}

@Composable
private fun DetectionAnswerButton(
    label: String,
    tag: String,
    onClick: () -> Unit,
) {
    val colors = AgarthaTheme.colors
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(tag),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.borderStrong),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = colors.surface,
            contentColor = colors.textPrimary,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Once a detection is confirmed as an egg or when reviewing a previously verified sample, the
 * per-box statements show: there is an egg → the box is placed right → it is the species the model
 * named. A ticked Q1 shows Q2 and Q3 together; an unticked one hides both, since neither means
 * anything without an egg.
 *
 * **Unticked always carries its correction**: the redraw action under Q2, the picker under Q3.
 *
 * The species step is a confirmation before a picker: the common answer is agreement, and
 * agreeing should not cost a pick from a list the medtech has just agreed with. Only unchecking
 * opens [SpeciesDropdown]. A model class the app cannot map to an [EggSpecies]
 * ([suggestedSpecies] null) has nothing to confirm, so the picker is offered directly.
 *
 * Q2 has three states worth naming, because the middle one is the whole point of the redraw
 * affordance and the last is what the checkbox made newly visible:
 *
 * - **Checked** — nothing under it. There is nothing to correct while the box is agreed to be
 *   right, which is why redrawing is not offered here.
 * - **Unchecked** — "Redraw the box", and it stays optional: unchecked with no redraw is a
 *   complete answer that records a localisation error on its own.
 * - **Unchecked, box replaced** — redraw and remove, and the checkbox is disabled, because the
 *   answer is latched until the replacement is removed.
 */
@Composable
private fun BoxQuestionChain(
    answers: VerificationAnswers?,
    suggestedSpecies: EggSpecies?,
    detectionIndex: Int,
    actions: VerificationSheetActions,
    suggestions: List<String> = emptyList(),
) {
    if (answers?.isEgg == null) {
        UnansweredDetectionPrompt(
            suggestedSpecies = suggestedSpecies,
            detectionIndex = detectionIndex,
            actions = actions,
        )
        return
    }

    CheckQuestion(
        title = stringResource(R.string.verify_q1),
        tag = VerifyTestTags.QUESTION_Q1,
        checked = answers.isEgg == true,
        onToggle = { actions.onQ1Selected(answers.isEgg != true) },
    )
    if (answers.isEgg == false) {
        Text(
            text = stringResource(R.string.verify_marked_not_egg_note),
            color = AgarthaTheme.colors.textTertiary,
            fontSize = 11.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        return
    }

    CheckQuestion(
        title = stringResource(R.string.verify_q2),
        tag = VerifyTestTags.QUESTION_Q2,
        checked = answers.isBoxCorrect == true,
        // Latched once a box has been replaced: "the model placed this right" is false and stays
        // false, whoever fixed it afterwards. `onQ2Selected` already refuses the tap, but a
        // Yes/No pair showed that honestly - as a Yes button that would not take - and a
        // checkbox silently ignoring a tap reads as a bug, so it says so instead.
        enabled = !answers.boxReplaced,
        onToggle = { actions.onQ2Selected(answers.isBoxCorrect != true) },
    )

    // Offered whenever Q2 is unticked, and never while it is ticked - there is nothing to correct
    // while the model's box is agreed to be right. Optional: answering "No" without redrawing is
    // a complete answer that records a localisation error on its own.
    //
    // Keyed on "not ticked" rather than on `== false`. A checkbox draws null and false the same,
    // so keying on false alone left an unticked Q2 with no redraw under it whenever the answer
    // was merely unset - the medtech had to tick and untick it to get the action back.
    //
    // A replaced box keeps the redraw and gains a remove, the same pair an added egg's box has.
    // A box drawn in the wrong place used to be final here, while the same mistake on an added
    // egg could be undone. Removing takes back the medtech's box only: the model's comes back
    // into view, still marked misplaced, because a model box is never removed (C8).
    if (answers.isBoxCorrect != true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DrawBoxAction(
                icon = BoxIcons.redraw,
                label = stringResource(R.string.verify_redraw_box),
                tag = VerifyTestTags.REDRAW_BOX,
                onClick = { actions.onBeginDraw(detectionIndex, null) },
            )
            if (answers.boxReplaced) {
                DrawBoxAction(
                    icon = BoxIcons.remove,
                    label = stringResource(R.string.verify_remove_box),
                    tag = VerifyTestTags.REMOVE_REPLACEMENT_BOX,
                    onClick = { actions.onRemoveReplacementBox(detectionIndex) },
                )
            }
        }
    }
    if (answers.boxReplaced) {
        Text(
            text = stringResource(R.string.verify_box_replaced),
            color = AgarthaTheme.colors.textTertiary,
            fontSize = 11.sp,
            modifier = Modifier
                .testTag(VerifyTestTags.BOX_REPLACED_NOTE)
                .padding(start = 4.dp, bottom = 12.dp),
        )
    }
    // No early return on Q2, whatever it holds. A box in the wrong place still contains a real
    // egg, and that egg still has to be named and counted - short-circuiting on a no dropped
    // it from the low-power-field count, and left the frame permanently unsubmittable, because
    // `Finding.isComplete` asks for a species on a BOX_INCORRECT row too. The verdict still
    // records BOX_INCORRECT; see computeVerdict. Stopping on an unset Q2 hid Q3 behind a box
    // that already looked unticked, so every question under a ticked Q1 is always shown.

    if (suggestedSpecies != null) {
        CheckQuestion(
            title = stringResource(R.string.verify_q3, suggestedSpecies.displayName),
            tag = VerifyTestTags.QUESTION_Q3,
            checked = answers.speciesConfirmed == true,
            onToggle = { actions.onSpeciesConfirmed(answers.speciesConfirmed != true) },
        )
    }
    // "Not ticked", for the same reason as the redraw above: an unset confirmation draws as an
    // unticked Q3 and has to carry the picker an unticked Q3 always carries.
    if (suggestedSpecies == null || answers.speciesConfirmed != true) {
        SpeciesDropdown(
            selected = answers.species,
            otherText = answers.otherSpeciesText,
            onSpeciesSelected = { species ->
                if (suggestedSpecies != null && species == suggestedSpecies) {
                    actions.onSpeciesConfirmed(true)
                } else {
                    actions.onSpeciesSelected(species)
                }
            },
            onOtherTextChanged = actions.onOtherSpeciesChanged,
            suggestions = suggestions,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(VerifyTestTags.SPECIES_DROPDOWN)
                .padding(bottom = 14.dp),
        )
    }

    val selectedSpecies = answers.species
    if (selectedSpecies != null && EggStage.forSpecies(selectedSpecies).isNotEmpty()) {
        StageDropdown(
            selectedSpecies = selectedSpecies,
            selectedStage = answers.stage,
            onStageSelected = actions.onStageSelected,
            otherStageText = answers.otherStageText,
            onOtherStageTextChanged = actions.onOtherStageChanged,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(VerifyTestTags.STAGE_DROPDOWN)
                .padding(bottom = 14.dp),
        )
    }
}

// DetectionCard and SourceBadge are gone with the section restructure.
//
// The card announced the current detection's species in large type above the questions; Q3 now
// asks about that species directly, one line below, and two statements of the same name is one
// more thing to read on a screen a medtech works through ten times a smear. The provenance pill
// it carried said AI-suggested or Manual, which is exactly what the model-output section's three
// states now say at greater length and in the place the medtech looks for it. The C7 caution the
// card sat above moved there with it.

/**
 * What Coil should load for this frame, or null when nothing can be.
 *
 * Three cases, in the order they are preferred. The frame's own bytes, which only exist on the
 * device that captured the sample. A local file, for a sample captured here and reopened. A
 * signed Storage URL, for one synced from another device — keyed on the stable storage path
 * rather than the URL, which carries a fresh token every time it is minted, so the disk cache
 * outlives the signature instead of missing on every open.
 */
@Composable
internal fun rememberFrameImageModel(frame: FlaggedFrame, source: SampleImageSource?): Any? {
    val context = LocalContext.current
    return remember(frame.sampleId, frame.jpegBytes.size, source) {
        when {
            frame.jpegBytes.isNotEmpty() -> frame.jpegBytes
            source is SampleImageSource.Local -> File(source.path)
            source is SampleImageSource.RemoteSignedUrl -> ImageRequest.Builder(context)
                .data(source.url)
                .memoryCacheKey(source.cacheKey)
                .diskCacheKey(source.cacheKey)
                .crossfade(true)
                .build()
            else -> null
        }
    }
}

/**
 * Says the frame cannot be shown, and why.
 *
 * The two reasons need different things from the medtech — one waits for a sync, the other for a
 * connection — and neither is "carry on annotating", which is what a blank canvas invites.
 */
@Composable
internal fun FrameUnavailable(reason: SampleImageSource?, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(AgarthaTheme.colors.surfaceVariant)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(
                when ((reason as? SampleImageSource.Unavailable)?.reason) {
                    SampleImageUnavailableReason.NO_STORAGE_PATH ->
                        R.string.sample_detail_image_no_storage_path
                    SampleImageUnavailableReason.REMOTE_LOAD_FAILED ->
                        R.string.sample_detail_image_remote_failed
                    else -> R.string.sample_detail_image_unavailable
                },
            ),
            color = AgarthaTheme.colors.textSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * An icon and a one-word label that draw, redraw or remove a box: [BoxIcons] names which.
 *
 * The icon makes the action findable at a glance, the label makes it unambiguous — a pencil and
 * a bin side by side under a question read as decoration until they say what they do. The label
 * is kept to a word so an egg row still fits its name beside two of these on a small phone.
 * Still low-key on purpose: drawing is always optional, and a filled button would read as
 * something the medtech has to do.
 *
 * The whole pair is one target, at least 48dp tall. The icon carries no description of its own:
 * the label beside it is what TalkBack reads, so the action is announced once, not twice.
 */
@Composable
internal fun DrawBoxAction(
    icon: ImageVector,
    label: String? = null,
    contentDescription: String? = label,
    tag: String,
    tint: Color = AgarthaTheme.colors.accent,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .testTag(tag)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = if (label == null) contentDescription else null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        if (label != null) {
            Text(
                text = label,
                color = tint,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

/** One glyph per box action, so the same action looks the same on every row that offers it. */
internal object BoxIcons {
    /** Draw a box where there is none yet. */
    val draw: ImageVector = Icons.Outlined.CropFree

    /** Draw a box again, over one already there. */
    val redraw: ImageVector = Icons.Outlined.Edit

    /** Discard a box the medtech drew. Never offered on the model's own. */
    val remove: ImageVector = Icons.Outlined.Delete
}

/**
 * One thing the medtech is agreeing or disagreeing with, as a checkbox on a tappable row.
 *
 * Replaced a title over a Yes/No button pair, which cost about 80dp three times over on a screen
 * a medtech works through ten times a smear. The copy moved with it, from a question to a
 * statement, because that is what a checkbox reads as.
 *
 * **A checkbox has two states where the buttons had three**, and that is only safe because the
 * screen pre-fills every answer from model output (86d4bk51w): nothing prediction-backed reaches
 * here unanswered, so there is no third state left to draw. Submitting a pre-filled row is the
 * medtech's confirmation of it; a row they disagree with is one they untick.
 *
 * The whole row is the target, not the 24dp box (Fitts), and [enabled] is for an answer that is
 * latched rather than merely set — a disabled box says the tap will not take, where one that
 * silently ignores it reads as a bug.
 */
@Composable
internal fun CheckQuestion(
    title: String,
    tag: String,
    checked: Boolean,
    onToggle: () -> Unit,
    enabled: Boolean = true,
) {
    val colors = AgarthaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .testTag(tag)
            .clip(RoundedCornerShape(12.dp))
            .background(if (checked) colors.accentTint2 else colors.surface)
            .border(
                if (checked) 1.5.dp else 1.dp,
                if (checked) colors.accent else colors.border,
                RoundedCornerShape(12.dp),
            )
            .clickable(enabled = enabled, onClick = onToggle)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = colors.accent,
                uncheckedColor = colors.borderStrong,
                checkmarkColor = colors.onAccent,
            ),
        )
        Text(
            text = title,
            color = if (enabled) colors.textPrimary else colors.textTertiary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 18.sp,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

/**
 * "Cancel inference?" (14zcqntj6p1). Cancelling cannot be undone, so it is confirmed, and the
 * dialog says what is lost: this sample's model output, for good.
 */
@Composable
private fun CancelInferenceDialog(actions: VerificationSheetActions) {
    if (LocalAppLocked.current) return
    AlertDialog(
        onDismissRequest = actions.onCancelInferenceDismissed,
        shape = DialogShape,
        title = { Text(stringResource(R.string.verify_cancel_inference_title)) },
        text = { Text(stringResource(R.string.verify_cancel_inference_body)) },
        confirmButton = {
            TextButton(
                onClick = actions.onCancelInferenceConfirmed,
                modifier = Modifier.testTag(VerifyTestTags.CANCEL_INFERENCE_CONFIRM),
            ) {
                Text(
                    stringResource(R.string.verify_cancel_inference_confirm),
                    color = AgarthaTheme.colors.danger,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = actions.onCancelInferenceDismissed,
                modifier = Modifier.testTag(VerifyTestTags.CANCEL_INFERENCE_DISMISS),
            ) {
                Text(stringResource(R.string.verify_cancel_inference_dismiss))
            }
        },
    )
}

@Composable
private fun NoteField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .testTag(VerifyTestTags.NOTE_FIELD),
        placeholder = { Text(placeholder, color = AgarthaTheme.colors.textTertiary, fontSize = 13.sp) },
        minLines = 2,
        maxLines = 3,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AgarthaTheme.colors.accent,
            unfocusedBorderColor = AgarthaTheme.colors.border,
            focusedContainerColor = AgarthaTheme.colors.surfaceMuted,
            unfocusedContainerColor = AgarthaTheme.colors.surfaceMuted,
            focusedTextColor = AgarthaTheme.colors.textPrimary,
            unfocusedTextColor = AgarthaTheme.colors.textPrimary,
        ),
    )
}

/**
 * Swallows every touch on the sheet beneath it, and takes focus off any text field so the
 * keyboard cannot keep typing into an answer the save has already taken.
 */
@Composable
private fun SavingInputBlocker() {
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { focusManager.clearFocus() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag(VerifyTestTags.SAVING_INPUT_BLOCKER)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
            },
    )
}

private class ExpandedCardAnchor {
    var sheet: LayoutCoordinates? = null
    var card: LayoutCoordinates? = null
}

private fun Modifier.collapseOnOutsideTap(
    anchor: ExpandedCardAnchor,
    expandedIndex: () -> Int?,
    onOutsideTap: (Int) -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val index = expandedIndex() ?: return@awaitEachGesture
        val sheet = anchor.sheet
        val card = anchor.card
        val isAttached = card?.isAttached == true
        if (sheet != null && card != null && isAttached) {
            if (sheet.localBoundingBoxOf(card, clipBounds = false).contains(down.position)) {
                return@awaitEachGesture
            }
        }
        var isTap = true
        var pointerPressed = true
        while (pointerPressed) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
            if (change == null) {
                break
            }
            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                isTap = false
            }
            pointerPressed = change.pressed
        }
        if (isTap) onOutsideTap(index)
    }
}

@Composable
private fun DetectionCardPreviewSample(
    darkTheme: Boolean,
    answers: VerificationAnswers,
    classLabel: String = "Hookworm",
    predictionCount: Int = 1,
) {
    val frame = FlaggedFrame(
        sampleId = "preview-sample",
        sessionId = "preview-session",
        capturedAt = Instant.EPOCH,
        jpegBytes = ByteArray(0),
        predictions = List(predictionCount) {
            Prediction(classLabel, 0.91f, 100f, 100f, 50f, 50f)
        },
        source = FrameSource.MODEL,
    )
    AgarthaVisionTheme(darkTheme = darkTheme) {
        Box(
            modifier = Modifier
                .background(AgarthaTheme.colors.background)
                .padding(16.dp),
        ) {
            VerificationCurrentDetection(
                state = VerificationUiState(
                    frame = frame,
                    findings = List(predictionCount) { index ->
                        Finding(
                            prediction = frame.predictions[index],
                            answers = if (index == 0) answers else VerificationAnswers(),
                        )
                    },
                ),
                actions = VerificationSheetActions(),
                frame = frame,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun DetectionCardUnansweredLightPreview() {
    DetectionCardPreviewSample(darkTheme = false, answers = VerificationAnswers())
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun DetectionCardUnansweredDarkPreview() {
    DetectionCardPreviewSample(
        darkTheme = true,
        answers = VerificationAnswers(),
        classLabel = "Ascaris lumbricoides",
        predictionCount = 2,
    )
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun DetectionCardAnsweredLightPreview() {
    DetectionCardPreviewSample(
        darkTheme = false,
        answers = VerificationAnswers(
            isEgg = true,
            isBoxCorrect = true,
            speciesConfirmed = true,
            species = EggSpecies.HOOKWORM,
        ),
    )
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun DetectionCardNotAnEggLightPreview() {
    DetectionCardPreviewSample(
        darkTheme = false,
        answers = VerificationAnswers(isEgg = false),
    )
}


