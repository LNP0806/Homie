package com.homie.app.feature.coliving.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.coliving.data.HouseholdRepository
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
class HouseholdBoardViewModel @Inject constructor(
    private val session: SessionRepository,
    private val repository: HouseholdRepository
) : ViewModel() {

    private data class Local(
        val dialog: BoardDialog? = null,
        val userMessage: String? = null
    )

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<HouseholdBoardUiState> =
        combine(session.colivingUserIdFlow(), reload) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(HouseholdBoardUiState(isLoading = false, errorMessage = COLIVING_NOT_SIGNED_IN))
                } else {
                    combine(repository.observeHousehold(uid), local) { snapshot, l ->
                        if (snapshot == null) {
                            HouseholdBoardUiState(
                                isLoading = false,
                                currentUserId = uid,
                                household = null,
                                activeDialog = l.dialog,
                                userMessage = l.userMessage
                            )
                        } else {
                            HouseholdBoardUiState(
                                isLoading = false,
                                currentUserId = uid,
                                household = snapshot.household,
                                members = snapshot.members,
                                invitableUsers = snapshot.invitableUsers,
                                notes = snapshot.notes,
                                shoppingItems = snapshot.shoppingItems,
                                polls = snapshot.polls,
                                activeDialog = l.dialog,
                                userMessage = l.userMessage
                            )
                        }
                    }.catch {
                        emit(
                            HouseholdBoardUiState(
                                isLoading = false,
                                errorMessage = it.message ?: "Không tải được bảng tin phòng"
                            )
                        )
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HouseholdBoardUiState())

    fun openDialog(dialog: BoardDialog) = local.update { it.copy(dialog = dialog) }

    fun dismissDialog() = local.update { it.copy(dialog = null) }

    fun updateInfo(name: String, address: String, landlordContact: String, rentDueDay: Int) =
        runWithHousehold("Đã cập nhật thông tin phòng", closeDialog = true) { hid, _ ->
            repository.updateInfo(hid, name, address, landlordContact, rentDueDay)
        }

    fun addRule(rule: String) =
        runWithHousehold("Đã ghim nội quy mới", closeDialog = true) { hid, _ ->
            repository.addRule(hid, rule)
        }

    fun removeRule(rule: String) =
        runWithHousehold("Đã xoá nội quy") { hid, _ ->
            repository.removeRule(hid, rule)
        }

    fun addNote(content: String) =
        runWithHousehold("Đã đăng ghi chú phòng", closeDialog = true) { hid, uid ->
            repository.addNote(hid, uid, content)
        }

    fun deleteNote(noteId: String) =
        runWithHousehold("Đã xoá ghi chú") { hid, _ ->
            repository.deleteNote(hid, noteId)
        }

    fun addShoppingItem(name: String, quantity: String) =
        runWithHousehold("Đã thêm vào danh sách mua sắm", closeDialog = true) { hid, uid ->
            repository.addShoppingItem(hid, uid, name, quantity)
        }

    fun toggleShoppingItem(itemId: String) =
        runWithHousehold(null) { hid, _ ->
            repository.toggleShoppingItem(hid, itemId)
        }

    fun deleteShoppingItem(itemId: String) =
        runWithHousehold("Đã xoá món đồ") { hid, _ ->
            repository.deleteShoppingItem(hid, itemId)
        }

    fun createPoll(question: String, options: List<String>) =
        runWithHousehold("Đã tạo bình chọn mới", closeDialog = true) { hid, _ ->
            repository.createPoll(hid, question, options)
        }

    fun votePoll(pollId: String, optionIndex: Int) =
        runWithHousehold("Đã ghi nhận bình chọn") { hid, uid ->
            repository.votePoll(hid, pollId, uid, optionIndex)
        }

    fun inviteMember(memberId: String) =
        runWithHousehold("Đã thêm thành viên vào phòng", closeDialog = true) { hid, _ ->
            repository.inviteMember(hid, memberId)
        }

    fun leaveHousehold() =
        runWithHousehold("Bạn đã rời khỏi phòng chung", closeDialog = true) { hid, uid ->
            repository.leaveHousehold(hid, uid)
        }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reload.update { it + 1 }

    private fun runWithHousehold(
        successMessage: String?,
        closeDialog: Boolean = false,
        block: suspend (householdId: String, userId: String) -> AppResult<*>
    ) {
        val householdId = uiState.value.household?.id ?: return
        val userId = session.currentUserIdOrNull() ?: return
        viewModelScope.launch {
            when (val result = block(householdId, userId)) {
                is AppResult.Success -> local.update {
                    it.copy(
                        dialog = if (closeDialog) null else it.dialog,
                        userMessage = successMessage ?: it.userMessage
                    )
                }
                is AppResult.Error -> local.update { it.copy(userMessage = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }
}
