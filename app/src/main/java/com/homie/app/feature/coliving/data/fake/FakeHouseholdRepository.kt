package com.homie.app.feature.coliving.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Household
import com.homie.app.feature.coliving.data.HouseholdNote
import com.homie.app.feature.coliving.data.HouseholdPoll
import com.homie.app.feature.coliving.data.HouseholdRepository
import com.homie.app.feature.coliving.data.HouseholdSnapshot
import com.homie.app.feature.coliving.data.ShoppingItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

const val DEMO_HOUSEHOLD_ID = "demo_household_1"

@Singleton
class FakeHouseholdRepository @Inject constructor() : HouseholdRepository {

    private data class Store(
        val household: Household,
        val notes: List<HouseholdNote>,
        val shoppingItems: List<ShoppingItem>,
        val polls: List<HouseholdPoll>
    )

    private val seq = AtomicInteger(100)
    private val now = System.currentTimeMillis()

    private val store = MutableStateFlow(
        Store(
            household = Household(
                id = DEMO_HOUSEHOLD_ID,
                name = "Phòng 402 - Chung cư mini Q.5",
                address = "227 Nguyễn Văn Cừ, Phường 4, Quận 5, TP.HCM",
                landlordContact = "Cô Mai (0909 123 456)",
                rentDueDay = 5,
                memberIds = listOf(DEMO_USER_ID, "demo_linh", "demo_trang"),
                pinnedRules = listOf(
                    "Giữ yên tĩnh sau 22:30 các ngày trong tuần",
                    "Rửa chén bát ngay sau khi nấu ăn",
                    "Báo trước ít nhất 24h nếu có bạn qua đêm"
                ),
                createdAt = now - 14L * 86_400_000L
            ),
            notes = listOf(
                HouseholdNote(
                    id = "note_1",
                    householdId = DEMO_HOUSEHOLD_ID,
                    authorId = "demo_linh",
                    content = "Cuối tuần này mình về quê từ tối thứ 6 đến chiều Chủ nhật nhé mọi người!",
                    isPinned = true,
                    createdAt = now - 3L * 3_600_000L
                ),
                HouseholdNote(
                    id = "note_2",
                    householdId = DEMO_HOUSEHOLD_ID,
                    authorId = "demo_trang",
                    content = "Cô Mai nhắn sáng thứ 7 có thợ tới vệ sinh máy lạnh lúc 9h.",
                    createdAt = now - 18L * 3_600_000L
                )
            ),
            shoppingItems = listOf(
                ShoppingItem(
                    id = "shop_1",
                    householdId = DEMO_HOUSEHOLD_ID,
                    name = "Nước rửa chén Sunlight",
                    quantity = "1 chai",
                    isChecked = false,
                    addedByUserId = DEMO_USER_ID,
                    createdAt = now - 2L * 3_600_000L
                ),
                ShoppingItem(
                    id = "shop_2",
                    householdId = DEMO_HOUSEHOLD_ID,
                    name = "Túi rác cuộn lớn",
                    quantity = "2 cuộn",
                    isChecked = false,
                    addedByUserId = "demo_linh",
                    createdAt = now - 5L * 3_600_000L
                ),
                ShoppingItem(
                    id = "shop_3",
                    householdId = DEMO_HOUSEHOLD_ID,
                    name = "Bình nước lọc 20L",
                    quantity = "1 bình",
                    isChecked = true,
                    addedByUserId = "demo_trang",
                    createdAt = now - 24L * 3_600_000L
                )
            ),
            polls = listOf(
                HouseholdPoll(
                    id = "poll_1",
                    householdId = DEMO_HOUSEHOLD_ID,
                    question = "Tối thứ 5 cả phòng ăn lẩu chung không?",
                    options = listOf("Chốt kèo luôn!", "Để cuối tuần nhé", "Mình bận lịch học"),
                    votesByUser = mapOf("demo_linh" to 0, "demo_trang" to 0),
                    createdAt = now - 6L * 3_600_000L
                )
            )
        )
    )

    override fun observeHousehold(userId: String): Flow<HouseholdSnapshot?> =
        store.map { s ->
            if (userId !in s.household.memberIds) {
                null
            } else {
                val members = s.household.memberIds.mapNotNull(FakeDataset::userById)
                val invitable = FakeDataset.users.filter { it.uid !in s.household.memberIds }
                HouseholdSnapshot(
                    household = s.household,
                    members = members,
                    invitableUsers = invitable,
                    notes = s.notes.sortedByDescending { it.createdAt },
                    shoppingItems = s.shoppingItems.sortedWith(
                        compareBy<ShoppingItem> { it.isChecked }.thenByDescending { it.createdAt }
                    ),
                    polls = s.polls.sortedByDescending { it.createdAt }
                )
            }
        }

    override suspend fun updateInfo(
        householdId: String,
        name: String,
        address: String,
        landlordContact: String,
        rentDueDay: Int
    ): AppResult<Unit> {
        val cleanName = name.trim()
        val cleanAddress = address.trim()
        if (cleanName.isEmpty()) return AppResult.Error("Tên phòng không được để trống")
        if (cleanAddress.isEmpty()) return AppResult.Error("Địa chỉ không được để trống")
        if (rentDueDay !in 1..31) return AppResult.Error("Ngày đóng tiền phải từ 1 đến 31")

        store.update { s ->
            if (s.household.id != householdId) return@update s
            s.copy(
                household = s.household.copy(
                    name = cleanName,
                    address = cleanAddress,
                    landlordContact = landlordContact.trim(),
                    rentDueDay = rentDueDay
                )
            )
        }
        return AppResult.Success(Unit)
    }

