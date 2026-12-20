package com.homie.app.feature.matching.autopilot

import com.homie.app.navigation.HomieRoutes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the controller needs from the app shell; bound by the navigation host. */
interface AutopilotHost {
    /** Opens [route] (a tab is selected like a tap in the navigation bar). */
    fun navigate(route: String)
    fun currentRoute(): String?

    /** Like the system Back; false when there is nothing to go back to. */
    fun back(): Boolean

    /** Pops back to [route] (not inclusive of anything above it being kept); false when it is not on the back stack. */
    fun popTo(route: String): Boolean

    /**
     * Scrolls the current screen by about one screen height; false when it could not be done. [onGesture] receives the
     * down time of the injected touch before it is dispatched, so the touch observer can tell it from the user's.
     */
    suspend fun scroll(direction: ScrollDirection, onGesture: (downTimeMs: Long) -> Unit): Boolean
}

/**
 * Single-flight conversation: plans a typed message, then runs its steps at once, one at a time with a gap, each
 * step appended to [entries] as a line. Card actions go through [bus] to the Ghép đôi screen's own view model.
 */
class AutopilotController(
    private val planner: AutopilotPlanner,
    private val scope: CoroutineScope,
    private val host: AutopilotHost,
    private val bus: AutopilotCommandBus,
    private val gateway: MatchingGateway = NoMatchingGateway,
    private val drafts: DraftGateway = NoDraftGateway,
    private val modules: ModuleGateway = NoModuleGateway,
    private val stepGapMs: Long = STEP_GAP_MS,
    private val undoWindowMs: Long = UNDO_WINDOW_MS
) {
    private val _entries = MutableStateFlow<List<ChatEntry>>(emptyList())
    val entries: StateFlow<List<ChatEntry>> = _entries.asStateFlow()

    private val _run = MutableStateFlow<AutopilotRun>(AutopilotRun.Idle)
    val run: StateFlow<AutopilotRun> = _run.asStateFlow()

    private val _mood = MutableStateFlow(RobotMood.IDLE)
    val mood: StateFlow<RobotMood> = _mood.asStateFlow()

    /** [inverse] puts a screen setting back; null for a card swipe, which is undone through the Ghép đôi screen. */
    private class UndoToken(val entryId: Long, val name: String, val topCard: String?, val inverse: (() -> Unit)? = null)

    /** The write behind a confirmation card, kept until the user taps Gửi or Hủy; nothing runs before then. */
    private val pendingHeavy = mutableMapOf<Long, suspend () -> GatewayResult>()

    /** The text the current run was started with; steps are checked against it so a wrong guess is never shown as done. */
    private var currentCommand = ""

    /** Set by a step that ended the run by asking the user something (a card or a "which one?" question). */
    private var haltedByQuestion = false

    private var job: Job? = null
    private var moodJob: Job? = null
    private var undoTimer: Job? = null
    private var undoToken: UndoToken? = null
    private var pending: List<AutopilotAction> = emptyList()
    private var pauseRequested = false
    private var nextId = 0L

    /** Down time of the gesture the assistant injected itself; a touch with this time is not the user's. */
    @Volatile
    private var injectedDownTime: Long? = null

    /** Bumped by every send and cancel so a plan that arrives after a cancel is discarded. */
    private var generation = 0

    /** Cancels any active run, clears chat history and timers (used on sign-out / account switch). */
    fun reset() {
        generation++
        pauseRequested = false
        job?.cancel()
        moodJob?.cancel()
        undoTimer?.cancel()
        job = null
        moodJob = null
        undoTimer = null
        undoToken = null
        pending = emptyList()
        pendingHeavy.clear()
        _run.value = AutopilotRun.Idle
        _mood.value = RobotMood.IDLE
        _entries.value = emptyList()
    }

    /** Plans and runs [text]. Ignored when blank or while another message is being planned or run. */
    fun send(text: String) {
        val command = text.trim()
        if (command.isEmpty() || _run.value.isBusy) return
        pauseRequested = false
        val mine = ++generation
        currentCommand = command
        add { ChatEntry.User(it, command) }
        if (ForbiddenZone.matches(command)) {
            reply(ForbiddenZone.REFUSAL, mood = RobotMood.ERROR)
            return
        }
        _run.value = AutopilotRun.Planning(command)
        setMood(RobotMood.WORKING)
        job = scope.launch {
            val result = try {
                planner.plan(command)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                PlanResult.Failed
            }
            if (mine != generation) return@launch
            when (result) {
                is PlanResult.Planned -> onPlanned(result.steps)
                PlanResult.NotUnderstood ->
                    reply(NOT_UNDERSTOOD, AutopilotCatalog.exampleCommands.map { ChatChip(it) }, RobotMood.ERROR)
                PlanResult.NoAi -> reply(NO_AI, mood = RobotMood.ERROR)
                PlanResult.Quota -> reply(QUOTA, mood = RobotMood.ERROR)
                PlanResult.Failed -> reply(AI_ERROR, listOf(ChatChip("Thử lại", command)), RobotMood.ERROR)
            }
        }
    }

    /** "Hủy" while planning: nothing runs and a late plan is discarded. */
    fun cancel() {
        if (_run.value is AutopilotRun.Planning) {
            generation++
            job?.cancel()
            _run.value = AutopilotRun.Idle
            setMood(RobotMood.IDLE)
        }
    }

    /**
     * "Dừng" / "Dừng hẳn": the remaining steps never run. The readiness wait is cancelled at once; a card action
     * already sent finishes, then the stop line is added and input is enabled again (state [AutopilotRun.Stopping]).
     */
    fun stop() {
        val done: Int
        val total: Int
        when (val r = _run.value) {
            is AutopilotRun.Running -> { done = r.step + 1; total = r.total }
            is AutopilotRun.Paused -> { done = r.next; total = r.total }
            is AutopilotRun.Planning -> { cancel(); return }
            is AutopilotRun.Stopping, AutopilotRun.Idle -> return
        }
        val running = job
        running?.cancel()
        pauseRequested = false
        _run.value = AutopilotRun.Stopping(done, total)
        scope.launch {
            running?.join()
            add { ChatEntry.Status(it, "Đã dừng ở bước $done/$total") }
            _run.value = AutopilotRun.Idle
            setMood(RobotMood.IDLE)
        }
    }

    /** "Tiếp tục" after a pause. */
    fun resume() {
        val r = _run.value as? AutopilotRun.Paused ?: return
        pauseRequested = false
        val steps = pending
        job = scope.launch { execute(steps, r.next) }
    }

    /** A touch on the app outside the panel: pauses before the next step, only while steps run. */
    fun onUserTouch(uptimeMillis: Long = -1L) {
        if (_run.value is AutopilotRun.Running && uptimeMillis != injectedDownTime) pauseRequested = true
    }

    /** "Gửi" on a confirmation card: only now is anything written. A failure keeps the card so it can be retried. */
    fun confirm(entryId: Long) {
        val heavy = pendingHeavy[entryId] ?: return
        val state = (entries.value.firstOrNull { it.id == entryId } as? ChatEntry.Confirm)?.state
        if (state != ConfirmState.PENDING && state != ConfirmState.FAILED) return
        updateEntry(entryId) { (it as ChatEntry.Confirm).copy(state = ConfirmState.SENDING, note = "") }
        scope.launch {
            val result = withContext(NonCancellable) { heavy() }
            when (result) {
                is GatewayResult.Done -> {
                    pendingHeavy.remove(entryId)
                    updateEntry(entryId) { (it as ChatEntry.Confirm).copy(state = ConfirmState.DONE, note = "✓ ${result.text}") }
                }
                is GatewayResult.Failed ->
                    updateEntry(entryId) { (it as ChatEntry.Confirm).copy(state = ConfirmState.FAILED, note = result.message) }
            }
        }
    }

    /** "Hủy" on a confirmation card: nothing is written. */
    fun dismiss(entryId: Long) {
        if (pendingHeavy.remove(entryId) == null) return
        updateEntry(entryId) { (it as ChatEntry.Confirm).copy(state = ConfirmState.CANCELLED, note = "Đã hủy, mình không làm gì cả.") }
    }

    /** "Hoàn tác" on the latest card line, within the undo window. */
    fun undo(entryId: Long) {
        if (_run.value.isBusy) return
        val token = undoToken?.takeIf { it.entryId == entryId } ?: return
        token.inverse?.let { inverse ->
            clearUndo()
            inverse()
            updateEntry(entryId) { (it as ChatEntry.Step).copy(text = "↶ Đã hoàn tác: ${token.name}") }
            return
        }
        if (bus.topCardId() != token.topCard) {
            clearUndo()
            return
        }
        clearUndo()
        scope.launch {
            when (val outcome = bus.send(ExplorerKind.UNDO)) {
                is ExplorerOutcome.Done ->
                    updateEntry(entryId) { (it as ChatEntry.Step).copy(text = "↶ Đã hoàn tác: ${token.name}") }
                else -> add { ChatEntry.Assistant(it, failureText(outcome)) }
            }
        }
    }

    /** Label of the last screen the current run opened, so an unsupported ask can say "đã mở X nhưng chưa…". */
    private var lastOpened: String? = null
    private var relatedNavigation = false

    private suspend fun onPlanned(steps: List<AutopilotAction>) {
        lastOpened = null
        // a screen opened beside an "I cannot do that" step is announced as such ("đã mở X nhưng chưa…"), so it needs no match
        relatedNavigation = steps.any { it is AutopilotAction.Unsupported }
        haltedByQuestion = false
        if (steps.all { it is AutopilotAction.Answer }) {
            reply(steps.joinToString("\n") { (it as AutopilotAction.Answer).text }, mood = RobotMood.DONE)
        } else {
            execute(steps, 0)
        }
    }

    private suspend fun execute(steps: List<AutopilotAction>, from: Int) {
        val total = steps.size
        for (i in from until total) {
            if (pauseRequested) {
                pending = steps
                _run.value = AutopilotRun.Paused(i, total)
                return
            }
            _run.value = AutopilotRun.Running(i, total)
            val failure = runStep(steps[i])
            currentCoroutineContext().ensureActive()
            if (haltedByQuestion) {
                // the rest of the plan is dropped: the user's answer starts a new command
                pauseRequested = false
                _run.value = AutopilotRun.Idle
                flashMood(RobotMood.DONE)
                return
            }
            if (failure != null) {
                add { ChatEntry.Status(it, "Đã dừng ở bước ${i + 1}/$total: $failure", isError = true) }
                _run.value = AutopilotRun.Idle
                flashMood(RobotMood.ERROR)
                return
            }
            if (i < total - 1) delay(stepGapMs)
        }
        pauseRequested = false
        _run.value = AutopilotRun.Idle
        flashMood(RobotMood.DONE)
    }

    /** Runs one step, appending its line; returns the failure reason, or null on success. */
    private suspend fun runStep(step: AutopilotAction): String? {
        when (step) {
            is AutopilotAction.Navigate -> {
                val screen = AutopilotCatalog.find(step.screenId)
                if (screen != null && !relatedNavigation && !RequestCheck.screenAsked(screen, step.asked ?: currentCommand)) {
                    // the model's pick does not match what was asked: open nothing and say so
                    add { ChatEntry.Assistant(it, notSureWhich(step.label), listOf(ChatChip("Mở ${step.label}"))) }
                    haltedByQuestion = true
                    return null
                }
                if (step.screenId == "ai_assistant") {
                    add { ChatEntry.Step(it, "✓ Đang mở trò chuyện") }
                } else {
                    host.navigate(step.route)
                    lastOpened = step.label
                    add { ChatEntry.Step(it, "✓ Mở ${step.label}") }
                }
            }
            is AutopilotAction.Unsupported -> {
                val opened = lastOpened
                add { ChatEntry.Assistant(it, if (opened != null) "Mình đã mở $opened nhưng chưa tự ${step.what} được." else "Mình chưa tự ${step.what} được.") }
            }
            is AutopilotAction.Screen -> return runScreenStep(step.command)
            is AutopilotAction.Heavy -> return runHeavyStep(step.request)
            is AutopilotAction.Draft -> return runDraftStep(step.request)
            is AutopilotAction.Module -> return runModuleStep(step.request)
            is AutopilotAction.Answer -> add { ChatEntry.Assistant(it, step.text) }
            is AutopilotAction.Rejected -> {
                add { ChatEntry.Step(it, "Bước không hợp lệ") }
                return step.reason
            }
            AutopilotAction.Back -> {
                if (!host.back()) return NO_BACK
                add { ChatEntry.Step(it, "✓ Quay lại") }
            }
            is AutopilotAction.Scroll -> {
                // a started gesture must end with its UP event, so it is not cancellable
                val scrolled = withContext(NonCancellable) { host.scroll(step.direction) { injectedDownTime = it } }
                if (!scrolled) return CANNOT_SCROLL
                add { ChatEntry.Step(it, if (step.direction == ScrollDirection.DOWN) "✓ Cuộn xuống" else "✓ Cuộn lên") }
            }
            is AutopilotAction.ExplorerAct -> {
                if (host.currentRoute() != HomieRoutes.MATCH_EXPLORER) {
                    host.navigate(HomieRoutes.MATCH_EXPLORER)
                    // the tab's saved state may restore a sub-screen (e.g. a profile) on top of Ghép đôi
                    if (host.currentRoute() != HomieRoutes.MATCH_EXPLORER) host.popTo(HomieRoutes.MATCH_EXPLORER)
                }
                val handler = bus.awaitHandler() ?: return NOT_READY
                // only the actual card command and its line are non-cancellable, so Dừng never leaves a half-recorded step
                val failure = withContext(NonCancellable) {
                    val outcome = handler.handle(step.kind)
                    if (outcome is ExplorerOutcome.Done) {
                        onCardDone(step.kind, outcome, handler.topCardId())
                        null
                    } else {
                        failureText(outcome)
                    }
                }
                if (failure != null) return failure
            }
        }
        return null
    }

    /**
     * Finds the named person and shows a confirmation card; nothing is written here. No match or several matches
     * end the run with a question (the several ones as chips).
     */
    private suspend fun runHeavyStep(request: HeavyRequest): String? {
        if (request.kind == HeavyKind.CREATE_APPOINTMENT) {
            val at = com.homie.app.feature.matching.ui.parseAppointmentTime(request.date, request.time)
            if (at == null || at <= System.currentTimeMillis()) return BAD_APPOINTMENT_TIME
        }
        val people = gateway.candidates(request.kind)
        when (val found = PersonResolver.resolve(request.person, people)) {
            PersonResolver.Resolution.None -> {
                val where = if (request.kind == HeavyKind.ACCEPT_REQUEST || request.kind == HeavyKind.DECLINE_REQUEST) {
                    "trong các lời mời đang chờ"
                } else {
                    "trong danh sách ghép đôi"
                }
                add { ChatEntry.Assistant(it, "Mình không thấy ${request.person} $where.") }
            }
            is PersonResolver.Resolution.Many -> add {
                ChatEntry.Assistant(
                    it,
                    "Bạn muốn nói ${request.person} nào?",
                    found.people.map { p -> ChatChip(p.name, request.asCommand(p.name)) }
                )
            }
            is PersonResolver.Resolution.One -> {
                val (title, body) = request.card(found.person.name)
                val id = add { ChatEntry.Confirm(it, title, body) }
                val person = found.person
                pendingHeavy[id] = { gateway.execute(request, person) }
            }
        }
        haltedByQuestion = true
        return null
    }

    /** Shows a card for a write of the user's own listing or profile; nothing is written until Gửi. */
    private suspend fun runDraftStep(request: DraftRequest): String? =
        when (val checked = ValueGuard.check(request, currentCommand)) {
            is Guarded.Ask -> showPrep(DraftPrep.Ask(checked.text, checked.chips))
            is Guarded.Ok -> showPrep(drafts.prepare(checked.request))
        }

    /** Same for Phòng chung, Nhóm thuê chung and Admin writes; a light toggle runs at once instead. */
    private suspend fun runModuleStep(request: ModuleRequest): String? =
        when (val checked = ValueGuard.check(request, currentCommand)) {
            is Guarded.Ask -> showPrep(DraftPrep.Ask(checked.text, checked.chips))
            is Guarded.Ok -> showPrep(modules.prepare(checked.request))
        }

    private suspend fun showPrep(prep: DraftPrep): String? {
        when (prep) {
            is DraftPrep.Card -> {
                val id = add { ChatEntry.Confirm(it, prep.title, prep.body) }
                pendingHeavy[id] = prep.send
            }
            is DraftPrep.Ask -> add { ChatEntry.Assistant(it, prep.text, prep.chips) }
            is DraftPrep.Light -> {
                val outcome = withContext(NonCancellable) { prep.run() }
                when (val result = outcome.result) {
                    is GatewayResult.Failed -> return result.message
                    is GatewayResult.Done -> {
                        clearUndo()
                        val id = add { ChatEntry.Step(it, "✓ ${result.text}") }
                        outcome.undo?.let { undo -> offerUndo(id, prep.name, null) { scope.launch { undo() } } }
                        return null
                    }
                }
            }
        }
        haltedByQuestion = true
        return null
    }

    private fun notSureWhich(label: String) =
        "Mình chưa chắc «$label» là màn bạn cần nên chưa mở gì cả. Nếu đúng, bấm gợi ý bên dưới, hoặc nói rõ màn hình bạn muốn."

    /** Opens the command's screen if needed, waits for it, and records the line only after the screen confirmed the change. */
    private suspend fun runScreenStep(command: ScreenCommand): String? {
        if (command is ScreenCommand.SelectTab && !RequestCheck.tabAsked(command.tab, currentCommand)) {
            add { ChatEntry.Assistant(it, "Mình chưa chắc bạn muốn tab «${command.tab.label}» nên chưa chuyển. Nếu đúng, bấm gợi ý bên dưới.", listOf(ChatChip("Chuyển sang tab ${command.tab.label}"))) }
            haltedByQuestion = true
            return null
        }
        if (command is ScreenCommand.SaveListing && host.currentRoute() != command.route) return OPEN_LISTING_FIRST
        if (host.currentRoute() != command.route) {
            host.navigate(command.route)
            lastOpened = AutopilotCatalog.screens.firstOrNull { it.route == command.route }?.label
        }
        val handler = bus.awaitScreen(command.route) ?: return SCREEN_NOT_READY
        return withContext(NonCancellable) {
            when (val outcome = handler.handle(command)) {
                is ScreenOutcome.Failed -> outcome.message
                is ScreenOutcome.Done -> {
                    clearUndo()
                    val id = add { ChatEntry.Step(it, "✓ ${outcome.text}") }
                    outcome.undo?.let { offerUndo(id, command.title(), null, it) }
                    null
                }
            }
        }
    }

    private fun onCardDone(kind: ExplorerKind, outcome: ExplorerOutcome.Done, topCard: String?) {
        val tail = "${outcome.name} · ${outcome.percent}% hợp"
        when (kind) {
            ExplorerKind.UNDO -> {
                clearUndo()
                add { ChatEntry.Step(it, if (outcome.name.isBlank()) "↶ Đã hoàn tác" else "↶ Đã hoàn tác: ${outcome.name}") }
            }
            ExplorerKind.OPEN_PROFILE -> add { ChatEntry.Step(it, "✓ Mở hồ sơ ${outcome.name}") }
            else -> {
                clearUndo()
                val verb = when (kind) {
                    ExplorerKind.LIKE -> "Đã thích"
                    ExplorerKind.PASS -> "Bỏ qua"
                    else -> "Siêu thích"
                }
                val id = add { ChatEntry.Step(it, "✓ $verb $tail") }
                if (outcome.matched) add { ChatEntry.Step(it, "🎉 Ghép đôi với ${outcome.name}!") } else offerUndo(id, outcome.name, topCard, null)
            }
        }
    }

    private fun failureText(outcome: ExplorerOutcome): String = when (outcome) {
        ExplorerOutcome.NoCards -> NO_CARDS
        ExplorerOutcome.NotReady -> NOT_READY
        is ExplorerOutcome.Failed -> outcome.message
        is ExplorerOutcome.Done -> ""
    }

    private fun offerUndo(entryId: Long, name: String, topCard: String?, inverse: (() -> Unit)?) {
        undoToken = UndoToken(entryId, name, topCard, inverse)
        updateEntry(entryId) { (it as ChatEntry.Step).copy(undoable = true) }
        undoTimer = scope.launch {
            var waited = 0L
            while (waited < undoWindowMs) {
                delay(UNDO_POLL_MS)
                waited += UNDO_POLL_MS
                // the user swiped by hand: this line is no longer the last swipe, so its undo would hit another card
                if (inverse == null && bus.topCardId() != topCard) break
            }
            if (undoToken?.entryId == entryId) clearUndo()
        }
    }

    private fun clearUndo() {
        undoTimer?.cancel()
        undoToken?.let { token -> updateEntry(token.entryId) { (it as ChatEntry.Step).copy(undoable = false) } }
        undoToken = null
    }

    private fun reply(text: String, chips: List<ChatChip> = emptyList(), mood: RobotMood) {
        add { ChatEntry.Assistant(it, text, chips) }
        _run.value = AutopilotRun.Idle
        flashMood(mood)
    }

    private fun add(build: (Long) -> ChatEntry): Long {
        val id = nextId++
        _entries.update { it + build(id) }
        return id
    }

    private fun updateEntry(id: Long, transform: (ChatEntry) -> ChatEntry) {
        _entries.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private fun setMood(mood: RobotMood) {
        moodJob?.cancel()
        _mood.value = mood
    }

    /** DONE (about 1 s) and ERROR (about 1.5 s) fall back to IDLE by themselves. */
    private fun flashMood(mood: RobotMood) {
        setMood(mood)
        moodJob = scope.launch {
            delay(if (mood == RobotMood.ERROR) 1_500L else 1_000L)
            _mood.value = RobotMood.IDLE
        }
    }

    companion object {
        const val STEP_GAP_MS = 600L
        const val UNDO_WINDOW_MS = 5_000L
        const val UNDO_POLL_MS = 250L
        const val NOT_UNDERSTOOD = "Mình chưa hiểu yêu cầu này."
        const val NO_AI = "Chưa có khoá AI nên mình chưa làm được."
        const val QUOTA = "Hết lượt AI hôm nay, thử lại sau."
        const val AI_ERROR = "AI đang lỗi, thử lại nhé."
        const val NO_BACK = "Không còn màn để quay lại"
        const val NO_CARDS = "Hết người để lướt"
        const val NOT_READY = "Màn Ghép đôi chưa sẵn sàng"
        const val BAD_APPOINTMENT_TIME = "Ngày giờ hẹn chưa hợp lệ hoặc đã qua (dd/MM/yyyy, HH:mm)."
        const val SCREEN_NOT_READY = "Màn hình chưa sẵn sàng, thử lại nhé."
        const val OPEN_LISTING_FIRST = "Bạn mở tin muốn lưu trước nhé, mình chưa tự chọn tin được."
        const val CANNOT_SCROLL = "Không cuộn được màn này."
    }
}
