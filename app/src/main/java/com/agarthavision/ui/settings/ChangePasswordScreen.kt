package com.agarthavision.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agarthavision.R
import com.agarthavision.ui.components.AgarthaButton
import com.agarthavision.ui.components.HumanCheckCallbacks
import com.agarthavision.ui.components.HumanCheckWidget
import com.agarthavision.ui.components.ResizeForKeyboard
import com.agarthavision.ui.icons.AgarthaIcons
import com.agarthavision.ui.icons.ArrowBackIosNew
import com.agarthavision.ui.icons.Check
import com.agarthavision.ui.icons.CheckCircle
import com.agarthavision.ui.icons.Error
import com.agarthavision.ui.icons.Visibility
import com.agarthavision.ui.icons.VisibilityOff
import com.agarthavision.ui.icons.WifiOff
import com.agarthavision.ui.theme.AgarthaTheme
import com.agarthavision.ui.theme.AppColors

// Turnstile's action for this surface: 1–32 letters, digits, `_` or `-`.
private const val HUMAN_CHECK_ACTION = "app_change_password"
private val SHEET_OVERLAP = 28.dp
private val SHEET_GAP = 18.dp

/** Actions [ChangePasswordContent] dispatches back to the [ChangePasswordViewModel]. */
data class ChangePasswordActions(
    val onCurrentPasswordChanged: (String) -> Unit,
    val onNewPasswordChanged: (String) -> Unit,
    val onConfirmPasswordChanged: (String) -> Unit,
    val onSubmit: () -> Unit,
    val onBack: () -> Unit,
    val humanCheck: HumanCheckCallbacks = HumanCheckCallbacks({}, {}, {}, {}),
)

/**
 * Change password, reached from Settings (14zcqntjph9). Online only: offline, the screen says so
 * and the button stays disabled, rather than failing on tap.
 */
@Composable
fun ChangePasswordScreen(
    onBack: () -> Unit,
    viewModel: ChangePasswordViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ResizeForKeyboard()
    ChangePasswordContent(
        state = state,
        actions = ChangePasswordActions(
            onCurrentPasswordChanged = viewModel::onCurrentPasswordChanged,
            onNewPasswordChanged = viewModel::onNewPasswordChanged,
            onConfirmPasswordChanged = viewModel::onConfirmPasswordChanged,
            onSubmit = viewModel::onSubmit,
            onBack = onBack,
            humanCheck = HumanCheckCallbacks(
                onToken = viewModel::onHumanCheckToken,
                onExpired = viewModel::onHumanCheckExpired,
                onError = viewModel::onHumanCheckError,
                onRetry = viewModel::onHumanCheckRetry,
            ),
        ),
    )
}

@Composable
internal fun ChangePasswordContent(
    state: ChangePasswordUiState,
    actions: ChangePasswordActions,
    modifier: Modifier = Modifier,
) {
    val colors = AgarthaTheme.colors
    val density = LocalDensity.current
    var headerHeightPx by remember { mutableIntStateOf(0) }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding(),
    ) {
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val headerHeight = with(density) { headerHeightPx.toDp() }
        val sheetMinHeight = (maxHeight - headerHeight + SHEET_OVERLAP).coerceAtLeast(0.dp)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ChangePasswordHeader(
                state = state,
                onBack = actions.onBack,
                topInset = statusBarTop,
                modifier = Modifier.onSizeChanged { headerHeightPx = it.height },
            )
            ChangePasswordSheet(minHeight = sheetMinHeight) {
                if (state.isChanged) {
                    ChangedSheetBody(onDone = actions.onBack)
                } else {
                    ChangePasswordFormBody(state = state, actions = actions)
                }
            }
        }
    }
}

