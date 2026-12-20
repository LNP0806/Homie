package com.homie.app.feature.identity.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.feature.identity.data.NotificationPreferences
import com.homie.app.feature.identity.ui.common.IdentityScaffold
import com.homie.app.feature.identity.ui.settings.SettingsPrivacyUiState
import com.homie.app.feature.identity.ui.settings.SettingsPrivacyViewModel
import com.homie.app.feature.matching.autopilot.LocalAutopilotCommandBus
import com.homie.app.feature.matching.autopilot.SettingKey
import com.homie.app.feature.matching.autopilot.SettingsCommandHandler
import com.homie.app.navigation.HomieRoutes

@Composable
fun SettingsPrivacyScreen(
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit = {}
) {
    val viewModel: SettingsPrivacyViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bus = LocalAutopilotCommandBus.current
    val darkNow by rememberUpdatedState(isDarkMode)
    val setDark by rememberUpdatedState(onToggleDarkMode)
    // While composed, the chat autopilot may flip these switches through the same callbacks the taps use.
    DisposableEffect(bus, viewModel) {
        val owner = Any()
        bus?.registerScreen(
            owner,
            HomieRoutes.SETTINGS_PRIVACY,
            SettingsCommandHandler(
                ready = { !viewModel.uiState.value.isLoading },
                read = { key -> readSetting(key, viewModel.uiState.value, darkNow) },
                write = { key, value ->
                    val on = value == "on"
                    when (key) {
                        SettingKey.DARK_MODE -> setDark(on)
                        SettingKey.LANGUAGE -> viewModel.setLanguage(value)
                        SettingKey.PROFILE_VISIBLE -> viewModel.toggleProfileVisibility(on)
                        SettingKey.NOTIF_MATCH -> viewModel.updateNotificationPrefs { it.copy(matchAlerts = on) }
                        SettingKey.NOTIF_CHAT -> viewModel.updateNotificationPrefs { it.copy(chatMessages = on) }
                        SettingKey.NOTIF_APPOINTMENT -> viewModel.updateNotificationPrefs { it.copy(appointments = on) }
                        SettingKey.NOTIF_HOUSEHOLD -> viewModel.updateNotificationPrefs { it.copy(householdUpdates = on) }
                    }
                }
            )
        )
        onDispose { bus?.unregisterScreen(owner) }
    }

    SettingsPrivacyContent(
        state = state,
        isDarkMode = isDarkMode,
        onToggleDarkMode = onToggleDarkMode,
        onBack = onBack,
        onToggleProfileVisibility = viewModel::toggleProfileVisibility,
        onUpdateNotifPrefs = viewModel::updateNotificationPrefs,
        onSelectLanguage = viewModel::setLanguage,
        onUnblock = viewModel::unblockUser,
        onChangePassword = viewModel::changePassword,
        onExportData = viewModel::exportPersonalData,
        onDismissExport = viewModel::dismissExportDialog,
        onDeleteAccount = {
            viewModel.deleteAccount { }
        },
        onSignOut = {
            viewModel.signOut()
        },
        onMessageShown = viewModel::onMessageShown
    )
}

private fun readSetting(key: SettingKey, state: SettingsPrivacyUiState, darkMode: Boolean): String {
    fun onOff(value: Boolean) = if (value) "on" else "off"
    return when (key) {
        SettingKey.DARK_MODE -> onOff(darkMode)
        SettingKey.LANGUAGE -> state.language
        SettingKey.PROFILE_VISIBLE -> onOff(state.isProfileVisible)
        SettingKey.NOTIF_MATCH -> onOff(state.notificationPrefs.matchAlerts)
        SettingKey.NOTIF_CHAT -> onOff(state.notificationPrefs.chatMessages)
        SettingKey.NOTIF_APPOINTMENT -> onOff(state.notificationPrefs.appointments)
        SettingKey.NOTIF_HOUSEHOLD -> onOff(state.notificationPrefs.householdUpdates)
    }
}

