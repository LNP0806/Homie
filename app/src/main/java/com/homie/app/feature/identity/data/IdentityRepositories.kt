package com.homie.app.feature.identity.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.AppNotification
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.User
import com.homie.app.core.model.VerificationRequest
import kotlinx.coroutines.flow.Flow

interface IdentityProfileRepository {
    fun observeUser(uid: String): Flow<User?>
    suspend fun updateProfile(user: User): AppResult<Unit>
    suspend fun updateAvatar(uid: String, avatarUrl: String): AppResult<Unit>
    suspend fun addPhoto(uid: String, photoUrl: String): AppResult<Unit>
    suspend fun removePhoto(uid: String, photoUrl: String): AppResult<Unit>
    suspend fun updateProfileVisibility(uid: String, visible: Boolean): AppResult<Unit>
}

interface LifestyleProfileRepository {
    fun observeProfile(uid: String): Flow<LifestyleProfile?>
    suspend fun saveProfile(profile: LifestyleProfile): AppResult<Unit>
}

interface IdentityAuthRepository {
    suspend fun signInWithEmail(email: String, password: String): AppResult<String>
    suspend fun registerWithEmail(displayName: String, email: String, password: String): AppResult<String>
    suspend fun signInWithGoogleIdToken(idToken: String): AppResult<String>
    suspend fun signInWithPhoneOtp(verificationId: String, smsCode: String): AppResult<String>
    suspend fun ensureCurrentUserDocument(): AppResult<Unit> = AppResult.Success(Unit)
    suspend fun sendEmailVerification(): AppResult<Unit>
    suspend fun sendPasswordReset(email: String): AppResult<Unit>
    suspend fun changePassword(newPassword: String): AppResult<Unit>
    suspend fun deleteAccount(uid: String): AppResult<Unit>
}

interface KycVerificationRepository {
    fun observeLatestVerification(uid: String): Flow<VerificationRequest?>
    suspend fun submitVerification(request: VerificationRequest): AppResult<VerificationRequest>
}

interface NotificationRepository {
    fun observeNotifications(uid: String): Flow<List<AppNotification>>
    suspend fun markAsRead(notificationId: String): AppResult<Unit>
    suspend fun markAllAsRead(uid: String): AppResult<Unit>
    suspend fun deleteNotification(notificationId: String): AppResult<Unit>
    suspend fun deleteAllNotifications(uid: String): AppResult<Unit>
}

interface PrivacyRepository {
    fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>>
    suspend fun blockUser(uid: String, targetUserId: String, targetName: String, reason: String): AppResult<Unit>
    suspend fun unblockUser(blockId: String): AppResult<Unit>
    suspend fun reportUser(reporterId: String, targetUserId: String, reason: String, description: String): AppResult<Unit>
}
