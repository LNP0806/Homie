package com.homie.app.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Semantic design tokens extending Material 3 for Atmospheric Glass & Deck · Ocean Breeze.
 */
@Immutable
data class HomieTokens(
    val isDark: Boolean,
    val auroraBlob1: Color,
    val auroraBlob2: Color,
    val auroraBlob3: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassBorder: Color,
    val glassBorderOuter: Color,
    val overlaySheet: Color,
    val overlayBorder: Color,
    val accentStart: Color,
    val accentEnd: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val deckStart: Color,
    val deckMid: Color,
    val deckEnd: Color,
    val heroCornerRadius: Dp = 28.dp,
    val cardCornerRadius: Dp = 22.dp,
    val sheetCornerRadius: Dp = 24.dp,
    val inputCornerRadius: Dp = 16.dp,
    val spacingXs: Dp = 4.dp,
    val spacingSm: Dp = 8.dp,
    val spacingMd: Dp = 12.dp,
    val spacingLg: Dp = 16.dp,
    val spacingXl: Dp = 24.dp
) {
    val accentGradient: Brush
        get() = Brush.linearGradient(listOf(accentStart, accentEnd))

    val deckBackdropGradient: Brush
        get() = Brush.linearGradient(listOf(deckStart, deckMid, deckEnd))
}

val LightHomieTokens = HomieTokens(
    isDark = false,
    auroraBlob1 = AuroraLightBlob1,
    auroraBlob2 = AuroraLightBlob2,
    auroraBlob3 = AuroraLightBlob3,
    glassSurface = GlassSurfaceLight,
    glassSurfaceElevated = GlassSurfaceElevatedLight,
    glassBorder = GlassBorderLight,
    glassBorderOuter = GlassBorderOuterLight,
    overlaySheet = GlassOverlaySheetLight,
    overlayBorder = Color(0x38FFFFFF),
    accentStart = OceanPrimaryLight,
    accentEnd = OceanSecondaryLight,
    success = OceanSuccessLight,
    successContainer = OceanSuccessContainerLight,
    onSuccessContainer = OceanOnSuccessContainerLight,
    deckStart = DeckGradientStart,
    deckMid = DeckGradientMid,
    deckEnd = DeckGradientEndLight
)

val DarkHomieTokens = HomieTokens(
    isDark = true,
    auroraBlob1 = AuroraDarkBlob1,
    auroraBlob2 = AuroraDarkBlob2,
    auroraBlob3 = AuroraDarkBlob3,
    glassSurface = GlassSurfaceDark,
    glassSurfaceElevated = GlassSurfaceElevatedDark,
    glassBorder = GlassBorderDark,
    glassBorderOuter = GlassBorderOuterDark,
    overlaySheet = GlassOverlaySheetDark,
    overlayBorder = Color(0x38FFFFFF),
    accentStart = OceanPrimaryDark,
    accentEnd = OceanSecondaryDark,
    success = OceanSuccessDark,
    successContainer = OceanSuccessContainerDark,
    onSuccessContainer = OceanOnSuccessContainerDark,
    deckStart = DeckGradientStart,
    deckMid = DeckGradientMid,
    deckEnd = DeckGradientEndDark
)

val LocalHomieTokens = staticCompositionLocalOf { LightHomieTokens }

/**
 * Extra bottom clearance needed by scrollable content on top-level tabs so the
 * Floating Glass Capsule Bottom Nav never obscures the final items.
 */
val LocalBottomNavInset = compositionLocalOf { 0.dp }

object HomieTheme {
    val tokens: HomieTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalHomieTokens.current
}
