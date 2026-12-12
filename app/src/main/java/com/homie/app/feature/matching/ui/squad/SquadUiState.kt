package com.homie.app.feature.matching.ui

import com.homie.app.core.model.User
import com.homie.app.feature.matching.data.SQUAD_MAX_MEMBERS
import com.homie.app.feature.matching.data.SquadDetail

/** Create-squad dialog: members picked from the user's matches, the leader excluded. */
data class CreateSquadState(
    val selectedIds: List<String> = emptyList(),
    val error: String? = null
) {
    /** The leader plus the selection may not exceed [SQUAD_MAX_MEMBERS]. */
    fun canSelect(userId: String): Boolean =
        userId in selectedIds || selectedIds.size + 1 < SQUAD_MAX_MEMBERS

    fun toggled(userId: String): CreateSquadState = when {
        userId in selectedIds -> copy(selectedIds = selectedIds - userId, error = null)
        canSelect(userId) -> copy(selectedIds = selectedIds + userId, error = null)
        else -> this
    }
}

data class SquadUiState(
    val isLoading: Boolean = true,
    val squads: List<SquadDetail> = emptyList(),
    /** Matched users that can be invited. */
    val partners: List<User> = emptyList(),
    /** Non-null while the create dialog is open. */
    val createDialog: CreateSquadState? = null,
    val userMessage: String? = null,
    val errorMessage: String? = null
)
