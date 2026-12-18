package com.homie.app.feature.matching.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Listing
import com.homie.app.feature.listings.data.fake.FakeListingRepository
import com.homie.app.feature.listings.ui.common.ListingFormatters
import com.homie.app.feature.matching.data.AiReplySource
import com.homie.app.feature.matching.data.firestore.AiTextGenerator
import com.homie.app.feature.matching.data.firestore.AiTurn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class FakeAiAssistantRepositoryTest {

    private val listingRepo = FakeListingRepository()
    private val me = DEMO_USER_ID

    private fun repo(generator: AiTextGenerator? = null) = FakeAiAssistantRepository(
        generator = generator,
        engine = AiMockEngine({ listingRepo.observeActiveListings().first() }),
        mockDelayMs = { 0L },
        clock = { 1L }
    )

    private fun money(v: Long) = ListingFormatters.formatVndCompact(v)

    private suspend fun reply(r: FakeAiAssistantRepository, q: String): String =
        (r.ask(me, q) as AppResult.Success).data.content

    private fun inDistrict(name: String): List<Listing> = runBlocking {
        listingRepo.observeActiveListings().first().filter { it.district == name }
    }

    @Test
    fun replies_areFlaggedAsDemoRepository() {
        assertTrue(repo().isDemo)
    }

    @Test
    fun ask_appendsQuestionThenAssistantReply() = runBlocking {
        val r = repo()
        val result = r.ask(me, "Quận 7 giá phòng bao nhiêu?")

        val history = r.history(me).first()
        assertEquals(listOf("user", "assistant"), history.map { it.role })
        assertEquals("Quận 7 giá phòng bao nhiêu?", history[0].content)
        assertEquals((result as AppResult.Success).data, history[1])
        assertTrue(history[1].content.contains("Quận 7"))
    }

    @Test
    fun ask_blankIsRejected() = runBlocking {
        val r = repo()
        assertTrue(r.ask(me, "  ") is AppResult.Error)
        assertTrue(r.history(me).first().isEmpty())
    }

    @Test
    fun history_isPerUser() = runBlocking {
        val r = repo()
        r.ask(me, "Xin chào")
        assertTrue(r.history("demo_linh").first().isEmpty())
    }

    @Test
    fun clearHistory_emptiesConversation() = runBlocking {
        val r = repo()
        r.ask(me, "Xin chào")
        r.clearHistory(me)
        assertTrue(r.history(me).first().isEmpty())
        assertTrue(r.replySources.first().isEmpty())
    }

    @Test
    fun noDiacriticsQuestion_getsSameAnswerAsAccented() = runBlocking {
        val accented = reply(repo(), "phòng quận 3 giá bao nhiêu")
        val plain = reply(repo(), "phong quan 3 gia bao nhieu")
        assertEquals(accented, plain)
        val l = inDistrict("Quận 3")
        assertTrue(plain.contains(money(l.minOf { it.pricePerMonthVnd })))
    }

    @Test
    fun priceAnswer_numbersMatchListings_forQuan5() = runBlocking {
        val l = inDistrict("Quận 5")
        val text = reply(repo(), "q5 giá phòng thế nào")
        assertTrue(text.contains(" ${l.size} "))
        assertTrue(text.contains(money(l.minOf { it.pricePerMonthVnd })))
        assertTrue(text.contains(money(l.maxOf { it.pricePerMonthVnd })))
        assertTrue(text.contains(money(l.map { it.pricePerMonthVnd }.average().toLong())))
    }

    @Test
    fun followUp_answersPreviousIntentForNewDistrict() = runBlocking {
        val r = repo()
        reply(r, "Quận 5 giá phòng bao nhiêu?")
        val text = reply(r, "con q3 thi sao")
        val l = inDistrict("Quận 3")
        assertTrue(text.contains("Quận 3"))
        assertTrue(text.contains(money(l.minOf { it.pricePerMonthVnd })))
        assertFalse(text.contains("Quận 5"))
    }

    @Test
    fun followUp_afterClearHistory_forgetsDistrictAndIntent() = runBlocking {
        val r = repo()
        reply(r, "gợi ý phòng quận 5")
        r.clearHistory(me)
        // Without a reset this would be recommendations for Quận 5; fresh context defaults to price for Quận 3.
        val text = reply(r, "còn quận 3 thì sao?")
        assertTrue(text.contains(money(inDistrict("Quận 3").minOf { it.pricePerMonthVnd })))
        assertFalse(text.contains("Gợi ý"))
        // A district-less intent question after another reset must not reuse any district.
        r.clearHistory(me)
        val general = reply(r, "giá bao nhiêu")
        assertTrue(general.contains("Bình Thạnh"))
    }

    @Test
    fun districtlessQuestion_usesRememberedDistrict() = runBlocking {
        val r = repo()
        reply(r, "quận 5 giá?")
        val text = reply(r, "gợi ý phòng")
        val q5 = inDistrict("Quận 5").map { it.title }.toSet()
        assertTrue(q5.any { text.contains(it) })
        val others = runBlocking { listingRepo.observeActiveListings().first() }.filter { it.district != "Quận 5" }
        assertTrue(others.none { text.contains(it.title) })
    }

    @Test
    fun geminiAnswer_stillUpdatesDistrictForLaterMockFallback() = runBlocking {
        var fail = false
        val r = repo(AiTextGenerator { if (fail) throw IOException("x") else "Gemini nói" })
        reply(r, "quận 5 giá?")
        fail = true
        val text = reply(r, "gợi ý phòng")
        assertTrue(inDistrict("Quận 5").any { text.contains(it.title) })
    }

    @Test
    fun cocAlone_isNotScam() = runBlocking {
        assertFalse(reply(repo(), "mua cóc ở đâu").contains("cọc trước khi xem phòng"))
    }

    @Test
    fun followUp_keepsRecommendIntent() = runBlocking {
        val r = repo()
        reply(r, "gợi ý phòng quận 5")
        val text = reply(r, "còn Bình Thạnh thì sao?")
        assertTrue(text.contains("Gợi ý") || text.contains("phòng nổi bật") || text.contains("có thể xem"))
        assertTrue(text.contains("Bình Thạnh"))
    }

    @Test
    fun unknownDistrict_saysNoDataAndListsKnownOnes() = runBlocking {
        val text = reply(repo(), "phòng ở Củ Chi giá bao nhiêu")
        assertTrue(text.contains("Củ Chi"))
        assertTrue(text.contains("Quận 5"))
        assertFalse(Regex("\\d[.,]\\d tr").containsMatchIn(text))
    }

    @Test
    fun outOfScope_getsPoliteRefusal() = runBlocking {
        val text = reply(repo(), "thời tiết ngày mai thế nào")
        assertTrue(text.contains("giá phòng") || text.contains("phòng trọ"))
        assertTrue(text.contains("Xin lỗi") || text.contains("chưa hỗ trợ") || text.contains("Rất tiếc"))
    }

    @Test
    fun scamQuestion_listsWarningSigns_evenWithoutDiacritics() = runBlocking {
        val text = reply(repo(), "chu nha bat coc truoc khi xem phong")
        assertTrue(text.contains("cọc trước khi xem phòng"))
        assertTrue(text.contains("giá thấp bất thường"))
    }

    @Test
    fun introQuestion_usesMatchName() = runBlocking {
        val text = reply(repo(), "viết tin nhắn làm quen với Ngọc Linh")
        assertTrue(text.contains("Ngọc Linh"))
    }

    @Test
    fun englishKeywords_areUnderstood() = runBlocking {
        assertTrue(reply(repo(), "room price district 1").contains("Quận 1"))
        assertTrue(reply(repo(), "hello").isNotBlank())
    }

    @Test
    fun differentQuestions_neverGetIdenticalReplies() = runBlocking {
        val r = repo()
        val questions = listOf(
            "giá phòng quận 5", "phòng quận 5 giá bao nhiêu", "q5 giá", "quận 5 giá thế nào", "giá thuê quận 5",
            "hello", "hi", "chào bạn", "alo", "xin chào", "cảm ơn", "thanks", "cam on nhieu", "tks",
            "thời tiết", "giải toán giúp mình", "bóng đá hôm nay"
        )
        val replies = questions.map { reply(r, it) }
        assertEquals(replies.size, replies.toSet().size)
    }

    @Test
    fun geminiSuccess_isLabelledGemini() = runBlocking {
        val r = repo(AiTextGenerator { "Trả lời từ Gemini" })
        val msg = (r.ask(me, "Xin chào") as AppResult.Success).data
        assertEquals("Trả lời từ Gemini", msg.content)
        assertEquals(AiReplySource.GEMINI, r.replySources.first()[msg.id])
    }

    @Test
    fun geminiFailure_fallsBackToMockAndIsLabelledMock() = runBlocking {
        val r = repo(AiTextGenerator { throw IOException("offline") })
        val msg = (r.ask(me, "giá phòng quận 3") as AppResult.Success).data
        assertTrue(msg.content.contains("Quận 3"))
        assertEquals(AiReplySource.MOCK, r.replySources.first()[msg.id])
    }

    @Test
    fun geminiEmptyText_fallsBackToMock() = runBlocking {
        val r = repo(AiTextGenerator { "  " })
        val msg = (r.ask(me, "giá phòng quận 3") as AppResult.Success).data
        assertEquals(AiReplySource.MOCK, r.replySources.first()[msg.id])
    }

    @Test
    fun blankKey_neverCallsGenerator_andUsesMock() = runBlocking {
        val r = repo(generator = null)
        val msg = (r.ask(me, "Xin chào") as AppResult.Success).data
        assertEquals(AiReplySource.MOCK, r.replySources.first()[msg.id])
    }

    @Test
    fun gemini_receivesHistoryAndQuestionAsTurns() = runBlocking {
        var seen: List<AiTurn> = emptyList()
        val r = repo(AiTextGenerator { seen = it; "ok" })
        r.ask(me, "Câu một")
        r.ask(me, "Câu hai")
        assertEquals(listOf("user", "model", "user"), seen.map { it.role })
        assertEquals("Câu hai", seen.last().text)
    }
}
