package com.homie.app.feature.matching.ui

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.model.Appointment
import com.homie.app.core.model.ChatMessage
import com.homie.app.feature.matching.data.AppointmentItem
import com.homie.app.feature.matching.data.AppointmentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure UI rules that live in UiState classes (no Android needed). */
class MatchingUiStateTest {

    @Test
    fun chat_sendDisabledWhenInputBlank() {
        assertFalse(ChatUiState(input = "").canSend)
        assertFalse(ChatUiState(input = "   ").canSend)
        assertTrue(ChatUiState(input = "Hi").canSend)
    }

    @Test
    fun chat_onlyOwnNotRecalledMessageCanBeRecalled() {
        val state = ChatUiState(currentUserId = DEMO_USER_ID)

        assertTrue(state.canRecall(ChatMessage(senderId = DEMO_USER_ID)))
        assertFalse(state.canRecall(ChatMessage(senderId = "demo_huy")))
        assertFalse(state.canRecall(ChatMessage(senderId = DEMO_USER_ID, isRecalled = true)))
    }

    @Test
    fun squad_selectionBlockedAfterThreeMembers() {
        var dialog = CreateSquadState()
        listOf("a", "b", "c", "d").forEach { dialog = dialog.toggled(it) }

        assertEquals(listOf("a", "b", "c"), dialog.selectedIds)
        assertFalse(dialog.canSelect("d"))
        assertTrue(dialog.canSelect("a")) // already selected can still be unselected
        assertEquals(listOf("b", "c"), dialog.toggled("a").selectedIds)
    }

    @Test
    fun review_submitDisabledUntilTargetAndEveryCriterionRated() {
        var form = WriteReviewForm(targetUserId = "demo_linh")
        assertFalse(form.canSubmit)
        assertNull(form.toRatings())

        ReviewCriterion.entries.dropLast(1).forEach { form = form.copy(ratings = form.ratings + (it to 4)) }
        assertFalse(form.canSubmit)

        form = form.copy(ratings = form.ratings + (ReviewCriterion.RELIABILITY to 5))
        assertTrue(form.canSubmit)
        assertEquals(listOf(4, 4, 4, 4, 5), form.toRatings()!!.asList())
        assertFalse(form.copy(targetUserId = null).canSubmit)
    }

    @Test
    fun ai_sendDisabledWhenBlankOrWhileReplyPending() {
        assertFalse(AiAssistantUiState(input = " ").canSend)
        assertFalse(AiAssistantUiState(input = "Hi", isTyping = true).canSend)
        assertTrue(AiAssistantUiState(input = "Hi").canSend)
    }

    @Test
    fun appointments_actionsFollowRoleAndStatus() {
        val state = AppointmentsUiState(currentUserId = DEMO_USER_ID)
        fun item(host: String, status: String) = AppointmentItem(
            Appointment(hostUserId = host, guestUserId = "other", status = status), null
        )

        assertTrue(state.canConfirm(item(DEMO_USER_ID, AppointmentStatus.PENDING)))
        assertFalse(state.canConfirm(item("other", AppointmentStatus.PENDING))) // I am the guest
        assertFalse(state.canConfirm(item(DEMO_USER_ID, AppointmentStatus.CONFIRMED)))
        assertTrue(state.canComplete(item("other", AppointmentStatus.CONFIRMED)))
        assertFalse(state.canComplete(item("other", AppointmentStatus.PENDING)))
        assertTrue(state.canCancel(item("other", AppointmentStatus.PENDING)))
        assertFalse(state.canCancel(item("other", AppointmentStatus.COMPLETED)))
    }

    @Test
    fun appointmentTime_parsesValidAndRejectsInvalid() {
        val millis = parseAppointmentTime("31/12/2030", "09:30")

        assertNotNull(millis)
        assertEquals("31/12/2030", formatAppointmentDate(millis!!))
        assertEquals("09:30", formatAppointmentTime(millis))
        assertNull(parseAppointmentTime("31/02/2030", "09:30"))
        assertNull(parseAppointmentTime("31/12/2030", "25:00"))
        assertNull(parseAppointmentTime("tomorrow", "09:30"))
    }
}
