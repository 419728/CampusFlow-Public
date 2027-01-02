package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.data.model.AppUiTheme
import com.example.ui.theme.LocalAppUiTheme

/**
 * Drop-in liquid glass replacement for Material 3 `Button`, preserving existing
 * `colors`, `enabled`, `contentPadding`, and `modifier` (including `testTag`s)
 * while rendering with Miuix liquid glass (`Modifier.glass`) in the Miuix theme,
 * or delegating directly to native Material 3 [Button] in the Google Material 3 theme.
 */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(999.dp),
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    if (LocalAppUiTheme.current == AppUiTheme.MATERIAL_3) {
        Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            colors = colors,
            elevation = elevation ?: ButtonDefaults.buttonElevation(),
            border = border,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            content = content
        )
        return
    }

    val defaultPrimary = ButtonDefaults.buttonColors().containerColor
    val customContainer = if (colors.containerColor != defaultPrimary && colors.containerColor != Color.Unspecified) {
        colors.containerColor.copy(alpha = 0.86f)
    } else {
        null
    }
    val customContent = if (colors.contentColor != ButtonDefaults.buttonColors().contentColor && colors.contentColor != Color.Unspecified) {
        colors.contentColor
    } else {
        null
    }

    LiquidGlassButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = LiquidGlassButtonStyle.PRIMARY,
        cornerRadius = 999.dp,
        contentPadding = contentPadding,
        minHeight = 42.dp,
        customContainerColor = customContainer,
        customContentColor = customContent,
        content = content
    )
}

/**
 * Drop-in liquid glass replacement for Material 3 `OutlinedButton`.
 * Delegates directly to native Material 3 [OutlinedButton] in the Google Material 3 theme.
 */
@Composable
fun GlassOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(999.dp),
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    if (LocalAppUiTheme.current == AppUiTheme.MATERIAL_3) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            colors = colors,
            elevation = elevation,
            border = border ?: ButtonDefaults.outlinedButtonBorder(enabled),
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            content = content
        )
        return
    }

    val defaultContent = ButtonDefaults.outlinedButtonColors().contentColor
    val customContent = if (colors.contentColor != defaultContent && colors.contentColor != Color.Unspecified) {
        colors.contentColor
    } else {
        null
    }

    LiquidGlassButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = LiquidGlassButtonStyle.OUTLINED,
        cornerRadius = 999.dp,
        contentPadding = contentPadding,
        minHeight = 42.dp,
        customContentColor = customContent,
        content = content
    )
}

/**
 * Drop-in liquid glass replacement for Material 3 `FilledTonalButton`.
 * Delegates directly to native Material 3 [FilledTonalButton] in the Google Material 3 theme.
 */
@Composable
fun GlassTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(999.dp),
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    if (LocalAppUiTheme.current == AppUiTheme.MATERIAL_3) {
        FilledTonalButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            colors = colors,
            elevation = elevation ?: ButtonDefaults.filledTonalButtonElevation(),
            border = border,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            content = content
        )
        return
    }

    val defaultContainer = ButtonDefaults.filledTonalButtonColors().containerColor
    val customContainer = if (colors.containerColor != defaultContainer && colors.containerColor != Color.Unspecified) {
        colors.containerColor.copy(alpha = 0.28f)
    } else {
        null
    }
    val customContent = if (colors.contentColor != ButtonDefaults.filledTonalButtonColors().contentColor && colors.contentColor != Color.Unspecified) {
        colors.contentColor
    } else {
        null
    }

    LiquidGlassButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = LiquidGlassButtonStyle.TONAL,
        cornerRadius = 999.dp,
        contentPadding = contentPadding,
        minHeight = 42.dp,
        customContainerColor = customContainer,
        customContentColor = customContent,
        content = content
    )
}
