package com.homie.app.feature.identity.data.firestore

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthProvider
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
    private val context: Context,
    private val db: FirebaseFirestore
) : IdentityProfileRepository {

    override fun observeUser(uid: String): Flow<User?> =
        db.collection(FirestoreCollections.USERS).document(uid).asFlow()

    override suspend fun updateProfile(user: User): AppResult<Unit> = firestoreCall {
        val updates = mutableMapOf<String, Any>(
            "displayName" to user.displayName.trim(),
            "schoolOrCompany" to user.schoolOrCompany.trim(),
            "bio" to user.bio.trim(),
            "hobbies" to user.hobbies,
            "updatedAt" to System.currentTimeMillis()
        )
        if (user.gender.isNotBlank()) {
            updates["gender"] = user.gender
        }
        db.collection(FirestoreCollections.USERS).document(user.uid).update(updates).await()
    }

    override suspend fun updateAvatar(uid: String, avatarUrl: String): AppResult<Unit> =
        firestoreCall {
            val resolvedUrl = encodeLocalImageToDataUrl(
                context = context,
                rawUriOrUrl = avatarUrl,
                maxDimensionPx = 384,
                maxBytes = 90_000
            )
            db.collection(FirestoreCollections.USERS).document(uid)
                .update(
                    mapOf(
                        "avatarUrl" to resolvedUrl,
                        "updatedAt" to System.currentTimeMillis()
                    )
                ).await()
        }

    override suspend fun addPhoto(uid: String, photoUrl: String): AppResult<Unit> = firestoreCall {
        val ref = db.collection(FirestoreCollections.USERS).document(uid)
        val user = ref.get().await().toObject(User::class.java)
            ?: throw IllegalStateException("Không tìm thấy người dùng")
        if (user.photoUrls.size >= 6) throw IllegalStateException("Tối đa 6 ảnh")
        val resolvedUrl = encodeLocalImageToDataUrl(
            context = context,
            rawUriOrUrl = photoUrl,
            maxDimensionPx = 480,
            maxBytes = 90_000
        )
        ref.update(
            mapOf(
                "photoUrls" to (user.photoUrls + resolvedUrl),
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

    private suspend fun ensureUserDocument(firebaseUser: FirebaseUser, fallbackName: String = "") {
        val docRef = db.collection(FirestoreCollections.USERS).document(firebaseUser.uid)
        val snapshot = docRef.get().await()
        if (!snapshot.exists()) {
            val user = User(
                uid = firebaseUser.uid,
                email = firebaseUser.email.orEmpty(),
                phoneNumber = firebaseUser.phoneNumber.orEmpty(),
                displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
                    ?: fallbackName.ifBlank {
                        firebaseUser.email?.substringBefore("@")
                            ?: firebaseUser.phoneNumber
                            ?: "Thành viên Homie"
                    },
                avatarUrl = firebaseUser.photoUrl?.toString().orEmpty()
            )
            docRef.set(user).await()
        }
    }

    override suspend fun signInWithEmail(email: String, password: String): AppResult<String> =
        firestoreCall {
            val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: throw IllegalStateException("Đăng nhập thất bại")
            ensureUserDocument(user)
            user.uid
        }

    override suspend fun registerWithEmail(
        displayName: String,
        email: String,
        password: String
    ): AppResult<String> = firestoreCall {
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val firebaseUser = result.user ?: throw IllegalStateException("Đăng ký thất bại")
        val user = User(
            uid = firebaseUser.uid,
            email = email.trim(),
            displayName = displayName.trim()
        )
        db.collection(FirestoreCollections.USERS).document(firebaseUser.uid).set(user).await()
        firebaseUser.uid
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): AppResult<String> =
        firestoreCall {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            val user = result.user ?: throw IllegalStateException("Đăng nhập Google thất bại")
            ensureUserDocument(user)
            user.uid
        }

    override suspend fun signInWithPhoneOtp(verificationId: String, smsCode: String): AppResult<String> =
        firestoreCall {
            val credential = PhoneAuthProvider.getCredential(verificationId, smsCode.trim())
            val result = auth.signInWithCredential(credential).await()
            val user = result.user ?: throw IllegalStateException("Xác thực OTP thất bại")
            ensureUserDocument(user)
            user.uid
        }

    override suspend fun ensureCurrentUserDocument(): AppResult<Unit> = firestoreCall {
        val current = auth.currentUser ?: throw IllegalStateException("Chưa đăng nhập")
        ensureUserDocument(current)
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
        val current = auth.currentUser ?: throw IllegalStateException("Chưa đăng nhập")
        val lastSignIn = current.metadata?.lastSignInTimestamp ?: 0L
        if (lastSignIn > 0L && System.currentTimeMillis() - lastSignIn > 4 * 60 * 1000L) {
            throw IllegalStateException("Vui lòng đăng xuất và đăng nhập lại trước khi xoá tài khoản để xác nhận bảo mật.")
        }
        runCatching {
            db.collection(FirestoreCollections.LIFESTYLE_PROFILES).document(uid).delete().await()
        }
        db.collection(FirestoreCollections.USERS).document(uid).delete().await()
        current.delete().await()
    }
}

class FirestoreKycVerificationRepository(
    private val context: Context,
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
        val frontUrl = encodeLocalImageToDataUrl(
            context = context,
            rawUriOrUrl = request.frontIdImageUrl,
            maxDimensionPx = 640,
            maxBytes = 150_000
        )
        val backUrl = encodeLocalImageToDataUrl(
            context = context,
            rawUriOrUrl = request.backIdImageUrl,
            maxDimensionPx = 640,
            maxBytes = 150_000
        )
        val selfieUrl = encodeLocalImageToDataUrl(
            context = context,
            rawUriOrUrl = request.selfieImageUrl,
            maxDimensionPx = 512,
            maxBytes = 130_000
        )
        val saved = request.copy(
            id = id,
            frontIdImageUrl = frontUrl,
            backIdImageUrl = backUrl,
            selfieImageUrl = selfieUrl,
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