    override suspend fun addRule(householdId: String, rule: String): AppResult<Unit> {
        val clean = rule.trim()
        if (clean.isEmpty()) return AppResult.Error("Nội quy không được để trống")
        store.update { s ->
            if (s.household.id != householdId || clean in s.household.pinnedRules) return@update s
            s.copy(household = s.household.copy(pinnedRules = s.household.pinnedRules + clean))
        }
        return AppResult.Success(Unit)
    }

    override suspend fun removeRule(householdId: String, rule: String): AppResult<Unit> {
        store.update { s ->
            if (s.household.id != householdId) return@update s
            s.copy(household = s.household.copy(pinnedRules = s.household.pinnedRules - rule))
        }
        return AppResult.Success(Unit)
    }

    override suspend fun addNote(householdId: String, authorId: String, content: String): AppResult<Unit> {
        val clean = content.trim()
        if (clean.isEmpty()) return AppResult.Error("Nội dung ghi chú không được để trống")
        val note = HouseholdNote(
            id = "note_${seq.incrementAndGet()}",
            householdId = householdId,
            authorId = authorId,
            content = clean,
            createdAt = System.currentTimeMillis()
        )
        store.update { s -> s.copy(notes = listOf(note) + s.notes) }
        return AppResult.Success(Unit)
    }

    override suspend fun deleteNote(householdId: String, noteId: String): AppResult<Unit> {
        store.update { s -> s.copy(notes = s.notes.filterNot { it.id == noteId }) }
        return AppResult.Success(Unit)
    }

    override suspend fun addShoppingItem(
        householdId: String,
        userId: String,
        name: String,
        quantity: String
    ): AppResult<Unit> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return AppResult.Error("Tên món đồ không được để trống")
        val item = ShoppingItem(
            id = "shop_${seq.incrementAndGet()}",
            householdId = householdId,
            name = cleanName,
            quantity = quantity.trim().ifEmpty { "1" },
            isChecked = false,
            addedByUserId = userId,
            createdAt = System.currentTimeMillis()
        )
        store.update { s -> s.copy(shoppingItems = listOf(item) + s.shoppingItems) }
        return AppResult.Success(Unit)
    }

    override suspend fun toggleShoppingItem(householdId: String, itemId: String): AppResult<Unit> {
        store.update { s ->
            s.copy(
                shoppingItems = s.shoppingItems.map { item ->
                    if (item.id == itemId) item.copy(isChecked = !item.isChecked) else item
                }
            )
        }
        return AppResult.Success(Unit)
    }

    override suspend fun deleteShoppingItem(householdId: String, itemId: String): AppResult<Unit> {
        store.update { s -> s.copy(shoppingItems = s.shoppingItems.filterNot { it.id == itemId }) }
        return AppResult.Success(Unit)
    }

    override suspend fun createPoll(householdId: String, question: String, options: List<String>): AppResult<Unit> {
        val cleanQ = question.trim()
        val cleanOpts = options.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanQ.isEmpty()) return AppResult.Error("Câu hỏi bình chọn không được để trống")
        if (cleanOpts.size < 2) return AppResult.Error("Cần ít nhất 2 phương án bình chọn")
        val poll = HouseholdPoll(
            id = "poll_${seq.incrementAndGet()}",
            householdId = householdId,
            question = cleanQ,
            options = cleanOpts,
            createdAt = System.currentTimeMillis()
        )
        store.update { s -> s.copy(polls = listOf(poll) + s.polls) }
        return AppResult.Success(Unit)
    }

    override suspend fun votePoll(
        householdId: String,
        pollId: String,
        userId: String,
        optionIndex: Int
    ): AppResult<Unit> {
        val poll = store.value.polls.firstOrNull { it.id == pollId }
            ?: return AppResult.Error("Không tìm thấy bình chọn")
        if (optionIndex !in poll.options.indices) {
            return AppResult.Error("Phương án không hợp lệ")
        }
        store.update { s ->
            s.copy(
                polls = s.polls.map { p ->
                    if (p.id == pollId) p.copy(votesByUser = p.votesByUser + (userId to optionIndex)) else p
                }
            )
        }
        return AppResult.Success(Unit)
    }

    override suspend fun inviteMember(householdId: String, memberId: String): AppResult<Unit> {
        if (FakeDataset.userById(memberId) == null) {
            return AppResult.Error("Không tìm thấy người dùng")
        }
        val current = store.value.household
        if (memberId in current.memberIds) {
            return AppResult.Error("Thành viên đã ở trong phòng")
        }
        store.update { s ->
            s.copy(household = s.household.copy(memberIds = s.household.memberIds + memberId))
        }
        return AppResult.Success(Unit)
    }

    override suspend fun leaveHousehold(householdId: String, userId: String): AppResult<Unit> {
        store.update { s ->
            if (s.household.id != householdId) return@update s
            s.copy(household = s.household.copy(memberIds = s.household.memberIds - userId))
        }
        return AppResult.Success(Unit)
    }
}
