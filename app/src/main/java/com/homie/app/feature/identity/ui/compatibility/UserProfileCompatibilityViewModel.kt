package com.homie.app.feature.identity.ui.compatibility

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.homie.app.feature.matching.data.RequestStatus
import com.homie.app.feature.matching.data.SwipeAction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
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

    private var loadJob: Job? = null

    private val _uiState = MutableStateFlow(UserProfileCompatibilityUiState())
    val uiState: StateFlow<UserProfileCompatibilityUiState> = _uiState.asStateFlow()

    fun load(userId: String) {
        loadJob?.cancel()
        val myUid = sessionRepository.currentUserIdOrNull()
        if (myUid == null) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "Vui lòng đăng nhập để xem hồ sơ tương thích."
                )
            }
            return
        }
        val resolvedId = resolveCompatibilityTarget(userId, myUid, dataSourceMode)
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val profileQuadFlow = combine(
                profileRepository.observeUser(myUid).catch { emit(null) },
                profileRepository.observeUser(resolvedId).catch { emit(null) },
                lifestyleRepository.observeProfile(myUid).catch { emit(null) },
                lifestyleRepository.observeProfile(resolvedId).catch { emit(null) }
            ) { me, target, myProfile, targetProfile ->
                Quad(me, target, myProfile, targetProfile)
            }
            val relationTripleFlow = combine(
                matchRepository.matches(myUid).catch { emit(emptyList()) },
                matchRepository.sentRequests(myUid).catch { emit(emptyList()) },
                privacyRepository.observeBlockedUsers(myUid).catch { emit(emptyList()) }
            ) { matches, sent, blocked ->
                val isMatched = matches.any { it.otherUser.uid == resolvedId }
                val hasPendingSent = sent.any {
                    it.otherUser.uid == resolvedId && it.request.status == RequestStatus.PENDING
                }
                val isBlocked = blocked.any { it.blockedUserId == resolvedId }
                Triple(isMatched, hasPendingSent, isBlocked)
            }
            combine(profileQuadFlow, relationTripleFlow) { quad, rel -> quad to rel }
                .catch { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Không tải được hồ sơ người dùng."
                        )
                    }
                }
                .collect { (quad, rel) ->
                    val (me, target, myProfile, targetProfile) = quad
                    val (isMatched, hasPendingSent, isBlocked) = rel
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
                            explanationText = buildExplanation(target.displayName.ifBlank { "người dùng này" }, breakdown),
                            errorMessage = null,
                            isOwnProfile = target.uid == myUid,
                            isMatched = isMatched,
                            isMatchRequestSent = it.isMatchRequestSent || hasPendingSent || isMatched,
                            isBlocked = isBlocked
                        )
                    }
                }
        }
    }

    fun sendMatchRequest() {
        val myUid = sessionRepository.currentUserIdOrNull() ?: return
        val state = _uiState.value
        val target = state.targetUser ?: return
        if (state.isOwnProfile || state.isSubmittingAction || state.isBlocked || state.isMatched) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true) }
            when (val res = matchRepository.swipe(myUid, target.uid, SwipeAction.LIKE)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        isSubmittingAction = false,
                        isMatchRequestSent = true,
                        isMatched = it.isMatched || res.data.matchCreated,
                        userMessage = if (res.data.matchCreated) {
                            "Đã ghép đôi thành công với ${target.displayName.ifBlank { "người dùng này" }}!"
                        } else {
                            "Đã gửi yêu cầu ghép tới ${target.displayName.ifBlank { "người dùng này" }}"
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
        val myUid = sessionRepository.currentUserIdOrNull() ?: return
        val target = _uiState.value.targetUser ?: return
        if (_uiState.value.isOwnProfile) return
        val trimmed = reason.trim()
        if (trimmed.isBlank()) {
            _uiState.update { it.copy(userMessage = "Vui lòng nhập lý do chặn") }
            return
        }
        viewModelScope.launch {
            when (val res = privacyRepository.blockUser(myUid, target.uid, target.displayName, trimmed)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isBlocked = true, userMessage = "Đã chặn ${target.displayName.ifBlank { "người dùng" }}")
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(userMessage = res.message)
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun reportTargetUser(reason: String, description: String) {
        val myUid = sessionRepository.currentUserIdOrNull() ?: return
        val target = _uiState.value.targetUser ?: return
        if (_uiState.value.isOwnProfile) return
        val trimmedReason = reason.trim()
        if (trimmedReason.isBlank()) {
            _uiState.update { it.copy(userMessage = "Vui lòng nhập lý do báo cáo") }
            return
        }
        viewModelScope.launch {
            when (val res = privacyRepository.reportUser(myUid, target.uid, trimmedReason, description.trim())) {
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
