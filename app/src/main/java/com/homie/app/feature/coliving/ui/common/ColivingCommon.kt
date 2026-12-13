package com.homie.app.feature.coliving.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.data.session.SessionState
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColivingScaffold(
    title: String,
    userMessage: String?,
    onMessageShown: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(userMessage) {
        if (userMessage != null) {
            snackbarHostState.showSnackbar(userMessage)
            onMessageShown()
        }
    }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(text = title) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                        }
                    }
                },
                actions = actions
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = floatingActionButton,
        content = content
    )
}

@Composable
internal fun MemberAvatar(name: String, modifier: Modifier = Modifier, size: Int = 36) {
    Box(
        modifier = modifier
            .size(size.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.trim().firstOrNull()?.uppercase() ?: "?",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
internal fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor
        )
    }
}
