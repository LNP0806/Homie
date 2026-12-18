package com.homie.app.feature.identity.ui.compatibility

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.CompatibilityBreakdown
import com.homie.app.core.domain.CompatibilityCalculator
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.feature.identity.data.IdentityProfileRepository
import com.homie.app.feature.identity.data.LifestyleProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UserProfileCompatibilityViewModel @Inject constructor(
    private val profileRepository: IdentityProfileRepository,
    private val lifestyleRepository: LifestyleProfileRepository,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val myUid: String
        get() = sessionRepository.currentUserIdOrNull() ?: DEMO_USER_ID

    private val _uiState = MutableStateFlow(UserProfileCompatibilityUiState())
    val uiState: StateFlow<UserProfileCompatibilityUiState> = _uiState.asStateFlow()

    fun load(userId: String) {
        val resolvedId = if (userId.isBlank() || userId == "demo_user") "demo_linh" else userId
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            combine(
                profileRepository.observeUser(myUid),
                profileRepository.observeUser(resolvedId),
                lifestyleRepository.observeProfile(myUid),
                lifestyleRepository.observeProfile(resolvedId)
            ) { me, target, myProfile, targetProfile ->
                Quad(me, target, myProfile, targetProfile)
            }.collect { (me, target, myProfile, targetProfile) ->
                if (target == null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Không tìm thấy hồ sơ người dùng ($resolvedId)"
                        )
                    }
                    return@collect
                }
                val profA = myProfile ?: LifestyleProfile(uid = myUid)
                val profB = targetProfile ?: LifestyleProfile(uid = resolvedId)
                val breakdown = CompatibilityCalculator.calculate(
                    profileA = profA,
                    profileB = profB,
                    genderA = me?.gender?.ifBlank { "any" } ?: "any",
                    genderB = target.gender.ifBlank { "any" }
                )
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        targetUser = target,
                        myProfile = profA,
                        targetProfile = profB,
                        breakdown = breakdown,
                        explanationText = buildExplanation(target.displayName, breakdown),
                        errorMessage = null,
                        isOwnProfile = target.uid == myUid
                    )
                }
            }
        }
    }

    private fun buildExplanation(name: String, breakdown: CompatibilityBreakdown): String {
        val topCriteria = breakdown.criteriaScores.entries
            .sortedByDescending { it.value }
            .take(2)
            .joinToString(", ") { "${criterionLabel(it.key)} (${it.value}%)" }
        val constraintNote = if (breakdown.hardConstraintsPassed) {
            "Đáp ứng đầy đủ tiêu chí bắt buộc về ngân sách, khu vực và giới tính."
        } else {
            "Lưu ý tiêu chí bắt buộc: ${breakdown.hardConstraintIssues.joinToString("; ")}."
        }
        return "Bạn và $name đạt ${breakdown.overallScorePercent}% tương thích. Điểm mạnh nhất là $topCriteria. $constraintNote"
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}

fun criterionLabel(key: String): String = when (key) {
    "sleep" -> "Giờ giấc ngủ"
    "cleanliness" -> "Sạch sẽ"
    "smoking" -> "Hút thuốc"
    "pets" -> "Thú cưng"
    "cooking" -> "Nấu ăn"
    "guests" -> "Tiếp khách"
    "noise" -> "Độ ồn"
    else -> key
}
