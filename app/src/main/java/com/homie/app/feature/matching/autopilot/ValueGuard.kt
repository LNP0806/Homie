package com.homie.app.feature.matching.autopilot

/** Outcome of [ValueGuard]: the request to go on with (invented values removed), or a question for the user. */
sealed interface Guarded<out T> {
    data class Ok<T>(val request: T) : Guarded<T>
    data class Ask(val text: String, val chips: List<ChatChip> = emptyList()) : Guarded<Nothing>
}

/**
 * Stops a number the user never said from reaching a card. The model sometimes fills a field it was not told (an edit
 * of a listing's title came back with a price of 10.000.000đ), so every amount, area, count and weekday of a request
 * must appear in the typed command or be derivable from it ("1tr2" = 1.200.000, "ba triệu" = 3.000.000). A value that
 * does not is dropped; when the request cannot go on without it, the user is asked instead. Checks are deliberately
 * lenient about spelling and strict about numbers: a false alarm costs one question, an invented value costs a wrong write.
 */
object ValueGuard {

    private val amountToken = Regex("""\d+(?:[.,]\d+)*\s*(?:(?:trieu|tr|m|k|nghin|ngan)(?:\s*ruoi|\d+)?)?""")
    private val plainToken = Regex("""\d+(?:[.,]\d+)?""")
    private val spokenDigits = mapOf(
        "mot" to 1, "hai" to 2, "ba" to 3, "bon" to 4, "tu" to 4, "nam" to 5, "sau" to 6, "bay" to 7, "tam" to 8, "chin" to 9, "muoi" to 10
    )
    private val spokenDigitAlt = spokenDigits.keys.joinToString("|")
    private val hundredThousands = Regex("""\b($spokenDigitAlt)\s+tram\s+(nghin|ngan|k)\b""")
    private val spokenAmount = Regex("""\b($spokenDigitAlt)\s+(trieu|nghin|ngan)\b""")
    private val spokenCount = Regex("""\b($spokenDigitAlt)\b""")

    private fun normalized(command: String): String {
        val folded = command.foldVi()
        return folded
            .replace(hundredThousands) { "${spokenDigits.getValue(it.groupValues[1])}00k" }
            .replace(spokenAmount) { "${spokenDigits.getValue(it.groupValues[1])}${if (it.groupValues[2] == "trieu") "tr" else "k"}" }
    }

    /**
     * Every money amount (VND) the command says or implies. A bare number below 1000 says nothing about money ("Quận 3",
     * "ở 4 người"), so it is not an amount; the user has to give a unit ("3 triệu", "600k") or the full figure.
     */
    fun amountsSaid(command: String): Set<Long> {
        val text = normalized(command)
        val out = mutableSetOf<Long>()
        amountToken.findAll(text).forEach { token ->
            val raw = token.value.trim()
            val bareSmall = raw.all { it.isDigit() } && (raw.toLongOrNull() ?: Long.MAX_VALUE) < 1_000
            if (!bareSmall) SearchFilterMapper.parseVnd(raw)?.let(out::add)
        }
        return out
    }

    /** Every plain number in the command (areas, counts), as typed or spelled in words. */
    fun numbersSaid(command: String): Set<Double> {
        val text = command.foldVi()
        val out = mutableSetOf<Double>()
        plainToken.findAll(text).forEach { m ->
            m.value.replace(',', '.').toDoubleOrNull()?.let(out::add)
            m.value.filter { it.isDigit() }.toDoubleOrNull()?.let(out::add)
        }
        spokenCount.findAll(text).forEach { out += spokenDigits.getValue(it.groupValues[1]).toDouble() }
        return out
    }

    fun amountSaid(command: String, value: Long): Boolean = value in amountsSaid(command)

    fun numberSaid(command: String, value: Double): Boolean = numbersSaid(command).any { kotlin.math.abs(it - value) < 1e-9 }

    private val weekdayWords = mapOf(
        1 to listOf("thu 2", "thu hai", "t2"),
        2 to listOf("thu 3", "thu ba", "t3"),
        3 to listOf("thu 4", "thu tu", "t4"),
        4 to listOf("thu 5", "thu nam", "t5"),
        5 to listOf("thu 6", "thu sau", "t6"),
        6 to listOf("thu 7", "thu bay", "t7"),
        7 to listOf("chu nhat", "cn")
    )

    /** True when the command names weekday [day] (1 = Monday .. 7 = Sunday). */
    fun weekdaySaid(command: String, day: Int): Boolean {
        val text = " ${command.foldVi().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()} "
        return weekdayWords[day].orEmpty().any { " $it " in text }
    }

    fun check(request: DraftRequest, command: String): Guarded<DraftRequest> = when (request) {
        is DraftRequest.CreateListing -> {
            val missing = listOfNotNull(
                "giá thuê mỗi tháng".takeIf { !amountSaid(command, request.priceVnd) },
                "diện tích (m²)".takeIf { !numberSaid(command, request.areaSqm) }
            )
            if (missing.isEmpty()) Guarded.Ok(request) else Guarded.Ask("Để đăng tin mình cần thêm ${missing.joinToString(", ")}.")
        }
        is DraftRequest.EditListing -> {
            val cleaned = request.copy(priceVnd = request.priceVnd?.takeIf { amountSaid(command, it) })
            if (cleaned.priceVnd == null && cleaned.newTitle == null && cleaned.status == null) {
                Guarded.Ask("Bạn muốn đổi giá tin thành bao nhiêu?")
            } else {
                Guarded.Ok(cleaned)
            }
        }
        is DraftRequest.EditProfile -> {
            val cleaned = request.copy(
                minBudgetVnd = request.minBudgetVnd?.takeIf { amountSaid(command, it) },
                maxBudgetVnd = request.maxBudgetVnd?.takeIf { amountSaid(command, it) }
            )
            if (cleaned.isEmpty) Guarded.Ask("Bạn muốn ngân sách bao nhiêu mỗi tháng?") else Guarded.Ok(cleaned)
        }
    }

    fun check(request: ModuleRequest, command: String): Guarded<ModuleRequest> = when (request) {
        is ColivingRequest.AddExpense ->
            if (request.amountVnd != null && amountSaid(command, request.amountVnd)) Guarded.Ok(request)
            else Guarded.Ask("Khoản “${request.title}” bao nhiêu tiền? Bạn nói số tiền giúp mình nhé.")
        is ColivingRequest.AddChore -> {
            // the weekday comes from the user's words, not from the model's number (it often reads "Thứ 4" as 4)
            val said = (1..7).filter { weekdaySaid(command, it) }
            when {
                said.size == 1 -> Guarded.Ok(request.copy(dayOfWeek = said.single()))
                request.dayOfWeek in said -> Guarded.Ok(request)
                else -> Guarded.Ask("Việc “${request.title}” vào thứ mấy trong tuần?", weekdayChips(command))
            }
        }
        is SquadRequest.Create -> {
            val max = request.maxMembers
            Guarded.Ok(if (max != null && !numberSaid(command, max.toDouble())) request.copy(maxMembers = null) else request)
        }
        else -> Guarded.Ok(request)
    }

    /** Chips that resend [command] with a weekday added. */
    private fun weekdayChips(command: String): List<ChatChip> =
        listOf("thứ 2", "thứ 3", "thứ 4", "thứ 5", "thứ 6", "thứ 7", "chủ nhật").map { ChatChip(it, "$command vào $it") }
}
