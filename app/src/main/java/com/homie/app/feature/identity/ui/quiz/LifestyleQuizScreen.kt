package com.homie.app.feature.identity.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.feature.identity.ui.common.IdentityScaffold
import com.homie.app.feature.identity.ui.common.formatVndMillions
import com.homie.app.feature.identity.ui.quiz.LifestyleQuizUiState
import com.homie.app.feature.identity.ui.quiz.LifestyleQuizViewModel
import com.homie.app.navigation.HomieRoutes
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
    val scrollState = rememberScrollState()
    LaunchedEffect(state.currentStep) {
        scrollState.scrollTo(0)
    }

    IdentityScaffold(
        title = "Bộ câu hỏi lối sống",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        actions = {
            TextButton(onClick = onBack) {
                Text("Bỏ qua")
            }
        }
    ) { padding ->
        if (state.isLoading) {
            LoadingState(modifier = Modifier.padding(padding))
            return@IdentityScaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Bước ${state.currentStep + 1} / ${state.totalSteps}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                LinearProgressIndicator(
                    progress = { (state.currentStep + 1) / state.totalSteps.toFloat() },
                    modifier = Modifier.fillMaxWidth()
                )

                when (state.currentStep) {
                    0 -> StepHabitsPartOne(state.profile, onUpdate)
                    1 -> StepHabitsPartTwo(state.profile, onUpdate)
                    2 -> StepWeights(state.profile, onUpdate)
                    else -> StepHardConstraints(state.profile, onUpdate, onToggleDistrict)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.currentStep > 0) {
                    OutlinedButton(
                        onClick = onPrev,
                        modifier = Modifier.weight(1f)
                    ) { Text("Quay lại") }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                if (state.currentStep < state.totalSteps - 1) {
                    Button(
                        onClick = onNext,
                        modifier = Modifier.weight(1f)
                    ) { Text("Tiếp theo") }
                } else {
                    Button(
                        onClick = onSave,
                        enabled = !state.isSaving,
                        modifier = Modifier.weight(1f)
                    ) { Text(if (state.isSaving) "Đang lưu..." else "Lưu hồ sơ lối sống") }
                }
            }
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
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )
    CriterionSlider(
        title = "Giờ giấc ngủ",
        leftLabel = "Ngủ sớm",
        rightLabel = "Cú đêm",
        value = profile.sleepSchedule,
        onValueChange = { v -> onUpdate { it.copy(sleepSchedule = v) } }
    )
    CriterionSlider(
        title = "Mức độ sạch sẽ",
        leftLabel = "Thoải mái",
        rightLabel = "Rất ngăn nắp",
        value = profile.cleanliness,
        onValueChange = { v -> onUpdate { it.copy(cleanliness = v) } }
    )
    CriterionSlider(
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
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )
    CriterionSlider(
        title = "Hút thuốc",
        leftLabel = "Không hút",
        rightLabel = "Thoải mái",
        value = profile.smokingTolerance,
        onValueChange = { v -> onUpdate { it.copy(smokingTolerance = v) } }
    )
    CriterionSlider(
        title = "Thú cưng",
        leftLabel = "Không nuôi",
        rightLabel = "Rất thích",
        value = profile.petTolerance,
        onValueChange = { v -> onUpdate { it.copy(petTolerance = v) } }
    )
    CriterionSlider(
        title = "Bạn bè ghé chơi",
        leftLabel = "Hiếm khi",
        rightLabel = "Thường xuyên",
        value = profile.guestFrequency,
        onValueChange = { v -> onUpdate { it.copy(guestFrequency = v) } }
    )
    CriterionSlider(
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
    Text(
        text = "Mức độ quan trọng của từng tiêu chí",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )
    Text(
        text = "Trọng số càng cao thì tiêu chí đó ảnh hưởng càng lớn đến điểm % tương thích.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    CriterionSlider("Ưu tiên Giờ giấc ngủ", "Ít quan trọng", "Rất quan trọng", profile.weightSleep) { v ->
        onUpdate { it.copy(weightSleep = v) }
    }
    CriterionSlider("Ưu tiên Sạch sẽ", "Ít quan trọng", "Rất quan trọng", profile.weightCleanliness) { v ->
        onUpdate { it.copy(weightCleanliness = v) }
    }
    CriterionSlider("Ưu tiên Hút thuốc", "Ít quan trọng", "Rất quan trọng", profile.weightSmoking) { v ->
        onUpdate { it.copy(weightSmoking = v) }
    }
    CriterionSlider("Ưu tiên Thú cưng", "Ít quan trọng", "Rất quan trọng", profile.weightPets) { v ->
        onUpdate { it.copy(weightPets = v) }
    }
    CriterionSlider("Ưu tiên Nấu ăn", "Ít quan trọng", "Rất quan trọng", profile.weightCooking) { v ->
        onUpdate { it.copy(weightCooking = v) }
    }
    CriterionSlider("Ưu tiên Khách ghé chơi", "Ít quan trọng", "Rất quan trọng", profile.weightGuests) { v ->
        onUpdate { it.copy(weightGuests = v) }
    }
    CriterionSlider("Ưu tiên Độ ồn", "Ít quan trọng", "Rất quan trọng", profile.weightNoise) { v ->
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
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )

    Text("Giới tính bạn ở ghép mong muốn", style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("any" to "Tất cả", "female" to "Nữ", "male" to "Nam").forEach { (key, label) ->
            FilterChip(
                selected = profile.preferredGender == key,
                onClick = { onUpdate { it.copy(preferredGender = key) } },
                label = { Text(label) }
            )
        }
    }

    Text(
        text = "Ngân sách: ${formatVndMillions(profile.minBudgetVnd)} – ${formatVndMillions(profile.maxBudgetVnd)} / tháng",
        style = MaterialTheme.typography.labelLarge
    )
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
        steps = 17
    )

    Text("Khu vực ưu tiên", style = MaterialTheme.typography.labelLarge)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        hcmcDistricts.forEach { district ->
            FilterChip(
                selected = district in profile.preferredDistricts,
                onClick = { onToggleDistrict(district) },
                label = { Text(district) }
            )
        }
    }
}

@Composable
private fun CriterionSlider(
    title: String,
    leftLabel: String,
    rightLabel: String,
    value: Double,
    onValueChange: (Double) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = "${(value * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.toFloat().coerceIn(0f, 1f),
            onValueChange = { onValueChange(it.toDouble()) }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(leftLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(rightLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
