package com.homie.app.feature.identity.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAvatar
import com.homie.app.core.ui.designsystem.HomieConfirmDialog
import com.homie.app.core.ui.designsystem.HomieDestructiveButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieSegmentedControl
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.identity.data.NotificationPreferences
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
    val tokens = HomieTheme.tokens

    HomieScaffold(
        title = "Cài đặt & Quyền riêng tư",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack
    ) { padding ->
        if (state.isLoading) {
            LoadingState(modifier = Modifier.padding(padding))
            return@HomieScaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Featured Appearance Section (Light / Dark Mode + Language)
            HomieGlassCard(
                modifier = Modifier.fillMaxWidth(),
                elevated = true,
                shape = RoundedCornerShape(tokens.heroCornerRadius),
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(tokens.accentGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Giao diện Sáng / Tối",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isDarkMode) {
                                    "Chế độ tối · Ocean Abyss"
                                } else {
                                    "Chế độ sáng · Ocean Breeze"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OceanSwitch(
                            checked = isDarkMode,
                            onCheckedChange = onToggleDarkMode
                        )
                    }

                    SettingsDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Ngôn ngữ hiển thị",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        HomieSegmentedControl(
                            options = listOf("Tiếng Việt", "English"),
                            selectedIndex = if (state.language == "en") 1 else 0,
                            onSelect = { idx -> onSelectLanguage(if (idx == 1) "en" else "vi") }
                        )
                    }
                }
            }

            // 2. Privacy Section
            HomieGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabelRow(
                        icon = Icons.Rounded.Shield,
                        title = "Quyền riêng tư"
                    )
                    SwitchRow(
                        title = "Hiển thị hồ sơ trong tìm kiếm",
                        subtitle = "Cho phép người khác tìm thấy và ghép đôi với bạn",
                        checked = state.isProfileVisible,
                        onCheckedChange = onToggleProfileVisibility
                    )
                }
            }

            // 3. Notifications Section
            HomieGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabelRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Thông báo"
                    )
                    SwitchRow(
                        title = "Thông báo ghép đôi",
                        checked = state.notificationPrefs.matchAlerts
                    ) { v ->
                        onUpdateNotifPrefs { it.copy(matchAlerts = v) }
                    }
                    SettingsDivider()
                    SwitchRow(
                        title = "Tin nhắn mới",
                        checked = state.notificationPrefs.chatMessages
                    ) { v ->
                        onUpdateNotifPrefs { it.copy(chatMessages = v) }
                    }
                    SettingsDivider()
                    SwitchRow(
                        title = "Lịch hẹn xem phòng",
                        checked = state.notificationPrefs.appointments
                    ) { v ->
                        onUpdateNotifPrefs { it.copy(appointments = v) }
                    }
                    SettingsDivider()
                    SwitchRow(
                        title = "Cập nhật phòng chung",
                        checked = state.notificationPrefs.householdUpdates
                    ) { v ->
                        onUpdateNotifPrefs { it.copy(householdUpdates = v) }
                    }
                }
            }

            // 4. Blocked List Section
            HomieGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Danh sách chặn",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        HomieStatusPill(
                            text = "${state.blockedUsers.size}",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.blockedUsers.isEmpty()) {
                        Text(
                            text = "Bạn chưa chặn ai.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.blockedUsers.forEachIndexed { index, blocked ->
                            if (index > 0) SettingsDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HomieAvatar(
                                    name = blocked.blockedDisplayName,
                                    size = 40.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = blocked.blockedDisplayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = blocked.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                HomieGlassPill(
                                    onClick = { onUnblock(blocked.id) },
                                    elevated = true
                                ) {
                                    Text(
                                        text = "Bỏ chặn",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Account Section
            HomieGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                Text(
                    text = "Tài khoản",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                AccountActionRow(
                    icon = Icons.Rounded.Download,
                    iconTint = MaterialTheme.colorScheme.primary,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    title = "Xuất dữ liệu cá nhân",
                    subtitle = "Tải hoặc chia sẻ bản sao JSON hồ sơ của bạn",
                    onClick = onExportData
                )
                SettingsDivider(modifier = Modifier.padding(horizontal = 16.dp))
                AccountActionRow(
                    icon = Icons.Rounded.LockReset,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    title = "Đổi mật khẩu",
                    subtitle = "Cập nhật mật khẩu đăng nhập mới",
                    onClick = { showChangePasswordDialog = true }
                )
                SettingsDivider(modifier = Modifier.padding(horizontal = 16.dp))
                AccountActionRow(
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                    title = "Đăng xuất",
                    subtitle = "Thoát khỏi thiết bị hiện tại",
                    onClick = { showSignOutConfirm = true }
                )
            }

            HomieDestructiveButton(
                text = "Xoá tài khoản",
                onClick = { showDeleteConfirm = true },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))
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
            shape = RoundedCornerShape(tokens.sheetCornerRadius),
            containerColor = tokens.glassSurfaceElevated,
            title = {
                Text(
                    text = "Đổi mật khẩu",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomieGlassTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = "Mật khẩu mới (>= 6 ký tự)",
                        visualTransformation = PasswordVisualTransformation(),
                        isError = tooShort,
                        supportingText = if (tooShort) "Cần ít nhất 6 ký tự" else null
                    )
                    HomieGlassTextField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it },
                        label = "Nhập lại mật khẩu mới",
                        visualTransformation = PasswordVisualTransformation(),
                        isError = mismatch,
                        supportingText = if (mismatch) "Mật khẩu xác nhận chưa khớp" else null
                    )
                }
            },
            confirmButton = {
                HomieGradientButton(
                    text = "Cập nhật",
                    enabled = canSave,
                    onClick = {
                        onChangePassword(newPass)
                        showChangePasswordDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }) {
                    Text("Hủy", style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }

    if (showSignOutConfirm) {
        HomieConfirmDialog(
            title = "Đăng xuất?",
            message = "Bạn sẽ thoát khỏi phiên đăng nhập hiện tại.",
            confirmLabel = "Đăng xuất",
            dismissLabel = "Hủy",
            isDestructive = true,
            onConfirm = {
                showSignOutConfirm = false
                onSignOut()
            },
            onDismiss = { showSignOutConfirm = false }
        )
    }

    if (showDeleteConfirm) {
        HomieConfirmDialog(
            title = "Xoá tài khoản vĩnh viễn?",
            message = "Tất cả dữ liệu hồ sơ và lối sống sẽ bị xoá khỏi hệ thống.",
            confirmLabel = "Xoá",
            dismissLabel = "Hủy",
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDeleteAccount()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    val exportedJson = state.exportedDataJson
    if (exportedJson != null) {
        AlertDialog(
            onDismissRequest = onDismissExport,
            shape = RoundedCornerShape(tokens.sheetCornerRadius),
            containerColor = tokens.glassSurfaceElevated,
            title = {
                Text(
                    text = "Dữ liệu cá nhân (JSON)",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = exportedJson,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                HomieGradientButton(
                    text = "Chia sẻ / Xuất",
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Dữ liệu Homie cá nhân")
                            putExtra(Intent.EXTRA_TEXT, exportedJson)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Xuất dữ liệu"))
                        onDismissExport()
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = onDismissExport) {
                    Text("Đóng", style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }
}

@Composable
private fun SectionLabelRow(
    icon: ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    subtitle: String? = null,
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
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        OceanSwitch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun OceanSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            checkedBorderColor = MaterialTheme.colorScheme.primary,
            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            uncheckedBorderColor = MaterialTheme.colorScheme.outline
        )
    )
}

@Composable
private fun AccountActionRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    )
}
