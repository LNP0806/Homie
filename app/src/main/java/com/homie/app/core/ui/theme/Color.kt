package com.homie.app.core.ui.theme

import androidx.compose.ui.graphics.Color

// ============================================================================
// Ocean Breeze Palette — Atmospheric Glass & Deck (WCAG AA >= 4.5:1)
// ============================================================================

// Primary: Ocean Blue (Light) / Sky Glow (Dark)
val OceanPrimaryLight = Color(0xFF0284C7)
val OceanOnPrimaryLight = Color(0xFFFFFFFF)
val OceanPrimaryContainerLight = Color(0xFFD6F0FC)
val OceanOnPrimaryContainerLight = Color(0xFF04344F)

val OceanPrimaryDark = Color(0xFF38BDF8)
val OceanOnPrimaryDark = Color(0xFF032D42)
val OceanPrimaryContainerDark = Color(0xFF0B4A6B)
val OceanOnPrimaryContainerDark = Color(0xFFD6F0FC)

// Secondary: Deep Teal (Light) / Mint Teal (Dark)
val OceanSecondaryLight = Color(0xFF0D9488)
val OceanOnSecondaryLight = Color(0xFFFFFFFF)
val OceanSecondaryContainerLight = Color(0xFFD2F4EF)
val OceanOnSecondaryContainerLight = Color(0xFF063733)

val OceanSecondaryDark = Color(0xFF2DD4BF)
val OceanOnSecondaryDark = Color(0xFF023732)
val OceanSecondaryContainerDark = Color(0xFF10544E)
val OceanOnSecondaryContainerDark = Color(0xFFD2F4EF)

// Tertiary: Warm Amber / Sun Gold (Super-like, Ratings, Highlights)
val OceanTertiaryLight = Color(0xFFB45309)
val OceanOnTertiaryLight = Color(0xFFFFFFFF)
val OceanTertiaryContainerLight = Color(0xFFFEF0D6)
val OceanOnTertiaryContainerLight = Color(0xFF3D1A00)

val OceanTertiaryDark = Color(0xFFFBBF24)
val OceanOnTertiaryDark = Color(0xFF422000)
val OceanTertiaryContainerDark = Color(0xFF633704)
val OceanOnTertiaryContainerDark = Color(0xFFFEF0D6)

// Semantic Status
val OceanSuccessLight = Color(0xFF059669)
val OceanSuccessContainerLight = Color(0xFFD1FAE5)
val OceanOnSuccessContainerLight = Color(0xFF064E3B)

val OceanSuccessDark = Color(0xFF34D399)
val OceanSuccessContainerDark = Color(0xFF065F46)
val OceanOnSuccessContainerDark = Color(0xFFD1FAE5)

val OceanErrorLight = Color(0xFFDC2626)
val OceanOnErrorLight = Color(0xFFFFFFFF)
val OceanErrorContainerLight = Color(0xFFFEE2E2)
val OceanOnErrorContainerLight = Color(0xFF7F1D1D)

val OceanErrorDark = Color(0xFFF87171)
val OceanOnErrorDark = Color(0xFF450A0A)
val OceanErrorContainerDark = Color(0xFF7F1D1D)
val OceanOnErrorContainerDark = Color(0xFFFEE2E2)

// Surfaces & Text (Ice Mist Light / Deep Abyss Dark)
val LightBackground = Color(0xFFEFF8FB)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFE1EFF5)
val LightOutline = Color(0xFFB5D2E0)
val LightOutlineVariant = Color(0xFFD2E6F0)
val LightOnSurface = Color(0xFF0E1F2A)
val LightOnSurfaceVariant = Color(0xFF4B6474)

val DarkBackground = Color(0xFF081319)
val DarkSurface = Color(0xFF10222E)
val DarkSurfaceVariant = Color(0xFF193242)
val DarkOutline = Color(0xFF34566B)
val DarkOutlineVariant = Color(0xFF213C4E)
val DarkOnSurface = Color(0xFFEDF7FC)
val DarkOnSurfaceVariant = Color(0xFF9DB8C7)

// Aurora Atmospheric Blobs
val AuroraLightBlob1 = Color(0x617DD3FC) // Sky 300 @ 38%
val AuroraLightBlob2 = Color(0x4D5EEAD4) // Teal 300 @ 30%
val AuroraLightBlob3 = Color(0x38A5B4FC) // Indigo 300 @ 22%

val AuroraDarkBlob1 = Color(0x5C0284C7)  // Ocean 600 @ 36%
val AuroraDarkBlob2 = Color(0x470D9488)  // Teal 600 @ 28%
val AuroraDarkBlob3 = Color(0x2E6366F1)  // Indigo 500 @ 18%

// Layered Translucent Glass Tokens (crisp Ocean hairline borders — zero muddy elevation grey bleed)
val GlassSurfaceLight = Color(0xF0FFFFFF)          // Frosted Ice White @ 94%
val GlassSurfaceElevatedLight = Color(0xFAFFFFFF)  // Crisp Elevated White @ 98%
val GlassBorderLight = Color(0xFFCDE5F3)           // Clean Ocean Sky hairline rim
val GlassBorderOuterLight = Color(0xFFBCE0F2)      // Subtle accent hairline
val GlassOverlaySheetLight = Color(0xA6091824)     // Dark frosted overlay on photos

val GlassSurfaceDark = Color(0xD910222E)           // Deep Abyss @ 85%
val GlassSurfaceElevatedDark = Color(0xF2152B3B)   // Deep Abyss elevated @ 95%
val GlassBorderDark = Color(0x3838BDF8)            // Sky glow hairline @ 22%
val GlassBorderOuterDark = Color(0x2638BDF8)       // Subtle outer rim
val GlassOverlaySheetDark = Color(0xBA07141E)      // Dark frosted overlay on photos

// Swipe Deck Portrait Gradients
val DeckGradientStart = Color(0xFF0C4A6E)
val DeckGradientMid = Color(0xFF115E59)
val DeckGradientEndLight = Color(0xFF091924)
val DeckGradientEndDark = Color(0xFF07141C)

// Legacy aliases kept briefly so existing references stay source-compatible during phased migration
val HomieCoral = OceanPrimaryLight
val HomieTeal = OceanSecondaryLight
val HomieAmber = OceanTertiaryLight
