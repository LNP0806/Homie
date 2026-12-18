package com.homie.app.feature.listings.data.fake

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Report
import com.homie.app.feature.listings.data.ReportHistoryRepository
import com.homie.app.feature.listings.model.ViewHistoryEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeReportHistoryRepository internal constructor(
    private val clock: () -> Long
) : ReportHistoryRepository {

    @Inject
    constructor() : this({ System.currentTimeMillis() })

    private val historyState = MutableStateFlow(FakeListingsSeed.viewHistory)
    private val reportsState = MutableStateFlow(FakeListingsSeed.reports)

    override fun observeViewHistory(userId: String): Flow<List<ViewHistoryEntry>> =
        historyState.map { list ->
            list.filter { it.userId == userId }
                .sortedByDescending { it.viewedAt }
        }

    override fun observeMyReports(userId: String): Flow<List<Report>> =
        reportsState.map { list ->
            list.filter { it.reporterId == userId }
                .sortedByDescending { it.createdAt }
        }

    override suspend fun recordView(userId: String, listingId: String): AppResult<Unit> {
        if (userId.isBlank() || listingId.isBlank()) return AppResult.Success(Unit)
        val docId = "${userId}_$listingId"
        val entry = ViewHistoryEntry(
            id = docId,
            userId = userId,
            listingId = listingId,
            viewedAt = clock()
        )
        historyState.update { list ->
            listOf(entry) + list.filterNot { it.id == docId }
        }
        return AppResult.Success(Unit)
    }

    override suspend fun removeHistoryEntry(userId: String, listingId: String): AppResult<Unit> {
        val docId = "${userId}_$listingId"
        historyState.update { list -> list.filterNot { it.id == docId } }
        return AppResult.Success(Unit)
    }

    override suspend fun clearHistory(userId: String): AppResult<Unit> {
        historyState.update { list -> list.filterNot { it.userId == userId } }
        return AppResult.Success(Unit)
    }

    override suspend fun submitReport(
        reporterId: String,
        listingId: String,
        reason: String,
        description: String,
        evidenceUris: List<String>
    ): AppResult<Report> {
        if (reporterId.isBlank()) return AppResult.Error("Bạn chưa đăng nhập")
        if (listingId.isBlank()) return AppResult.Error("Vui lòng chọn tin đăng cần báo cáo")
        if (reason.isBlank()) return AppResult.Error("Vui lòng chọn lý do báo cáo")
        if (description.isBlank()) return AppResult.Error("Vui lòng mô tả chi tiết dấu hiệu vi phạm")

        val report = Report(
            id = "report_${UUID.randomUUID().toString().take(8)}",
            reporterId = reporterId,
            targetType = "listing",
            targetId = listingId,
            reason = reason.trim(),
            description = description.trim(),
            evidenceUrls = evidenceUris,
            status = "open",
            adminActionLog = "Đã tiếp nhận báo cáo, chờ quản trị viên kiểm tra",
            createdAt = clock()
        )
        reportsState.update { listOf(report) + it }
        return AppResult.Success(report)
    }
}
