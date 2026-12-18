package com.homie.app.feature.identity.ui.compatibility

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.di.DataSourceMode
import com.homie.app.core.domain.AppResult
import com.homie.app.core.domain.CompatibilityBreakdown
import com.homie.app.core.domain.CompatibilityCalculator
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.feature.identity.data.IdentityProfileRepository
import com.homie.app.feature.identity.data.LifestyleProfileRepository
import com.homie.app.feature.identity.data.PrivacyRepository
import com.homie.app.feature.matching.data.MatchRepository
import com.homie.app.feature.matching.data.SwipeAction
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
    private val matchRepository: MatchRepository,
    private val privacyRepository: PrivacyRepository,
    private val sessionRepository: SessionRepository,
    private val dataSourceMode: DataSourceMode
) : ViewModel() {

    private val myUid: String
        get() = sessionRepository.currentUserIdOrNull() ?: DEMO_USER_ID

    private val _uiState = MutableStateFlow(UserProfileCompatibilityUiState())
    val uiState: StateFlow<UserProfileCompatibilityUiState> = _uiState.asStateFlow()

    fun load(userId: String) {
        val resolvedId = resolveCompatibilityTarget(userId, myUid, dataSourceMode)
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

    fun sendMatchRequest() {
        val target = _uiState.value.targetUser ?: return
        if (_uiState.value.isOwnProfile || _uiState.value.isSubmittingAction) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            when (val res = matchRepository.swipe(myUid, target.uid, SwipeAction.LIKE)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        isMatchRequestSent = true,
                        userMessage = if (res.data.matchCreated) {
                            "Đã ghép đôi thành công với ${target.displayName}!"
                        } else {
                            "Đã gửi yêu cầu ghép tới ${target.displayName}"
                        }
                    )
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isSubmittingAction = false, userMessage = res.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun blockTargetUser(reason: String) {
        val target = _uiState.value.targetUser ?: return
        if (_uiState.value.isOwnProfile) return
        viewModelScope.launch {
            when (val res = privacyRepository.blockUser(myUid, target.uid, target.displayName, reason)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(userMessage = "Đã chặn ${target.displayName}")
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(userMessage = res.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun reportTargetUser(reason: String, description: String) {
        val target = _uiState.value.targetUser ?: return
        if (_uiState.value.isOwnProfile) return
        viewModelScope.launch {
            when (val res = privacyRepository.reportUser(myUid, target.uid, reason, description)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(userMessage = "Đã gửi báo cáo vi phạm cho Admin xem xét")
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(userMessage = res.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(userMessage = null) }

    private fun buildExplanation(name: String, breakdown: CompatibilityBreakdown): String {
        val sorted = breakdown.criteriaScores.entries.sortedByDescending { it.value }
        val topCriteria = sorted.take(2)
            .joinToString(", ") { "${criterionLabel(it.key)} (${it.value}%)" }
        val diffCriteria = sorted.takeLast(2).reversed()
            .filter { it.value < 85 }
            .joinToString(", ") { "${criterionLabel(it.key)} (${it.value}%)" }
        val diffSentence = if (diffCriteria.isNotBlank()) {
            " Điểm khác biệt cần trao đổi thêm: $diffCriteria."
        } else {
            ""
        }
        val constraintNote = if (breakdown.hardConstraintsPassed) {
            "Đáp ứng đầy đủ tiêu chí bắt buộc về ngân sách, khu vực và giới tính."
        } else {
            "Lưu ý tiêu chí bắt buộc: ${breakdown.hardConstraintIssues.joinToString("; ")}."
        }
        return "Bạn và $name đạt ${breakdown.overallScorePercent}% tương thích. Điểm hợp nổi bật: $topCriteria.$diffSentence $constraintNote"
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}

/**
 * The placeholder target ("demo_user" or blank) means "no specific person": in FAKE mode it is the demo partner,
 * with real data it is the signed-in user's own lifestyle result (never a demo id that has no document).
 */
internal fun resolveCompatibilityTarget(userId: String, myUid: String, mode: DataSourceMode): String =
    if (userId.isNotBlank() && userId != "demo_user") {
        userId
    } else if (mode == DataSourceMode.FIREBASE) {
        myUid
    } else {
        "demo_linh"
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
