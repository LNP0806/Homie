package com.homie.app.feature.matching.autopilot

import com.homie.app.feature.listings.model.ListingFilterCriteria
import kotlinx.coroutines.delay

/**
 * Applies a room search to the Tìm kiếm & bộ lọc screen's own view model, so the screen shows the filter and its
 * results exactly as if the user had set it. [criteria] and [resultCount] read the screen's current state.
 */
class SearchCommandHandler(
    private val ready: () -> Boolean,
    private val criteria: () -> ListingFilterCriteria,
    private val resultCount: () -> Int,
    private val apply: (ListingFilterCriteria) -> Unit,
    private val settleWaitMs: Long = SETTLE_WAIT_MS
) : ScreenHandler {

    override fun isReady(): Boolean = ready()

    override suspend fun handle(command: ScreenCommand): ScreenOutcome {
        val search = command as? ScreenCommand.SearchRooms ?: return ScreenOutcome.Failed(SettingsCommandHandler.WRONG_SCREEN)
        val before = criteria()
        val target = SearchFilterMapper.toCriteria(search.spec)
        apply(target)
        var waited = 0L
        while (waited < settleWaitMs && criteria() != target) {
            delay(POLL_MS)
            waited += POLL_MS
        }
        if (criteria() != target) return ScreenOutcome.Failed("Chưa áp dụng được bộ lọc, thử lại nhé.")
        return ScreenOutcome.Done(summary(search.spec, resultCount()), undo = { apply(before) })
    }

    companion object {
        const val SETTLE_WAIT_MS = 1_500L
        private const val POLL_MS = 50L

        fun summary(spec: SearchSpec, count: Int): String {
            val parts = buildList {
                if (spec.districts.isNotEmpty()) add(spec.districts.joinToString(", "))
                if (spec.roomTypes.isNotEmpty()) add(spec.roomTypes.joinToString(", ") { SearchFilterMapper.roomTypeLabel(it) })
                if (spec.amenities.isNotEmpty()) add(spec.amenities.joinToString(", "))
                spec.keyword?.let { add("“$it”") }
                when {
                    spec.minPriceVnd != null && spec.maxPriceVnd != null ->
                        add("${SearchFilterMapper.formatVnd(spec.minPriceVnd)}–${SearchFilterMapper.formatVnd(spec.maxPriceVnd)}đ/tháng")
                    spec.maxPriceVnd != null -> add("≤ ${SearchFilterMapper.formatVnd(spec.maxPriceVnd)}đ/tháng")
                    spec.minPriceVnd != null -> add("≥ ${SearchFilterMapper.formatVnd(spec.minPriceVnd)}đ/tháng")
                }
            }
            val head = if (parts.isEmpty()) "Đã mở tìm kiếm" else "Đã lọc: ${parts.joinToString(" · ")}"
            val unknown = if (spec.unknownDistricts.isEmpty()) "" else
                " (chưa có khu vực ${spec.unknownDistricts.joinToString(", ")} trong bộ lọc)"
            return "$head · $count tin khớp$unknown"
        }
    }
}
