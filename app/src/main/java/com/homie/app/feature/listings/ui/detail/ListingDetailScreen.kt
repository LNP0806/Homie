package com.homie.app.feature.listings.ui

import android.content.Intent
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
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
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.listings.data.fake.FakeListingsSeed
import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingWithMeta
import com.homie.app.feature.listings.ui.common.CompatibilityPill
import com.homie.app.feature.listings.ui.common.ListingCard
import com.homie.app.feature.listings.ui.common.ListingFormatters
import com.homie.app.feature.listings.ui.common.ListingTypeBadge
import com.homie.app.feature.listings.ui.common.ListingsScaffold
import com.homie.app.feature.listings.ui.common.ScamWarningBanner
import com.homie.app.feature.listings.ui.common.VerifiedInlineBadge
import com.homie.app.feature.matching.autopilot.ListingSaveHandler
import com.homie.app.feature.matching.autopilot.LocalAutopilotCommandBus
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
    val bus = LocalAutopilotCommandBus.current
    val savedNow by rememberUpdatedState(state.item?.isSaved == true)
    val readyNow by rememberUpdatedState(state.item != null)
    // While composed, the chat autopilot may save or unsave this listing through the same toggle the bookmark uses.
    DisposableEffect(bus, viewModel) {
        val owner = Any()
        bus?.registerScreen(
            owner,
            HomieRoutes.LISTING_DETAIL,
            ListingSaveHandler(ready = { readyNow }, isSaved = { savedNow }, toggle = viewModel::toggleSave)
        )
        onDispose { bus?.unregisterScreen(owner) }
    }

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

    ListingsScaffold(
        title = "Chi tiết tin đăng",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            if (item != null) {
                IconButton(onClick = onToggleSave) {
                    Icon(
                        imageVector = if (item.isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Lưu tin"
                    )
                }
                IconButton(onClick = { onShare(item) }) {
                    Icon(Icons.Default.Share, contentDescription = "Chia sẻ")
                }
                IconButton(onClick = onReport) {
                    Icon(Icons.Default.Flag, contentDescription = "Báo cáo")
                }
            }
        },
        bottomBar = {
            if (item != null && item.listing.ownerId != state.currentUserId) {
                Surface(tonalElevation = 4.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onBookAppointment,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hẹn xem", maxLines = 1)
                        }
                        Button(
                            onClick = { onMessageOwner(item.listing.ownerId) },
                            enabled = item.listing.ownerId.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ChatBubbleOutline, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nhắn tin", maxLines = 1)
                        }
                    }
                }
            }
        }
    ) { padding ->
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            state.errorMessage != null -> ErrorState(
                message = state.errorMessage,
                onRetry = onRetry,
                modifier = Modifier.padding(padding)
            )
            item != null -> {
                val listing = item.listing
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    GalleryHeader(
                        imageUrls = listing.imageUrls,
                        roomTypeLabel = ListingCatalog.roomTypeLabel(listing.roomType),
                        onImageClick = { index -> fullscreenGalleryIndex = index }
                    )

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (listing.aiScamFlagged) {
                            ScamWarningBanner(reason = listing.aiScamReason)
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ListingTypeBadge(type = listing.type)
                            if (item.compatibility != null) {
                                CompatibilityPill(percent = item.compatibilityPercent)
                            }
                            Text(
                                text = "• ${listing.viewCount} lượt xem • ${listing.saveCount} lượt lưu",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = listing.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = ListingFormatters.formatVndPerMonth(listing.pricePerMonthVnd),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        // Estimated cost per person card
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Chi phí ước tính & Thông số phòng",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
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
                                    "Số người hiện tại",
                                    "${listing.currentOccupants}/${listing.maxOccupants} • Ưu tiên ${ListingFormatters.formatGenderPreference(listing.preferredGender)} (${listing.minAge}–${listing.maxAge} tuổi)"
                                )
                            }
                        }

                        if (listing.description.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Mô tả chi tiết",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = listing.description,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        if (listing.amenities.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Tiện ích có sẵn",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listing.amenities.forEach { amenity ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = amenity,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Location & commute distance
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Vị trí & Di chuyển",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    TextButton(onClick = onOpenMap) {
                                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Mở bản đồ")
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${listing.address}, ${listing.district}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                val commute = ListingFormatters.formatDistanceAndTime(
                                    item.distanceKm,
                                    item.estimatedMinutes
                                )
                                if (commute != null) {
                                    Text(
                                        text = "Cách ${state.anchorName}: $commute",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        // Owner & Compatibility card
                        if (item.owner != null) {
                            Card(
                                onClick = { onOpenOwnerProfile(item.owner.uid) },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (item.owner.avatarUrl.isNotBlank()) {
                                                HomieImage(
                                                    model = item.owner.avatarUrl,
                                                    contentDescription = item.owner.displayName,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(CircleShape)
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = item.owner.displayName.firstOrNull()?.uppercase() ?: "?",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                            }
                                            Column {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = item.owner.displayName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    if (item.owner.verificationStatus == VerificationStatus.VERIFIED) {
                                                        VerifiedInlineBadge()
                                                    }
                                                }
                                                Text(
                                                    text = item.owner.schoolOrCompany,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (item.compatibility != null) {
                                            CompatibilityPill(percent = item.compatibilityPercent)
                                        }
                                    }

                                    item.compatibility?.let { breakdown ->
                                        HorizontalDivider()
                                        CompatibilityMiniBreakdown(breakdown = breakdown)
                                    }
                                    Text(
                                        text = "Chạm để xem hồ sơ & biểu đồ tương thích đầy đủ →",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        if (state.similarListings.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Tin tương tự gần đây",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = PaddingValues(bottom = 16.dp)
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
private fun GalleryHeader(
    imageUrls: List<String>,
    roomTypeLabel: String,
    onImageClick: (Int) -> Unit
) {
    if (imageUrls.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Apartment,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(roomTypeLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { imageUrls.size })
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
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
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
        ) {
            Text(
                text = "${pagerState.currentPage + 1}/${imageUrls.size} • Chạm để phóng to",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall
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
            color = Color.Black
        ) {
            val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { imageUrls.size })
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
            ) {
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
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Đóng", tint = Color.White)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(20.dp)
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${imageUrls.size}",
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.titleSmall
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
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEach { (key, title) ->
            val score = breakdown.criteriaScores[key] ?: 0
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    modifier = Modifier.width(74.dp),
                    style = MaterialTheme.typography.labelSmall
                )
                LinearProgressIndicator(
                    progress = { score / 100f },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
                Text(
                    text = "$score%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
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
        Surface {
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
