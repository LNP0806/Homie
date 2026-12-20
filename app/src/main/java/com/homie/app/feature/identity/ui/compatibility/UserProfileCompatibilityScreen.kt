package com.homie.app.feature.identity.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.StarRate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.domain.CompatibilityBreakdown
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAvatar
import com.homie.app.core.ui.designsystem.HomieDestructiveButton
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.designsystem.HomieVerificationBadge
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.identity.ui.common.formatVndMillions
import com.homie.app.feature.identity.ui.compatibility.UserProfileCompatibilityUiState
import com.homie.app.feature.identity.ui.compatibility.UserProfileCompatibilityViewModel
import com.homie.app.feature.identity.ui.compatibility.criterionLabel
import com.homie.app.navigation.HomieRoutes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val radarAxisLabels = listOf(
    "Giờ ngủ",
    "Sạch sẽ",
    "Thuốc lá",
    "Thú cưng",
    "Nấu ăn",
    "Khách",
    "Độ ồn"
)

@Composable
fun UserProfileCompatibilityScreen(
    userId: String,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val viewModel: UserProfileCompatibilityViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(userId) {
        viewModel.load(userId)
    }

    UserProfileCompatibilityContent(
        state = state,
        onBack = onBack,
        onRetry = { viewModel.load(userId) },
        onSendMatchRequest = viewModel::sendMatchRequest,
        onBlockUser = viewModel::blockTargetUser,
        onReportUser = viewModel::reportTargetUser,
        onMessageShown = viewModel::onMessageShown,
        onNavigate = onNavigate
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UserProfileCompatibilityContent(
    state: UserProfileCompatibilityUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSendMatchRequest: () -> Unit,
    onBlockUser: (String) -> Unit,
    onReportUser: (String, String) -> Unit,
    onMessageShown: () -> Unit,
    onNavigate: (String) -> Unit
) {
    var showBlockDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    val tokens = HomieTheme.tokens
    val loadedUser = if (!state.isLoading && state.errorMessage == null && state.breakdown != null) {
        state.targetUser
    } else {
        null
    }
    val displayName = state.targetUser?.displayName?.ifBlank { "Người dùng Homie" } ?: "Hồ sơ & Tương thích"

    HomieScaffold(
        title = displayName,
        subtitle = when {
            state.isOwnProfile && state.targetUser != null -> "Hồ sơ lối sống của bạn"
            !state.isOwnProfile && state.breakdown != null -> "${state.breakdown.overallScorePercent}% độ hợp lối sống"
            else -> null
        },
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        bottomBar = {
            if (loadedUser != null) {
                Surface(
                    color = tokens.glassSurfaceElevated,
                    border = BorderStroke(1.dp, tokens.glassBorder),
                    shape = RoundedCornerShape(
                        topStart = tokens.sheetCornerRadius,
                        topEnd = tokens.sheetCornerRadius
                    ),
                    shadowElevation = if (tokens.isDark) 0.dp else 10.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.isOwnProfile) {
                            HomieGradientButton(
                                text = "Tìm bạn hợp gu",
                                onClick = { onNavigate(HomieRoutes.MATCH_EXPLORER) },
                                modifier = Modifier.weight(1f),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Explore,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                            HomieGlassButton(
                                text = "Sửa lối sống",
                                onClick = { onNavigate(HomieRoutes.LIFESTYLE_QUIZ) },
                                modifier = Modifier.weight(1f),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                        } else {
                            HomieGradientButton(
                                text = if (state.isMatched) "Nhắn tin" else "Ghép đôi để chat",
                                onClick = { onNavigate(HomieRoutes.chatWith(loadedUser.uid)) },
                                enabled = state.isMatched && !state.isBlocked,
                                modifier = Modifier.weight(1f),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.ChatBubbleOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                            Surface(
                                onClick = { showBlockDialog = true },
                                enabled = !state.isBlocked,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = tokens.glassSurface.copy(alpha = if (state.isBlocked) 0.5f else 1f),
                                border = BorderStroke(1.dp, tokens.glassBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = if (state.isBlocked) "Đã chặn" else "Chặn",
                                        tint = if (state.isBlocked) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = if (state.isBlocked) "Đã chặn" else "Chặn",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (state.isBlocked) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                onClick = { showReportDialog = true },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Flag,
                                        contentDescription = "Báo cáo",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = "Báo cáo",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        val err = state.errorMessage
        when {
            state.isLoading -> LoadingState(modifier = Modifier.padding(padding))
            err != null -> ErrorState(message = err, onRetry = onRetry, modifier = Modifier.padding(padding))
            state.targetUser != null && state.breakdown != null -> {
                val user = state.targetUser
                val safeName = user.displayName.ifBlank { "Người dùng Homie" }
                val subline = listOfNotNull(
                    user.schoolOrCompany.trim().takeIf { it.isNotBlank() },
                    "Uy tín ${user.trustScore}/5.0"
                ).joinToString(" • ")
                val breakdown = state.breakdown
                val isVerified = user.verificationStatus == VerificationStatus.VERIFIED

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Hero Identity Header Card
                    HomieGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        elevated = true,
                        shape = RoundedCornerShape(tokens.heroCornerRadius),
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                HomieAvatar(
                                    name = safeName,
                                    photoUrl = user.avatarUrl.ifBlank { null },
                                    size = 68.dp,
                                    showGradientRing = true,
                                    isVerified = isVerified
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = safeName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = subline,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    HomieVerificationBadge(status = user.verificationStatus)
                                }
                            }
                            if (user.bio.isNotBlank()) {
                                Text(
                                    text = user.bio,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (user.hobbies.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    user.hobbies.forEach { hobby ->
                                        HomieGlassPill {
                                            Text(
                                                text = hobby,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val myProfile = state.myProfile
                    val targetProfile = state.targetProfile

                    if (state.isOwnProfile) {
                        if (myProfile != null) {
                            OwnLifestyleSummaryCard(profile = myProfile)
                            HomieGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(18.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Biểu đồ Radar lối sống của bạn",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    CompatibilityRadarChart(
                                        myProfile = myProfile,
                                        targetProfile = null,
                                        modifier = Modifier.size(268.dp)
                                    )
                                }
                            }
                            OwnLifestyleMetricsCard(profile = myProfile)
                        }
                    } else {
                        if (state.isBlocked) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(tokens.cardCornerRadius),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "Bạn đã chặn người dùng này. Vào Cài đặt & Quyền riêng tư để bỏ chặn nếu muốn tương tác lại.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }

                        // Circular Ocean Gradient Match Gauge + AI Explanation Card
                        HomieGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            elevated = true,
                            contentPadding = PaddingValues(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                OceanMatchGauge(
                                    scorePercent = breakdown.overallScorePercent,
                                    modifier = Modifier.size(116.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Phân tích tương thích AI",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = state.explanationText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Quick Connect & Reviews Action Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!state.isBlocked && !state.isMatched) {
                                HomieGradientButton(
                                    text = if (state.isMatchRequestSent) "Đã gửi yêu cầu ghép" else "Gửi yêu cầu ghép",
                                    onClick = onSendMatchRequest,
                                    enabled = !state.isMatchRequestSent && !state.isSubmittingAction,
                                    loading = state.isSubmittingAction,
                                    modifier = Modifier.weight(1.3f),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Favorite,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                )
                            }
                            HomieGlassButton(
                                text = "Đánh giá",
                                onClick = { onNavigate(HomieRoutes.REVIEWS) },
                                modifier = Modifier.weight(1f),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.StarRate,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                        }

                        // 7 Lifestyle Comparison Bars
                        CriteriaBreakdownCard(breakdown = breakdown)

                        // Radar Chart Comparison
                        if (myProfile != null && targetProfile != null) {
                            HomieGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(18.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Biểu đồ Radar lối sống (Bạn vs $safeName)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    CompatibilityRadarChart(
                                        myProfile = myProfile,
                                        targetProfile = targetProfile,
                                        modifier = Modifier.size(268.dp)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        HomieStatusPill(
                                            text = "● Bạn",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        HomieStatusPill(
                                            text = "● $safeName",
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }

    if (showBlockDialog) {
        var reason by remember { mutableStateOf("Không phù hợp thói quen sinh hoạt") }
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            shape = RoundedCornerShape(tokens.sheetCornerRadius),
            containerColor = tokens.glassSurfaceElevated,
            title = {
                Text(
                    text = "Chặn người dùng này?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                HomieGlassTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = "Lý do chặn",
                    isError = reason.isBlank()
                )
            },
            confirmButton = {
                HomieDestructiveButton(
                    text = "Xác nhận chặn",
                    enabled = reason.isNotBlank(),
                    onClick = {
                        onBlockUser(reason.trim())
                        showBlockDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showBlockDialog = false }) {
                    Text("Hủy", style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }

    if (showReportDialog) {
        var reason by remember { mutableStateOf("Thông tin không đúng sự thật") }
        var detail by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            shape = RoundedCornerShape(tokens.sheetCornerRadius),
            containerColor = tokens.glassSurfaceElevated,
            title = {
                Text(
                    text = "Báo cáo người dùng",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomieGlassTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = "Lý do",
                        isError = reason.isBlank()
                    )
                    HomieGlassTextField(
                        value = detail,
                        onValueChange = { detail = it },
                        label = "Mô tả thêm",
                        singleLine = false,
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                HomieDestructiveButton(
                    text = "Gửi báo cáo",
                    enabled = reason.isNotBlank(),
                    onClick = {
                        onReportUser(reason.trim(), detail.trim())
                        showReportDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text("Hủy", style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }
}

@Composable
private fun OwnLifestyleSummaryCard(profile: LifestyleProfile) {
    val genderLabel = when (profile.preferredGender.lowercase()) {
        "male" -> "Nam"
        "female" -> "Nữ"
        else -> "Tất cả"
    }
    val districtsLabel = if (profile.preferredDistricts.isEmpty()) {
        "Chưa chọn khu vực ưu tiên"
    } else {
        profile.preferredDistricts.joinToString(", ")
    }
    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Hồ sơ lối sống của bạn",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Ngân sách: ${formatVndMillions(profile.minBudgetVnd)} – ${formatVndMillions(profile.maxBudgetVnd)} / tháng",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Giới tính bạn ở ghép: $genderLabel",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Khu vực ưu tiên: $districtsLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OwnLifestyleMetricsCard(profile: LifestyleProfile) {
    val tokens = HomieTheme.tokens
    val items = listOf(
        "sleep" to profile.sleepSchedule,
        "cleanliness" to profile.cleanliness,
        "smoking" to profile.smokingTolerance,
        "pets" to profile.petTolerance,
        "cooking" to profile.cookingFrequency,
        "guests" to profile.guestFrequency,
        "noise" to profile.noiseTolerance
    )
    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Các chỉ số lối sống của bạn",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            items.forEach { (key, value) ->
                val clamped = value.coerceIn(0.0, 1.0)
                val pct = (clamped * 100).roundToInt()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = criterionLabel(key),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(clamped.toFloat())
                                .clip(CircleShape)
                                .background(tokens.accentGradient)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OceanMatchGauge(
    scorePercent: Int,
    modifier: Modifier = Modifier
) {
    val tokens = HomieTheme.tokens
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val animatedSweep by animateFloatAsState(
        targetValue = (scorePercent.coerceIn(0, 100) / 100f) * 360f,
        animationSpec = tween(durationMillis = 650),
        label = "matchGaugeSweep"
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 11.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Background track ring
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Ocean Breeze gradient active arc
            drawArc(
                brush = Brush.linearGradient(
                    colors = listOf(tokens.accentStart, tokens.accentEnd),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                ),
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$scorePercent%",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "hợp",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CriteriaBreakdownCard(breakdown: CompatibilityBreakdown) {
    val tokens = HomieTheme.tokens
    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Chi tiết 7 tiêu chí lối sống",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                HomieStatusPill(
                    text = "${breakdown.criteriaScores.size} tiêu chí",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            breakdown.criteriaScores.forEach { (key, score) ->
                val ratio = (score / 100f).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = criterionLabel(key),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$score%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(ratio)
                                .clip(CircleShape)
                                .background(tokens.accentGradient)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompatibilityRadarChart(
    myProfile: LifestyleProfile,
    targetProfile: LifestyleProfile?,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val textMeasurer = rememberTextMeasurer()

    val valuesA = listOf(
        myProfile.sleepSchedule,
        myProfile.cleanliness,
        myProfile.smokingTolerance,
        myProfile.petTolerance,
        myProfile.cookingFrequency,
        myProfile.guestFrequency,
        myProfile.noiseTolerance
    )
    val valuesB = targetProfile?.let {
        listOf(
            it.sleepSchedule,
            it.cleanliness,
            it.smokingTolerance,
            it.petTolerance,
            it.cookingFrequency,
            it.guestFrequency,
            it.noiseTolerance
        )
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.31f
        val labelRadius = radius + 24.dp.toPx()
        val count = valuesA.size
        val gridStroke = 1.dp.toPx()
        val polyStroke = 2.dp.toPx()

        // Grid rings
        listOf(0.33f, 0.66f, 1f).forEach { factor ->
            val ringPath = Path()
            for (i in 0 until count) {
                val angle = -PI / 2 + i * (2 * PI / count)
                val x = center.x + (radius * factor * cos(angle)).toFloat()
                val y = center.y + (radius * factor * sin(angle)).toFloat()
                if (i == 0) ringPath.moveTo(x, y) else ringPath.lineTo(x, y)
            }
            ringPath.close()
            drawPath(ringPath, color = gridColor, style = Stroke(width = gridStroke))
        }

        // Axes & labels
        for (i in 0 until count) {
            val angle = -PI / 2 + i * (2 * PI / count)
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            val x = center.x + radius * cosA
            val y = center.y + radius * sinA
            drawLine(gridColor, center, Offset(x, y), strokeWidth = gridStroke)

            val label = radarAxisLabels[i]
            val measured = textMeasurer.measure(label, style = labelStyle)
            val lx = (center.x + labelRadius * cosA - measured.size.width / 2f)
                .coerceIn(0f, (size.width - measured.size.width).coerceAtLeast(0f))
            val ly = (center.y + labelRadius * sinA - measured.size.height / 2f)
                .coerceIn(0f, (size.height - measured.size.height).coerceAtLeast(0f))
            drawText(measured, topLeft = Offset(lx, ly))
        }

        fun buildPolygon(values: List<Double>): Path {
            val path = Path()
            values.forEachIndexed { i, v ->
                val safeV = if (v.isFinite()) v else 0.5
                val ratio = safeV.toFloat().coerceIn(0.1f, 1f)
                val angle = -PI / 2 + i * (2 * PI / count)
                val x = center.x + (radius * ratio * cos(angle)).toFloat()
                val y = center.y + (radius * ratio * sin(angle)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            return path
        }

        val pathA = buildPolygon(valuesA)
        drawPath(pathA, color = primaryColor.copy(alpha = 0.24f))
        drawPath(pathA, color = primaryColor, style = Stroke(width = polyStroke))

        if (valuesB != null) {
            val pathB = buildPolygon(valuesB)
            drawPath(pathB, color = secondaryColor.copy(alpha = 0.22f))
            drawPath(pathB, color = secondaryColor, style = Stroke(width = polyStroke))
        }
    }
}
