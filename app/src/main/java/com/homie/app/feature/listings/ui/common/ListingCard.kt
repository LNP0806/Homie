package com.homie.app.feature.listings.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.domain.CompatibilityBreakdown
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieAvatar
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassOverlaySheet
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieMatchBadge
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.designsystem.HomieVerifiedIcon
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.listings.data.fake.FakeListingsSeed
import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingWithMeta

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ListingCard(
    item: ListingWithMeta,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier,
    showSaveButton: Boolean = true
) {
    val listing = item.listing
    val tokens = HomieTheme.tokens

    HomieGlassCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        contentPadding = PaddingValues(0.dp)
    ) {
        // 16:10 photo cover with dark frosted price/area overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .background(tokens.deckBackdropGradient)
        ) {
            val coverUrl = listing.imageUrls.firstOrNull()
            if (coverUrl != null) {
                HomieImage(
                    model = coverUrl,
                    contentDescription = listing.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apartment,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(38.dp)
                    )
                    Text(
                        text = ListingCatalog.roomTypeLabel(listing.roomType),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            // Bottom subtle dark gradient scrim for crisp legibility
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xC806141F))
                        )
                    )
                    .padding(top = 36.dp, start = 10.dp, end = 10.dp, bottom = 10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (listing.aiScamFlagged) {
                        HomieStatusPill(
                            text = "Cảnh báo AI",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        )
                    }

                    HomieGlassOverlaySheet(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ListingFormatters.formatVndPerMonth(listing.pricePerMonthVnd),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = "${listing.areaSqm.toInt()} m² · ${listing.currentOccupants}/${listing.maxOccupants} người",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Top row: badges + bookmark
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ListingTypeBadge(type = listing.type)
                    if (item.compatibility != null) {
                        HomieMatchBadge(percent = item.compatibilityPercent)
                    }
                }

                if (showSaveButton) {
                    HomieIconGlassButton(
                        onClick = onToggleSave,
                        contentDescription = if (item.isSaved) "Bỏ lưu" else "Lưu tin",
                        size = 40.dp,
                        darkOverlay = true
                    ) {
                        Icon(
                            imageVector = if (item.isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            tint = if (item.isSaved) MaterialTheme.colorScheme.primary else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Card content body
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = listing.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                val distanceText = ListingFormatters.formatDistanceAndTime(
                    item.distanceKm,
                    item.estimatedMinutes
                )
                val locationLine = buildString {
                    append(listing.district.ifBlank { listing.address })
                    if (distanceText != null) {
                        append(" • ")
                        append(distanceText)
                    }
                }
                Text(
                    text = locationLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (listing.amenities.isNotEmpty()) {
                val visibleAmenities = listing.amenities.take(3)
                val extraCount = listing.amenities.size - visibleAmenities.size
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    visibleAmenities.forEach { amenity ->
                        HomieGlassPill {
                            Text(
                                text = amenity,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    if (extraCount > 0) {
                        HomieGlassPill {
                            Text(
                                text = "+$extraCount",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (item.owner != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HomieAvatar(
                            name = item.owner.displayName,
                            photoUrl = item.owner.avatarUrl,
                            size = 28.dp
                        )
                        Text(
                            text = item.owner.displayName.ifBlank { "Người dùng Homie" },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.owner.verificationStatus == VerificationStatus.VERIFIED) {
                            HomieVerifiedIcon()
                        }
                    }
                    Text(
                        text = "Ưu tiên: ${ListingFormatters.formatGenderPreference(listing.preferredGender)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Preview(name = "ListingCard Light", showBackground = true)
@Preview(
    name = "ListingCard Dark",
    showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ListingCardPreview() {
    val item = ListingWithMeta(
        listing = FakeListingsSeed.listings.first(),
        owner = FakeDataset.userById("demo_linh"),
        compatibility = CompatibilityBreakdown(92, emptyMap(), true),
        distanceKm = 0.8,
        estimatedMinutes = 3,
        isSaved = true
    )
    HomieTheme {
        HomieAuroraBackground {
            Box(Modifier.padding(16.dp)) {
                ListingCard(item = item, onClick = {}, onToggleSave = {})
            }
        }
    }
}
