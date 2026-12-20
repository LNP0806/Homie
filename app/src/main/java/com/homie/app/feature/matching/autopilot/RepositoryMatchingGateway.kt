package com.homie.app.feature.matching.autopilot

import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.AppointmentRepository
import com.homie.app.feature.matching.data.ChatRepository
import com.homie.app.feature.matching.data.MatchRepository
import com.homie.app.feature.matching.data.RequestStatus
import com.homie.app.feature.matching.data.ReviewRatings
import com.homie.app.feature.matching.data.ReviewRepository
import com.homie.app.feature.matching.ui.parseAppointmentTime
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** [MatchingGateway] over the Matching repositories, the same calls the Matching screens' view models make. */
class RepositoryMatchingGateway @Inject constructor(
    private val session: SessionRepository,
    private val matches: MatchRepository,
    private val chat: ChatRepository,
    private val appointments: AppointmentRepository,
    private val reviews: ReviewRepository
) : MatchingGateway {

    override suspend fun candidates(kind: HeavyKind): List<PersonRef> {
        val uid = session.currentUserIdOrNull() ?: return emptyList()
        return when (kind) {
            HeavyKind.ACCEPT_REQUEST, HeavyKind.DECLINE_REQUEST ->
                matches.receivedRequests(uid).first()
                    .filter { it.request.status == RequestStatus.PENDING }
                    .map { PersonRef(it.otherUser.uid, it.otherUser.displayName, requestId = it.request.id) }
            else ->
                matches.matches(uid).first()
                    .map { PersonRef(it.otherUser.uid, it.otherUser.displayName, matchId = it.match.id, conversationId = it.conversationId) }
        }
    }

    override suspend fun execute(request: HeavyRequest, person: PersonRef): GatewayResult {
        val uid = session.currentUserIdOrNull() ?: return GatewayResult.Failed("Bạn chưa đăng nhập.")
        val name = person.name
        return when (request.kind) {
            HeavyKind.SEND_MESSAGE -> {
                val conversation = person.conversationId ?: return GatewayResult.Failed("Chưa có cuộc trò chuyện với $name.")
                result(chat.send(conversation, uid, request.text), "Đã gửi tin cho $name")
            }
            HeavyKind.CREATE_APPOINTMENT -> {
                val at = parseAppointmentTime(request.date, request.time)
                    ?: return GatewayResult.Failed("Ngày giờ không hợp lệ (dd/MM/yyyy, HH:mm).")
                result(appointments.create(uid, person.userId, at, request.location.trim(), request.text.trim()), "Đã tạo lịch hẹn với $name")
            }
            HeavyKind.WRITE_REVIEW -> {
                val stars = request.rating.coerceIn(1, 5)
                result(reviews.submit(uid, person.userId, ReviewRatings(stars, stars, stars, stars, stars), request.text), "Đã đánh giá $name")
            }
            HeavyKind.UNMATCH -> {
                val matchId = person.matchId ?: return GatewayResult.Failed("Không tìm thấy cặp ghép với $name.")
                result(matches.unmatch(uid, matchId), "Đã huỷ ghép đôi với $name")
            }
            HeavyKind.ACCEPT_REQUEST -> {
                val id = person.requestId ?: return GatewayResult.Failed("Không tìm thấy lời mời của $name.")
                result(matches.acceptRequest(uid, id), "Đã chấp nhận lời mời của $name")
            }
            HeavyKind.DECLINE_REQUEST -> {
                val id = person.requestId ?: return GatewayResult.Failed("Không tìm thấy lời mời của $name.")
                result(matches.declineRequest(uid, id), "Đã từ chối lời mời của $name")
            }
        }
    }

    private fun result(outcome: AppResult<*>, done: String): GatewayResult = when (outcome) {
        is AppResult.Success -> GatewayResult.Done(done)
        is AppResult.Error -> GatewayResult.Failed(outcome.message)
        AppResult.Loading -> GatewayResult.Failed("Chưa hoàn tất, thử lại nhé.")
    }
}
