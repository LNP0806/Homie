package com.homie.app.feature.matching.autopilot

import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Chore
import com.homie.app.core.model.User
import com.homie.app.feature.coliving.data.AgreementRepository
import com.homie.app.feature.coliving.data.ChoreRepository
import com.homie.app.feature.coliving.data.ExpenseRepository
import com.homie.app.feature.coliving.data.HouseholdRepository
import com.homie.app.feature.coliving.data.HouseholdSnapshot
import com.homie.app.feature.coliving.data.SplitType
import com.homie.app.feature.coliving.domain.ExpenseSplitter
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * [ModuleGateway] for the household the user lives in, over the same repositories the Phòng chung, Chia chi phí,
 * Việc nhà and Thỏa thuận screens use. [prepare] only reads; every write sits in a card's `send` (run after Gửi) or,
 * for ticking a shopping item, in the light step's `run`.
 */
class RepositoryColivingGateway @Inject constructor(
    private val session: SessionRepository,
    private val households: HouseholdRepository,
    private val expenses: ExpenseRepository,
    private val chores: ChoreRepository,
    private val agreements: AgreementRepository
) : ModuleGateway {

    override suspend fun prepare(request: ModuleRequest): DraftPrep {
        if (request !is ColivingRequest) return DraftPrep.Ask("Chưa làm được việc này.")
        val uid = session.currentUserIdOrNull() ?: return DraftPrep.Ask("Bạn chưa đăng nhập.")
        val snap = households.observeHousehold(uid).first() ?: return DraftPrep.Ask(NO_HOUSEHOLD)
        val hid = snap.household.id
        return when (request) {
            is ColivingRequest.AddExpense -> addExpense(uid, snap, request)
            is ColivingRequest.Settle -> settle(uid, snap, request)
            is ColivingRequest.AddChore -> addChore(uid, snap, request)
            is ColivingRequest.CompleteChore -> completeChore(uid, snap, request)
            is ColivingRequest.AddNote -> DraftPrep.Card(
                "Thêm ghi chú cho phòng chung", "“${request.text}”",
                send = { asResult(households.addNote(hid, uid, request.text), "Đã thêm ghi chú") }
            )
            is ColivingRequest.AddShopping -> DraftPrep.Card(
                "Thêm vào danh sách mua sắm", request.item + if (request.quantity != "1") " × ${request.quantity}" else "",
                send = { asResult(households.addShoppingItem(hid, uid, request.item, request.quantity), "Đã thêm ${request.item} vào danh sách mua sắm") }
            )
            is ColivingRequest.ToggleShopping -> toggleShopping(uid, snap, request)
            is ColivingRequest.VotePoll -> votePoll(uid, snap, request)
            ColivingRequest.SignAgreement -> signAgreement(uid, snap)
        }
    }

    /** Resolves a typed name among the household members; "tôi/mình" is the user. [again] rebuilds the command for a chip. */
    private sealed interface Member {
        data class One(val user: User) : Member
        data class Ask(val prep: DraftPrep.Ask) : Member
    }

    private fun member(typed: String, uid: String, snap: HouseholdSnapshot, again: (String) -> String): Member {
        val folded = typed.foldVi()
        if (folded in setOf("toi", "minh", "tui", "me", "ban than")) {
            return snap.members.firstOrNull { it.uid == uid }?.let { Member.One(it) } ?: Member.Ask(DraftPrep.Ask("Mình chưa đọc được tên bạn trong phòng chung."))
        }
        val people = snap.members.map { PersonRef(it.uid, it.displayName) }
        return when (val found = PersonResolver.resolve(typed, people)) {
            is PersonResolver.Resolution.One -> Member.One(snap.members.first { it.uid == found.person.userId })
            is PersonResolver.Resolution.Many ->
                Member.Ask(DraftPrep.Ask("Bạn muốn nói $typed nào?", found.people.map { ChatChip(it.name, again(it.name)) }))
            PersonResolver.Resolution.None ->
                Member.Ask(DraftPrep.Ask("Mình không thấy $typed trong phòng chung.", snap.members.map { ChatChip(it.displayName, again(it.displayName)) }))
        }
    }

    private fun addExpense(uid: String, snap: HouseholdSnapshot, r: ColivingRequest.AddExpense): DraftPrep {
        val amount = r.amountVnd ?: return DraftPrep.Ask("Khoản “${r.title}” bao nhiêu tiền?")
        val payer = if (r.payer.isBlank()) {
            snap.members.firstOrNull { it.uid == uid } ?: return DraftPrep.Ask("Mình chưa đọc được tên bạn trong phòng chung.")
        } else {
            when (val m = member(r.payer, uid, snap) { r.asCommand(it) }) {
                is Member.One -> m.user
                is Member.Ask -> return m.prep
            }
        }
        val split = if (r.splitWith.isEmpty()) {
            snap.members
        } else {
            r.splitWith.map { name ->
                when (val m = member(name, uid, snap) { full -> r.asCommand(payer.displayName).replace(name, full) }) {
                    is Member.One -> m.user
                    is Member.Ask -> return m.prep
                }
            }.distinctBy { it.uid }
        }
        val shares = when (val s = ExpenseSplitter.calculateShares(amount, SplitType.EQUAL, split.map { it.uid })) {
            is AppResult.Success -> s.data
            is AppResult.Error -> return DraftPrep.Ask(s.message)
            AppResult.Loading -> return DraftPrep.Ask("Chưa tính được phần chia, thử lại nhé.")
        }
        val category = ColivingMapper.category(r.title)
        val body = buildString {
            append("${SearchFilterMapper.formatVnd(amount)}đ · ${ColivingMapper.categoryLabel(category)}")
            append("\nNgười trả: ${payer.displayName}" + if (r.payer.isBlank()) " (mặc định là bạn vì bạn không nói người khác)" else "")
            append("\nChia đều cho ${split.joinToString(", ") { it.displayName }}")
            append(" (mỗi người khoảng ${SearchFilterMapper.formatVnd(amount / split.size)}đ)")
        }
        return DraftPrep.Card(
            "Thêm khoản chi: ${r.title}", body,
            send = {
                asResult(
                    expenses.addExpense(snap.household.id, r.title, category, amount, payer.uid, SplitType.EQUAL, shares, null),
                    "Đã thêm khoản chi “${r.title}” ${SearchFilterMapper.formatVnd(amount)}đ"
                )
            }
        )
    }

    private suspend fun settle(uid: String, snap: HouseholdSnapshot, r: ColivingRequest.Settle): DraftPrep {
        val other = when (val m = member(r.person, uid, snap) { r.asCommand(it) }) {
            is Member.One -> m.user
            is Member.Ask -> return m.prep
        }
        if (other.uid == uid) return DraftPrep.Ask("Bạn không thể thanh toán nợ với chính mình.")
        val hid = snap.household.id
        val net = ExpenseSplitter.computeNetBalances(expenses.observeExpenses(hid).first(), expenses.observeSettlements(hid).first())
        val transfers = ExpenseSplitter.simplifyDebts(net)
        val transfer = transfers.firstOrNull { (it.fromUserId == uid && it.toUserId == other.uid) || (it.fromUserId == other.uid && it.toUserId == uid) }
            ?: return DraftPrep.Ask("Hiện không có khoản nợ nào giữa bạn và ${other.displayName}.")
        val iPay = transfer.fromUserId == uid
        val money = "${SearchFilterMapper.formatVnd(transfer.amountVnd)}đ"
        return DraftPrep.Card(
            "Ghi nhận thanh toán nợ",
            if (iPay) "Bạn trả $money cho ${other.displayName}" else "${other.displayName} trả $money cho bạn",
            send = {
                asResult(
                    expenses.recordSettlement(hid, transfer.fromUserId, transfer.toUserId, transfer.amountVnd),
                    "Đã ghi nhận thanh toán $money với ${other.displayName}"
                )
            }
        )
    }

    private fun addChore(uid: String, snap: HouseholdSnapshot, r: ColivingRequest.AddChore): DraftPrep {
        val day = r.dayOfWeek ?: return DraftPrep.Ask("Việc “${r.title}” vào thứ mấy trong tuần?")
        if (r.assignee.isBlank()) {
            return DraftPrep.Ask("Việc “${r.title}” giao cho ai trước?", snap.members.map { ChatChip(it.displayName, r.copy(assignee = it.displayName).asCommand(it.displayName)) })
        }
        val first = when (val m = member(r.assignee, uid, snap) { r.asCommand(it) }) {
            is Member.One -> m.user
            is Member.Ask -> return m.prep
        }
        val rotation = listOf(first.uid) + snap.household.memberIds.filter { it != first.uid }
        return DraftPrep.Card(
            "Thêm việc nhà: ${r.title}",
            "${ColivingMapper.dayLabel(day)} hằng tuần\nLượt đầu: ${first.displayName}\nLuân phiên: ${rotation.mapNotNull { id -> snap.members.firstOrNull { it.uid == id }?.displayName }.joinToString(" → ")}",
            send = { asResult(chores.createChore(snap.household.id, r.title, day, rotation), "Đã thêm việc nhà “${r.title}” cho ${first.displayName}") }
        )
    }

    private suspend fun completeChore(uid: String, snap: HouseholdSnapshot, r: ColivingRequest.CompleteChore): DraftPrep {
        val open = chores.observeChores(snap.household.id).first().filter { !it.isCompleted }
        val found: List<Chore> = if (r.chore.isBlank()) open.filter { it.assignedUserId == uid } else open.matchingTitle(r.chore) { it.title }
        val chore = when (found.size) {
            0 -> return DraftPrep.Ask(if (open.isEmpty()) "Không còn việc nhà nào chưa làm." else "Mình không thấy việc nhà ${r.chore.ifBlank { "nào đang đến lượt bạn" }}.")
            1 -> found.single()
            else -> return DraftPrep.Ask("Bạn làm xong việc nào?", found.map { ChatChip(it.title, r.asCommand(it.title)) })
        }
        val who = snap.members.firstOrNull { it.uid == chore.assignedUserId }?.displayName ?: "người được giao"
        return DraftPrep.Card(
            "Hoàn thành việc nhà: ${chore.title}",
            "Người làm: bạn (lượt của $who)\nViệc sẽ chuyển lượt cho người kế tiếp.",
            send = { asResult(chores.completeChore(snap.household.id, chore.id, uid, null), "Đã hoàn thành “${chore.title}”") }
        )
    }

    private suspend fun toggleShopping(uid: String, snap: HouseholdSnapshot, r: ColivingRequest.ToggleShopping): DraftPrep {
        val hid = snap.household.id
        val found = snap.shoppingItems.matchingTitle(r.item) { it.name }
        val item = when (found.size) {
            0 -> return DraftPrep.Ask("Mình không thấy “${r.item}” trong danh sách mua sắm.")
            1 -> found.single()
            else -> return DraftPrep.Ask("Bạn muốn nói món nào?", found.map { ChatChip(it.name, r.asCommand(it.name)) })
        }
        if (item.isChecked == r.checked) {
            return DraftPrep.Ask(if (r.checked) "“${item.name}” đã được đánh dấu là đã mua rồi." else "“${item.name}” chưa được đánh dấu là đã mua.")
        }
        return DraftPrep.Light(item.name) {
            suspend fun flip(want: Boolean): GatewayResult {
                when (val res = households.toggleShoppingItem(hid, item.id)) {
                    is AppResult.Error -> return GatewayResult.Failed(res.message)
                    else -> Unit
                }
                // read back: only report what the list now shows
                val now = households.observeHousehold(uid).first()?.shoppingItems?.firstOrNull { it.id == item.id }
                return when {
                    now == null -> GatewayResult.Failed("Không đọc lại được món “${item.name}”.")
                    now.isChecked != want -> GatewayResult.Failed("Món “${item.name}” chưa đổi trạng thái, thử lại nhé.")
                    else -> GatewayResult.Done(if (want) "Đã đánh dấu đã mua: ${item.name}" else "Đã bỏ đánh dấu: ${item.name}")
                }
            }
            val result = flip(r.checked)
            val undo: (suspend () -> Unit)? = if (result is GatewayResult.Done) { { flip(!r.checked); Unit } } else null
            LightOutcome(result, undo)
        }
    }

    private suspend fun votePoll(uid: String, snap: HouseholdSnapshot, r: ColivingRequest.VotePoll): DraftPrep {
        val found = if (r.poll.isBlank()) snap.polls else snap.polls.matchingTitle(r.poll) { it.question }
        val poll = when (found.size) {
            0 -> return DraftPrep.Ask(if (snap.polls.isEmpty()) "Phòng chung chưa có cuộc bình chọn nào." else "Mình không thấy cuộc bình chọn “${r.poll}”.")
            1 -> found.single()
            else -> return DraftPrep.Ask("Bạn muốn bình chọn ở câu hỏi nào?", found.map { ChatChip(it.question, r.copy(poll = it.question).asCommand(it.question)) })
        }
        val options = poll.options.withIndex().toList().matchingTitle(r.option) { it.value }
        val picked = when (options.size) {
            0 -> return DraftPrep.Ask("Câu hỏi “${poll.question}” không có phương án “${r.option}”.", poll.options.map { ChatChip(it, r.copy(poll = poll.question, option = it).asCommand(poll.question)) })
            1 -> options.single()
            else -> return DraftPrep.Ask("Phương án nào?", options.map { ChatChip(it.value, r.copy(poll = poll.question, option = it.value).asCommand(poll.question)) })
        }
        val previous = poll.votesByUser[uid]
        return DraftPrep.Card(
            "Bình chọn: ${poll.question}",
            "Chọn: ${picked.value}" + if (previous != null && previous != picked.index) "\n(Đổi từ: ${poll.options.getOrNull(previous).orEmpty()})" else "",
            send = { asResult(households.votePoll(snap.household.id, poll.id, uid, picked.index), "Đã bình chọn “${picked.value}”") }
        )
    }

    private suspend fun signAgreement(uid: String, snap: HouseholdSnapshot): DraftPrep {
        val hid = snap.household.id
        val current = agreements.observeAgreements(hid).first().maxByOrNull { it.version }
            ?: return DraftPrep.Ask("Phòng chung chưa có thỏa thuận nào để ký.")
        if (uid in current.signaturesByUser) return DraftPrep.Ask("Bạn đã ký thỏa thuận phiên bản ${current.version} rồi.")
        val signed = current.signaturesByUser.keys.count { it in snap.household.memberIds }
        val body = buildString {
            append("Phiên bản ${current.version} · đã ký $signed/${snap.household.memberIds.size} thành viên")
            append("\nTiền thuê: ${SearchFilterMapper.formatVnd(current.monthlyRentVnd)}đ/tháng · cọc ${SearchFilterMapper.formatVnd(current.depositVnd)}đ")
            append("\nChia tiện ích: ${current.utilitySplitRule}")
            append("\nGiờ yên tĩnh: ${current.quietHours}")
            append("\nKhách qua đêm: ${current.overnightGuestPolicy}")
            append("\nThú cưng: ${current.petPolicy}")
            append("\nChữ ký: nét ký mặc định do trợ lý tạo, mình không ký tay thay bạn được.")
        }
        return DraftPrep.Card(
            "Ký thỏa thuận phiên bản ${current.version}", body,
            // shortcut: a fixed stroke stands in for the hand-drawn signature, upgrade by asking the user to draw it on the Thỏa thuận screen
            send = { asResult(agreements.signAgreement(hid, current.id, uid, DEFAULT_SIGNATURE, snap.household.memberIds), "Đã ký thỏa thuận phiên bản ${current.version}") }
        )
    }

    companion object {
        const val NO_HOUSEHOLD = "Bạn chưa ở trong phòng chung nào nên mình chưa làm được việc này. Bạn tạo hoặc tham gia một phòng chung trước nhé."
        const val DEFAULT_SIGNATURE = "0.100,0.600;0.250,0.300;0.400,0.700;0.550,0.300;0.700,0.700;0.900,0.450"
    }
}
