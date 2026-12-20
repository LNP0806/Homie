package com.homie.app.feature.matching.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.ui.Alignment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Appointment
import com.homie.app.core.model.User
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.EmptyStateAction
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.matching.data.AppointmentItem
import com.homie.app.feature.matching.data.AppointmentStatus

@Composable
fun AppointmentsScreen(onBack: () -> Unit) {
    val viewModel: AppointmentsViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AppointmentsContent(
        state = state,
        onBack = onBack,
        onOpenCreate = viewModel::openCreateDialog,
        onDismissCreate = viewModel::dismissCreateDialog,
        onCreate = viewModel::create,
        onConfirm = viewModel::confirm,
        onCancel = viewModel::cancel,
        onComplete = viewModel::complete,
        onRetry = viewModel::retry,
        onMessageShown = viewModel::onMessageShown
    )
}

@Composable
fun AppointmentsContent(
    state: AppointmentsUiState,
    onBack: () -> Unit,
    onOpenCreate: () -> Unit,
    onDismissCreate: () -> Unit,
    onCreate: (otherUserId: String?, date: String, time: String, location: String, note: String) -> Unit,
    onConfirm: (String) -> Unit,
    onCancel: (String) -> Unit,
    onComplete: (appointmentId: String, outcomeNote: String) -> Unit,
    onRetry: () -> Unit,
    onMessageShown: () -> Unit
) {
    var completing by remember { mutableStateOf<AppointmentItem?>(null) }
    val showContent = !state.isLoading && state.errorMessage == null && state.items.isNotEmpty()
    MatchingScaffold(
        title = "Lịch hẹn xem phòng",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        floatingActionButton = {
            if (showContent) {
                ExtendedFloatingActionButton(
                    onClick = onOpenCreate,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Tạo lịch hẹn") }
                )
            }
        }
    ) { padding ->
        Surface(modifier = Modifier.fillMaxSize().padding(padding)) {
            val error = state.errorMessage
            when {
                state.isLoading -> LoadingState()
                error != null -> ErrorState(error, onRetry)
                state.items.isEmpty() -> EmptyState(
                    message = "Bạn chưa có lịch hẹn nào",
                    action = EmptyStateAction("Tạo lịch hẹn", onOpenCreate)
                )
                else -> {
                    val (upcoming, past) = state.items.partition { it.appointment.status in UPCOMING_STATUSES }
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = FAB_CLEARANCE),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        appointmentSection("Sắp tới", upcoming, state, onConfirm, onCancel) { completing = it }
                        appointmentSection("Đã qua", past, state, onConfirm, onCancel) { completing = it }
                    }
                }
            }
        }
    }
    state.createDialog?.let { dialog ->
        CreateAppointmentDialog(
            partners = state.partners,
            error = dialog.error,
            onDismiss = onDismissCreate,
            onCreate = onCreate
        )
    }
    completing?.let { item ->
        CompleteDialog(
            onDismiss = { completing = null },
            onSubmit = { note ->
                onComplete(item.appointment.id, note)
                completing = null
            }
        )
    }
}

private val UPCOMING_STATUSES = setOf(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED)

/** Keeps the last card's actions clear of the extended FAB. */
private val FAB_CLEARANCE = 88.dp

