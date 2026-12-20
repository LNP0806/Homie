package com.homie.app.core.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.theme.HomieTheme

/**
 * Unified user avatar supporting remote/base64 photos ([HomieImage]) with an
 * Ocean Breeze gradient monogram fallback and optional KYC verified badge dot.
 */
@Composable
fun HomieAvatar(
    name: String,
    modifier: Modifier = Modifier,
    photoUrl: String? = null,
    size: Dp = 44.dp,
    showGradientRing: Boolean = false,
    isVerified: Boolean = false
) {
    val tokens = HomieTheme.tokens
    val initials = name.trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .takeLast(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (showGradientRing) {
                        Modifier.border(2.dp, tokens.accentGradient, CircleShape)
                    } else {
                        Modifier
                    }
                )
                .clip(CircleShape)
                .background(tokens.accentGradient),
            contentAlignment = Alignment.Center
        ) {
            if (!photoUrl.isNullOrBlank()) {
                HomieImage(
                    model = photoUrl,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = initials,
                    style = when {
                        size >= 64.dp -> MaterialTheme.typography.headlineSmall
                        size >= 40.dp -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.labelMedium
                    },
                    color = Color.White
                )
            }
        }

        if (isVerified) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size * 0.34f).coerceIn(14.dp, 22.dp))
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = "Đã xác minh KYC",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.fillMaxSize(0.88f)
                )
            }
        }
    }
}
