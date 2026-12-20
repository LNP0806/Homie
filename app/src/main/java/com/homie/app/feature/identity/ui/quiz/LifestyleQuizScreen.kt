package com.homie.app.feature.identity.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.identity.ui.common.formatVndMillions
import com.homie.app.feature.identity.ui.quiz.LifestyleQuizUiState
import com.homie.app.feature.identity.ui.quiz.LifestyleQuizViewModel
import kotlin.math.roundToInt

private val hcmcDistricts = listOf(
    "Quận 1", "Quận 3", "Quận 5", "Quận 7", "Quận 10",
    "Bình Thạnh", "Phú Nhuận", "Tân Bình", "Gò Vấp", "Thủ Đức"
)

@Composable
fun LifestyleQuizScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val viewModel: LifestyleQuizViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifestyleQuizContent(
        state = state,
        onBack = onBack,
        onNext = viewModel::nextStep,
        onPrev = viewModel::previousStep,
        onUpdate = viewModel::updateProfile,
        onToggleDistrict = viewModel::toggleDistrict,
        onSave = {
            viewModel.save { onBack() }
        },
        onMessageShown = viewModel::onMessageShown
    )
}

@Composable
internal fun LifestyleQuizContent(
    state: LifestyleQuizUiState,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onUpdate: ((LifestyleProfile) -> LifestyleProfile) -> Unit,
    onToggleDistrict: (String) -> Unit,
    onSave: () -> Unit,
    onMessageShown: () -> Unit
) {
    val tokens = HomieTheme.tokens
    val scrollState = rememberScrollState()
    LaunchedEffect(state.currentStep) {
        scrollState.scrollTo(0)
    }
    val progress by animateFloatAsState(
        targetValue = ((state.currentStep + 1) / state.totalSteps.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 300),
        label = "quizProgress"
    )

    HomieScaffold(
        title = "Bộ câu hỏi lối sống",
        subtitle = "Bước ${state.currentStep + 1} / ${state.totalSteps}",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            HomieGlassPill(
                onClick = onBack,
                elevated = true,
                modifier = Modifier.padding(end = 12.dp)
            ) {
                Text(
                    text = "Bỏ qua",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        },
        bottomBar = {
            if (!state.isLoading) {
                Surface(
                    color = tokens.glassSurfaceElevated,
                    border = BorderStroke(1.dp, tokens.glassBorder),
                    shape = RoundedCornerShape(topStart = tokens.sheetCornerRadius, topEnd = tokens.sheetCornerRadius),
                    shadowElevation = if (tokens.isDark) 0.dp else 10.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (state.currentStep > 0) {
                            HomieGlassButton(
                                text = "Quay lại",
                                onClick = onPrev,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (state.currentStep < state.totalSteps - 1) {
                            HomieGradientButton(
                                text = "Tiếp theo",
                                onClick = onNext,
                                modifier = Modifier.weight(if (state.currentStep > 0) 1.3f else 1f)
                            )
                        } else {
                            HomieGradientButton(
                                text = if (state.isSaving) "Đang lưu..." else "Lưu hồ sơ lối sống",
                                onClick = onSave,
                                enabled = !state.isSaving,
                                loading = state.isSaving,
                                modifier = Modifier.weight(if (state.currentStep > 0) 1.4f else 1f)
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (state.isLoading) {
            LoadingState(modifier = Modifier.padding(padding))
            return@HomieScaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Gradient Progress Header Card
            HomieGlassCard(
                modifier = Modifier.fillMaxWidth(),
                elevated = true,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (state.currentStep) {
                            0 -> "Thói quen sinh hoạt"
                            1 -> "Không gian chung"
                            2 -> "Trọng số ưu tiên"
                            else -> "Tiêu chí bắt buộc"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HomieStatusPill(
                        text = "${(progress * 100).roundToInt()}%",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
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
                            .fillMaxWidth(progress)
                            .clip(CircleShape)
                            .background(tokens.accentGradient)
                    )
                }
            }

            when (state.currentStep) {
                0 -> StepHabitsPartOne(state.profile, onUpdate)
                1 -> StepHabitsPartTwo(state.profile, onUpdate)
                2 -> StepWeights(state.profile, onUpdate)
                else -> StepHardConstraints(state.profile, onUpdate, onToggleDistrict)
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StepHabitsPartOne(
    profile: LifestyleProfile,
    onUpdate: ((LifestyleProfile) -> LifestyleProfile) -> Unit
) {
    Text(
        text = "Thói quen sinh hoạt hằng ngày",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground
    )
    CriterionSliderCard(
        title = "Giờ giấc ngủ",
        leftLabel = "Ngủ sớm",
        rightLabel = "Cú đêm",
        value = profile.sleepSchedule,
        onValueChange = { v -> onUpdate { it.copy(sleepSchedule = v) } }
    )
    CriterionSliderCard(
        title = "Mức độ sạch sẽ",
        leftLabel = "Thoải mái",
        rightLabel = "Rất ngăn nắp",
        value = profile.cleanliness,
        onValueChange = { v -> onUpdate { it.copy(cleanliness = v) } }
    )
    CriterionSliderCard(
        title = "Tần suất nấu ăn",
        leftLabel = "Ít nấu",
        rightLabel = "Nấu mỗi ngày",
        value = profile.cookingFrequency,
        onValueChange = { v -> onUpdate { it.copy(cookingFrequency = v) } }
    )
}

@Composable
private fun StepHabitsPartTwo(
    profile: LifestyleProfile,
    onUpdate: ((LifestyleProfile) -> LifestyleProfile) -> Unit
) {
    Text(
        text = "Không gian chung & thói quen khác",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground
    )
    CriterionSliderCard(
        title = "Hút thuốc",
        leftLabel = "Không hút",
        rightLabel = "Thoải mái",
        value = profile.smokingTolerance,
        onValueChange = { v -> onUpdate { it.copy(smokingTolerance = v) } }
    )
    CriterionSliderCard(
        title = "Thú cưng",
        leftLabel = "Không nuôi",
        rightLabel = "Rất thích",
        value = profile.petTolerance,
        onValueChange = { v -> onUpdate { it.copy(petTolerance = v) } }
    )
    CriterionSliderCard(
        title = "Bạn bè ghé chơi",
        leftLabel = "Hiếm khi",
        rightLabel = "Thường xuyên",
        value = profile.guestFrequency,
        onValueChange = { v -> onUpdate { it.copy(guestFrequency = v) } }
    )
    CriterionSliderCard(
        title = "Độ ồn mong muốn",
        leftLabel = "Yên tĩnh",
        rightLabel = "Sôi nổi",
        value = profile.noiseTolerance,
        onValueChange = { v -> onUpdate { it.copy(noiseTolerance = v) } }
    )
}

@Composable
private fun StepWeights(
    profile: LifestyleProfile,
    onUpdate: ((LifestyleProfile) -> LifestyleProfile) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Mức độ quan trọng của từng tiêu chí",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Trọng số càng cao thì tiêu chí đó ảnh hưởng càng lớn đến điểm % tương thích.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    CriterionSliderCard("Ưu tiên Giờ giấc ngủ", "Ít quan trọng", "Rất quan trọng", profile.weightSleep) { v ->
        onUpdate { it.copy(weightSleep = v) }
    }
    CriterionSliderCard("Ưu tiên Sạch sẽ", "Ít quan trọng", "Rất quan trọng", profile.weightCleanliness) { v ->
        onUpdate { it.copy(weightCleanliness = v) }
    }
    CriterionSliderCard("Ưu tiên Hút thuốc", "Ít quan trọng", "Rất quan trọng", profile.weightSmoking) { v ->
        onUpdate { it.copy(weightSmoking = v) }
    }
    CriterionSliderCard("Ưu tiên Thú cưng", "Ít quan trọng", "Rất quan trọng", profile.weightPets) { v ->
        onUpdate { it.copy(weightPets = v) }
    }
    CriterionSliderCard("Ưu tiên Nấu ăn", "Ít quan trọng", "Rất quan trọng", profile.weightCooking) { v ->
        onUpdate { it.copy(weightCooking = v) }
    }
    CriterionSliderCard("Ưu tiên Khách ghé chơi", "Ít quan trọng", "Rất quan trọng", profile.weightGuests) { v ->
        onUpdate { it.copy(weightGuests = v) }
    }
    CriterionSliderCard("Ưu tiên Độ ồn", "Ít quan trọng", "Rất quan trọng", profile.weightNoise) { v ->
        onUpdate { it.copy(weightNoise = v) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepHardConstraints(
    profile: LifestyleProfile,
    onUpdate: ((LifestyleProfile) -> LifestyleProfile) -> Unit,
    onToggleDistrict: (String) -> Unit
) {
    Text(
        text = "Tiêu chí bắt buộc (Hard Constraints)",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground
    )

    HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Giới tính bạn ở ghép mong muốn",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("any" to "Tất cả", "female" to "Nữ", "male" to "Nam").forEach { (key, label) ->
                    HomieFilterChip(
                        label = label,
                        selected = profile.preferredGender == key,
                        onClick = { onUpdate { it.copy(preferredGender = key) } }
                    )
                }
            }
        }
    }

    HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ngân sách / tháng",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                HomieStatusPill(
                    text = "${formatVndMillions(profile.minBudgetVnd)} – ${formatVndMillions(profile.maxBudgetVnd)}",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            val minStep = (profile.minBudgetVnd / 500_000L).toFloat().coerceIn(2f, 20f)
            val maxStep = (profile.maxBudgetVnd / 500_000L).toFloat().coerceIn(minStep, 20f)
            RangeSlider(
                value = minStep..maxStep,
                onValueChange = { range ->
                    val minVnd = range.start.roundToInt() * 500_000L
                    val maxVnd = (range.endInclusive.roundToInt() * 500_000L).coerceAtLeast(minVnd)
                    onUpdate { it.copy(minBudgetVnd = minVnd, maxBudgetVnd = maxVnd) }
                },
                valueRange = 2f..20f,
                steps = 17,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("1tr", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("10tr", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Khu vực ưu tiên",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (profile.preferredDistricts.isNotEmpty()) {
                    HomieStatusPill(
                        text = "${profile.preferredDistricts.size} quận",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                hcmcDistricts.forEach { district ->
                    HomieFilterChip(
                        label = district,
                        selected = district in profile.preferredDistricts,
                        onClick = { onToggleDistrict(district) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CriterionSliderCard(
    title: String,
    leftLabel: String,
    rightLabel: String,
    value: Double,
    onValueChange: (Double) -> Unit
) {
    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                HomieStatusPill(
                    text = "${(value * 100).roundToInt()}%",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Slider(
                value = value.toFloat().coerceIn(0f, 1f),
                onValueChange = { onValueChange(it.toDouble()) },
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = leftLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = rightLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
