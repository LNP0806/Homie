package com.homie.app.feature.listings.data.firestore

import android.net.Uri
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.data.firestoreCall
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Report
import com.homie.app.feature.listings.data.ReportHistoryRepository
import com.homie.app.feature.listings.model.ViewHistoryEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreReportHistoryRepository(
    private val firestore: FirebaseFirestore?,
    private val storage: FirebaseStorage?
) : ReportHistoryRepository {

    private fun historyRef() = firestore?.collection(FirestoreCollections.VIEW_HISTORY)
    private fun reportsRef() = firestore?.collection(FirestoreCollections.REPORTS)

    override fun observeViewHistory(userId: String): Flow<List<ViewHistoryEntry>> {
        val ref = historyRef() ?: return flowOf(emptyList())
        return ref.whereEqualTo("userId", userId)
            .asFlow<ViewHistoryEntry>()
            .map { list -> list.sortedByDescending { it.viewedAt } }
    }

    override fun observeMyReports(userId: String): Flow<List<Report>> {
        val ref = reportsRef() ?: return flowOf(emptyList())
        return ref.whereEqualTo("reporterId", userId)
            .asFlow<Report>()
            .map { list -> list.sortedByDescending { it.createdAt } }
    }

    override suspend fun recordView(userId: String, listingId: String): AppResult<Unit> = firestoreCall {
        val ref = requireNotNull(historyRef()) { "Firestore chưa được cấu hình" }
        val docId = "${userId}_$listingId"
        val entry = ViewHistoryEntry(
            id = docId,
            userId = userId,
            listingId = listingId,
            viewedAt = System.currentTimeMillis()
        )
        ref.document(docId).set(entry).await()
    }

    override suspend fun removeHistoryEntry(userId: String, listingId: String): AppResult<Unit> = firestoreCall {
        val ref = requireNotNull(historyRef()) { "Firestore chưa được cấu hình" }
        ref.document("${userId}_$listingId").delete().await()
    }

    override suspend fun clearHistory(userId: String): AppResult<Unit> = firestoreCall {
        val ref = requireNotNull(historyRef()) { "Firestore chưa được cấu hình" }
        val batch = requireNotNull(firestore).batch()
        val docs = ref.whereEqualTo("userId", userId).get().await()
        docs.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
    }

    override suspend fun submitReport(
        reporterId: String,
        listingId: String,
        reason: String,
        description: String,
        evidenceUris: List<String>
    ): AppResult<Report> = firestoreCall {
        val ref = requireNotNull(reportsRef()) { "Firestore chưa được cấu hình" }
        require(listingId.isNotBlank()) { "Vui lòng chọn tin đăng cần báo cáo" }
        require(reason.isNotBlank()) { "Vui lòng chọn lý do báo cáo" }
        require(description.isNotBlank()) { "Vui lòng mô tả chi tiết dấu hiệu vi phạm" }

        val doc = ref.document()
        val uploadedUrls = mutableListOf<String>()
        // Storage is touched only when a local file must be uploaded, so reporting without evidence never needs a bucket.
        val storageRef by lazy {
            try {
                checkNotNull(storage) { "storage unavailable" }.reference
            } catch (e: IllegalStateException) {
                throw IllegalStateException("Chưa thể tải ảnh lên: dịch vụ lưu trữ ảnh chưa sẵn sàng", e)
            }
        }
        evidenceUris.take(5).forEachIndexed { idx, rawUri ->
            if (rawUri.startsWith("http://") || rawUri.startsWith("https://")) {
                uploadedUrls += rawUri
            } else {
                val fileRef = storageRef.child("reports/${doc.id}/${idx}_${UUID.randomUUID()}.jpg")
                fileRef.putFile(Uri.parse(rawUri)).await()
                uploadedUrls += fileRef.downloadUrl.await().toString()
            }
        }

        val payload = Report(
            id = doc.id,
            reporterId = reporterId,
            targetType = "listing",
            targetId = listingId,
            reason = reason.trim(),
            description = description.trim(),
            evidenceUrls = uploadedUrls,
            status = "open",
            adminActionLog = "Đã tiếp nhận báo cáo, chờ quản trị viên kiểm tra",
            createdAt = System.currentTimeMillis()
        )
        doc.set(payload).await()
        payload
    }
}
