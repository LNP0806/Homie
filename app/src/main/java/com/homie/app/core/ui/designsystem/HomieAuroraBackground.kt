package com.homie.app.core.ui.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.homie.app.core.ui.theme.HomieTheme

/**
 * GPU-friendly 3-blob radial Aurora atmospheric canvas for Ocean Breeze Glass (60fps on API 26–36).
 */
@Composable
fun HomieAuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.background
    val tokens = HomieTheme.tokens

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            // Top-left Ocean Sky glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tokens.auroraBlob1, Color.Transparent),
                    center = Offset(w * 0.12f, h * 0.08f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.12f, h * 0.08f)
            )
            // Top-right Mint Teal glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tokens.auroraBlob2, Color.Transparent),
                    center = Offset(w * 0.92f, h * 0.16f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.92f, h * 0.16f)
            )
            // Lower soft atmospheric depth
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tokens.auroraBlob3, Color.Transparent),
                    center = Offset(w * 0.50f, h * 0.88f),
                    radius = w * 0.92f
                ),
                radius = w * 0.92f,
                center = Offset(w * 0.50f, h * 0.88f)
            )
        }
        content()
    }
}
