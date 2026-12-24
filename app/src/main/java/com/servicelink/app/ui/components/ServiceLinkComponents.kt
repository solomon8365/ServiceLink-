package com.servicelink.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Card
import androidx.compose.material.Icon
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicelink.app.R
import com.servicelink.app.ui.theme.ServiceLinkTheme

/**
 * Reusable card matching `@style/Widget.ServiceLink.Card`.
 */
@Composable
fun ServiceLinkCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val radius = dimensionResource(R.dimen.radius_md)
    val elevation = dimensionResource(R.dimen.card_elevation)
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(radius),
        backgroundColor = MaterialTheme.colors.surface,
        elevation = elevation,
        border = BorderStroke(1.dp, ServiceLinkTheme.extraColors.borderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dimensionResource(R.dimen.spacing_lg)),
            content = content
        )
    }
}

/**
 * Reusable primary CTA button matching `@style/Widget.ServiceLink.PrimaryButton`.
 */
@Composable
fun ServiceLinkPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val radius = dimensionResource(R.dimen.radius_md)
    val minHeight = dimensionResource(R.dimen.button_height)
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(radius),
        colors = ButtonDefaults.buttonColors(
            backgroundColor = MaterialTheme.colors.primary,
            contentColor = MaterialTheme.colors.onPrimary
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .defaultMinSize(minHeight = (minHeight - 12.dp).coerceAtLeast(36.dp))
    ) {
        Text(
            text = text,
            style = LocalTextStyle.current.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = TextUnit.Unspecified,
                platformStyle = PlatformTextStyle(includeFontPadding = true)
            )
        )
    }
}

/**
 * Reusable outlined input field matching `@style/Widget.ServiceLink.TextInput`.
 * Supports both editable inputs and read-only picker triggers via [onClick].
 */
@Composable
fun ServiceLinkOutlinedField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIconRes: Int? = null,
    error: String? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    onClick: (() -> Unit)? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val radius = dimensionResource(R.dimen.radius_md)
    val interactionSource = remember { MutableInteractionSource() }

    if (onClick != null) {
        LaunchedEffect(interactionSource, enabled, onClick) {
            interactionSource.interactions.collect { interaction ->
                if (interaction is PressInteraction.Release && enabled) {
                    onClick()
                }
            }
        }
    }

    val fieldModifier = if (onClick != null) {
        Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Button
                onClick {
                    if (enabled) {
                        onClick()
                    }
                    true
                }
            }
    } else {
        Modifier.fillMaxWidth()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(text = label) },
            textStyle = LocalTextStyle.current.copy(
                fontSize = 16.sp,
                lineHeight = TextUnit.Unspecified,
                letterSpacing = 0.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = true)
            ),
            leadingIcon = leadingIconRes?.let { iconRes ->
                {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colors.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            },
            isError = !error.isNullOrEmpty(),
            enabled = enabled,
            readOnly = readOnly,
            singleLine = singleLine,
            minLines = minLines,
            interactionSource = interactionSource,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(radius),
            colors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = MaterialTheme.colors.onSurface,
                disabledTextColor = ServiceLinkTheme.extraColors.textSecondary,
                focusedBorderColor = MaterialTheme.colors.primary,
                unfocusedBorderColor = MaterialTheme.colors.primary,
                disabledBorderColor = MaterialTheme.colors.primary.copy(alpha = 0.38f),
                focusedLabelColor = MaterialTheme.colors.primary,
                unfocusedLabelColor = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                errorBorderColor = MaterialTheme.colors.error,
                errorLabelColor = MaterialTheme.colors.error,
                cursorColor = MaterialTheme.colors.primary,
                backgroundColor = Color.Transparent
            ),
            modifier = fieldModifier
        )
        if (!error.isNullOrEmpty()) {
            Text(
                text = error,
                color = MaterialTheme.colors.error,
                style = LocalTextStyle.current.copy(
                    fontSize = 12.sp,
                    letterSpacing = 0.sp,
                    lineHeight = TextUnit.Unspecified,
                    platformStyle = PlatformTextStyle(includeFontPadding = true)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp)
            )
        }
    }
}
