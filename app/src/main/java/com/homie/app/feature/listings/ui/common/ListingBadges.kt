package com.homie.app.feature.listings.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.ListingType
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.theme.HomieTheme

@Composable
internal fun ListingTypeBadge(type: String, modifier: Modifier = Modifier) {
    val isHasRoom = type == ListingType.HAS_ROOM
    HomieStatusPill(
        text = ListingFormatters.formatTypeLabel(type),
        containerColor = if (isHasRoom) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.tertiaryContainer
        },
        contentColor = if (isHasRoom) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onTertiaryContainer
        },
        modifier = modifier
    )
}

@Composable
internal fun ListingStatusBadge(status: String, modifier: Modifier = Modifier) {
    val tokens = HomieTheme.tokens
    val (containerColor, contentColor) = when (status) {
        ListingStatus.ACTIVE -> tokens.successContainer to tokens.onSuccessContainer
        ListingStatus.MATCHED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        ListingStatus.DRAFT -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    HomieStatusPill(
        text = ListingFormatters.formatStatusLabel(status),
        containerColor = containerColor,
        contentColor = contentColor,
        modifier = modifier
    )
}
