package com.homie.app.feature.coliving.ui

import com.homie.app.core.model.Household
import com.homie.app.core.model.User
import com.homie.app.feature.coliving.data.HouseholdNote
import com.homie.app.feature.coliving.data.HouseholdPoll
import com.homie.app.feature.coliving.data.ShoppingItem

enum class BoardDialog {
    EDIT_INFO,
    ADD_RULE,
    ADD_NOTE,
    ADD_SHOPPING,
    CREATE_POLL,
    INVITE_MEMBER,
    CONFIRM_LEAVE
}

data class HouseholdBoardUiState(
    val isLoading: Boolean = true,
    val currentUserId: String = "",
    val household: Household? = null,
    val members: List<User> = emptyList(),
    val invitableUsers: List<User> = emptyList(),
    val notes: List<HouseholdNote> = emptyList(),
    val shoppingItems: List<ShoppingItem> = emptyList(),
    val polls: List<HouseholdPoll> = emptyList(),
    val activeDialog: BoardDialog? = null,
    val userMessage: String? = null,
    val errorMessage: String? = null
)
