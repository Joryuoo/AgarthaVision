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
import com.agarthavision.ui.icons.Check
import com.agarthavision.ui.icons.CheckCircle
import com.agarthavision.ui.icons.Error
import com.agarthavision.ui.icons.Visibility
import com.agarthavision.ui.icons.VisibilityOff
import com.agarthavision.ui.icons.WifiOff
import com.agarthavision.ui.theme.AgarthaTheme
import com.agarthavision.ui.theme.AppColors

/** The failure notice: a plain-words reason no single field is at fault for. */
@Composable
internal fun NoticeBox(text: String) {
    val colors = AgarthaTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.dangerTint, shape)
            .border(1.dp, colors.danger, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = text,
            color = colors.dangerText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 18.sp,
        )
    }
}

@Composable
internal fun OfflineNotice(modifier: Modifier = Modifier) {
    val colors = AgarthaTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.goldTint, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = AgarthaIcons.WifiOff,
            contentDescription = null,
            tint = colors.goldText,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = stringResource(R.string.change_password_offline_notice),
            color = colors.goldText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 18.sp,
        )
    }
}

/** Live meter and checklist under the new-password field. Advice only; it never blocks a submit. */
@Composable
internal fun StrengthAdvice(strength: PasswordStrength) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StrengthMeter(level = strength.level)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TipRow(text = stringResource(R.string.change_password_tip_length), met = strength.hasMinLength)
            TipRow(text = stringResource(R.string.change_password_tip_case), met = strength.hasLowerAndUpper)
            TipRow(text = stringResource(R.string.change_password_tip_number), met = strength.hasNumber)
            TipRow(text = stringResource(R.string.change_password_tip_symbol), met = strength.hasSymbol)
            TipRow(text = stringResource(R.string.change_password_tip_different), met = strength.differsFromCurrent)
        }
    }
}

@Composable
private fun StrengthMeter(level: PasswordStrengthLevel) {
    val colors = AgarthaTheme.colors
    val levelLabel = when (level) {
        PasswordStrengthLevel.NONE -> null
        PasswordStrengthLevel.WEAK -> R.string.change_password_strength_weak
        PasswordStrengthLevel.FAIR -> R.string.change_password_strength_fair
        PasswordStrengthLevel.GOOD -> R.string.change_password_strength_good
        PasswordStrengthLevel.STRONG -> R.string.change_password_strength_strong
    }
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            repeat(MAX_SEGMENTS) { index ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .background(
                            if (index < level.segments) colors.success else colors.borderStrong,
                            RoundedCornerShape(2.dp),
                        ),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.change_password_strength_label),
                color = colors.textSecondary,
                fontSize = 12.sp,
            )
            if (levelLabel != null) {
                Text(
                    text = stringResource(levelLabel),
                    color = colors.successText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

private const val MAX_SEGMENTS = 4

@Composable
private fun TipRow(text: String, met: Boolean) {
    val colors = AgarthaTheme.colors
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = AgarthaIcons.CheckCircle,
            contentDescription = stringResource(
                if (met) R.string.change_password_tip_met else R.string.change_password_tip_not_met,
            ),
            tint = if (met) colors.success else colors.textTertiary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = text,
            color = if (met) colors.textPrimary else colors.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
internal fun InlineError(text: String) {
    val colors = AgarthaTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            imageVector = AgarthaIcons.Error,
            contentDescription = null,
            tint = colors.dangerText,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(14.dp),
        )
        Text(
            text = text,
            color = colors.dangerText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 16.sp,
        )
    }
}
