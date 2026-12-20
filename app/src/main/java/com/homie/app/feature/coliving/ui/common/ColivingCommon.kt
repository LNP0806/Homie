package com.homie.app.feature.coliving.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.data.session.SessionState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.coliving.data.AgreementStatus
import com.homie.app.feature.coliving.data.ExpenseCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

internal const val COLIVING_NOT_SIGNED_IN = "Bạn chưa đăng nhập"
internal const val NO_HOUSEHOLD_MESSAGE = "Bạn chưa tham gia phòng chung nào"

internal fun SessionRepository.colivingUserIdFlow(): Flow<String?> =
    state.map { (it as? SessionState.SignedIn)?.uid }.distinctUntilChanged()

internal fun formatVnd(amountVnd: Long): String {
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
    return "${formatter.format(amountVnd)}đ"
}

internal fun formatVndCompact(amountVnd: Long): String = when {
    amountVnd >= 1_000_000L -> {
        val millions = amountVnd / 1_000_000.0
        if (amountVnd % 1_000_000L == 0L) {
            "${amountVnd / 1_000_000L}tr"
        } else {
            String.format(Locale.forLanguageTag("vi-VN"), "%.1ftr", millions)
        }
    }
    amountVnd >= 1_000L -> "${amountVnd / 1_000L}k"
    else -> "${amountVnd}đ"
}

internal fun dayOfWeekLabel(dayOfWeek: Int): String = when (dayOfWeek) {
    1 -> "Thứ 2"
    2 -> "Thứ 3"
    3 -> "Thứ 4"
    4 -> "Thứ 5"
    5 -> "Thứ 6"
    6 -> "Thứ 7"
    7 -> "Chủ nhật"
    else -> "T$dayOfWeek"
}

internal fun dayOfWeekShort(dayOfWeek: Int): String = when (dayOfWeek) {
    1 -> "T2"
    2 -> "T3"
    3 -> "T4"
    4 -> "T5"
    5 -> "T6"
    6 -> "T7"
    7 -> "CN"
    else -> "?"
}

internal fun expenseCategoryLabel(category: String): String = when (category) {
    ExpenseCategory.RENT -> "Tiền phòng"
    ExpenseCategory.ELECTRICITY -> "Tiền điện"
    ExpenseCategory.WATER -> "Tiền nước"
    ExpenseCategory.WIFI -> "Wifi / Net"
    ExpenseCategory.SUPPLIES -> "Đồ dùng"
    else -> "Khác"
}

internal fun expenseCategoryIcon(category: String): ImageVector = when (category) {
    ExpenseCategory.RENT -> Icons.Rounded.Home
    ExpenseCategory.ELECTRICITY -> Icons.Rounded.ElectricBolt
    ExpenseCategory.WATER -> Icons.Rounded.WaterDrop
    ExpenseCategory.WIFI -> Icons.Rounded.Wifi
    ExpenseCategory.SUPPLIES -> Icons.Rounded.ShoppingBag
    else -> Icons.Rounded.ReceiptLong
}

internal fun agreementStatusLabel(status: String): String = when (status) {
    AgreementStatus.ACTIVE -> "Đang hiệu lực"
    AgreementStatus.PENDING_SIGNATURES -> "Chờ ký đủ"
    else -> "Bản nháp"
}

internal fun daysUntilRentDue(rentDueDay: Int, today: LocalDate = LocalDate.now()): Int {
    val clampedThisMonth = rentDueDay.coerceIn(1, today.lengthOfMonth())
    val dueThisMonth = today.withDayOfMonth(clampedThisMonth)
    return if (!dueThisMonth.isBefore(today)) {
        dueThisMonth.dayOfMonth - today.dayOfMonth
    } else {
        val nextMonth = today.plusMonths(1)
        val clampedNext = rentDueDay.coerceIn(1, nextMonth.lengthOfMonth())
        val dueNext = nextMonth.withDayOfMonth(clampedNext)
        java.time.temporal.ChronoUnit.DAYS.between(today, dueNext).toInt()
    }
}

/**
 * Ocean Breeze gradient progress bar used across Co-living polls, agreements, chores, and charts.
 */
@Composable
internal fun OceanGradientProgressBar(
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
