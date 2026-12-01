package com.agarthavision.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agarthavision.R
import com.agarthavision.ui.theme.AgarthaTheme
import com.agarthavision.ui.theme.AppColors

/**
 * Whether the application is currently covered by the biometric lock screen.
 *
 * Dialogs, bottom sheets, and popup menus read this to avoid spawning separate Android
 * `WindowManager` sub-windows above [BiometricLockOverlay] while locked, without dismissing or
 * losing their underlying state.
 */
val LocalAppLocked = compositionLocalOf { false }

object BiometricLockTestTags {
    const val OVERLAY = "biometric_lock_overlay"
    const val UNLOCK_BUTTON = "biometric_lock_unlock_button"
}

/**
 * Hosts application [content] behind [BiometricLockOverlay] when [isLocked] is true.
 *
 * Keeps [content] in the composition while locked so unsaved edits, scroll state, and pending
 * dialog/sheet states survive authentication, while skipping placement of [content] so underlying
 * nodes are not drawn, hit-tested, or exposed to accessibility focus until unlocked.
 */
@Composable
fun BiometricLockHost(
    isLocked: Boolean,
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalAppLocked provides isLocked) {
        Box(modifier = modifier.fillMaxSize()) {
            Layout(
                content = content,
                modifier = Modifier.fillMaxSize(),
            ) { measurables, constraints ->
                val placeables = measurables.map { it.measure(constraints) }
                layout(constraints.maxWidth, constraints.maxHeight) {
                    if (!isLocked) {
                        placeables.forEach { it.placeRelative(0, 0) }
                    }
                }
            }

            if (isLocked) {
                BackHandler(enabled = true) {
                    // Consume system Back while locked so underlying screens or dialogs cannot be invoked.
                }
                BiometricLockOverlay(
                    onUnlockClick = onUnlockClick,
                )
            }
        }
    }
}

/**
 * Full-screen lock overlay displayed when Biometric Lock is active and the app is locked.
 *
 * Covers the entire UI so patient data and session details are completely hidden until
 * biometric authentication succeeds. Uses the Login hero treatment (maroon panel, lung pattern,
 * logo tile) so the most repeated screen in the app reads as AgarthaVision.
 */
@Composable
fun BiometricLockOverlay(
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AgarthaTheme.colors
    // Same panel colours as the Login hero: deeper maroon in dark mode.
    val panel = if (colors.isDark) AppColors.MaroonPressed else AppColors.Maroon
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(panel)
            .clickable(enabled = true, onClick = {}) // absorbs touches to prevent background clicks
            .testTag(BiometricLockTestTags.OVERLAY),
    ) {
        // Scale the line art (500x537 artwork) so it reaches the bottom edge on any screen height.
        val patternOffsetY = (-70).dp
        val patternHeight = maxOf(537.dp, maxHeight - patternOffsetY)
        val patternWidth = patternHeight * (500f / 537f)
        Image(
            painter = painterResource(id = R.drawable.ill_login_pattern),
            contentDescription = null,
            alpha = 0.10f,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 150.dp, y = patternOffsetY)
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .size(width = patternWidth, height = patternHeight),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Scrolls so nothing clips on small phones or with large system font sizes.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                LockedLogo()
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.biometric_lock_overlay_title),
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.biometric_lock_overlay_subtitle),
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 320.dp),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // White pill pinned to the bottom, within thumb reach.
            Button(
                onClick = onUnlockClick,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = AppColors.Maroon,
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag(BiometricLockTestTags.UNLOCK_BUTTON),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Fingerprint,
                    contentDescription = null,
                    tint = AppColors.Maroon,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.biometric_prompt_title),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** Login logo tile with a small lock badge on its corner, so logo and lock read as one mark. */
@Composable
private fun LockedLogo() {
    Box(modifier = Modifier.size(92.dp)) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .align(Alignment.TopStart)
                .shadow(
                    elevation = 8.dp,
                    shape = RoundedCornerShape(18.dp),
                    spotColor = Color.Black.copy(alpha = 0.25f),
                    ambientColor = Color.Black.copy(alpha = 0.25f),
                )
                .background(Color.White, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_logo),
                contentDescription = stringResource(R.string.login_logo_description),
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .align(Alignment.BottomEnd)
                .background(AppColors.Maroon, CircleShape)
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
