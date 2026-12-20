package com.homie.app.core.ui.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.homie.app.core.ui.theme.HomieTheme

/**
 * Primary translucent frosted glass container for cards, sections, and list items.
 */
@Composable
fun HomieGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(HomieTheme.tokens.cardCornerRadius),
    elevated: Boolean = false,
    containerColor: Color = if (elevated) HomieTheme.tokens.glassSurfaceElevated else HomieTheme.tokens.glassSurface,
    borderColor: Color = HomieTheme.tokens.glassBorder,
    shadowElevation: Dp = 0.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val border = BorderStroke(1.dp, borderColor)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = border,
            shadowElevation = shadowElevation
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = border,
            shadowElevation = shadowElevation
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

/**
 * Dark frosted glass overlay card used on top of photography (Hero listing cards, Swipe Deck sheets).
 */
@Composable
fun HomieGlassOverlaySheet(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = HomieTheme.tokens
    Surface(
        modifier = modifier,
        shape = shape,
        color = tokens.overlaySheet,
        border = BorderStroke(1.dp, tokens.overlayBorder)
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/**
 * Pill-shaped frosted glass surface for compact badges, floating toggles, and chips.
 */
@Composable
fun HomieGlassPill(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    elevated: Boolean = false,
    containerColor: Color = if (elevated) HomieTheme.tokens.glassSurfaceElevated else HomieTheme.tokens.glassSurface,
    borderColor: Color = HomieTheme.tokens.glassBorder,
    content: @Composable () -> Unit
) {
    val border = BorderStroke(1.dp, borderColor)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = CircleShape,
            color = containerColor,
            border = border,
            content = content
        )
    } else {
        Surface(
            modifier = modifier,
            shape = CircleShape,
            color = containerColor,
            border = border,
            content = content
        )
    }
}
