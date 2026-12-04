package com.agarthavision.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agarthavision.R
import com.agarthavision.ui.icons.AgarthaIcons
import com.agarthavision.ui.icons.Visibility
import com.agarthavision.ui.icons.VisibilityOff
import com.agarthavision.ui.theme.AgarthaTheme

/**
 * A labelled password field with a show/hide toggle, styled like the login form's fields. The
 * keyboard offers Next, or Done when [onDone] is given (the last field submits the form).
 */
// Each parameter is a distinct, independently meaningful field input.
@Suppress("LongParameterList")
@Composable
internal fun PasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    error: String?,
    placeholder: String? = null,
    onDone: (() -> Unit)? = null,
) {
    val colors = AgarthaTheme.colors
    var visible by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    val borderColor = when {
        error != null -> colors.danger
        isFocused -> colors.accent
        else -> colors.borderStrong
    }
    val borderWidth = if (error != null || isFocused) 2.dp else 1.dp
    val shape = RoundedCornerShape(14.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = label, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { isFocused = it.isFocused },
            textStyle = TextStyle(
                color = colors.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = if (visible) 0.sp else 0.96.sp,
            ),
            singleLine = true,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = if (onDone != null) ImeAction.Done else ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
            cursorBrush = SolidColor(colors.accent),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .background(if (error != null) colors.dangerTint else colors.surfaceVariant, shape)
                        .border(borderWidth, borderColor, shape)
                        .padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f).padding(vertical = 13.dp)) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(text = placeholder, color = colors.textSecondary, fontSize = 15.sp)
                        }
                        innerTextField()
                    }
                    VisibilityToggle(visible = visible, onToggle = { visible = !visible })
                }
            },
        )
        if (error != null) {
            InlineError(text = error)
        }
    }
}

@Composable
private fun VisibilityToggle(visible: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle) {
        Icon(
            imageVector = if (visible) AgarthaIcons.VisibilityOff else AgarthaIcons.Visibility,
            contentDescription = stringResource(
                if (visible) R.string.change_password_hide else R.string.change_password_show,
            ),
            tint = AgarthaTheme.colors.textSecondary,
            modifier = Modifier.size(22.dp),
        )
    }
}
