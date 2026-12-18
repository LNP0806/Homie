package com.homie.app.feature.identity.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.AppNotification
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.User
import com.homie.app.core.model.VerificationRequest
import com.homie.app.feature.identity.data.BlockedUser
import com.homie.app.feature.identity.data.IdentityAuthRepository
import com.homie.app.feature.identity.data.IdentityProfileRepository
import com.homie.app.feature.identity.data.KycVerificationRepository
import com.homie.app.feature.identity.data.LifestyleProfileRepository
import com.homie.app.feature.identity.data.NotificationRepository
import com.homie.app.feature.identity.data.PrivacyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeIdentityProfileRepository @Inject constructor(
    private val store: FakeIdentityStore
) : IdentityProfileRepository {

    override fun observeUser(uid: String): Flow<User?> =
        store.users.map { list -> list.firstOrNull { it.uid == uid } }

    override suspend fun updateProfile(user: User): AppResult<Unit> {
        store.upsertUser(user.copy(updatedAt = System.currentTimeMillis()))
        return AppResult.Success(Unit)
    }

    override suspend fun updateAvatar(uid: String, avatarUrl: String): AppResult<Unit> {
        val trimmed = avatarUrl.trim()
        if (trimmed.isBlank()) return AppResult.Error("Ảnh đại diện không hợp lệ")
        val current = store.users.value.firstOrNull { it.uid == uid }
            ?: return AppResult.Error("Không tìm thấy người dùng")
        store.upsertUser(current.copy(avatarUrl = trimmed, updatedAt = System.currentTimeMillis()))
        return AppResult.Success(Unit)
    }

    override suspend fun addPhoto(uid: String, photoUrl: String): AppResult<Unit> {
        val trimmed = photoUrl.trim()
        if (trimmed.isBlank()) return AppResult.Error("URL ảnh không được để trống")
        val current = store.users.value.firstOrNull { it.uid == uid }
            ?: return AppResult.Error("Không tìm thấy người dùng")
        if (current.photoUrls.size >= 6) return AppResult.Error("Tối đa 6 ảnh trong bộ sưu tập")
        store.upsertUser(
            current.copy(
                photoUrls = current.photoUrls + trimmed,
                updatedAt = System.currentTimeMillis()
            )
        )
        return AppResult.Success(Unit)
    }

    override suspend fun removePhoto(uid: String, photoUrl: String): AppResult<Unit> {
        val current = store.users.value.firstOrNull { it.uid == uid }
            ?: return AppResult.Error("Không tìm thấy người dùng")
        store.upsertUser(
            current.copy(
                photoUrls = current.photoUrls.filterNot { it == photoUrl },
                updatedAt = System.currentTimeMillis()
            )
        )
        return AppResult.Success(Unit)
    }

    override suspend fun updateProfileVisibility(uid: String, visible: Boolean): AppResult<Unit> {
        val current = store.users.value.firstOrNull { it.uid == uid }
            ?: return AppResult.Error("Không tìm thấy người dùng")
        store.upsertUser(
            current.copy(
                isProfileVisible = visible,
                updatedAt = System.currentTimeMillis()
            )
        )
        return AppResult.Success(Unit)
    }
}

@Singleton
class FakeLifestyleProfileRepository @Inject constructor(
    private val store: FakeIdentityStore
) : LifestyleProfileRepository {

    override fun observeProfile(uid: String): Flow<LifestyleProfile?> =
        store.lifestyleProfiles.map { list -> list.firstOrNull { it.uid == uid } }

    override suspend fun saveProfile(profile: LifestyleProfile): AppResult<Unit> {
        store.upsertLifestyleProfile(profile.copy(updatedAt = System.currentTimeMillis()))
        return AppResult.Success(Unit)
    }
}

