package com.homie.app.feature.listings.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.domain.CompatibilityBreakdown
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieAvatar
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassOverlaySheet
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieMatchBadge
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieScamWarningBanner
import com.homie.app.core.ui.designsystem.HomieSectionHeader
import com.homie.app.core.ui.designsystem.HomieVerificationBadge
import com.homie.app.core.ui.designsystem.HomieVerifiedIcon
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.listings.data.fake.FakeListingsSeed
import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingWithMeta
import com.homie.app.feature.listings.ui.common.ListingCard
import com.homie.app.feature.listings.ui.common.ListingFormatters
import com.homie.app.feature.listings.ui.common.ListingTypeBadge
import com.homie.app.navigation.HomieRoutes

@Composable
fun ListingDetailScreen(
    @Suppress("UNUSED_PARAMETER") listingId: String,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val viewModel: ListingDetailViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    ListingDetailContent(
        state = state,
        onBack = onBack,
        onToggleSave = viewModel::toggleSave,
        onShare = { item ->
            val shareText = "${item.listing.title}\n" +
                "Giá: ${ListingFormatters.formatVndPerMonth(item.listing.pricePerMonthVnd)}\n" +
                "Địa chỉ: ${item.listing.address}, ${item.listing.district}"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            context.startActivity(Intent.createChooser(intent, "Chia sẻ tin đăng"))
        },
        onReport = {
            viewModel.prepareReport()
            onNavigate(HomieRoutes.REPORT_AND_HISTORY)
        },
        onMessageOwner = { ownerId ->
            onNavigate(HomieRoutes.chatWith(ownerId))
        },
        onBookAppointment = { onNavigate(HomieRoutes.APPOINTMENTS) },
        onOpenOwnerProfile = { ownerId -> onNavigate(HomieRoutes.userCompatibility(ownerId)) },
        onOpenMap = { onNavigate(HomieRoutes.MAP_VIEW) },
        onOpenListing = { id -> onNavigate(HomieRoutes.listingDetail(id)) },
        onRetry = viewModel::retry,
        onMessageShown = viewModel::onMessageShown
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ListingDetailContent(
    state: ListingDetailUiState,
    onBack: () -> Unit,
    onToggleSave: () -> Unit,
    onShare: (ListingWithMeta) -> Unit,
    onReport: () -> Unit,
    onMessageOwner: (String) -> Unit,
    onBookAppointment: () -> Unit,
    onOpenOwnerProfile: (String) -> Unit,
    onOpenMap: () -> Unit,
    onOpenListing: (String) -> Unit,
    onRetry: () -> Unit,
    onMessageShown: () -> Unit
) {
    var fullscreenGalleryIndex by remember { mutableStateOf<Int?>(null) }
    val item = state.item
    val tokens = HomieTheme.tokens

    HomieScaffold(
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (item != null && item.listing.ownerId != state.currentUserId) {
                Surface(
                    color = tokens.glassSurfaceElevated,
                    border = BorderStroke(1.dp, tokens.glassBorder),
                    shadowElevation = if (tokens.isDark) 0.dp else 10.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HomieGlassButton(
                            text = "Đặt lịch",
                            onClick = onBookAppointment,
                            modifier = Modifier.weight(1f),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                        HomieGradientButton(
                            text = "Nhắn tin",
                            onClick = { onMessageOwner(item.listing.ownerId) },
                            enabled = item.listing.ownerId.isNotBlank(),
                            modifier = Modifier.weight(1.15f),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { padding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    LoadingState()
                    FloatingBackOnlyBar(onBack = onBack)
                }
            }
            state.errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    ErrorState(message = state.errorMessage, onRetry = onRetry)
                    FloatingBackOnlyBar(onBack = onBack)
                }
            }
            item != null -> {
                val listing = item.listing
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Full-bleed hero photo pager
                        HeroPhotoPager(
                            imageUrls = listing.imageUrls,
                            roomTypeLabel = ListingCatalog.roomTypeLabel(listing.roomType),
                            onImageClick = { index -> fullscreenGalleryIndex = index }
                        )

                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (listing.aiScamFlagged) {
                                HomieScamWarningBanner(reason = listing.aiScamReason)
                            }

                            // Price, match & room specs glass card
                            HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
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
                                        Text(
                                            text = "${listing.viewCount} xem · ${listing.saveCount} lưu",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Text(
                                        text = listing.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    Text(
                                        text = ListingFormatters.formatVndPerMonth(listing.pricePerMonthVnd),
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                                    Text(
                                        text = "Chi phí ước tính & Thông số phòng",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    DetailRow(
                                        "Chi phí mỗi người",
                                        "~${ListingFormatters.formatVndPerMonth(state.estimatedMonthlyPerPersonVnd)} (${listing.maxOccupants} người)"
                                    )
                                    DetailRow(
                                        "Tiền cọc",
                                        ListingFormatters.formatVndCompact(listing.depositVnd)
                                    )
                                    DetailRow(
                                        "Diện tích / Loại",
                                        "${listing.areaSqm.toInt()} m² • ${ListingCatalog.roomTypeLabel(listing.roomType)}"
                                    )
                                    DetailRow(
                                        "Số người & Ưu tiên",
                                        "${listing.currentOccupants}/${listing.maxOccupants} • ${ListingFormatters.formatGenderPreference(listing.preferredGender)} (${listing.minAge}–${listing.maxAge} tuổi)"
                                    )
                                }
                            }

                            if (listing.description.isNotBlank()) {
                                HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Mô tả chi tiết",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = listing.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (listing.amenities.isNotEmpty()) {
                                HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = "Tiện ích có sẵn",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listing.amenities.forEach { amenity ->
                                                HomieGlassPill(elevated = true) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.CheckCircle,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.secondary,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Text(
                                                            text = amenity,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Location & commute distance glass card
                            HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Vị trí & Di chuyển",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        HomieGlassPill(
                                            onClick = onOpenMap,
                                            elevated = true
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Map,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Mở bản đồ",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "${listing.address}, ${listing.district}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    val commute = ListingFormatters.formatDistanceAndTime(
                                        item.distanceKm,
                                        item.estimatedMinutes
                                    )
                                    if (commute != null) {
                                        Text(
                                            text = "Cách ${state.anchorName}: $commute",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }

                            // Owner & Compatibility glass card
                            if (item.owner != null) {
                                HomieGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onOpenOwnerProfile(item.owner.uid) }
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                HomieAvatar(
                                                    name = item.owner.displayName,
                                                    photoUrl = item.owner.avatarUrl,
                                                    size = 48.dp,
                                                    showGradientRing = true,
                                                    isVerified = item.owner.verificationStatus == VerificationStatus.VERIFIED
                                                )
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                    ) {
                                                        Text(
                                                            text = item.owner.displayName,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        if (item.owner.verificationStatus == VerificationStatus.VERIFIED) {
                                                            HomieVerifiedIcon()
                                                        }
                                                    }
                                                    if (item.owner.schoolOrCompany.isNotBlank()) {
                                                        Text(
                                                            text = item.owner.schoolOrCompany,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                            if (item.compatibility != null) {
                                                HomieMatchBadge(percent = item.compatibilityPercent)
                                            }
                                        }

                                        HomieVerificationBadge(status = item.owner.verificationStatus)

                                        item.compatibility?.let { breakdown ->
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                            CompatibilityMiniBreakdown(breakdown = breakdown)
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "Xem hồ sơ & biểu đồ tương thích đầy đủ",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (state.similarListings.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomieSectionHeader(title = "Tin tương tự gần đây")
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        contentPadding = PaddingValues(bottom = 20.dp)
                                    ) {
                                        items(state.similarListings, key = { it.listing.id }) { similar ->
                                            Box(modifier = Modifier.width(280.dp)) {
                                                ListingCard(
                                                    item = similar,
                                                    onClick = { onOpenListing(similar.listing.id) },
                                                    onToggleSave = {},
                                                    showSaveButton = false
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Box(modifier = Modifier.height(16.dp))
                            }
                        }
                    }

                    // Floating dark glass top action bar over the hero photo
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HomieIconGlassButton(
                            onClick = onBack,
                            contentDescription = "Quay lại",
                            darkOverlay = true
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HomieIconGlassButton(
                                onClick = onToggleSave,
                                contentDescription = if (item.isSaved) "Bỏ lưu" else "Lưu tin",
                                darkOverlay = true
                            ) {
                                Icon(
                                    imageVector = if (item.isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = null,
                                    tint = if (item.isSaved) MaterialTheme.colorScheme.primary else Color.White
                                )
                            }
                            HomieIconGlassButton(
                                onClick = { onShare(item) },
                                contentDescription = "Chia sẻ",
                                darkOverlay = true
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null
                                )
                            }
                            HomieIconGlassButton(
                                onClick = onReport,
                                contentDescription = "Báo cáo",
                                darkOverlay = true
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Flag,
                                    contentDescription = null
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val activeUrls = item?.listing?.imageUrls.orEmpty()
    if (fullscreenGalleryIndex != null && activeUrls.isNotEmpty()) {
        FullscreenImageDialog(
            imageUrls = activeUrls,
            initialPage = fullscreenGalleryIndex ?: 0,
            onDismiss = { fullscreenGalleryIndex = null }
        )
    }
}

@Composable
private fun FloatingBackOnlyBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        HomieIconGlassButton(
            onClick = onBack,
            contentDescription = "Quay lại"
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null
            )
        }
    }
}

@Composable
private fun HeroPhotoPager(
    imageUrls: List<String>,
    roomTypeLabel: String,
    onImageClick: (Int) -> Unit
) {
    val tokens = HomieTheme.tokens

    if (imageUrls.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp)
                .background(tokens.deckBackdropGradient),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apartment,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = Color.White.copy(alpha = 0.8f)
                )
                Text(
                    text = roomTypeLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White.copy(alpha = 0.88f)
                )
            }
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { imageUrls.size })
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .background(tokens.deckBackdropGradient)
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            HomieImage(
                model = imageUrls[page],
                contentDescription = "Ảnh phòng ${page + 1}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onImageClick(page) }
            )
        }

        // Top & bottom subtle vignettes for floating button & pill legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(listOf(Color(0x9906131D), Color.Transparent))
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA06131D)))
                )
        )

        HomieGlassOverlaySheet(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(14.dp),
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = "${pagerState.currentPage + 1}/${imageUrls.size} • Chạm phóng to",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
        }
    }
}

@Composable
private fun FullscreenImageDialog(
    imageUrls: List<String>,
    initialPage: Int,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF061017)
        ) {
            val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { imageUrls.size })
            Box(modifier = Modifier.fillMaxSize()) {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    var scale by remember(page) { mutableFloatStateOf(1f) }
                    HomieImage(
                        model = imageUrls[page],
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(page) {
                                detectTransformGestures { _, _, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(1f, 3f)
                                }
                            }
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale
                            )
                    )
                }
                HomieIconGlassButton(
                    onClick = onDismiss,
                    contentDescription = "Đóng",
                    darkOverlay = true,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(16.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null)
                }
                HomieGlassOverlaySheet(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(20.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${imageUrls.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CompatibilityMiniBreakdown(breakdown: CompatibilityBreakdown) {
    val labels = listOf(
        "sleep" to "Giờ ngủ",
        "cleanliness" to "Sạch sẽ",
        "smoking" to "Hút thuốc",
        "pets" to "Thú cưng"
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEach { (key, title) ->
            val score = breakdown.criteriaScores[key] ?: 0
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = title,
                    modifier = Modifier.width(74.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LinearProgressIndicator(
                    progress = { score / 100f },
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Text(
                    text = "$score%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Preview(name = "ListingDetail Light", showBackground = true)
@Preview(
    name = "ListingDetail Dark",
    showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ListingDetailPreview() {
    val seed = FakeListingsSeed.listings.first()
    val meta = ListingWithMeta(
        listing = seed,
        owner = FakeDataset.userById(seed.ownerId),
        compatibility = CompatibilityBreakdown(
            overallScorePercent = 91,
            criteriaScores = mapOf("sleep" to 95, "cleanliness" to 92, "smoking" to 100, "pets" to 85),
            hardConstraintsPassed = true
        ),
        distanceKm = 0.6,
        estimatedMinutes = 2,
        isSaved = true
    )
    HomieTheme {
        HomieAuroraBackground {
            ListingDetailContent(
                state = ListingDetailUiState(
                    isLoading = false,
                    item = meta,
                    anchorName = "ĐH Khoa học Tự nhiên (Q.5)",
                    estimatedMonthlyPerPersonVnd = 1_700_000L
                ),
                onBack = {},
                onToggleSave = {},
                onShare = {},
                onReport = {},
                onMessageOwner = {},
                onBookAppointment = {},
                onOpenOwnerProfile = {},
                onOpenMap = {},
                onOpenListing = {},
                onRetry = {},
                onMessageShown = {}
            )
        }
    }
}
