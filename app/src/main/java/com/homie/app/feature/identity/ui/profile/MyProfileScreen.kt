package com.homie.app.feature.identity.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.model.User
import com.homie.app.core.model.UserRole
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.feature.identity.ui.common.IdentityScaffold
import com.homie.app.feature.identity.ui.common.StaticTagPill
import com.homie.app.feature.identity.ui.common.VerificationBadgeChip
import com.homie.app.feature.identity.ui.profile.MyProfileUiState
import com.homie.app.feature.identity.ui.profile.MyProfileViewModel
import com.homie.app.navigation.HomieRoutes

@Composable
fun MyProfileScreen(
    onNavigate: (String) -> Unit,
    onSignOut: (() -> Unit)? = null
) {
    val viewModel: MyProfileViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    MyProfileContent(
        state = state,
        onUpdateProfile = { name, school, bio, hobbies, gender ->
            viewModel.updateBasicInfo(name, school, bio, hobbies, gender)
        },
        onUpdateAvatar = viewModel::updateAvatar,
        onAddPhoto = viewModel::addPhoto,
        onRemovePhoto = viewModel::removePhoto,
        onNavigate = onNavigate,
        onSignOut = onSignOut,
        onMessageShown = viewModel::onMessageShown
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MyProfileContent(
    state: MyProfileUiState,
    onUpdateProfile: (String, String, String, String, String) -> Unit,
    onUpdateAvatar: (String) -> Unit,
    onAddPhoto: (String) -> Unit,
    onRemovePhoto: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onSignOut: (() -> Unit)? = null,
    onMessageShown: () -> Unit
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var showAddPhotoDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) onUpdateAvatar(uri.toString())
    }
    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) onAddPhoto(uri.toString())
    }

    IdentityScaffold(
        title = "Hồ sơ cá nhân",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        actions = {
            IconButton(onClick = { onNavigate(HomieRoutes.NOTIFICATIONS) }) {
                BadgedBox(
                    badge = {
                        if (state.unreadNotificationCount > 0) {
                            Badge { Text(state.unreadNotificationCount.toString()) }
                        }
                    }
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = "Thông báo")
                }
            }
            IconButton(onClick = { onNavigate(HomieRoutes.SETTINGS_PRIVACY) }) {
                Icon(Icons.Default.Settings, contentDescription = "Cài đặt")
            }
        }
    ) { padding ->
        when {
            state.isLoading -> LoadingState(modifier = Modifier.padding(padding))
            state.user == null -> EmptyState(
                message = "Chưa có thông tin hồ sơ.",
                modifier = Modifier.padding(padding)
            )
            else -> {
                val user = state.user
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        ProfileHeaderCard(
                            user = user,
                            onEditClick = { showEditDialog = true },
                            onChangeAvatarClick = { avatarPicker.launch("image/*") },
                            onPreviewClick = { onNavigate(HomieRoutes.userCompatibility(user.uid)) }
                        )
                    }

                    item {
                        PhotoGalleryCard(
                            photoUrls = user.photoUrls,
                            onPickFromDevice = { galleryPicker.launch("image/*") },
                            onAddPhotoClick = { showAddPhotoDialog = true },
                            onRemovePhoto = onRemovePhoto
                        )
                    }

                    item {
                        ProfileMenuCard(
                            isAdmin = user.role == UserRole.ADMIN,
                            unreadCount = state.unreadNotificationCount,
                            onNavigate = onNavigate,
                            onSignOut = if (onSignOut != null) {
                                { showSignOutConfirm = true }
                            } else {
                                null
                            }
                        )
                    }
                }
            }
        }
    }

    val currentUser = state.user
    if (showEditDialog && currentUser != null) {
        EditProfileDialog(
            user = currentUser,
            onDismiss = { showEditDialog = false },
            onConfirm = { name, school, bio, hobbies, gender ->
                onUpdateProfile(name, school, bio, hobbies, gender)
                showEditDialog = false
            }
        )
    }

    if (showAddPhotoDialog) {
        var urlInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddPhotoDialog = false },
            title = { Text("Thêm ảnh hồ sơ (tối đa 6)") },
            text = {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("URL ảnh (https://...)") },
                    placeholder = { Text("https://example.com/photo.jpg") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = urlInput.isNotBlank(),
                    onClick = {
                        onAddPhoto(urlInput.trim())
                        showAddPhotoDialog = false
                    }
                ) { Text("Thêm") }
            },
            dismissButton = {
                TextButton(onClick = { showAddPhotoDialog = false }) { Text("Hủy") }
            }
        )
    }

    if (showSignOutConfirm && onSignOut != null) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Đăng xuất?") },
            text = { Text("Bạn sẽ thoát khỏi phiên đăng nhập hiện tại trên thiết bị này.") },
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileHeaderCard(
    user: User,
    onEditClick: () -> Unit,
    onChangeAvatarClick: () -> Unit,
    onPreviewClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(modifier = Modifier.clickable(onClick = onChangeAvatarClick)) {
                    if (user.avatarUrl.isNotBlank()) {
                        HomieImage(
                            model = user.avatarUrl,
                            contentDescription = user.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(68.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = user.displayName.take(1).uppercase(),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName.ifBlank { "Người dùng Homie" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${user.schoolOrCompany.ifBlank { "Chưa cập nhật" }} • Uy tín ${user.trustScore}/5.0",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = onEditClick) {
                    Icon(Icons.Default.Edit, contentDescription = "Chỉnh sửa")
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VerificationBadgeChip(status = user.verificationStatus)
                user.badges.forEach { badge ->
                    StaticTagPill(badge)
                }
            }

            if (user.bio.isNotBlank()) {
                Text(user.bio, style = MaterialTheme.typography.bodyMedium)
            }

            if (user.hobbies.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    user.hobbies.forEach { hobby ->
                        StaticTagPill(hobby)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onChangeAvatarClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Đổi ảnh đại diện")
                }
                OutlinedButton(
                    onClick = onPreviewClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Xem trước hồ sơ")
                }
            }
        }
    }
}

@Composable
private fun PhotoGalleryCard(
    photoUrls: List<String>,
    onPickFromDevice: () -> Unit,
    onAddPhotoClick: () -> Unit,
    onRemovePhoto: (String) -> Unit
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Bộ ảnh cá nhân (${photoUrls.size}/6)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPickFromDevice,
                    enabled = photoUrls.size < 6,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Chọn từ máy")
                }
                OutlinedButton(
                    onClick = onAddPhotoClick,
                    enabled = photoUrls.size < 6,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Thêm URL")
                }
            }

            if (photoUrls.isEmpty()) {
                Text(
                    text = "Chưa có ảnh nào. Thêm ảnh giúp hồ sơ tăng độ tin cậy.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(photoUrls) { url ->
                        Box(modifier = Modifier.size(104.dp)) {
                            HomieImage(
                                model = url,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(36.dp)
                                    .clickable { onRemovePhoto(url) }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .background(
                                            MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f),
                                            CircleShape
                                        )
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Xóa ảnh",
                                        tint = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileMenuCard(
    isAdmin: Boolean,
    unreadCount: Int,
    onNavigate: (String) -> Unit,
    onSignOut: (() -> Unit)?
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            ProfileMenuItem(
                icon = Icons.Default.Psychology,
                title = "Bộ câu hỏi lối sống",
                subtitle = "Cập nhật thói quen & trọng số tương thích",
                onClick = { onNavigate(HomieRoutes.LIFESTYLE_QUIZ) }
            )
            HorizontalDivider()
            ProfileMenuItem(
                icon = Icons.Default.VerifiedUser,
                title = "Xác minh danh tính (KYC)",
                subtitle = "Email sinh viên & CCCD (OCR)",
                onClick = { onNavigate(HomieRoutes.KYC_VERIFICATION) }
            )
            HorizontalDivider()
            ProfileMenuItem(
                icon = Icons.Default.AutoAwesome,
                title = "Phân tích độ tương thích",
                subtitle = "Khám phá & so sánh độ hợp với bạn ở ghép",
                onClick = { onNavigate(HomieRoutes.MATCH_EXPLORER) }
            )
            HorizontalDivider()
            ProfileMenuItem(
                icon = Icons.Default.Notifications,
                title = "Trung tâm thông báo",
                subtitle = if (unreadCount > 0) "$unreadCount thông báo chưa đọc" else "Đã xem tất cả",
                onClick = { onNavigate(HomieRoutes.NOTIFICATIONS) }
            )
            HorizontalDivider()
            ProfileMenuItem(
                icon = Icons.Default.Settings,
                title = "Cài đặt & Quyền riêng tư",
                subtitle = "Dark Mode, ẩn hồ sơ, danh sách chặn",
                onClick = { onNavigate(HomieRoutes.SETTINGS_PRIVACY) }
            )
            HorizontalDivider()
            ProfileMenuItem(
                icon = Icons.AutoMirrored.Filled.Login,
                title = "Onboarding & Đăng nhập",
                subtitle = "Xem lại màn hình giới thiệu / đổi tài khoản",
                onClick = { onNavigate(HomieRoutes.ONBOARDING_AUTH) }
            )
            if (isAdmin) {
                HorizontalDivider()
                ProfileMenuItem(
                    icon = Icons.Default.AdminPanelSettings,
                    title = "Admin Dashboard",
                    subtitle = "Thống kê hệ thống & kiểm duyệt",
                    onClick = { onNavigate(HomieRoutes.ADMIN_DASHBOARD) }
                )
            }
            if (onSignOut != null) {
                HorizontalDivider()
                ProfileMenuItem(
                    icon = Icons.AutoMirrored.Filled.Logout,
                    title = "Đăng xuất",
                    subtitle = "Thoát phiên đăng nhập hiện tại",
                    onClick = onSignOut
                )
            }
        }
    }
}

@Composable
private fun ProfileMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(title, fontWeight = FontWeight.Medium) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, contentDescription = null) },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditProfileDialog(
    user: User,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(user.displayName) }
    var school by remember { mutableStateOf(user.schoolOrCompany) }
    var bio by remember { mutableStateOf(user.bio) }
    var hobbies by remember { mutableStateOf(user.hobbies.joinToString(", ")) }
    var gender by remember { mutableStateOf(user.gender.ifBlank { "other" }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chỉnh sửa hồ sơ") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Họ tên") },
                    singleLine = true,
                    isError = name.isBlank(),
                    supportingText = if (name.isBlank()) {
                        { Text("Họ tên không được để trống") }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Giới tính", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("male" to "Nam", "female" to "Nữ", "other" to "Khác").forEach { (key, label) ->
                        FilterChip(
                            selected = gender.equals(key, ignoreCase = true),
                            onClick = { gender = key },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = school,
                    onValueChange = { school = it },
                    label = { Text("Trường / Công ty") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Giới thiệu bản thân") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hobbies,
                    onValueChange = { hobbies = it },
                    label = { Text("Sở thích (cách nhau bởi dấu phẩy)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name.trim(), school.trim(), bio.trim(), hobbies, gender) }
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}
