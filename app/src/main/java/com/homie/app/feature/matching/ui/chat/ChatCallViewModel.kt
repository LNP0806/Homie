package com.homie.app.feature.matching.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.feature.identity.data.PrivacyRepository
import com.homie.app.feature.matching.data.ChatRepository
import com.homie.app.feature.matching.data.MatchRepository
import com.homie.app.feature.matching.data.conversationIdFor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Whether the 1-1 chat shows the voice and video call buttons, and whom they call. */
data class CallButtons(val visible: Boolean = false, val conversationId: String = "", val peerId: String = "")

/**
 * Call buttons exist only in a 1-1 chat between matched users where the viewer has not blocked the other person
 * (spec "Call eligibility"). A blocked viewer is not told: the server refuses their call instead.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ChatCallViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    session: SessionRepository,
    chat: ChatRepository,
    privacy: PrivacyRepository,
    matches: MatchRepository
) : ViewModel() {

    private val routeConversationId: String = savedStateHandle.get<String>("conversationId").orEmpty()
    private val routeUserId: String? = savedStateHandle.get<String>("userId")

    val buttons: StateFlow<CallButtons> = session.userIdFlow().flatMapLatest { uid ->
        if (uid == null) {
            flowOf(CallButtons())
        } else {
            val conversationId = routeConversationId.ifBlank { routeUserId?.let { conversationIdFor(uid, it) }.orEmpty() }
            combine(
                chat.conversation(conversationId, uid),
                privacy.observeBlockedUsers(uid),
                matches.matches(uid)
            ) { info, blocked, matched ->
                val peer = info?.otherUser
                val eligible = info != null && !info.conversation.isGroup && peer != null &&
                    blocked.none { it.blockedUserId == peer.uid } && matched.any { it.conversationId == conversationId }
                if (eligible) CallButtons(true, conversationId, peer!!.uid) else CallButtons()
            }.catch { emit(CallButtons()) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CallButtons())
}
