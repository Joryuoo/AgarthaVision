@file:Suppress("FunctionNaming", "LongMethod")

package com.agarthavision.ui.capture

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.agarthavision.R
import com.agarthavision.ui.components.rememberReducedMotion
import com.agarthavision.ui.icons.AgarthaIcons
import com.agarthavision.ui.icons.Close
import kotlinx.coroutines.delay
import kotlin.math.abs

private const val PREVIEW_TIMEOUT_MS = 4_000L
private val PreviewSize = 88.dp
private val SwipeDismissDistance = 56.dp

/**
 * Screenshot-style thumbnail of the photo the last shutter tap saved.
 *
 * Tapping opens it ([onOpen]); the close button, a horizontal swipe, or the accessibility-aware
 * timeout dismisses it ([onDismiss]). Both callbacks carry the id so a stale call cannot clear a
 * newer photo. Renders nothing when [photo] is null or has no bytes.
 */
@Composable
internal fun CapturePhotoPreview(
    photo: CapturedPhoto?,
    onOpen: (String) -> Unit,
    onDismiss: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visiblePhoto = photo?.takeIf { it.jpegBytes.isNotEmpty() }
    // Kept so the exit animation still has a photo to draw after the state has cleared it.
    var lastPhoto by remember { mutableStateOf(visiblePhoto) }
    if (visiblePhoto != null && lastPhoto !== visiblePhoto) lastPhoto = visiblePhoto

    val accessibilityManager = LocalAccessibilityManager.current
    LaunchedEffect(visiblePhoto?.sampleId) {
        val id = visiblePhoto?.sampleId ?: return@LaunchedEffect
        val timeout = accessibilityManager?.calculateRecommendedTimeoutMillis(
            originalTimeoutMillis = PREVIEW_TIMEOUT_MS,
            containsIcons = true,
            containsControls = true,
        ) ?: PREVIEW_TIMEOUT_MS
        delay(timeout)
        onDismiss(id)
    }

    val reducedMotion = rememberReducedMotion()
    AnimatedVisibility(
        visible = visiblePhoto != null,
        modifier = modifier,
        enter = if (reducedMotion) fadeIn() else slideInHorizontally { -it } + fadeIn(),
        exit = if (reducedMotion) fadeOut() else slideOutHorizontally { -it } + fadeOut(),
    ) {
        val shown = visiblePhoto ?: lastPhoto
        if (shown != null) PreviewContent(shown, onOpen, onDismiss)
    }
}

@Composable
private fun PreviewContent(
    photo: CapturedPhoto,
    onOpen: (String) -> Unit,
    onDismiss: (String) -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val description = stringResource(R.string.capture_photo_preview_desc)
    val openLabel = stringResource(R.string.capture_photo_preview_open)
    val closeLabel = stringResource(R.string.capture_photo_preview_close)
    val swipePx = with(LocalDensity.current) { SwipeDismissDistance.toPx() }
    var dragX by remember(photo.sampleId) { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .size(PreviewSize)
            .offset { IntOffset(dragX.toInt(), 0) }
            .pointerInput(photo.sampleId) {
                detectHorizontalDragGestures(
                    onDragEnd = { dragX = 0f },
                    onDragCancel = { dragX = 0f },
                ) { _, delta ->
                    dragX += delta
                    if (abs(dragX) > swipePx) onDismiss(photo.sampleId)
                }
            },
    ) {
        AsyncImage(
            model = photo.jpegBytes,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .shadow(14.dp, shape, spotColor = Color.Black.copy(alpha = 0.35f))
                .clip(shape)
                .border(2.dp, Color.White, shape)
                .semantics {
                    contentDescription = description
                    liveRegion = LiveRegionMode.Polite
                }
                .clickable(onClickLabel = openLabel) { onOpen(photo.sampleId) },
        )

        // 48dp touch target around a small visible chip, hanging off the top-end corner.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 14.dp, y = (-14).dp)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) { onDismiss(photo.sampleId) },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AgarthaIcons.Close,
                    contentDescription = closeLabel,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
