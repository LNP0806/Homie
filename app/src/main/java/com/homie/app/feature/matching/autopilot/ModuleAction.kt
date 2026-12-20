package com.homie.app.feature.matching.autopilot

/**
 * A write in another module (Phòng chung / Chia chi phí / Việc nhà / Thỏa thuận, Nhóm thuê chung, Admin). Each one waits
 * for [Gửi] on a card, except a light toggle that runs at once; the gateways only call that module's existing repositories.
 */
sealed interface ModuleRequest

/** Reads what is needed and builds the card, the question or the light step; never writes before the user taps Gửi. */
interface ModuleGateway {
    suspend fun prepare(request: ModuleRequest): DraftPrep
}

/** Used where no gateway is wired (previews, older tests). */
object NoModuleGateway : ModuleGateway {
    override suspend fun prepare(request: ModuleRequest): DraftPrep = DraftPrep.Ask("Chưa làm được việc này.")
}

/** Whole words of a title without case, diacritics or punctuation, so a title typed back from a chip still matches. */
internal fun String.titleWords(): Set<String> = foldVi().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.toSet()

/** Picks the items whose title holds every typed word; an empty [typed] matches all. */
internal fun <T> List<T>.matchingTitle(typed: String, title: (T) -> String): List<T> {
    val words = typed.titleWords()
    if (words.isEmpty()) return this
    val exact = filter { title(it).foldVi() == typed.foldVi() }
    if (exact.size == 1) return exact
    return filter { title(it).titleWords().containsAll(words) }
}

internal fun asResult(outcome: com.homie.app.core.domain.AppResult<*>, done: String): GatewayResult = when (outcome) {
    is com.homie.app.core.domain.AppResult.Success -> GatewayResult.Done(done)
    is com.homie.app.core.domain.AppResult.Error -> GatewayResult.Failed(outcome.message)
    com.homie.app.core.domain.AppResult.Loading -> GatewayResult.Failed("Chưa hoàn tất, thử lại nhé.")
}

/** Sends a [ModuleRequest] to the gateway of its module. */
class RepositoryModuleGateway @javax.inject.Inject constructor(
    private val coliving: RepositoryColivingGateway,
    private val squad: RepositorySquadGateway,
    private val admin: RepositoryAdminGateway
) : ModuleGateway {
    override suspend fun prepare(request: ModuleRequest): DraftPrep = when (request) {
        is ColivingRequest -> coliving.prepare(request)
        is SquadRequest -> squad.prepare(request)
        is AdminRequest -> admin.prepare(request)
    }
}
