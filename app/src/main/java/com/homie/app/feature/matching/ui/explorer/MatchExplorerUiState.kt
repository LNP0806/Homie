package com.homie.app.feature.matching.ui

import com.homie.app.feature.matching.data.Candidate

/** Shown in the "It's a Match" dialog. */
data class MatchFound(val name: String, val conversationId: String)

data class MatchExplorerUiState(
    val isLoading: Boolean = true,
    val candidates: List<Candidate> = emptyList(),
    val canUndo: Boolean = false,
    val matchFound: MatchFound? = null,
    val userMessage: String? = null,
    val errorMessage: String? = null
) {
    /** The card on top: the best remaining candidate. */
    val current: Candidate? get() = candidates.firstOrNull()
}
