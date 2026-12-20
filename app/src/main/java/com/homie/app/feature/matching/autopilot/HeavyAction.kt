package com.homie.app.feature.matching.autopilot

/** Actions that write something other people see or that cannot be undone; each waits for [Gửi] on a card. */
enum class HeavyKind(val id: String) {
    SEND_MESSAGE("send_message"),
    CREATE_APPOINTMENT("create_appointment"),
    WRITE_REVIEW("write_review"),
    UNMATCH("unmatch"),
    ACCEPT_REQUEST("accept_request"),
    DECLINE_REQUEST("decline_request");

    companion object {
        fun byId(id: String?): HeavyKind? = entries.firstOrNull { it.id == id?.trim() }
    }
}

/** What the model asked for, with the person still as the user typed it. [text] is the message, review comment or note. */
data class HeavyRequest(
    val kind: HeavyKind,
    val person: String,
    val text: String = "",
    val date: String = "",
    val time: String = "",
    val location: String = "",
    val rating: Int = 0
) {
    /** The same request as a typed command for [fullName]; used by the "which one?" chips. */
    fun asCommand(fullName: String): String = when (kind) {
        HeavyKind.SEND_MESSAGE -> "nhắn cho $fullName là $text"
        HeavyKind.CREATE_APPOINTMENT -> "hẹn $fullName lúc $time ngày $date tại $location" + if (text.isBlank()) "" else ", $text"
        HeavyKind.WRITE_REVIEW -> "đánh giá $fullName $rating sao" + if (text.isBlank()) "" else ": $text"
        HeavyKind.UNMATCH -> "huỷ ghép đôi với $fullName"
        HeavyKind.ACCEPT_REQUEST -> "chấp nhận lời mời của $fullName"
        HeavyKind.DECLINE_REQUEST -> "từ chối lời mời của $fullName"
    }

    /** Title and body of the confirmation card for [fullName]. */
    fun card(fullName: String): Pair<String, String> = when (kind) {
        HeavyKind.SEND_MESSAGE -> "Gửi tin nhắn cho $fullName" to "“$text”"
        HeavyKind.CREATE_APPOINTMENT ->
            "Tạo lịch hẹn với $fullName" to "$time ngày $date · $location" + if (text.isBlank()) "" else "\nGhi chú: $text"
        HeavyKind.WRITE_REVIEW -> "Đánh giá $fullName" to "$rating/5 sao" + if (text.isBlank()) "" else " — “$text”"
        HeavyKind.UNMATCH -> "Huỷ ghép đôi với $fullName" to "Hai bạn sẽ không còn trong danh sách ghép đôi."
        HeavyKind.ACCEPT_REQUEST -> "Chấp nhận lời mời của $fullName" to "Hai bạn sẽ được ghép đôi và có thể nhắn tin."
        HeavyKind.DECLINE_REQUEST -> "Từ chối lời mời của $fullName" to "Lời mời sẽ bị đóng."
    }
}

/** A person a heavy request may act on. [matchId] and [conversationId] are set for matches, [requestId] for received requests. */
data class PersonRef(
    val userId: String,
    val name: String,
    val matchId: String? = null,
    val conversationId: String? = null,
    val requestId: String? = null
)

sealed interface GatewayResult {
    data class Done(val text: String) : GatewayResult
    data class Failed(val message: String) : GatewayResult
}

/** The Matching data the heavy actions read and write; the controller never writes before the user taps Gửi. */
interface MatchingGateway {
    /** Matches for most kinds, pending received requests for accept/decline. */
    suspend fun candidates(kind: HeavyKind): List<PersonRef>

    suspend fun execute(request: HeavyRequest, person: PersonRef): GatewayResult
}

/** Used where no gateway is wired (previews, older tests): nobody can be found. */
object NoMatchingGateway : MatchingGateway {
    override suspend fun candidates(kind: HeavyKind): List<PersonRef> = emptyList()
    override suspend fun execute(request: HeavyRequest, person: PersonRef): GatewayResult = GatewayResult.Failed("Chưa làm được việc này.")
}

/** Finds the person the user named among [people]; names are compared without case or diacritics. */
object PersonResolver {
    sealed interface Resolution {
        data object None : Resolution
        data class One(val person: PersonRef) : Resolution
        data class Many(val people: List<PersonRef>) : Resolution
    }

    fun resolve(typed: String, people: List<PersonRef>): Resolution {
        val query = typed.foldVi()
        if (query.isEmpty()) return Resolution.None
        people.filter { it.name.foldVi() == query }.let { exact ->
            if (exact.size == 1) return Resolution.One(exact.single())
        }
        // every typed word must be a whole word of the name: "ha" finds "Thu Hà" but not "Hạnh"
        val words = query.split(' ').filter { it.isNotEmpty() }
        val found = people.filter { p -> p.name.foldVi().split(' ').toSet().containsAll(words) }
        return when (found.size) {
            0 -> Resolution.None
            // shortcut: two people with the very same full name cannot be told apart by a chip, so the user is asked again; upgrade by adding the id to the chip
            1 -> Resolution.One(found.single())
            else -> Resolution.Many(found)
        }
    }
}

/** Things autopilot never does for the user, whatever the model says: it refuses politely and changes nothing. */
object ForbiddenZone {
    const val REFUSAL = "Việc này mình không làm thay bạn được (xoá tài khoản, thanh toán, mật khẩu…). Bạn tự thao tác trong ứng dụng nhé."

    private val phrases = listOf(
        "xoa tai khoan", "xoa nick", "huy tai khoan", "dong tai khoan", "delete account", "delete my account",
        "thanh toan", "chuyen tien", "chuyen khoan", "payment", "the ngan hang", "the tin dung",
        "mat khau", "password", "otp",
        "xoa nguoi dung", "xoa user", "delete user", "xoa tai khoan nguoi dung"
    )

    fun matches(command: String): Boolean {
        val folded = command.foldVi()
        return phrases.any { it in folded }
    }
}
