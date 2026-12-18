package com.homie.app.feature.matching.call

import com.homie.app.core.model.VerificationStatus
import com.homie.app.feature.identity.data.PrivacyRepository
import com.homie.app.feature.matching.data.ChatRepository
import com.homie.app.feature.matching.data.MatchRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/** The other participant of the conversation, read through the existing chat repository. */
class ChatCallPeerDirectory(private val chat: ChatRepository) : CallPeerDirectory {
    override suspend fun peer(conversationId: String, myUid: String): CallPeer? =
        chat.conversation(conversationId, myUid).first()?.let { info ->
            info.otherUser?.let { CallPeer(it.uid, it.displayName.ifBlank { "Người dùng" }, it.verificationStatus == VerificationStatus.VERIFIED) }
        }
}

/**
 * True once the user has blocked the peer, or the match of the conversation is gone. The blocked side cannot read
 * the block (the rules hide it), so it ends from the call document the blocker writes instead.
 */
class RepositoryCallSafetyWatcher(
    private val privacy: PrivacyRepository,
    private val matches: MatchRepository
) : CallSafetyWatcher {
    override fun blockedOrUnmatched(myUid: String, peerId: String, conversationId: String): Flow<Boolean> {
        val blocked = privacy.observeBlockedUsers(myUid).map { list -> list.any { it.blockedUserId == peerId } }.filter { it }
        val unmatched = flow {
            // The first emission may be a partial cache: only a match that was seen and then vanished counts.
            var seen = false
            matches.matches(myUid).collect { items ->
                val present = items.any { it.conversationId == conversationId }
                if (present) seen = true else if (seen) emit(true)
            }
        }
        return merge(blocked, unmatched)
    }
}
