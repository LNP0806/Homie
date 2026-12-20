package com.homie.app.feature.admin.ui

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
    AdminScaffold(
        title = "Tổng quan quản trị",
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
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TimeRangeFilter.entries.forEach { range ->
                                FilterChip(
                                    selected = state.selectedRange == range,
                                    onClick = { onSelectRange(range) },
                                    label = { Text(range.label) }
                                )
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                KpiCard(
                                    title = "Người dùng mới",
                                    value = metrics.newUsers.toString(),
                                    icon = Icons.Default.People,
                                    iconBg = scheme.primaryContainer,
                                    iconTint = scheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiCard(
                                    title = "Tin đăng mới",
                                    value = metrics.newListings.toString(),
                                    icon = Icons.Default.HomeWork,
                                    iconBg = scheme.secondaryContainer,
                                    iconTint = scheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                KpiCard(
                                    title = "Lượt ghép đôi",
                                    value = metrics.totalMatches.toString(),
                                    icon = Icons.Default.Favorite,
                                    iconBg = scheme.tertiaryContainer,
                                    iconTint = scheme.onTertiaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiCard(
                                    title = "Báo cáo chờ xử lý",
                                    value = metrics.openReports.toString(),
                                    icon = Icons.Default.ReportProblem,
                                    iconBg = if (metrics.openReports > 0) scheme.errorContainer else scheme.surfaceVariant,
                                    iconTint = if (metrics.openReports > 0) scheme.onErrorContainer else scheme.onSurfaceVariant,
                                    highlightError = metrics.openReports > 0,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onNavigate(HomieRoutes.ADMIN_MODERATION) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Kiểm duyệt (${metrics.pendingKyc + metrics.openReports})",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { onNavigate(HomieRoutes.ADMIN_MANAGEMENT) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Quản trị",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    item {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = AdminCardShape,
                            colors = CardDefaults.outlinedCardColors(containerColor = scheme.surface),
                            border = BorderStroke(1.dp, scheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Tỉ lệ xác minh KYC",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${metrics.verificationRatePercent}% (${metrics.verifiedUsers}/${metrics.totalUsers})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = scheme.secondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { metrics.verificationRatePercent / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                )
                                Text(
                                    text = "Đang có ${metrics.pendingKyc} hồ sơ KYC chờ duyệt.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    item {
                        TrendChartCard(points = metrics.activityTrend, rangeLabel = state.selectedRange.label)
                    }

                    item {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = AdminCardShape,
                            colors = CardDefaults.outlinedCardColors(containerColor = scheme.surface),
                            border = BorderStroke(1.dp, scheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Khu vực có nhiều tin đăng nhất",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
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
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(d.district, style = MaterialTheme.typography.bodyMedium)
                                                Text(
                                                    text = "${d.count} tin",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { d.count.toFloat() / maxCount.toFloat() },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(CircleShape)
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
private fun KpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    highlightError: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    OutlinedCard(
        modifier = modifier,
        shape = AdminCardShape,
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (highlightError) scheme.errorContainer.copy(alpha = 0.28f) else scheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (highlightError) scheme.error.copy(alpha = 0.45f) else scheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(iconBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = iconTint)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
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
private fun TrendChartCard(
    points: List<TrendPoint>,
    rangeLabel: String
) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = AdminCardShape,
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Xu hướng hoạt động",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                AdminPill(
                    text = rangeLabel,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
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
                // Numeric value labels above each bar
                Row(modifier = Modifier.fillMaxWidth()) {
                    points.forEach { pt ->
                        Text(
                            text = pt.count.toString(),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                ) {
                    val slotWidth = size.width / points.size
                    val barWidth = (slotWidth * 0.44f).coerceAtMost(36.dp.toPx())
                    val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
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
                                color = barColor,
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
