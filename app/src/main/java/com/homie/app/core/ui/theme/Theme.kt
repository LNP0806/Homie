package com.homie.app.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = HomieCoral,
    onPrimary = HomieOnCoral,
    primaryContainer = HomieCoralContainer,
    onPrimaryContainer = HomieOnCoralContainer,
    secondary = HomieTeal,
    onSecondary = Color.White,
    secondaryContainer = HomieTealContainer,
    onSecondaryContainer = HomieOnTealContainer,
    tertiary = HomieAmber,
    onTertiary = Color.White,
    tertiaryContainer = HomieAmberContainer,
    onTertiaryContainer = HomieOnAmberContainer,
    background = LightBackground,
    surface = LightSurface,
    surfaceVariant = LightSurfaceVariant,
    outlineVariant = LightOutlineVariant,
    onBackground = LightOnSurface,
    onSurface = LightOnSurface,
    onSurfaceVariant = LightOnSurfaceVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = HomieCoralDark,
    onPrimary = Color(0xFF5E1200),
    primaryContainer = Color(0xFF7D220D),
    onPrimaryContainer = HomieCoralContainer,
    secondary = HomieTealDark,
    onSecondary = Color(0xFF003737),
    secondaryContainer = Color(0xFF164747),
    onSecondaryContainer = HomieTealContainer,
    tertiary = HomieAmberDark,
    onTertiary = Color(0xFF472700),
    tertiaryContainer = Color(0xFF633900),
    onTertiaryContainer = HomieAmberContainer,
    background = DarkBackground,
    surface = DarkSurface,
    surfaceVariant = DarkSurfaceVariant,
    outlineVariant = DarkOutlineVariant,
    onBackground = DarkOnSurface,
    onSurface = DarkOnSurface,
    onSurfaceVariant = DarkOnSurfaceVariant
)

@Composable
fun HomieTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = HomieTypography,
        content = content
    )
}
