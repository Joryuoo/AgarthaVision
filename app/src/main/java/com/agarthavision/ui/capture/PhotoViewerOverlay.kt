@file:Suppress("FunctionNaming")

package com.agarthavision.ui.capture

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.agarthavision.R
import com.agarthavision.ui.components.AgarthaButton
import com.agarthavision.ui.components.AgarthaButtonVariant
import com.agarthavision.ui.components.LocalAppLocked
import com.agarthavision.ui.theme.AgarthaTheme
import com.agarthavision.ui.theme.DialogShape
import com.agarthavision.ui.icons.AgarthaIcons
import com.agarthavision.ui.icons.Close

/**
 * Photo-only viewer for the frame a capture just saved: scrim, pinch zoom (1 to 5 times), and
 * a close button and a Discard action behind a confirm dialog. Deliberately not the
 * verification sheet; reviewing happens in the queue.
 */
@Composable
internal fun PhotoViewerOverlay(
    imageModel: Any,
    onDismiss: () -> Unit,
    onDiscard: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    var confirmingDiscard by remember { mutableStateOf(false) }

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
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // Scrim: tapping outside the photo dismisses.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.9f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(horizontal = 8.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color.White.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AgarthaIcons.Close,
                        contentDescription = stringResource(R.string.capture_photo_viewer_close),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Saved frames are square.
            AsyncImage(
                model = imageModel,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                    .transformable(state = transformableState),
            )

            Box(
                modifier = Modifier
                    .padding(top = 20.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
                    .clickable(role = Role.Button) { confirmingDiscard = true }
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.capture_photo_discard_action),
                    color = Color.White,
                )
            }

        }

        if (confirmingDiscard && !LocalAppLocked.current) {
            AlertDialog(
                onDismissRequest = { confirmingDiscard = false },
                shape = DialogShape,
                containerColor = AgarthaTheme.colors.surfaceHigh,
                titleContentColor = AgarthaTheme.colors.textPrimary,
                textContentColor = AgarthaTheme.colors.textPrimary,
                title = { Text(stringResource(R.string.capture_photo_discard_title)) },
                text = { Text(stringResource(R.string.capture_photo_discard_body)) },
                confirmButton = {
                    AgarthaButton(
                        onClick = {
                            confirmingDiscard = false
                            onDiscard()
                        },
                        variant = AgarthaButtonVariant.Destructive,
                    ) {
                        Text(stringResource(R.string.capture_photo_discard_confirm))
                    }
                },
                dismissButton = {
                    AgarthaButton(
                        onClick = { confirmingDiscard = false },
                        variant = AgarthaButtonVariant.Secondary,
                    ) {
                        Text(stringResource(R.string.capture_photo_discard_keep))
                    }
                },
            )
        }
    }
}
