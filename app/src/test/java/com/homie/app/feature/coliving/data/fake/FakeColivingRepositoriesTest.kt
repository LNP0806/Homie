package com.homie.app.feature.coliving.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.coliving.data.AgreementStatus
import com.homie.app.feature.coliving.data.ExpenseCategory
import com.homie.app.feature.coliving.data.SplitType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeColivingRepositoriesTest {

    @Test
    fun household_crudRulesNotesShoppingPollAndLeave() = runBlocking {
        val repo = FakeHouseholdRepository()
        val initial = repo.observeHousehold(DEMO_USER_ID).first()
        assertNotNull(initial)

        assertTrue(repo.addRule(DEMO_HOUSEHOLD_ID, "Tắt đèn khi ra khỏi phòng") is AppResult.Success)
        assertTrue(repo.addNote(DEMO_HOUSEHOLD_ID, DEMO_USER_ID, "Tối nay mình về trễ") is AppResult.Success)
        assertTrue(repo.addShoppingItem(DEMO_HOUSEHOLD_ID, DEMO_USER_ID, "Giấy vệ sinh", "1 lốc") is AppResult.Success)
        assertTrue(repo.createPoll(DEMO_HOUSEHOLD_ID, "Đổi gói wifi?", listOf("Có", "Không")) is AppResult.Success)

        val updated = repo.observeHousehold(DEMO_USER_ID).first()!!
        assertTrue("Tắt đèn khi ra khỏi phòng" in updated.household.pinnedRules)
        assertTrue(updated.notes.any { it.content == "Tối nay mình về trễ" })
        val addedShop = updated.shoppingItems.first { it.name == "Giấy vệ sinh" }
        repo.toggleShoppingItem(DEMO_HOUSEHOLD_ID, addedShop.id)
        assertTrue(repo.observeHousehold(DEMO_USER_ID).first()!!.shoppingItems.first { it.id == addedShop.id }.isChecked)

        val poll = updated.polls.first { it.question == "Đổi gói wifi?" }
        assertTrue(repo.votePoll(DEMO_HOUSEHOLD_ID, poll.id, DEMO_USER_ID, 0) is AppResult.Success)
        assertEquals(0, repo.observeHousehold(DEMO_USER_ID).first()!!.polls.first { it.id == poll.id }.votesByUser[DEMO_USER_ID])

        assertTrue(repo.inviteMember(DEMO_HOUSEHOLD_ID, "demo_huy") is AppResult.Success)
        assertTrue("demo_huy" in repo.observeHousehold(DEMO_USER_ID).first()!!.household.memberIds)

        assertTrue(repo.leaveHousehold(DEMO_HOUSEHOLD_ID, DEMO_USER_ID) is AppResult.Success)
        assertNull(repo.observeHousehold(DEMO_USER_ID).first())
    }

    @Test
    fun agreement_allMembersSignActivates_andEditingActiveCreatesNewVersion() = runBlocking {
        val repo = FakeAgreementRepository()
        val members = listOf(DEMO_USER_ID, "demo_linh", "demo_trang")
        val v1 = repo.observeAgreements(DEMO_HOUSEHOLD_ID).first().first()
        assertEquals(AgreementStatus.PENDING_SIGNATURES, v1.status)

        // demo_linh & demo_trang already signed in seed; signing by demo_me completes it
        val signed = repo.signAgreement(DEMO_HOUSEHOLD_ID, v1.id, DEMO_USER_ID, "0.1,0.2;0.8,0.6", members)
        assertTrue(signed is AppResult.Success)
        assertEquals(AgreementStatus.ACTIVE, (signed as AppResult.Success).data.status)

        // Updating an active agreement creates version 2 with cleared signatures
        val edited = repo.updateTerms(
            householdId = DEMO_HOUSEHOLD_ID,
            agreementId = v1.id,
            monthlyRentVnd = 8_000_000L,
            depositVnd = 8_000_000L,
            utilitySplitRule = "Chia đều",
            quietHours = "23:00 - 06:30",
            overnightGuestPolicy = "Báo trước 12h",
            petPolicy = "Cho phép mèo"
        )
        assertTrue(edited is AppResult.Success)
        val v2 = (edited as AppResult.Success).data
        assertEquals(2, v2.version)
        assertEquals(AgreementStatus.PENDING_SIGNATURES, v2.status)
        assertTrue(v2.signaturesByUser.isEmpty())
    }

    @Test
    fun expense_addDeleteAndRecordSettlement() = runBlocking {
        val repo = FakeExpenseRepository()
        val before = repo.observeExpenses(DEMO_HOUSEHOLD_ID).first().size

        val added = repo.addExpense(
            householdId = DEMO_HOUSEHOLD_ID,
            title = "Mua bóng đèn",
            category = ExpenseCategory.SUPPLIES,
            amountVnd = 150_000L,
            paidByUserId = DEMO_USER_ID,
            splitType = SplitType.EQUAL,
            sharesByUser = mapOf(DEMO_USER_ID to 50_000L, "demo_linh" to 50_000L, "demo_trang" to 50_000L),
            receiptImageUrl = null
        )
        assertTrue(added is AppResult.Success)
        assertEquals(before + 1, repo.observeExpenses(DEMO_HOUSEHOLD_ID).first().size)

        val settled = repo.recordSettlement(DEMO_HOUSEHOLD_ID, "demo_trang", DEMO_USER_ID, 200_000L)
        assertTrue(settled is AppResult.Success)
        assertTrue(repo.observeSettlements(DEMO_HOUSEHOLD_ID).first().any { it.amountVnd == 200_000L })

        repo.deleteExpense(DEMO_HOUSEHOLD_ID, (added as AppResult.Success).data.id)
        assertEquals(before, repo.observeExpenses(DEMO_HOUSEHOLD_ID).first().size)
    }

    @Test
    fun chore_completeRotatesAssigneeAndAppendsLog() = runBlocking {
        val repo = FakeChoreRepository()
        val chore = repo.observeChores(DEMO_HOUSEHOLD_ID).first().first { it.assignedUserId == DEMO_USER_ID }
        val logsBefore = repo.observeLogs(DEMO_HOUSEHOLD_ID).first().size

        val res = repo.completeChore(DEMO_HOUSEHOLD_ID, chore.id, DEMO_USER_ID, "content://proof.jpg")
        assertTrue(res is AppResult.Success)
        assertEquals("demo_linh", (res as AppResult.Success).data.assignedUserId)
        assertEquals(logsBefore + 1, repo.observeLogs(DEMO_HOUSEHOLD_ID).first().size)
    }
}