@Composable
internal fun SettingsPrivacyContent(
    state: SettingsPrivacyUiState,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onBack: () -> Unit,
    onToggleProfileVisibility: (Boolean) -> Unit,
    onUpdateNotifPrefs: ((NotificationPreferences) -> NotificationPreferences) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onUnblock: (String) -> Unit,
    onChangePassword: (String) -> Unit,
    onExportData: () -> Unit,
    onDismissExport: () -> Unit,
    onDeleteAccount: () -> Unit,
    onSignOut: () -> Unit,
    onMessageShown: () -> Unit
) {
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    val context = LocalContext.current

    IdentityScaffold(
        title = "Cài đặt & Quyền riêng tư",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack
    ) { padding ->
        if (state.isLoading) {
            LoadingState(modifier = Modifier.padding(padding))
            return@IdentityScaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Giao diện & Hiển thị",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    SwitchRow("Chế độ tối (Dark Mode)", isDarkMode, onToggleDarkMode)
                    SwitchRow("Hiển thị hồ sơ trong tìm kiếm", state.isProfileVisible, onToggleProfileVisibility)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.language == "vi",
                            onClick = { onSelectLanguage("vi") },
                            label = { Text("Tiếng Việt") }
                        )
                        FilterChip(
                            selected = state.language == "en",
                            onClick = { onSelectLanguage("en") },
                            label = { Text("English") }
                        )
                    }
                }
            }

            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Tuỳ chỉnh thông báo",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    SwitchRow("Thông báo ghép đôi", state.notificationPrefs.matchAlerts) { v ->
                        onUpdateNotifPrefs { it.copy(matchAlerts = v) }
                    }
                    SwitchRow("Tin nhắn mới", state.notificationPrefs.chatMessages) { v ->
                        onUpdateNotifPrefs { it.copy(chatMessages = v) }
                    }
                    SwitchRow("Lịch hẹn xem phòng", state.notificationPrefs.appointments) { v ->
                        onUpdateNotifPrefs { it.copy(appointments = v) }
                    }
                    SwitchRow("Cập nhật phòng chung", state.notificationPrefs.householdUpdates) { v ->
                        onUpdateNotifPrefs { it.copy(householdUpdates = v) }
                    }
                }
            }

            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Danh sách đã chặn (${state.blockedUsers.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (state.blockedUsers.isEmpty()) {
                        Text(
                            "Bạn chưa chặn ai.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.blockedUsers.forEachIndexed { index, blocked ->
                            if (index > 0) HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(blocked.blockedDisplayName, fontWeight = FontWeight.Medium)
                                    Text(
                                        blocked.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { onUnblock(blocked.id) }) {
                                    Text("Bỏ chặn")
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onExportData,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Xuất dữ liệu cá nhân") }

            OutlinedButton(
                onClick = { showChangePasswordDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Đổi mật khẩu") }

            OutlinedButton(
                onClick = { showSignOutConfirm = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Đăng xuất") }

            Button(
                onClick = { showDeleteConfirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Xoá tài khoản") }
        }
    }

    if (showChangePasswordDialog) {
        var newPass by remember { mutableStateOf("") }
        var confirmPass by remember { mutableStateOf("") }
        val tooShort = newPass.isNotEmpty() && newPass.length < 6
        val mismatch = confirmPass.isNotEmpty() && confirmPass != newPass
        val canSave = newPass.length >= 6 && confirmPass == newPass
        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            title = { Text("Đổi mật khẩu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = { Text("Mật khẩu mới (>= 6 ký tự)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        isError = tooShort,
                        supportingText = if (tooShort) {
                            { Text("Cần ít nhất 6 ký tự") }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it },
                        label = { Text("Nhập lại mật khẩu mới") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        isError = mismatch,
                        supportingText = if (mismatch) {
                            { Text("Mật khẩu xác nhận chưa khớp") }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = canSave,
                    onClick = {
                        onChangePassword(newPass)
                        showChangePasswordDialog = false
                    }
                ) { Text("Cập nhật") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }) { Text("Hủy") }
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Đăng xuất?") },
            text = { Text("Bạn sẽ thoát khỏi phiên đăng nhập hiện tại.") },
            confirmButton = {
                Button(onClick = {
                    showSignOutConfirm = false
                    onSignOut()
                }) { Text("Đăng xuất") }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text("Hủy") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Xoá tài khoản vĩnh viễn?") },
            text = { Text("Tất cả dữ liệu hồ sơ và lối sống sẽ bị xoá khỏi hệ thống.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    }
                ) { Text("Xoá") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Hủy") }
            }
        )
    }

    val exportedJson = state.exportedDataJson
    if (exportedJson != null) {
        AlertDialog(
            onDismissRequest = onDismissExport,
            title = { Text("Dữ liệu cá nhân (JSON)") },
            text = {
                Text(
                    text = exportedJson,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                Button(onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Dữ liệu Homie cá nhân")
                        putExtra(Intent.EXTRA_TEXT, exportedJson)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Xuất dữ liệu"))
                    onDismissExport()
                }) { Text("Chia sẻ / Xuất") }
            },
            dismissButton = {
                TextButton(onClick = onDismissExport) { Text("Đóng") }
            }
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}