@Singleton
class FakeIdentityAuthRepository @Inject constructor(
    private val store: FakeIdentityStore
) : IdentityAuthRepository {

    override suspend fun signInWithEmail(email: String, password: String): AppResult<String> {
        if (email.isBlank() || !email.contains("@")) {
            return AppResult.Error("Email không hợp lệ")
        }
        if (password.length < 6) {
            return AppResult.Error("Mật khẩu phải có ít nhất 6 ký tự")
        }
        return AppResult.Success(DEMO_USER_ID)
    }

    override suspend fun registerWithEmail(
        displayName: String,
        email: String,
        password: String
    ): AppResult<String> {
        if (displayName.isBlank()) return AppResult.Error("Vui lòng nhập họ tên")
        if (email.isBlank() || !email.contains("@")) return AppResult.Error("Email không hợp lệ")
        if (password.length < 6) return AppResult.Error("Mật khẩu phải có ít nhất 6 ký tự")
        val existing = store.users.value.firstOrNull { it.uid == DEMO_USER_ID }
        if (existing != null) {
            store.upsertUser(
                existing.copy(
                    displayName = displayName.trim(),
                    email = email.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        return AppResult.Success(DEMO_USER_ID)
    }

    override suspend fun signInWithGoogleDemoOrToken(
        email: String,
        displayName: String
    ): AppResult<String> {
        val existing = store.users.value.firstOrNull { it.uid == DEMO_USER_ID }
        if (existing != null && email.isNotBlank()) {
            store.upsertUser(
                existing.copy(
                    displayName = displayName.trim().ifBlank { existing.displayName },
                    email = email.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        return AppResult.Success(DEMO_USER_ID)
    }

    override suspend fun sendEmailVerification(): AppResult<Unit> = AppResult.Success(Unit)

    override suspend fun sendPasswordReset(email: String): AppResult<Unit> {
        if (email.isBlank() || !email.contains("@")) {
            return AppResult.Error("Email không hợp lệ")
        }
        return AppResult.Success(Unit)
    }

    override suspend fun changePassword(newPassword: String): AppResult<Unit> {
        if (newPassword.length < 6) {
            return AppResult.Error("Mật khẩu mới phải có ít nhất 6 ký tự")
        }
        return AppResult.Success(Unit)
    }

    override suspend fun deleteAccount(uid: String): AppResult<Unit> = AppResult.Success(Unit)
}

@Singleton
class FakeKycVerificationRepository @Inject constructor(
    private val store: FakeIdentityStore
) : KycVerificationRepository {

    override fun observeLatestVerification(uid: String): Flow<VerificationRequest?> =
        store.verifications.map { list ->
            list.filter { it.userId == uid }.maxByOrNull { it.createdAt }
        }

    override suspend fun submitVerification(request: VerificationRequest): AppResult<VerificationRequest> {
        if (request.idCardNumber.length !in 9..12) {
            return AppResult.Error("Số CCCD/CMND phải từ 9 đến 12 ký tự")
        }
        if (request.extractedFullName.isBlank()) {
            return AppResult.Error("Vui lòng nhập hoặc quét họ tên trên CCCD")
        }
        return AppResult.Success(store.addVerification(request))
    }
}

@Singleton
class FakeNotificationRepository @Inject constructor(
    private val store: FakeIdentityStore
) : NotificationRepository {

    override fun observeNotifications(uid: String): Flow<List<AppNotification>> =
        store.notifications.map { list ->
            list.filter { it.userId == uid }.sortedByDescending { it.createdAt }
        }

    override suspend fun markAsRead(notificationId: String): AppResult<Unit> {
        store.notifications.update { list ->
            list.map { if (it.id == notificationId) it.copy(isRead = true) else it }
        }
        return AppResult.Success(Unit)
    }

    override suspend fun markAllAsRead(uid: String): AppResult<Unit> {
        store.notifications.update { list ->
            list.map { if (it.userId == uid) it.copy(isRead = true) else it }
        }
        return AppResult.Success(Unit)
    }

    override suspend fun deleteNotification(notificationId: String): AppResult<Unit> {
        store.notifications.update { list -> list.filterNot { it.id == notificationId } }
        return AppResult.Success(Unit)
    }

    override suspend fun deleteAllNotifications(uid: String): AppResult<Unit> {
        store.notifications.update { list -> list.filterNot { it.userId == uid } }
        return AppResult.Success(Unit)
    }
}

@Singleton
class FakePrivacyRepository @Inject constructor(
    private val store: FakeIdentityStore
) : PrivacyRepository {

    override fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>> =
        store.blockedUsers.map { list ->
            list.filter { it.blockerId == uid }.sortedByDescending { it.createdAt }
        }

    override suspend fun blockUser(
        uid: String,
        targetUserId: String,
        targetName: String,
        reason: String
    ): AppResult<Unit> {
        if (targetUserId == uid) return AppResult.Error("Không thể chặn chính mình")
        val item = BlockedUser(
            id = "block_${UUID.randomUUID().toString().take(8)}",
            blockerId = uid,
            blockedUserId = targetUserId,
            blockedDisplayName = targetName.ifBlank { targetUserId },
            reason = reason.ifBlank { "Người dùng chặn" }
        )
        store.blockedUsers.update { list -> list + item }
        return AppResult.Success(Unit)
    }

    override suspend fun unblockUser(blockId: String): AppResult<Unit> {
        store.blockedUsers.update { list -> list.filterNot { it.id == blockId } }
        return AppResult.Success(Unit)
    }

    override suspend fun reportUser(
        reporterId: String,
        targetUserId: String,
        reason: String,
        description: String
    ): AppResult<Unit> {
        if (targetUserId == reporterId) return AppResult.Error("Không thể tự báo cáo chính mình")
        if (reason.isBlank()) return AppResult.Error("Vui lòng chọn hoặc nhập lý do báo cáo")
        return AppResult.Success(Unit)
    }
}
