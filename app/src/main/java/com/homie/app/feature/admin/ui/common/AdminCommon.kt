package com.homie.app.feature.admin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.data.session.SessionState
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.UserRole
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.admin.data.CategoryType
import com.homie.app.feature.identity.data.IdentityProfileRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.text.NumberFormat
import java.util.Locale

internal sealed interface AdminAccess {
    data object SignedOut : AdminAccess
    data object Forbidden : AdminAccess
    data class Allowed(val adminUid: String) : AdminAccess
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun observeAdminAccess(
    session: SessionRepository,
    profileRepository: IdentityProfileRepository
): Flow<AdminAccess> = session.state.flatMapLatest { s ->
    val uid = (s as? SessionState.SignedIn)?.uid
    if (uid == null) {
        flowOf(AdminAccess.SignedOut)
    } else {
        profileRepository.observeUser(uid)
            .map { user ->
                if (user?.role == UserRole.ADMIN) AdminAccess.Allowed(uid) else AdminAccess.Forbidden
            }
            .catch { emit(AdminAccess.Forbidden) }
    }
}

internal const val ADMIN_SIGNED_OUT_MESSAGE = "Vui lòng đăng nhập bằng tài khoản quản trị."
internal const val ADMIN_FORBIDDEN_MESSAGE = "Bạn không có quyền truy cập trang quản trị."

internal fun formatAdminVnd(amountVnd: Long): String {
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
    return "${formatter.format(amountVnd)}đ"
}

internal fun verificationStatusLabel(status: String): String = when (status) {
    VerificationStatus.VERIFIED -> "Đã xác minh"
    VerificationStatus.PENDING -> "Chờ duyệt"
    VerificationStatus.REJECTED -> "Từ chối"
    else -> "Chưa xác minh"
}

internal fun listingStatusLabel(status: String): String = when (status) {
    ListingStatus.ACTIVE -> "Đang hiển thị"
    ListingStatus.DRAFT -> "Nháp"
    ListingStatus.HIDDEN -> "Đã ẩn"
    ListingStatus.MATCHED -> "Đã tìm được"
    else -> status
}

internal fun categoryTypeLabel(type: String): String = when (type) {
    CategoryType.AMENITY -> "Tiện ích"
    CategoryType.DISTRICT -> "Khu vực"
    CategoryType.LIFESTYLE_QUESTION -> "Câu hỏi lối sống"
    else -> type
}

/**
 * Ocean Breeze gradient progress bar for Admin analytics & KYC verification metrics.
 */
@Composable
internal fun AdminGradientProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 7.dp
) {
    val tokens = HomieTheme.tokens
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(tokens.accentGradient)
            )
        }
    }
}
