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
import com.homie.app.feature.identity.ui.compatibility.UserProfileCompatibilityUiState
import com.homie.app.feature.identity.ui.compatibility.UserProfileCompatibilityViewModel
import com.homie.app.feature.identity.ui.compatibility.criterionLabel
import com.homie.app.navigation.HomieRoutes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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

    HomieScaffold(
        title = state.targetUser?.displayName ?: "Hồ sơ & Tương thích",
        subtitle = if (state.breakdown != null) "${state.breakdown.overallScorePercent}% độ hợp lối sống" else null,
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
                        HomieGradientButton(
                            text = "Nhắn tin",
                            onClick = { onNavigate(HomieRoutes.chatWith(loadedUser.uid)) },
                            enabled = !state.isOwnProfile,
                            modifier = Modifier.weight(1f),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                        if (!state.isOwnProfile) {
                            Surface(
                                onClick = { showBlockDialog = true },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = tokens.glassSurface,
                                border = BorderStroke(1.dp, tokens.glassBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = "Chặn",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = "Chặn",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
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
                                    name = user.displayName,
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
                                        text = user.displayName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${user.schoolOrCompany.ifBlank { "Thành viên Homie" }} • Uy tín ${user.trustScore}/5.0",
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
                        if (!state.isOwnProfile) {
                            HomieGradientButton(
                                text = if (state.isMatchRequestSent) "Đã gửi ghép" else "Gửi yêu cầu ghép",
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
                    val myProfile = state.myProfile
                    val targetProfile = state.targetProfile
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
                                    text = "Biểu đồ Radar lối sống",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                CompatibilityRadarChart(
                                    myProfile = myProfile,
                                    targetProfile = targetProfile,
                                    modifier = Modifier.size(216.dp)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    HomieStatusPill(
                                        text = "● Bạn",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    HomieStatusPill(
                                        text = "● ${user.displayName}",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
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
                    label = "Lý do chặn"
                )
            },
            confirmButton = {
                HomieDestructiveButton(
                    text = "Xác nhận chặn",
                    onClick = {
                        onBlockUser(reason)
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
                        label = "Lý do"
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
                    onClick = {
                        onReportUser(reason, detail)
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
    targetProfile: LifestyleProfile,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val valuesA = listOf(
        myProfile.sleepSchedule,
        myProfile.cleanliness,
        myProfile.smokingTolerance,
        myProfile.petTolerance,
        myProfile.cookingFrequency,
        myProfile.guestFrequency,
        myProfile.noiseTolerance
    )
    val valuesB = listOf(
        targetProfile.sleepSchedule,
        targetProfile.cleanliness,
        targetProfile.smokingTolerance,
        targetProfile.petTolerance,
        targetProfile.cookingFrequency,
        targetProfile.guestFrequency,
        targetProfile.noiseTolerance
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.42f
        val count = valuesA.size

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
            drawPath(ringPath, color = gridColor, style = Stroke(width = 1.5f))
        }

        // Axes
        for (i in 0 until count) {
            val angle = -PI / 2 + i * (2 * PI / count)
            val x = center.x + (radius * cos(angle)).toFloat()
            val y = center.y + (radius * sin(angle)).toFloat()
            drawLine(gridColor, center, Offset(x, y), strokeWidth = 1.5f)
        }

        fun buildPolygon(values: List<Double>): Path {
            val path = Path()
            values.forEachIndexed { i, v ->
                val ratio = v.toFloat().coerceIn(0.1f, 1f)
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
        drawPath(pathA, color = primaryColor, style = Stroke(width = 3f))

        val pathB = buildPolygon(valuesB)
        drawPath(pathB, color = secondaryColor.copy(alpha = 0.22f))
        drawPath(pathB, color = secondaryColor, style = Stroke(width = 3f))
    }
}
