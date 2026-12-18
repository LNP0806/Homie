package com.homie.app.feature.identity.data.firestore

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.data.firestoreCall
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.AppNotification
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.Report
import com.homie.app.core.model.User
import com.homie.app.core.model.VerificationRequest
import com.homie.app.core.model.VerificationStatus
import com.homie.app.feature.identity.data.BlockedUser
import com.homie.app.feature.identity.data.IdentityAuthRepository
import com.homie.app.feature.identity.data.IdentityProfileRepository
import com.homie.app.feature.identity.data.KycVerificationRepository
import com.homie.app.feature.identity.data.LifestyleProfileRepository
import com.homie.app.feature.identity.data.NotificationRepository
import com.homie.app.feature.identity.data.PrivacyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreIdentityProfileRepository(
    private val db: FirebaseFirestore
) : IdentityProfileRepository {

    override fun observeUser(uid: String): Flow<User?> =
        db.collection(FirestoreCollections.USERS).document(uid).asFlow()

    override suspend fun updateProfile(user: User): AppResult<Unit> = firestoreCall {
        val updated = user.copy(updatedAt = System.currentTimeMillis())
        db.collection(FirestoreCollections.USERS).document(updated.uid).set(updated).await()
    }

    override suspend fun updateAvatar(uid: String, avatarUrl: String): AppResult<Unit> =
        firestoreCall {
            db.collection(FirestoreCollections.USERS).document(uid)
                .update(
                    mapOf(
                        "avatarUrl" to avatarUrl.trim(),
                        "updatedAt" to System.currentTimeMillis()
                    )
                ).await()
        }

    override suspend fun addPhoto(uid: String, photoUrl: String): AppResult<Unit> = firestoreCall {
        val ref = db.collection(FirestoreCollections.USERS).document(uid)
        val user = ref.get().await().toObject(User::class.java)
            ?: throw IllegalStateException("Không tìm thấy người dùng")
        if (user.photoUrls.size >= 6) throw IllegalStateException("Tối đa 6 ảnh")
        ref.update(
            mapOf(
                "photoUrls" to (user.photoUrls + photoUrl.trim()),
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
    }

    override suspend fun removePhoto(uid: String, photoUrl: String): AppResult<Unit> = firestoreCall {
        val ref = db.collection(FirestoreCollections.USERS).document(uid)
        val user = ref.get().await().toObject(User::class.java)
            ?: throw IllegalStateException("Không tìm thấy người dùng")
        ref.update(
            mapOf(
                "photoUrls" to user.photoUrls.filterNot { it == photoUrl },
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
    }

    override suspend fun updateProfileVisibility(uid: String, visible: Boolean): AppResult<Unit> =
        firestoreCall {
            db.collection(FirestoreCollections.USERS).document(uid)
                .update(
                    mapOf(
                        "isProfileVisible" to visible,
                        "updatedAt" to System.currentTimeMillis()
                    )
                ).await()
        }
}

class FirestoreLifestyleProfileRepository(
    private val db: FirebaseFirestore
) : LifestyleProfileRepository {

    override fun observeProfile(uid: String): Flow<LifestyleProfile?> =
        db.collection(FirestoreCollections.LIFESTYLE_PROFILES).document(uid).asFlow()

    override suspend fun saveProfile(profile: LifestyleProfile): AppResult<Unit> = firestoreCall {
        val updated = profile.copy(updatedAt = System.currentTimeMillis())
        db.collection(FirestoreCollections.LIFESTYLE_PROFILES)
            .document(updated.uid)
            .set(updated)
            .await()
    }
}

class FirestoreIdentityAuthRepository(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore
) : IdentityAuthRepository {

    override suspend fun signInWithEmail(email: String, password: String): AppResult<String> =
        firestoreCall {
            val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
            result.user?.uid ?: throw IllegalStateException("Đăng nhập thất bại")
        }

    override suspend fun registerWithEmail(
        displayName: String,
        email: String,
        password: String
    ): AppResult<String> = firestoreCall {
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = result.user?.uid ?: throw IllegalStateException("Đăng ký thất bại")
        val user = User(
            uid = uid,
            email = email.trim(),
            displayName = displayName.trim()
        )
        db.collection(FirestoreCollections.USERS).document(uid).set(user).await()
        uid
    }

    override suspend fun signInWithGoogleDemoOrToken(
        email: String,
        displayName: String
    ): AppResult<String> = firestoreCall {
        val current = auth.currentUser ?: throw IllegalStateException("Vui lòng chọn hoặc đăng nhập tài khoản Google")
        current.uid
    }

    override suspend fun sendEmailVerification(): AppResult<Unit> = firestoreCall {
        val current = auth.currentUser ?: throw IllegalStateException("Chưa đăng nhập")
        current.sendEmailVerification().await()
    }

    override suspend fun sendPasswordReset(email: String): AppResult<Unit> = firestoreCall {
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    override suspend fun changePassword(newPassword: String): AppResult<Unit> = firestoreCall {
        val current = auth.currentUser ?: throw IllegalStateException("Chưa đăng nhập")
        current.updatePassword(newPassword).await()
    }

    override suspend fun deleteAccount(uid: String): AppResult<Unit> = firestoreCall {
        db.collection(FirestoreCollections.USERS).document(uid).delete().await()
        auth.currentUser?.delete()?.await()
    }
}

class FirestoreKycVerificationRepository(
    private val db: FirebaseFirestore
) : KycVerificationRepository {

    override fun observeLatestVerification(uid: String): Flow<VerificationRequest?> =
        db.collection(FirestoreCollections.VERIFICATIONS)
            .whereEqualTo("userId", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(1)
            .asFlow<VerificationRequest>()
            .map { it.firstOrNull() }

    override suspend fun submitVerification(
        request: VerificationRequest
    ): AppResult<VerificationRequest> = firestoreCall {
        val id = request.id.ifBlank { UUID.randomUUID().toString() }
        val saved = request.copy(
            id = id,
            status = VerificationStatus.PENDING,
            createdAt = System.currentTimeMillis()
        )
        db.collection(FirestoreCollections.VERIFICATIONS).document(id).set(saved).await()
        saved
    }
}

class FirestoreNotificationRepository(
    private val db: FirebaseFirestore
) : NotificationRepository {

    override fun observeNotifications(uid: String): Flow<List<AppNotification>> =
        db.collection(FirestoreCollections.NOTIFICATIONS)
            .whereEqualTo("userId", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .asFlow()

    override suspend fun markAsRead(notificationId: String): AppResult<Unit> = firestoreCall {
        db.collection(FirestoreCollections.NOTIFICATIONS)
            .document(notificationId)
            .update("isRead", true)
            .await()
    }

    override suspend fun markAllAsRead(uid: String): AppResult<Unit> = firestoreCall {
        val docs = db.collection(FirestoreCollections.NOTIFICATIONS)
            .whereEqualTo("userId", uid)
            .whereEqualTo("isRead", false)
            .get()
            .await()
        val batch = db.batch()
        docs.documents.forEach { batch.update(it.reference, "isRead", true) }
        batch.commit().await()
    }

    override suspend fun deleteNotification(notificationId: String): AppResult<Unit> = firestoreCall {
        db.collection(FirestoreCollections.NOTIFICATIONS).document(notificationId).delete().await()
    }

    override suspend fun deleteAllNotifications(uid: String): AppResult<Unit> = firestoreCall {
        val docs = db.collection(FirestoreCollections.NOTIFICATIONS)
            .whereEqualTo("userId", uid)
            .get()
            .await()
        val batch = db.batch()
        docs.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
    }
}

class FirestorePrivacyRepository(
    private val db: FirebaseFirestore
) : PrivacyRepository {

    override fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>> =
        db.collection(FirestoreCollections.BLOCKS)
            .whereEqualTo("blockerId", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .asFlow()

    override suspend fun blockUser(
        uid: String,
        targetUserId: String,
        targetName: String,
        reason: String
    ): AppResult<Unit> = firestoreCall {
        val id = "${uid}_${targetUserId}"
        val block = BlockedUser(
            id = id,
            blockerId = uid,
            blockedUserId = targetUserId,
            blockedDisplayName = targetName,
            reason = reason
        )
        db.collection(FirestoreCollections.BLOCKS).document(id).set(block).await()
    }

    override suspend fun unblockUser(blockId: String): AppResult<Unit> = firestoreCall {
        db.collection(FirestoreCollections.BLOCKS).document(blockId).delete().await()
    }

    override suspend fun reportUser(
        reporterId: String,
        targetUserId: String,
        reason: String,
        description: String
    ): AppResult<Unit> = firestoreCall {
        val id = UUID.randomUUID().toString()
        val report = Report(
            id = id,
            reporterId = reporterId,
            targetType = "user",
            targetId = targetUserId,
            reason = reason.trim(),
            description = description.trim()
        )
        db.collection(FirestoreCollections.REPORTS).document(id).set(report).await()
    }
}
