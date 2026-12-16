package com.homie.app.feature.listings.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Report
import com.homie.app.feature.listings.model.ViewHistoryEntry
import kotlinx.coroutines.flow.Flow

interface ReportHistoryRepository {
    fun observeViewHistory(userId: String): Flow<List<ViewHistoryEntry>>
    fun observeMyReports(userId: String): Flow<List<Report>>

    suspend fun recordView(userId: String, listingId: String): AppResult<Unit>
    suspend fun removeHistoryEntry(userId: String, listingId: String): AppResult<Unit>
    suspend fun clearHistory(userId: String): AppResult<Unit>
    suspend fun submitReport(
        reporterId: String,
        listingId: String,
        reason: String,
        description: String,
        evidenceUris: List<String>
    ): AppResult<Report>
}
