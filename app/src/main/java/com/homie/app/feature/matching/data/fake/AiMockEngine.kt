package com.homie.app.feature.matching.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Listing
import com.homie.app.core.model.User
import com.homie.app.feature.listings.ui.common.ListingFormatters
import java.text.Normalizer
import kotlin.math.abs

/**
 * Offline assistant used when Gemini is unavailable. It answers in Vietnamese from the app's own listings and
 * demo users, understands accent-less typing and a few English keywords, and remembers the last district and
 * intent per user so "còn quận 3 thì sao?" repeats the previous question for another district.
 *
 * Replies are deterministic (template picked from the question text) and never byte-identical for two
 * different questions of one user.
 */
class AiMockEngine(
    private val activeListings: suspend () -> List<Listing>,
    private val people: () -> List<User> = { FakeDataset.users.filter { it.uid != DEMO_USER_ID } }
) {
    enum class Intent { GREETING, THANKS, PRICE, RECOMMEND, SCAM, INTRO, ROOMMATE, HELP, OUT_OF_SCOPE }

    private data class District(val key: String, val display: String)

    private class Context {
        var district: District? = null
        var intent: Intent? = null
        val replies = HashSet<String>()
        val questions = HashSet<String>()
    }

    private val contexts = HashMap<String, Context>()

    @Synchronized
    fun reset(userId: String) {
        contexts.remove(userId)
    }

    suspend fun reply(userId: String, question: String): String {
        val listings = try {
            activeListings()
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
        return compose(userId, question, listings)
    }

    /** Records the district/intent of a question answered elsewhere (Gemini), so a later mock reply keeps context. */
    @Synchronized
    fun observe(userId: String, question: String) {
        val ctx = contexts.getOrPut(userId) { Context() }
        val folded = fold(question)
        val norm = " " + folded.replace(NON_ALNUM, " ").replace(SPACES, " ").trim() + " "
        val district = parseDistrict(folded, norm)
        val intent = detectIntent(norm, district != null, parseBudgetVnd(folded) != null)
        if (district != null) ctx.district = district
        if (intent != null) ctx.intent = intent
    }

    @Synchronized
    private fun compose(userId: String, question: String, listings: List<Listing>): String {
        val ctx = contexts.getOrPut(userId) { Context() }
        val folded = fold(question)
        val norm = " " + folded.replace(NON_ALNUM, " ").replace(SPACES, " ").trim() + " "
        val district = parseDistrict(folded, norm)
        val budget = parseBudgetVnd(folded)
        var intent = detectIntent(norm, district != null, budget != null)
        if (intent == null) {
            intent = if (district != null) {
                ctx.intent?.takeIf { it == Intent.PRICE || it == Intent.RECOMMEND } ?: Intent.PRICE
            } else {
                Intent.OUT_OF_SCOPE
            }
        }
        val effective = district ?: ctx.district.takeIf { intent == Intent.PRICE || intent == Intent.RECOMMEND }
        val data = Data(listings, norm, folded, effective, budget)
        val seed = abs(norm.hashCode())
        val repeated = !ctx.questions.add(norm)
        val reply = pick(intent, data, seed, ctx.replies, avoidDuplicates = !repeated)
        ctx.replies.add(reply)
        if (district != null) ctx.district = district
        if (intent != Intent.OUT_OF_SCOPE) ctx.intent = intent
        return reply
    }

    private class Data(
        val listings: List<Listing>,
        val norm: String,
        val folded: String,
        val district: District?,
        val budget: Long?
    )

    /** First template/tail combination (starting from the seed) not yet used as a reply by this user. */
    private fun pick(intent: Intent, d: Data, seed: Int, used: Set<String>, avoidDuplicates: Boolean): String {
        val bodies = bodies(intent, d)
        val tails = tails(intent)
        val total = bodies.size * tails.size
        for (k in 0 until total) {
            val body = bodies[(seed + k) % bodies.size]
            val tail = tails[(seed / bodies.size + k / bodies.size) % tails.size]
            val candidate = body + tail
            if (!avoidDuplicates || candidate !in used) return candidate
        }
        // shortcut: every template combination was used already, so a counter keeps replies distinct.
        return bodies[seed % bodies.size] + tails[0] + " (lần ${used.size + 1})"
    }

    private fun tails(intent: Intent): List<String> = when (intent) {
        Intent.PRICE, Intent.RECOMMEND -> listOf(
            " Bạn định chi tối đa bao nhiêu để mình lọc giúp?",
            " Muốn mình so sánh với khu khác không?",
            " Bạn cần ở một mình hay ở ghép để mình tính lại chi phí?",
            " Bạn muốn xem phòng nào trước, mình hướng dẫn cách hẹn xem nhé."
        )
        Intent.ROOMMATE -> listOf(" Cần mình soạn sẵn bảng chia chi phí không?", " Bạn muốn thêm mẹo nào nữa không?")
        else -> listOf("")
    }

    private fun bodies(intent: Intent, d: Data): List<String> = when (intent) {
        Intent.GREETING -> listOf(
            "Chào bạn! Mình là trợ lý Homie, hỏi mình về giá phòng, khu vực, dấu hiệu lừa đảo hay cách làm quen nhé.",
            "Xin chào! Hôm nay bạn muốn tìm phòng ở khu nào?",
            "Chào bạn, rất vui được hỗ trợ. Bạn đang tìm phòng hay tìm bạn ở ghép?",
            "Hi bạn! Cần mình xem giá phòng hay soạn tin làm quen không?"
        )
        Intent.THANKS -> listOf(
            "Không có gì đâu bạn! Cần gì cứ hỏi mình nhé.",
            "Rất vui được giúp bạn. Còn gì thắc mắc về phòng trọ không?",
            "Dạ không có chi, chúc bạn sớm tìm được chỗ ở ưng ý!",
            "Mình luôn sẵn sàng, bạn cứ hỏi tiếp nhé."
        )
        Intent.HELP -> listOf(
            "Mình giúp được 5 việc: xem mặt bằng giá theo quận, gợi ý phòng phù hợp, nhận biết dấu hiệu lừa đảo, " +
                "soạn tin nhắn làm quen và mẹo ở ghép. Bạn muốn bắt đầu từ đâu?",
            "Bạn có thể hỏi mình về giá phòng từng quận, gợi ý phòng, cảnh báo lừa đảo khi đặt cọc, soạn tin làm " +
                "quen hoặc cách chia tiền khi ở ghép.",
            "Mình là trợ lý Homie: tư vấn giá và khu vực, gợi ý phòng, cảnh báo lừa đảo, soạn tin làm quen, mẹo ở ghép."
        )
        Intent.OUT_OF_SCOPE -> listOf(
            "Xin lỗi, câu này nằm ngoài phạm vi của mình. Mình chỉ tư vấn giá phòng, khu vực, an toàn khi thuê trọ, " +
                "soạn tin làm quen và mẹo ở ghép. Bạn thử hỏi một trong các chủ đề đó nhé.",
            "Mình chưa hỗ trợ được chủ đề này, vì mình chỉ giúp về tìm phòng và bạn ở ghép (giá, khu vực, lừa đảo, " +
                "tin nhắn làm quen). Bạn muốn hỏi phần nào?",
            "Rất tiếc đây không phải việc mình làm được. Mình tập trung vào phòng trọ và ở ghép: giá theo quận, " +
                "gợi ý phòng, cảnh báo lừa đảo, soạn tin nhắn."
        )
        Intent.SCAM -> scamBodies(d)
        Intent.INTRO -> introBodies(d)
        Intent.ROOMMATE -> roommateBodies(d)
        Intent.PRICE -> priceBodies(d)
        Intent.RECOMMEND -> recommendBodies(d)
    }

    // ---- scam -----------------------------------------------------------------------------------------------

    private fun scamBodies(d: Data): List<String> {
        val flagged = d.listings.firstOrNull { it.aiScamFlagged }
        val example = if (flagged != null) {
            "Ví dụ trong app có tin ${flagged.district} giá ${money(flagged.pricePerMonthVnd)}/tháng bị gắn cờ " +
                "vì giá quá thấp và đòi chuyển cọc trước khi xem phòng."
        } else {
            "Ví dụ tin giá rẻ bất thường ở trung tâm mà đòi chuyển cọc trước thường là bẫy."
        }
        val signs = "(1) yêu cầu cọc trước khi xem phòng, (2) giá thấp bất thường so với khu vực, " +
            "(3) chỉ nhận chuyển khoản, không có hợp đồng, (4) hối thúc chốt trong hôm nay."
        return listOf(
            "Cẩn thận các dấu hiệu lừa đảo: $signs $example Hãy xem phòng trực tiếp, đối chiếu giấy tờ chủ nhà " +
                "và chỉ cọc khi đã ký hợp đồng.",
            "Về đặt cọc, bạn nên tránh 4 tín hiệu sau: $signs $example Nên hẹn xem phòng, chụp lại hợp đồng " +
                "và không chuyển khoản cho người chưa gặp.",
            "An toàn khi thuê trọ: không cọc khi chưa xem phòng, so giá với mặt bằng khu vực, luôn có hợp đồng " +
                "và biên nhận. Dấu hiệu đáng ngờ: $signs $example"
        )
    }

    // ---- intro message ----------------------------------------------------------------------------------------

    private fun introBodies(d: Data): List<String> {
        val all = people()
        val target = all.firstOrNull { u ->
            val full = normKey(u.displayName)
            " $full " in d.norm || given(u).let { it.length >= 3 && it != "minh" && " $it " in d.norm }
        }
        if (target == null) {
            val asked = Regex("(?:cho|voi)\\s+([a-z]+)").find(d.folded)?.groupValues?.get(1)
            val names = all.take(4).joinToString(", ") { it.displayName }
            return if (asked != null && asked !in NAME_STOPWORDS) {
                listOf(
                    "Mình không thấy ${asked.replaceFirstChar { it.uppercase() }} trong danh sách match của bạn. " +
                        "Bạn đang có $names. Bạn muốn viết cho ai?",
                    "Chưa có ai tên ${asked.replaceFirstChar { it.uppercase() }} trong match. Mình thấy $names, " +
                        "chọn một người để mình soạn tin nhé."
                )
            } else {
                listOf(
                    "Gợi ý tin làm quen: \"Chào bạn, mình thấy tụi mình hợp nhau về lối sống, bạn đang tìm phòng " +
                        "ở khu nào vậy?\" Bạn nói tên người muốn nhắn, mình soạn riêng nhé.",
                    "Một mẫu mở đầu lịch sự: \"Chào bạn, mình thấy hồ sơ của bạn khá hợp với mình. Bạn còn tìm " +
                        "người ở ghép không?\" Cho mình tên match để cá nhân hóa nhé.",
                    "Tin nhắn làm quen nên ngắn, chân thành, nhắc một điểm chung. Mẫu: \"Chào bạn, mình cũng đang " +
                        "tìm chỗ ở ghép, mình có thể hỏi bạn vài điều không?\" Bạn muốn gửi cho ai?"
                )
            }
        }
        val first = target.displayName.substringAfterLast(' ')
        val hobby = target.hobbies.firstOrNull() ?: "cà phê"
        val school = target.schoolOrCompany.ifBlank { "khu vực này" }
        return listOf(
            "Bản nháp gửi ${target.displayName}: \"Chào $first, mình thấy tụi mình có điểm chung là thích $hobby. " +
                "Bạn đang tìm phòng ở khu nào vậy? Mình rất muốn trao đổi thêm.\"",
            "Mình soạn thử cho ${target.displayName}: \"Hi $first, mình biết bạn ở $school và thích $hobby. " +
                "Nếu bạn còn tìm người ở ghép thì mình nhắn làm quen chút nhé!\"",
            "Gợi ý nhắn ${target.displayName}: \"Chào $first! Mình cũng mê $hobby, thấy lịch sinh hoạt của tụi " +
                "mình khá hợp. Cuối tuần này bạn rảnh cà phê nói chuyện không?\""
        )
    }

    private fun given(u: User): String = normKey(u.displayName).substringAfterLast(' ')

    // ---- roommate ---------------------------------------------------------------------------------------------

    private fun roommateBodies(d: Data): List<String> {
        val prices = d.listings.map { it.pricePerMonthVnd }.filter { it > 0 }
        val example = if (prices.isNotEmpty()) {
            val avg = prices.average().toLong()
            "Ví dụ phòng ${money(avg)}/tháng (mức trung bình trong app), chia đôi mỗi người ${money(avg / 2)}."
        } else {
            ""
        }
        return listOf(
            "Mẹo ở ghép: chia đều tiền phòng, điện nước tính theo công tơ hoặc theo đầu người, ghi vào sổ chung " +
                "và chuyển khoản đúng hạn. $example",
            "Để đỡ mâu thuẫn, hãy thống nhất từ đầu về giờ giấc, khách đến chơi, dọn dẹp luân phiên và cách chia " +
                "hóa đơn. $example",
            "Chia chi phí ở ghép: tiền phòng chia đều, điện nước chia theo mức dùng, internet chia đều, đồ dùng " +
                "chung mua bằng quỹ chung. $example"
        )
    }

    // ---- price ------------------------------------------------------------------------------------------------

    private fun inDistrict(d: Data, district: District): List<Listing> =
        d.listings.filter { normKey(it.district) == district.key && it.pricePerMonthVnd > 0 }

    private fun districtsWithData(d: Data): String =
        d.listings.filter { it.district.isNotBlank() }.groupingBy { it.district }.eachCount()
            .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .joinToString(", ") { it.key }

    private fun priceBodies(d: Data): List<String> {
        val district = d.district
        if (district == null) {
            val all = d.listings.filter { it.pricePerMonthVnd > 0 }
            if (all.isEmpty()) return listOf("Hiện app chưa có dữ liệu phòng để so sánh giá.")
            val min = money(all.minOf { it.pricePerMonthVnd })
            val max = money(all.maxOf { it.pricePerMonthVnd })
            val avg = money(all.map { it.pricePerMonthVnd }.average().toLong())
            val perDistrict = all.groupBy { it.district }.entries.sortedBy { it.key }.joinToString("; ") { (name, ls) ->
                "$name ${money(ls.minOf { it.pricePerMonthVnd })} - ${money(ls.maxOf { it.pricePerMonthVnd })}"
            }
            return listOf(
                "Trên toàn app có ${all.size} phòng, giá từ $min đến $max/tháng, trung bình $avg. Theo khu: $perDistrict. " +
                    "Bạn quan tâm quận nào?",
                "Mặt bằng chung: ${all.size} tin, thấp nhất $min, cao nhất $max, trung bình khoảng $avg/tháng. " +
                    "Chi tiết từng khu: $perDistrict. Bạn muốn xem quận nào?",
                "Mình tổng hợp từ ${all.size} tin trong app: khoảng $min đến $max/tháng (trung bình $avg). " +
                    "Từng khu: $perDistrict. Bạn đang nhắm quận nào?"
            )
        }
        val ls = inDistrict(d, district)
        if (ls.isEmpty()) return noData(district, d)
        val min = money(ls.minOf { it.pricePerMonthVnd })
        val max = money(ls.maxOf { it.pricePerMonthVnd })
        val avg = money(ls.map { it.pricePerMonthVnd }.average().toLong())
        val flag = ls.firstOrNull { it.aiScamFlagged }
            ?.let { " Lưu ý: tin giá ${money(it.pricePerMonthVnd)} bị gắn cờ nghi lừa đảo, đừng cọc trước khi xem phòng." }
            .orEmpty()
        val n = ls.size
        if (n == 1) {
            val l = ls.first()
            return listOf(
                "Hiện app có 1 phòng ở ${district.display}: ${l.title}, giá $min/tháng.$flag",
                "${district.display} đang có đúng 1 tin: ${l.title} với giá $min/tháng.$flag",
                "Dữ liệu trong app cho ${district.display}: 1 phòng duy nhất, $min/tháng (${l.title}).$flag"
            )
        }
        return listOf(
            "Hiện app có $n phòng ở ${district.display}, giá từ $min đến $max/tháng, trung bình khoảng $avg/tháng.$flag",
            "Mình tra trong app: ${district.display} có $n tin, thấp nhất $min, cao nhất $max, trung bình $avg/tháng.$flag",
            "Mặt bằng giá ${district.display}: $min - $max/tháng, trung bình $avg, dựa trên $n tin đang hiển thị.$flag"
        )
    }

    private fun noData(district: District, d: Data): List<String> {
        val list = districtsWithData(d).ifBlank { "chưa có khu nào" }
        return listOf(
            "Hiện app chưa có phòng nào ở ${district.display}. Các khu đang có dữ liệu: $list.",
            "Mình chưa có dữ liệu phòng ở ${district.display}. Bạn thử các khu: $list nhé.",
            "Chưa có tin đăng nào ở ${district.display} trong app. Khu đang có phòng: $list."
        )
    }

    // ---- recommend --------------------------------------------------------------------------------------------

    private fun recommendBodies(d: Data): List<String> {
        val district = d.district
        var pool = d.listings.filter { !it.aiScamFlagged && it.pricePerMonthVnd > 0 }
        if (district != null) {
            pool = pool.filter { normKey(it.district) == district.key }
            if (pool.isEmpty()) return noData(district, d)
        }
        val budget = d.budget
        val within = if (budget != null) pool.filter { it.pricePerMonthVnd <= budget } else pool
        val ranked = (if (budget != null && within.isNotEmpty()) within.sortedByDescending { it.pricePerMonthVnd }
        else pool.sortedBy { it.pricePerMonthVnd }).take(3)
        if (ranked.isEmpty()) return listOf("Hiện app chưa có phòng phù hợp để gợi ý.")
        val where = district?.display ?: "toàn app"
        val note = if (budget != null && within.isEmpty()) {
            " Chưa có phòng nào dưới ${money(budget)}, đây là các phòng gần ngân sách nhất."
        } else if (budget != null) {
            " Đã lọc theo ngân sách khoảng ${money(budget)}."
        } else {
            ""
        }
        val lines = ranked.joinToString("; ") { "${it.title} (${it.district}, ${money(it.pricePerMonthVnd)}/tháng)" }
        return listOf(
            "Gợi ý ở $where: $lines.$note",
            "Mình chọn ${ranked.size} phòng nổi bật ở $where: $lines.$note",
            "Với yêu cầu của bạn ($where), có thể xem: $lines.$note"
        )
    }

    // ---- parsing ----------------------------------------------------------------------------------------------

    private fun detectIntent(norm: String, hasDistrict: Boolean, hasBudget: Boolean): Intent? {
        fun has(vararg kws: String) = kws.any { " $it " in norm }
        return when {
            has("lua dao", "scam", "dat coc", "tien coc", "bat coc", "chuyen coc", "dong coc", "dua coc", "coc truoc", "deposit", "gia mao", "fake", "bi lua", "an toan") -> Intent.SCAM
            has("lam quen", "soan tin", "viet tin", "tin nhan", "nhan tin", "intro", "icebreaker") -> Intent.INTRO
            has(
                "o ghep", "roommate", "roommates", "ban cung phong", "cung phong", "chia tien", "chia chi phi",
                "tien dien", "tien nuoc", "hoa don", "noi quy", "bills", "chia dien"
            ) -> Intent.ROOMMATE
            has("goi y", "de xuat", "recommend", "suggest", "nen thue", "tim phong", "phong nao", "phong tot", "phong re") ->
                Intent.RECOMMEND
            has("gia", "bao nhieu", "price", "rent", "tien phong", "chi phi", "cost", "gia thue") -> Intent.PRICE
            has("cam on", "thanks", "thank", "thank you", "tks", "thank u") -> Intent.THANKS
            has("giup duoc gi", "lam duoc gi", "co the gi", "ban la ai", "what can you", "help", "tro ly") -> Intent.HELP
            norm.trim().split(' ').size <= 5 && norm.trim().split(' ').any { it in GREETINGS } -> Intent.GREETING
            hasBudget -> Intent.RECOMMEND
            else -> null
        }
    }

    private fun parseDistrict(folded: String, norm: String): District? {
        Regex("(?:\\bquan|\\bq|district)\\s*\\.?\\s*(\\d{1,2})\\b").find(folded)?.let {
            val n = it.groupValues[1].toInt()
            return District("quan $n", "Quận $n")
        }
        return NAMED_DISTRICTS.entries.firstOrNull { " ${it.key} " in norm }?.let { District(it.key, it.value) }
    }

    /** "dưới 4 triệu", "3tr", "2,5 trieu" -> VND. */
    private fun parseBudgetVnd(folded: String): Long? {
        val m = Regex("(\\d+(?:[.,]\\d+)?)\\s*(?:tr|trieu|m)\\b").find(folded) ?: return null
        return (m.groupValues[1].replace(',', '.').toDouble() * 1_000_000).toLong()
    }

    /** Same price text as the Listings screen (e.g. "3.4 tr"). */
    private fun money(v: Long): String = ListingFormatters.formatVndCompact(v)

    companion object {
        private val NON_ALNUM = Regex("[^a-z0-9]+")
        private val SPACES = Regex("\\s+")
        private val GREETINGS = setOf("chao", "hello", "hi", "hey", "alo", "hola", "helo")
        private val NAME_STOPWORDS = setOf(
            "ban", "minh", "ai", "nguoi", "mot", "em", "anh", "chi", "co", "chu", "nha", "nay", "do", "nhung", "me"
        )
        private val NAMED_DISTRICTS = mapOf(
            "binh thanh" to "Bình Thạnh", "thu duc" to "Thủ Đức", "go vap" to "Gò Vấp",
            "phu nhuan" to "Phú Nhuận", "tan binh" to "Tân Bình", "binh tan" to "Bình Tân",
            "tan phu" to "Tân Phú", "cu chi" to "Củ Chi", "hoc mon" to "Hóc Môn",
            "binh chanh" to "Bình Chánh", "nha be" to "Nhà Bè", "can gio" to "Cần Giờ"
        )

        /** Lowercase, accent-free, đ -> d; punctuation kept (used for numbers such as "q.5" or "3,5tr"). */
        internal fun fold(text: String): String =
            Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
                .replace('đ', 'd')

        /** Fold plus punctuation removal; the key used to compare district and person names. */
        internal fun normKey(text: String): String =
            fold(text).replace(NON_ALNUM, " ").replace(SPACES, " ").trim()
    }
}