@Composable
private fun ChangePasswordHeader(
    state: ChangePasswordUiState,
    onBack: () -> Unit,
    topInset: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = AgarthaTheme.colors
    val subtitle = if (state.isChanged) {
        stringResource(R.string.change_password_done_header_subtitle)
    } else {
        state.email
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .background(if (colors.isDark) AppColors.MaroonPressed else AppColors.Maroon)
            .drawBehind {
                // Decor ring bleeding off the top-right corner.
                drawCircle(
                    color = Color.White.copy(alpha = 0.07f),
                    radius = 113.dp.toPx(),
                    center = Offset(345.dp.toPx(), 20.dp.toPx()),
                    style = Stroke(width = 34.dp.toPx()),
                )
            }
            .padding(top = topInset + 28.dp, start = 20.dp, end = 20.dp, bottom = 56.dp),
    ) {
        HeaderBackButton(onBack = onBack)
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(
                if (state.isChanged) R.string.change_password_done_header_title else R.string.change_password_title,
            ),
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.sp,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** A 40dp frosted circle inside a 48dp touch target. */
@Composable
private fun HeaderBackButton(onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .offset(x = (-4).dp)
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onBack),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(Color.White.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = AgarthaIcons.ArrowBackIosNew,
                contentDescription = stringResource(R.string.nav_back),
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** The rounded sheet that overlaps the header's bottom edge, holding [content]. */
@Composable
private fun ChangePasswordSheet(minHeight: Dp, content: @Composable ColumnScope.() -> Unit) {
    val colors = AgarthaTheme.colors
    Column(
        modifier = Modifier
            // Pull the sheet up so it overlaps the header's bottom edge.
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val overlap = SHEET_OVERLAP.roundToPx()
                layout(placeable.width, placeable.height - overlap) {
                    placeable.place(0, -overlap)
                }
            }
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .background(colors.background, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            // IME inset already includes the nav-bar area, so exclude it to avoid double-counting.
            .windowInsetsPadding(WindowInsets.navigationBars.exclude(WindowInsets.ime))
            .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        content = content,
    )
}

@Composable
private fun ColumnScope.ChangePasswordFormBody(state: ChangePasswordUiState, actions: ChangePasswordActions) {
    val colors = AgarthaTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = SHEET_GAP),
        verticalArrangement = Arrangement.spacedBy(SHEET_GAP),
    ) {
        if (state.isOffline) {
            OfflineNotice(modifier = Modifier.testTag(CHANGE_PASSWORD_OFFLINE_TAG))
        }
        PasswordField(
            label = stringResource(R.string.change_password_current_label),
            value = state.currentPassword,
            onValueChange = actions.onCurrentPasswordChanged,
            error = state.currentError?.let { fieldErrorText(it, null) },
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PasswordField(
                label = stringResource(R.string.change_password_new_label),
                value = state.newPassword,
                onValueChange = actions.onNewPasswordChanged,
                error = state.newError?.let { fieldErrorText(it, state.weakPasswordDetail) },
            )
            StrengthAdvice(strength = state.strength)
        }
        PasswordField(
            label = stringResource(R.string.change_password_confirm_label),
            value = state.confirmPassword,
            onValueChange = actions.onConfirmPasswordChanged,
            error = state.confirmError?.let { fieldErrorText(it, null) },
            placeholder = stringResource(R.string.change_password_confirm_placeholder),
            onDone = actions.onSubmit,
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SHEET_GAP),
    ) {
        state.failure?.let { failure ->
            NoticeBox(
                text = stringResource(
                    when (failure) {
                        ChangePasswordFailure.NO_CONNECTION -> R.string.change_password_failed_offline
                        ChangePasswordFailure.UNCONFIRMED -> R.string.change_password_failed_unconfirmed
                        ChangePasswordFailure.HUMAN_CHECK_REJECTED -> R.string.change_password_failed_human_check
                        ChangePasswordFailure.FAILED -> R.string.change_password_failed
                    },
                ),
            )
        }

        if (state.humanCheck.required && !state.isChanged) {
            HumanCheckWidget(
                action = HUMAN_CHECK_ACTION,
                state = state.humanCheck,
                callbacks = actions.humanCheck,
            )
        }

        AgarthaButton(
            onClick = actions.onSubmit,
            enabled = state.canSubmit,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag(CHANGE_PASSWORD_SUBMIT_TAG),
        ) {
            if (state.isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = colors.onBrandFill,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    text = stringResource(R.string.change_password_submit),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun fieldErrorText(error: PasswordFieldError, weakDetail: String?): String = when (error) {
    PasswordFieldError.REQUIRED -> stringResource(R.string.change_password_error_required)
    PasswordFieldError.WRONG_CURRENT -> stringResource(R.string.change_password_error_wrong_current)
    PasswordFieldError.MISMATCH -> stringResource(R.string.change_password_error_mismatch)
    PasswordFieldError.SAME_AS_CURRENT -> stringResource(R.string.change_password_error_same)
    PasswordFieldError.WEAK -> listOfNotNull(stringResource(R.string.change_password_error_weak), weakDetail)
        .joinToString(" ")
}

@Composable
private fun ColumnScope.ChangedSheetBody(onDone: () -> Unit) {
    val colors = AgarthaTheme.colors
    val tint = colors.success.copy(alpha = 0.12f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(CHANGE_PASSWORD_DONE_TAG)
            .padding(bottom = SHEET_GAP),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier.size(104.dp).background(tint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.size(74.dp).background(tint, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AgarthaIcons.Check,
                    contentDescription = null,
                    tint = colors.successText,
                    modifier = Modifier.size(44.dp),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.change_password_done_title),
            color = colors.textPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.change_password_done_body),
            color = colors.textSecondary,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
        )
    }
    AgarthaButton(
        onClick = onDone,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
    ) {
        Text(
            text = stringResource(R.string.change_password_done),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

const val CHANGE_PASSWORD_OFFLINE_TAG = "change_password_offline"
const val CHANGE_PASSWORD_SUBMIT_TAG = "change_password_submit"
const val CHANGE_PASSWORD_DONE_TAG = "change_password_done"