private fun LazyListScope.appointmentSection(
    title: String,
    items: List<AppointmentItem>,
    state: AppointmentsUiState,
    onConfirm: (String) -> Unit,
    onCancel: (String) -> Unit,
    onComplete: (AppointmentItem) -> Unit
) {
    if (items.isEmpty()) return
    item(key = "header_$title") {
        Text(
            "$title (${items.size})",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    items(items, key = { it.appointment.id }) { item ->
        AppointmentCard(
            item = item,
            state = state,
            onConfirm = onConfirm,
            onCancel = onCancel,
            onComplete = { onComplete(item) }
        )
    }
}

/** Date block on the left (scan by day), what/where/who in the middle, actions last. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppointmentCard(
    item: AppointmentItem,
    state: AppointmentsUiState,
    onConfirm: (String) -> Unit,
    onCancel: (String) -> Unit,
    onComplete: () -> Unit
) {
    val appointment = item.appointment
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                DateBlock(appointment.scheduledAt)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            formatAppointmentTime(appointment.scheduledAt),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium
                        )
                        AppointmentStatusPill(appointment.status)
                    }
                    Text(appointment.location, style = MaterialTheme.typography.bodyMedium)
                    item.otherUser?.let { other ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            UserAvatar(other.displayName, size = 24)
                            Text(
                                "Cùng với ${other.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (appointment.note.isNotBlank()) {
                        Text(
                            "Ghi chú: ${appointment.note}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (appointment.outcomeNote.isNotBlank()) {
                        Text("Kết quả: ${appointment.outcomeNote}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (state.canConfirm(item) || state.canComplete(item) || state.canCancel(item)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    if (state.canCancel(item)) TextButton(onClick = { onCancel(appointment.id) }) { Text("Huỷ lịch") }
                    if (state.canComplete(item)) Button(onClick = onComplete) { Text("Hoàn tất") }
                    if (state.canConfirm(item)) Button(onClick = { onConfirm(appointment.id) }) { Text("Xác nhận") }
                }
            }
        }
    }
}

@Composable
private fun DateBlock(millis: Long) {
    val date = Date(millis)
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) {
        Column(
            modifier = Modifier.width(56.dp).padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                SimpleDateFormat("dd", Locale.US).format(date),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                "Th " + SimpleDateFormat("M", Locale.US).format(date),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun AppointmentStatusPill(status: String) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (status) {
        AppointmentStatus.PENDING -> colors.tertiaryContainer to colors.onTertiaryContainer
        AppointmentStatus.CONFIRMED -> colors.secondaryContainer to colors.onSecondaryContainer
        AppointmentStatus.CANCELLED -> colors.errorContainer to colors.onErrorContainer
        else -> colors.surfaceVariant to colors.onSurfaceVariant
    }
    StatusPill(statusLabelOf(status), container, content)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateAppointmentDialog(
    partners: List<User>,
    error: String?,
    onDismiss: () -> Unit,
    onCreate: (String?, String, String, String, String) -> Unit
) {
    val tomorrow = remember { System.currentTimeMillis() + 24 * 60 * 60_000L }
    var partnerId by remember { mutableStateOf<String?>(null) }
    var date by remember { mutableStateOf(formatAppointmentDate(tomorrow)) }
    var time by remember { mutableStateOf("09:00") }
    var location by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tạo lịch hẹn") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (partners.isEmpty()) {
                    Text("Bạn cần ghép đôi với ai đó trước khi hẹn xem phòng.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text("Đi cùng", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        partners.forEach { user ->
                            FilterChip(
                                selected = partnerId == user.uid,
                                onClick = { partnerId = user.uid },
                                label = { Text(user.displayName) }
                            )
                        }
                    }
                    OutlinedTextField(date, { date = it }, label = { Text("Ngày (dd/MM/yyyy)") }, singleLine = true)
                    OutlinedTextField(time, { time = it }, label = { Text("Giờ (HH:mm)") }, singleLine = true)
                    OutlinedTextField(location, { location = it }, label = { Text("Địa điểm *") })
                    OutlinedTextField(note, { note = it }, label = { Text("Ghi chú (tuỳ chọn)") })
                }
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                enabled = partners.isNotEmpty(),
                onClick = { onCreate(partnerId, date, time, location, note) }
            ) { Text("Tạo") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}

@Composable
private fun CompleteDialog(onDismiss: () -> Unit, onSubmit: (String) -> Unit) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hoàn tất lịch hẹn") },
        text = { OutlinedTextField(note, { note = it }, label = { Text("Kết quả buổi xem phòng") }) },
        confirmButton = { Button(onClick = { onSubmit(note) }, enabled = note.isNotBlank()) { Text("Hoàn tất") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}

private fun previewItems(): List<AppointmentItem> {
    val linh = FakeDataset.users[1]
    return listOf(
        AppointmentItem(
            Appointment("1", hostUserId = DEMO_USER_ID, guestUserId = linh.uid, scheduledAt = 1_800_000_000_000L,
                location = "Chung cư Sunrise, Quận 7", note = "Mang CCCD", status = AppointmentStatus.PENDING),
            linh
        ),
        AppointmentItem(
            Appointment("2", hostUserId = "demo_huy", guestUserId = DEMO_USER_ID, scheduledAt = 1_800_100_000_000L,
                location = "KTX Thủ Đức", status = AppointmentStatus.COMPLETED, outcomeNote = "Phòng sạch, đã cọc."),
            FakeDataset.users[4]
        )
    )
}

@Preview(name = "Appointments light", showBackground = true)
@Preview(name = "Appointments dark", showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AppointmentsContentPreview() {
    HomieTheme {
        Surface {
            AppointmentsContent(
                state = AppointmentsUiState(isLoading = false, currentUserId = DEMO_USER_ID, items = previewItems()),
                onBack = {}, onOpenCreate = {}, onDismissCreate = {}, onCreate = { _, _, _, _, _ -> },
                onConfirm = {}, onCancel = {}, onComplete = { _, _ -> }, onRetry = {}, onMessageShown = {}
            )
        }
    }
}

@Preview(name = "Appointments empty", showBackground = true)
@Composable
private fun AppointmentsEmptyPreview() {
    HomieTheme {
        Surface {
            AppointmentsContent(
                state = AppointmentsUiState(isLoading = false, currentUserId = DEMO_USER_ID),
                onBack = {}, onOpenCreate = {}, onDismissCreate = {}, onCreate = { _, _, _, _, _ -> },
                onConfirm = {}, onCancel = {}, onComplete = { _, _ -> }, onRetry = {}, onMessageShown = {}
            )
        }
    }
}
