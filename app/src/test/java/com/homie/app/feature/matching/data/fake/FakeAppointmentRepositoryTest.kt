package com.homie.app.feature.matching.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.AppointmentStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeAppointmentRepositoryTest {

    private val now = 1_800_000_000_000L
    private val hour = 3_600_000L
    private val repo = FakeAppointmentRepository { now }
    private val me = DEMO_USER_ID

    private suspend fun statusOf(id: String) =
        repo.appointments(me).first().first { it.appointment.id == id }.appointment.status

    @Test
    fun list_containsOnlyMyAppointmentsSortedByTime() = runBlocking {
        val list = repo.appointments(me).first()

        assertTrue(list.isNotEmpty())
        assertEquals(list.map { it.appointment.scheduledAt }.sorted(), list.map { it.appointment.scheduledAt })
        assertTrue(list.all { me in listOf(it.appointment.hostUserId, it.appointment.guestUserId) })
        assertTrue(repo.appointments("demo_minh").first().isEmpty())
    }

    @Test
    fun create_futureTime_startsPendingWithMeAsGuest() = runBlocking {
        val result = repo.create(me, "demo_huy", now + hour, "Quận 1", "Mang CCCD")

        val created = (result as AppResult.Success).data
        assertEquals(AppointmentStatus.PENDING, created.status)
        assertEquals(me, created.guestUserId)
        assertEquals("demo_huy", created.hostUserId)
        assertEquals(created, repo.appointments(me).first().first { it.appointment.id == created.id }.appointment)
    }

    @Test
    fun create_pastTime_isRejectedAndNothingAdded() = runBlocking {
        val before = repo.appointments(me).first().size

        assertTrue(repo.create(me, "demo_huy", now - hour, "Quận 1", "") is AppResult.Error)
        assertTrue(repo.create(me, "demo_huy", now, "Quận 1", "") is AppResult.Error)
        assertEquals(before, repo.appointments(me).first().size)
    }

    @Test
    fun create_rejectsBlankLocationAndSelf() = runBlocking {
        assertTrue(repo.create(me, "demo_huy", now + hour, " ", "") is AppResult.Error)
        assertTrue(repo.create(me, me, now + hour, "Quận 1", "") is AppResult.Error)
    }

    @Test
    fun confirm_onlyHostCanConfirmPending() = runBlocking {
        // seeded: I am the host of the pending one, guest of the confirmed one
        assertTrue(repo.confirm(me, "seed_appt_pending") is AppResult.Success)
        assertEquals(AppointmentStatus.CONFIRMED, statusOf("seed_appt_pending"))

        val mine = (repo.create(me, "demo_huy", now + hour, "Quận 1", "") as AppResult.Success).data
        assertTrue(repo.confirm(me, mine.id) is AppResult.Error) // I am the guest
        assertEquals(AppointmentStatus.PENDING, statusOf(mine.id))
        assertTrue(repo.confirm("demo_huy", mine.id) is AppResult.Success)
        assertTrue(repo.confirm("demo_minh", mine.id) is AppResult.Error) // not a participant
    }

    @Test
    fun cancel_eitherParticipant_butNotOnceCompleted() = runBlocking {
        assertTrue(repo.cancel(me, "seed_appt_confirmed") is AppResult.Success) // guest cancels
        assertEquals(AppointmentStatus.CANCELLED, statusOf("seed_appt_confirmed"))
        assertTrue(repo.cancel("demo_linh", "seed_appt_pending") is AppResult.Success) // other participant cancels
        assertTrue(repo.cancel(me, "seed_appt_done") is AppResult.Error)
    }

    @Test
    fun complete_confirmedWithNote_storesNote() = runBlocking {
        assertTrue(repo.complete(me, "seed_appt_confirmed", "Phòng ổn, sẽ thuê") is AppResult.Success)

        val done = repo.appointments(me).first().first { it.appointment.id == "seed_appt_confirmed" }.appointment
        assertEquals(AppointmentStatus.COMPLETED, done.status)
        assertEquals("Phòng ổn, sẽ thuê", done.outcomeNote)
    }

    @Test
    fun complete_requiresConfirmedAndNote() = runBlocking {
        assertTrue(repo.complete(me, "seed_appt_pending", "ok") is AppResult.Error) // still pending
        assertTrue(repo.complete(me, "seed_appt_confirmed", "  ") is AppResult.Error)
        assertEquals(AppointmentStatus.CONFIRMED, statusOf("seed_appt_confirmed"))
    }
}
