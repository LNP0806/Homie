package com.homie.app.feature.matching.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.MatchRepository
import com.homie.app.feature.matching.data.ReviewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReviewsViewModel @Inject constructor(
    private val session: SessionRepository,
    private val repository: ReviewRepository,
    private val matches: MatchRepository
) : ViewModel() {

    private data class Local(val form: WriteReviewForm? = null, val userMessage: String? = null)

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<ReviewsUiState> =
        combine(session.userIdFlow(), reload) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(ReviewsUiState(isLoading = false, errorMessage = NOT_SIGNED_IN_MESSAGE))
                } else {
                    combine(repository.received(uid), matches.matches(uid), local) { summary, matched, l ->
                        ReviewsUiState(
                            isLoading = false,
                            reviews = summary.items,
                            average = summary.average,
                            partners = matched.map { it.otherUser },
                            form = l.form,
                            userMessage = l.userMessage
                        )
                    }.catch { emit(ReviewsUiState(isLoading = false, errorMessage = it.message ?: "Không tải được dữ liệu")) }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReviewsUiState())

    fun openForm() = local.update { it.copy(form = WriteReviewForm()) }

    fun dismissForm() = local.update { it.copy(form = null) }

    fun selectTarget(userId: String) = updateForm { it.copy(targetUserId = userId, error = null) }

    fun rate(criterion: ReviewCriterion, stars: Int) =
        updateForm { it.copy(ratings = it.ratings + (criterion to stars.coerceIn(1, 5)), error = null) }

    fun onCommentChange(text: String) = updateForm { it.copy(comment = text) }

    private var isSubmitting = false

    fun submit() {
        val uid = session.currentUserIdOrNull() ?: return
        val form = local.value.form ?: return
        val target = form.targetUserId
        val ratings = form.toRatings()
        if (target == null || ratings == null || isSubmitting) return
        isSubmitting = true
        viewModelScope.launch {
            try {
                when (val result = repository.submit(uid, target, ratings, form.comment)) {
                    is AppResult.Success -> local.update { it.copy(form = null, userMessage = "Đã gửi đánh giá") }
                    is AppResult.Error -> updateForm { it.copy(error = result.message) }
                    AppResult.Loading -> Unit
                }
            } finally {
                isSubmitting = false
            }
        }
    }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reload.update { it + 1 }

    private fun updateForm(transform: (WriteReviewForm) -> WriteReviewForm) =
        local.update { l -> l.copy(form = l.form?.let(transform)) }
}
