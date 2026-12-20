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
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.admin.data.CategoryType
import java.text.NumberFormat
import java.util.Locale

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
