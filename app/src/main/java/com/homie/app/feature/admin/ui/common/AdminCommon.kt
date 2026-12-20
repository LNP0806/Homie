package com.homie.app.feature.admin.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.data.session.SessionState
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.UserRole
import com.homie.app.core.model.VerificationStatus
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

internal val AdminCardShape = RoundedCornerShape(16.dp)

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdminScaffold(
    title: String,
    onBack: () -> Unit,
    userMessage: String?,
    onMessageShown: () -> Unit,
    modifier: Modifier = Modifier,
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
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                actions = actions,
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
internal fun AdminPill(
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
internal fun AdminConfirmDialog(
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
