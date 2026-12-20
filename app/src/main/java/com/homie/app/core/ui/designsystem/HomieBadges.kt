package com.homie.app.core.ui.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.theme.HomieTheme

/**
 * Signature Ocean Breeze gradient compatibility pill ("94% hợp").
 */
@Composable
fun HomieMatchBadge(
    percent: Int,
    modifier: Modifier = Modifier,
    suffix: String = "hợp"
) {
    val tokens = HomieTheme.tokens
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(tokens.accentGradient)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = "$percent% $suffix",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            maxLines = 1
        )
    }
}

/**
 * Unified status pill replacing duplicated StatusPill / AdminPill / ListingStatusBadge.
 */
@Composable
fun HomieStatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (leadingIcon != null) leadingIcon()
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Inline verified checkmark icon.
 */
@Composable
fun HomieVerifiedIcon(modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.Rounded.Verified,
        contentDescription = "Đã xác minh KYC",
        tint = MaterialTheme.colorScheme.secondary,
        modifier = modifier.size(16.dp)
    )
}

/**
 * Unified KYC verification badge pill across Identity, Listings, Matching, and Admin.
 */
@Composable
fun HomieVerificationBadge(
    status: String,
    modifier: Modifier = Modifier
) {
    val tokens = HomieTheme.tokens
    val (label, bg, fg) = when (status) {
        VerificationStatus.VERIFIED -> Triple("Đã xác minh KYC", tokens.successContainer, tokens.onSuccessContainer)
        VerificationStatus.PENDING -> Triple("Đang chờ duyệt KYC", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        VerificationStatus.REJECTED -> Triple("KYC bị từ chối", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        else -> Triple("Chưa xác minh", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HomieStatusPill(
        text = label,
        containerColor = bg,
        contentColor = fg,
        modifier = modifier,
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
        }
    )
}

/**
 * Glass AI scam warning banner with strong error contrast.
 */
@Composable
fun HomieScamWarningBanner(
    reason: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = "Cảnh báo AI",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Cảnh báo AI: ${reason.ifBlank { "Tin đăng có dấu hiệu bất thường, không chuyển cọc trước khi xem phòng." }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

/**
 * Consistent section title + optional action link ("Xem tất cả", "Bản đồ", etc.).
 */
@Composable
fun HomieSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
