package com.homie.app.feature.admin.ui

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.admin.data.DashboardMetrics
import com.homie.app.feature.admin.data.DistrictListingCount
import com.homie.app.feature.admin.data.TimeRangeFilter
import com.homie.app.feature.admin.data.TrendPoint
import com.homie.app.navigation.HomieRoutes

@Composable
fun AdminDashboardScreen(
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    viewModel: AdminDashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AdminDashboardContent(
        state = state,
        onBack = onBack,
        onNavigate = onNavigate,
        onSelectRange = viewModel::selectRange,
        onMessageShown = viewModel::onMessageShown,
        onRetry = viewModel::retry
    )
}

@Composable
internal fun AdminDashboardContent(
    state: AdminDashboardUiState,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    onSelectRange: (TimeRangeFilter) -> Unit,
    onMessageShown: () -> Unit,
    onRetry: () -> Unit
) {
    HomieScaffold(
        title = "Tổng quan quản trị",
        subtitle = "Trung tâm quản trị Homie",
        onBack = onBack,
        userMessage = state.userMessage,
        onMessageShown = onMessageShown
    ) { padding ->
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            state.errorMessage != null -> ErrorState(
                message = state.errorMessage,
                onRetry = onRetry,
                modifier = Modifier.padding(padding)
            )
            else -> {
                val metrics = state.metrics
                val scheme = MaterialTheme.colorScheme
                val tokens = HomieTheme.tokens

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TimeRangeFilter.entries.forEach { range ->
                                HomieFilterChip(
                                    label = range.label,
                                    selected = state.selectedRange == range,
                                    onClick = { onSelectRange(range) }
                                )
                            }
                        }
                    }

                    // 2x2 KPI Glass Tiles (Users, Pending KYC, Listings, Open Reports)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                KpiGlassTile(
                                    title = "Người dùng",
                                    value = metrics.totalUsers.toString(),
                                    subtitle = "+${metrics.newUsers} mới",
                                    icon = Icons.Rounded.People,
                                    iconBg = scheme.primaryContainer,
                                    iconTint = scheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiGlassTile(
                                    title = "KYC chờ duyệt",
                                    value = metrics.pendingKyc.toString(),
                                    subtitle = "${metrics.verificationRatePercent}% đã duyệt",
                                    icon = Icons.Rounded.VerifiedUser,
                                    iconBg = scheme.tertiaryContainer,
                                    iconTint = scheme.onTertiaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                KpiGlassTile(
                                    title = "Tin đăng mới",
                                    value = metrics.newListings.toString(),
                                    subtitle = "${metrics.totalMatches} ghép đôi",
                                    icon = Icons.Rounded.HomeWork,
                                    iconBg = scheme.secondaryContainer,
                                    iconTint = scheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiGlassTile(
                                    title = "Báo cáo mở",
                                    value = metrics.openReports.toString(),
                                    subtitle = if (metrics.openReports > 0) "Cần xử lý" else "Ổn định",
                                    icon = Icons.Rounded.ReportProblem,
                                    iconBg = if (metrics.openReports > 0) scheme.errorContainer else scheme.surfaceVariant,
                                    iconTint = if (metrics.openReports > 0) scheme.onErrorContainer else scheme.onSurfaceVariant,
                                    highlightError = metrics.openReports > 0,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Ocean Glass Quick Navigation Cards to Moderation & Management
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val pendingTotal = metrics.pendingKyc + metrics.openReports
                            QuickAdminNavCard(
                                title = "Kiểm duyệt KYC & Báo cáo",
                                subtitle = "Phê duyệt CCCD/selfie và xử lý tin vi phạm",
                                icon = Icons.Rounded.VerifiedUser,
                                badgeText = if (pendingTotal > 0) "$pendingTotal chờ" else "Sạch",
                                badgeHighlight = pendingTotal > 0,
                                onClick = { onNavigate(HomieRoutes.ADMIN_MODERATION) }
                            )
                            QuickAdminNavCard(
                                title = "Quản trị hệ thống",
                                subtitle = "Người dùng, tin đăng, danh mục & mẫu thoả thuận",
                                icon = Icons.Rounded.ManageAccounts,
                                badgeText = "${metrics.totalUsers} TK",
                                badgeHighlight = false,
                                onClick = { onNavigate(HomieRoutes.ADMIN_MANAGEMENT) }
                            )
                        }
                    }

                    // KYC verification rate glass card
                    item {
                        HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Tỉ lệ xác minh KYC",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${metrics.verificationRatePercent}% (${metrics.verifiedUsers}/${metrics.totalUsers})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                        color = tokens.success,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                AdminGradientProgressBar(
                                    progress = metrics.verificationRatePercent / 100f,
                                    height = 8.dp
                                )
                                Text(
                                    text = "Đang có ${metrics.pendingKyc} hồ sơ KYC chờ duyệt.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Trend Chart Card
                    item {
                        TrendChartCard(points = metrics.activityTrend, rangeLabel = state.selectedRange.label)
                    }

                    // Top Districts Card
                    item {
                        HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Khu vực có nhiều tin đăng nhất",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (metrics.topDistricts.isEmpty()) {
                                    Text(
                                        text = "Chưa có dữ liệu tin đăng.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant
                                    )
                                } else {
                                    val maxCount = metrics.topDistricts.maxOf { it.count }.coerceAtLeast(1)
                                    metrics.topDistricts.forEach { d ->
                                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(d.district, style = MaterialTheme.typography.bodyMedium)
                                                Text(
                                                    text = "${d.count} tin",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = scheme.primary
                                                )
                                            }
                                            AdminGradientProgressBar(
                                                progress = d.count.toFloat() / maxCount.toFloat(),
                                                height = 6.dp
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
}

@Composable
private fun KpiGlassTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    highlightError: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = HomieTheme.tokens

    HomieGlassCard(
        modifier = modifier,
        elevated = true,
        shape = RoundedCornerShape(22.dp),
        containerColor = if (highlightError) {
            scheme.errorContainer.copy(alpha = if (tokens.isDark) 0.45f else 0.55f)
        } else {
            tokens.glassSurfaceElevated
        },
        borderColor = if (highlightError) scheme.error.copy(alpha = 0.45f) else tokens.glassBorder,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = iconTint)
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (highlightError) scheme.error else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.ExtraBold,
                    color = if (highlightError) scheme.error else scheme.onSurface
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickAdminNavCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeText: String,
    badgeHighlight: Boolean,
    onClick: () -> Unit
) {
    val tokens = HomieTheme.tokens
    val scheme = MaterialTheme.colorScheme
    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        elevated = true,
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tokens.accentGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HomieStatusPill(
                text = badgeText,
                containerColor = if (badgeHighlight) scheme.errorContainer else scheme.primaryContainer,
                contentColor = if (badgeHighlight) scheme.onErrorContainer else scheme.onPrimaryContainer
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TrendChartCard(
    points: List<TrendPoint>,
    rangeLabel: String
) {
    val tokens = HomieTheme.tokens
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)

    HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Xu hướng hoạt động",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                HomieStatusPill(
                    text = rangeLabel,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            if (points.isEmpty()) {
                Text(
                    text = "Chưa có dữ liệu hoạt động.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val maxVal = points.maxOf { it.count }.coerceAtLeast(1)
                Row(modifier = Modifier.fillMaxWidth()) {
                    points.forEach { pt ->
                        Text(
                            text = pt.count.toString(),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(108.dp)
                ) {
                    val slotWidth = size.width / points.size
                    val barWidth = (slotWidth * 0.44f).coerceAtMost(36.dp.toPx())
                    val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    val barBrush = Brush.verticalGradient(listOf(tokens.accentStart, tokens.accentEnd))
                    points.forEachIndexed { idx, pt ->
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(left, 0f),
                            size = Size(barWidth, size.height),
                            cornerRadius = corner
                        )
                        if (pt.count > 0) {
                            val ratio = pt.count.toFloat() / maxVal.toFloat()
                            val h = (size.height * ratio).coerceAtLeast(4.dp.toPx())
                            drawRoundRect(
                                brush = barBrush,
                                topLeft = Offset(left, size.height - h),
                                size = Size(barWidth, h),
                                cornerRadius = corner
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    points.forEach { pt ->
                        Text(
                            text = pt.label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "Admin Dashboard Light", showBackground = true)
@Preview(name = "Admin Dashboard Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AdminDashboardPreview() {
    HomieTheme {
        HomieAuroraBackground {
            AdminDashboardContent(
                state = AdminDashboardUiState(
                    isLoading = false,
                    metrics = DashboardMetrics(
                        newUsers = 5,
                        newListings = 4,
                        totalMatches = 7,
                        openReports = 2,
                        pendingKyc = 2,
                        verifiedUsers = 3,
                        totalUsers = 8,
                        activityTrend = listOf(TrendPoint("T2", 3), TrendPoint("T3", 6), TrendPoint("T4", 4)),
                        topDistricts = listOf(DistrictListingCount("Quận 5", 2), DistrictListingCount("Quận 10", 1))
                    )
                ),
                onBack = {},
                onNavigate = {},
                onSelectRange = {},
                onMessageShown = {},
                onRetry = {}
            )
        }
    }
}
