package com.homie.app.feature.coliving.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import kotlin.math.abs

internal const val COLIVING_NOT_SIGNED_IN = "Bạn chưa đăng nhập"
internal const val NO_HOUSEHOLD_MESSAGE = "Bạn chưa tham gia phòng chung nào"

internal val ColivingCardShape = RoundedCornerShape(16.dp)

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
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                        }
                    }
                },
                actions = actions,
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = floatingActionButton,
        content = content
    )
}

@Composable
internal fun MemberAvatar(name: String, modifier: Modifier = Modifier, size: Int = 36) {
    val scheme = MaterialTheme.colorScheme
    val (bg, fg) = when (abs(name.hashCode()) % 3) {
        0 -> scheme.primaryContainer to scheme.onPrimaryContainer
        1 -> scheme.secondaryContainer to scheme.onSecondaryContainer
        else -> scheme.tertiaryContainer to scheme.onTertiaryContainer
    }
    Box(
        modifier = modifier
            .size(size.dp)
            .background(bg, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.trim().firstOrNull()?.uppercase() ?: "?",
            style = if (size <= 28) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg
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
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ColivingConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Xoá",
    isDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Huỷ") }
        }
    )
}
