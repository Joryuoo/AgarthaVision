@file:Suppress("FunctionNaming")

package com.agarthavision.ui.capture

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.agarthavision.R
import com.agarthavision.ui.components.AgarthaButton
import com.agarthavision.ui.components.AgarthaButtonSize
import com.agarthavision.ui.components.AgarthaButtonVariant
import com.agarthavision.ui.components.LocalAppLocked
import com.agarthavision.ui.theme.AgarthaTheme
import com.agarthavision.ui.theme.DialogShape

/** Test tags for [CaptureReviewOverlay]. */
internal object CaptureReviewTags {
    const val OVERLAY = "capture_review_overlay"
    const val PHOTO = "capture_review_photo"
    const val KEEP = "capture_review_keep"
    const val RETAKE = "capture_review_retake"
}

/**
 * Keep or retake the photo just taken, before any model sees it (14zcqnu1eg2).
 *
 * Covers the camera and the shutter on purpose: the next field is captured only once this photo
 * is answered, so photos cannot stack up unchecked. It has no timeout and no tap-outside dismiss;
 * the only ways out are Keep ([onKeep]) and Retake ([onRetake], behind a confirm dialog).
 *
 * The photo can be pinched to 5 times to judge focus, the same zoom the earlier photo viewer had.
 * [notices] is the capture screen's banner and toast column, drawn above the photo so the
 * "Cloud model unreachable" banner and any error stay visible while a photo is under review.
 */
@Composable
internal fun CaptureReviewOverlay(
    photo: CapturedPhoto,
    onKeep: () -> Unit,
    onRetake: () -> Unit,
    notices: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmingRetake by remember(photo.sampleId) { mutableStateOf(false) }

    var scale by remember(photo.sampleId) { mutableFloatStateOf(1f) }
    var offset by remember(photo.sampleId) { mutableStateOf(Offset.Zero) }
    val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, MAX_ZOOM)
        offset = if (scale == 1f) Offset.Zero else offset + panChange
    }
    val photoDescription = stringResource(R.string.capture_review_photo_desc)

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(CaptureReviewTags.OVERLAY)
            .background(Color.Black.copy(alpha = 0.92f))
            // Swallows taps so nothing behind the scrim, the shutter included, can be reached. A
            // pointer handler, not `clickable`: a clickable scrim would merge the photo's label into
            // one tappable node for TalkBack.
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.capture_review_title),
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.capture_review_hint),
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 14.sp,
                )
            }

            notices()

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Saved frames are square. Height first, so a short screen shrinks the photo
                // instead of pushing the buttons off it.
                AsyncImage(
                    model = photo.jpegBytes,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .aspectRatio(1f, matchHeightConstraintsFirst = true)
                        .clip(RoundedCornerShape(12.dp))
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                        .transformable(state = transformableState)
                        .testTag(CaptureReviewTags.PHOTO)
                        .semantics { contentDescription = photoDescription },
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AgarthaButton(
                    onClick = { confirmingRetake = true },
                    variant = AgarthaButtonVariant.Secondary,
                    size = AgarthaButtonSize.Large,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(CaptureReviewTags.RETAKE),
                ) {
                    Text(stringResource(R.string.capture_review_retake))
                }
                AgarthaButton(
                    onClick = onKeep,
                    variant = AgarthaButtonVariant.Primary,
                    size = AgarthaButtonSize.Large,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(CaptureReviewTags.KEEP),
                ) {
                    Text(stringResource(R.string.capture_review_keep))
                }
            }
        }

        if (confirmingRetake && !LocalAppLocked.current) {
            AlertDialog(
                onDismissRequest = { confirmingRetake = false },
                shape = DialogShape,
                containerColor = AgarthaTheme.colors.surfaceHigh,
                titleContentColor = AgarthaTheme.colors.textPrimary,
                textContentColor = AgarthaTheme.colors.textPrimary,
                title = { Text(stringResource(R.string.capture_review_retake_title)) },
                text = { Text(stringResource(R.string.capture_review_retake_body)) },
                confirmButton = {
                    AgarthaButton(
                        onClick = {
                            confirmingRetake = false
                            onRetake()
                        },
                        variant = AgarthaButtonVariant.Destructive,
                    ) {
                        Text(stringResource(R.string.capture_review_retake_confirm))
                    }
                },
                dismissButton = {
                    AgarthaButton(
                        onClick = { confirmingRetake = false },
                        variant = AgarthaButtonVariant.Secondary,
                    ) {
                        Text(stringResource(R.string.capture_review_retake_cancel))
                    }
                },
            )
        }
    }
}

private const val MAX_ZOOM = 5f
