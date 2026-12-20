package com.homie.app.feature.identity.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.domain.CompatibilityBreakdown
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.feature.identity.ui.common.IdentityScaffold
import com.homie.app.feature.identity.ui.common.StaticTagPill
import com.homie.app.feature.identity.ui.common.VerificationBadgeChip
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

    val displayName = state.targetUser?.displayName?.ifBlank { "Người dùng Homie" } ?: "Hồ sơ & Tương thích"

    IdentityScaffold(
        title = displayName,
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack
    ) { padding ->
        val err = state.errorMessage
        when {
            state.isLoading -> LoadingState(modifier = Modifier.padding(padding))
            err != null -> ErrorState(message = err, onRetry = onRetry, modifier = Modifier.padding(padding))
            state.targetUser != null && state.breakdown != null -> {
                val user = state.targetUser
                val safeName = user.displayName.ifBlank { "Người dùng Homie" }
                val breakdown = state.breakdown
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (user.avatarUrl.isNotBlank()) {
                                    HomieImage(
                                        model = user.avatarUrl,
                                        contentDescription = safeName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(60.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(60.dp)
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                safeName.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        safeName,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val subline = listOfNotNull(
                                        user.schoolOrCompany.trim().takeIf { it.isNotBlank() },
                                        "Uy tín ${user.trustScore}/5.0"
                                    ).joinToString(" • ")
                                    Text(
                                        subline,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!state.isOwnProfile) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "${breakdown.overallScorePercent}%",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                            VerificationBadgeChip(status = user.verificationStatus)
                            if (user.bio.isNotBlank()) {
                                Text(user.bio, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (user.hobbies.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    user.hobbies.forEach { StaticTagPill(it) }
                                }
                            }
                        }
                    }

                    val myProfile = state.myProfile
                    val targetProfile = state.targetProfile

                    if (state.isOwnProfile) {
                        if (myProfile != null) {
                            OwnLifestyleSummaryCard(profile = myProfile)
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        "Biểu đồ Radar lối sống của bạn",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = { onNavigate(HomieRoutes.MATCH_EXPLORER) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Explore, contentDescription = null)
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Tìm bạn hợp gu")
                            }
                            OutlinedButton(
                                onClick = { onNavigate(HomieRoutes.LIFESTYLE_QUIZ) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null)
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Sửa lối sống")
                            }
                        }
                    } else {
                        if (state.isBlocked) {
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Bạn đã chặn người dùng này. Vào Cài đặt & Quyền riêng tư để bỏ chặn nếu muốn tương tác lại.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }

                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "Phân tích tương thích AI",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(state.explanationText, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        if (myProfile != null && targetProfile != null) {
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        "Biểu đồ Radar lối sống (Bạn vs $safeName)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    CompatibilityRadarChart(
                                        myProfile = myProfile,
                                        targetProfile = targetProfile,
                                        modifier = Modifier.size(268.dp)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                        Text(
                                            "● Bạn",
                                            color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        Text(
                                            "● $safeName",
                                            color = MaterialTheme.colorScheme.tertiary,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }

                        CriteriaBreakdownCard(breakdown = breakdown)

                        if (!state.isBlocked && !state.isMatched) {
                            Button(
                                onClick = onSendMatchRequest,
                                enabled = !state.isMatchRequestSent && !state.isSubmittingAction,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Favorite, contentDescription = null)
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    if (state.isMatchRequestSent) "Đã gửi yêu cầu ghép" else "Gửi yêu cầu ghép"
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = { onNavigate(HomieRoutes.chatWith(user.uid)) },
                                enabled = state.isMatched && !state.isBlocked,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.ChatBubbleOutline, contentDescription = null)
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(if (state.isMatched) "Nhắn tin" else "Ghép đôi để chat")
                            }
                            OutlinedButton(
                                onClick = { onNavigate(HomieRoutes.REVIEWS) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.StarRate, contentDescription = null)
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Đánh giá")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showBlockDialog = true },
                                enabled = !state.isBlocked,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Block, contentDescription = null)
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(if (state.isBlocked) "Đã chặn" else "Chặn")
                            }
                            OutlinedButton(
                                onClick = { showReportDialog = true },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Flag, contentDescription = null)
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Báo cáo")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBlockDialog) {
        var reason by remember { mutableStateOf("Không phù hợp thói quen sinh hoạt") }
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            title = { Text("Chặn người dùng này?") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Lý do chặn") },
                    singleLine = true,
                    isError = reason.isBlank(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = reason.isNotBlank(),
                    onClick = {
                        onBlockUser(reason.trim())
                        showBlockDialog = false
                    }
                ) { Text("Xác nhận chặn") }
            },
            dismissButton = {
                TextButton(onClick = { showBlockDialog = false }) { Text("Hủy") }
            }
        )
    }

    if (showReportDialog) {
        var reason by remember { mutableStateOf("Thông tin không đúng sự thật") }
        var detail by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Báo cáo người dùng") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Lý do") },
                        singleLine = true,
                        isError = reason.isBlank(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = detail,
                        onValueChange = { detail = it },
                        label = { Text("Mô tả thêm") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = reason.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onReportUser(reason.trim(), detail.trim())
                        showReportDialog = false
                    }
                ) { Text("Gửi báo cáo") }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Hủy") }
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
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "Hồ sơ lối sống của bạn",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Ngân sách: ${formatVndMillions(profile.minBudgetVnd)} – ${formatVndMillions(profile.maxBudgetVnd)} / tháng",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Giới tính bạn ở ghép: $genderLabel",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Khu vực ưu tiên: $districtsLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OwnLifestyleMetricsCard(profile: LifestyleProfile) {
    val items = listOf(
        "sleep" to profile.sleepSchedule,
        "cleanliness" to profile.cleanliness,
        "smoking" to profile.smokingTolerance,
        "pets" to profile.petTolerance,
        "cooking" to profile.cookingFrequency,
        "guests" to profile.guestFrequency,
        "noise" to profile.noiseTolerance
    )
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Các chỉ số lối sống của bạn",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            items.forEach { (key, value) ->
                val pct = (value.coerceIn(0.0, 1.0) * 100).roundToInt()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(criterionLabel(key), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "$pct%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { value.toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CriteriaBreakdownCard(breakdown: CompatibilityBreakdown) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Chi tiết theo từng tiêu chí",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            breakdown.criteriaScores.forEach { (key, score) ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(criterionLabel(key), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "$score%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (score / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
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
    val secondaryColor = MaterialTheme.colorScheme.tertiary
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
        drawPath(pathA, color = primaryColor.copy(alpha = 0.22f))
        drawPath(pathA, color = primaryColor, style = Stroke(width = polyStroke))

        if (valuesB != null) {
            val pathB = buildPolygon(valuesB)
            drawPath(pathB, color = secondaryColor.copy(alpha = 0.20f))
            drawPath(pathB, color = secondaryColor, style = Stroke(width = polyStroke))
        }
    }
}
