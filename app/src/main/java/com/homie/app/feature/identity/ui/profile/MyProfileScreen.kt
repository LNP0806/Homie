package com.homie.app.feature.identity.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.model.User
import com.homie.app.core.model.UserRole
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAvatar
import com.homie.app.core.ui.designsystem.HomieConfirmDialog
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassPill
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.designsystem.HomieVerificationBadge
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.core.ui.theme.LocalBottomNavInset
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

    val tokens = HomieTheme.tokens
    val bottomInset = LocalBottomNavInset.current

    HomieScaffold(
        title = "Hồ sơ cá nhân",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        actions = {
            Box(modifier = Modifier.padding(end = 6.dp)) {
                HomieIconGlassButton(
                    onClick = { onNavigate(HomieRoutes.NOTIFICATIONS) },
                    contentDescription = "Thông báo"
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (state.unreadNotificationCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(tokens.accentGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.unreadNotificationCount > 9) "9+" else state.unreadNotificationCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
            HomieIconGlassButton(
                onClick = { onNavigate(HomieRoutes.SETTINGS_PRIVACY) },
                contentDescription = "Cài đặt",
                modifier = Modifier.padding(end = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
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
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 10.dp,
                        bottom = bottomInset + 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        ProfileHeaderCard(
                            user = user,
                            onEditClick = { showEditDialog = true },
                            onChangeAvatarClick = { avatarPicker.launch("image/*") },
                            onPreviewClick = { onNavigate(HomieRoutes.userCompatibility(user.uid)) },
                            onOpenQuiz = { onNavigate(HomieRoutes.LIFESTYLE_QUIZ) }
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
            shape = RoundedCornerShape(tokens.sheetCornerRadius),
            containerColor = tokens.glassSurfaceElevated,
            title = {
                Text(
                    text = "Thêm ảnh hồ sơ (tối đa 6)",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                HomieGlassTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = "URL ảnh (https://...)",
                    placeholder = "https://example.com/photo.jpg"
                )
            },
            confirmButton = {
                HomieGradientButton(
                    text = "Thêm",
                    enabled = urlInput.isNotBlank(),
                    onClick = {
                        onAddPhoto(urlInput.trim())
                        showAddPhotoDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showAddPhotoDialog = false }) {
                    Text("Hủy", style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }

    if (showSignOutConfirm && onSignOut != null) {
        HomieConfirmDialog(
            title = "Đăng xuất?",
            message = "Bạn sẽ thoát khỏi phiên đăng nhập hiện tại trên thiết bị này.",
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileHeaderCard(
    user: User,
    onEditClick: () -> Unit,
    onChangeAvatarClick: () -> Unit,
    onPreviewClick: () -> Unit,
    onOpenQuiz: () -> Unit
) {
    val tokens = HomieTheme.tokens
    val displayName = user.displayName.ifBlank { "Người dùng Homie" }
    val isVerified = user.verificationStatus == VerificationStatus.VERIFIED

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
                Box(modifier = Modifier.clickable(onClick = onChangeAvatarClick)) {
                    HomieAvatar(
                        name = displayName,
                        photoUrl = user.avatarUrl.ifBlank { null },
                        size = 76.dp,
                        showGradientRing = true,
                        isVerified = isVerified
                    )
                    Surface(
                        onClick = onChangeAvatarClick,
                        shape = CircleShape,
                        color = tokens.glassSurfaceElevated,
                        border = BorderStroke(1.dp, tokens.glassBorder),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "Đổi ảnh đại diện",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = user.schoolOrCompany.ifBlank { "Chưa cập nhật trường / công ty" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    HomieVerificationBadge(status = user.verificationStatus)
                }

                HomieIconGlassButton(
                    onClick = onEditClick,
                    contentDescription = "Chỉnh sửa hồ sơ"
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Quick Stats Strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = tokens.glassSurface,
                border = BorderStroke(1.dp, tokens.glassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileStatItem(
                        label = "Uy tín",
                        value = "${user.trustScore}/5.0",
                        highlight = true
                    )
                    ProfileStatDivider()
                    ProfileStatItem(
                        label = "Bộ ảnh",
                        value = "${user.photoUrls.size}/6"
                    )
                    ProfileStatDivider()
                    ProfileStatItem(
                        label = "Hiển thị",
                        value = if (user.isProfileVisible) "Công khai" else "Đang ẩn",
                        onClick = onOpenQuiz
                    )
                }
            }

            if (user.bio.isNotBlank()) {
                Text(
                    text = user.bio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (user.badges.isNotEmpty() || user.hobbies.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    user.badges.forEach { badge ->
                        HomieStatusPill(
                            text = badge,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        )
                    }
                    user.hobbies.forEach { hobby ->
                        HomieGlassPill {
                            Text(
                                text = hobby,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomieGlassButton(
                    text = "Đổi ảnh",
                    onClick = onChangeAvatarClick,
                    modifier = Modifier.weight(1f),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AddAPhoto,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                HomieGlassButton(
                    text = "Xem trước",
                    onClick = onPreviewClick,
                    modifier = Modifier.weight(1f),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun ProfileStatItem(
    label: String,
    value: String,
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProfileStatDivider() {
    Box(
        modifier = Modifier
            .size(width = 1.dp, height = 26.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
private fun PhotoGalleryCard(
    photoUrls: List<String>,
    onPickFromDevice: () -> Unit,
    onAddPhotoClick: () -> Unit,
    onRemovePhoto: (String) -> Unit
) {
    val tokens = HomieTheme.tokens
    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bộ ảnh cá nhân",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                HomieStatusPill(
                    text = "${photoUrls.size}/6 ảnh",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            if (photoUrls.isEmpty()) {
                Text(
                    text = "Chưa có ảnh nào. Thêm ảnh giúp hồ sơ nổi bật và tăng độ tin cậy với bạn ở ghép.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(photoUrls) { url ->
                        Box(
                            modifier = Modifier
                                .size(width = 112.dp, height = 128.dp)
                                .clip(RoundedCornerShape(18.dp))
                        ) {
                            HomieImage(
                                model = url,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(36.dp)
                                    .clickable { onRemovePhoto(url) }
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = tokens.overlaySheet,
                                    border = BorderStroke(1.dp, tokens.overlayBorder),
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Xóa ảnh",
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomieGlassButton(
                    text = "Chọn từ máy",
                    onClick = onPickFromDevice,
                    enabled = photoUrls.size < 6,
                    modifier = Modifier.weight(1f),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                HomieGlassButton(
                    text = "Thêm URL",
                    onClick = onAddPhotoClick,
                    enabled = photoUrls.size < 6,
                    modifier = Modifier.weight(1f),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AddAPhoto,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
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
    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 6.dp)
    ) {
        ProfileMenuItem(
            icon = Icons.Rounded.Psychology,
            iconTint = MaterialTheme.colorScheme.primary,
            iconBg = MaterialTheme.colorScheme.primaryContainer,
            title = "Bộ câu hỏi lối sống",
            subtitle = "Cập nhật thói quen & trọng số tương thích",
            onClick = { onNavigate(HomieRoutes.LIFESTYLE_QUIZ) }
        )
        MenuGlassDivider()
        ProfileMenuItem(
            icon = Icons.Rounded.VerifiedUser,
            iconTint = MaterialTheme.colorScheme.secondary,
            iconBg = MaterialTheme.colorScheme.secondaryContainer,
            title = "Xác minh danh tính (KYC)",
            subtitle = "Email sinh viên & CCCD (OCR)",
            onClick = { onNavigate(HomieRoutes.KYC_VERIFICATION) }
        )
        MenuGlassDivider()
        ProfileMenuItem(
            icon = Icons.Rounded.AutoAwesome,
            iconTint = MaterialTheme.colorScheme.tertiary,
            iconBg = MaterialTheme.colorScheme.tertiaryContainer,
            title = "Phân tích độ tương thích",
            subtitle = "Khám phá & so sánh độ hợp với bạn ở ghép",
            onClick = { onNavigate(HomieRoutes.MATCH_EXPLORER) }
        )
        MenuGlassDivider()
        ProfileMenuItem(
            icon = Icons.Rounded.Notifications,
            iconTint = MaterialTheme.colorScheme.primary,
            iconBg = MaterialTheme.colorScheme.primaryContainer,
            title = "Trung tâm thông báo",
            subtitle = if (unreadCount > 0) "$unreadCount thông báo chưa đọc" else "Đã xem tất cả",
            badgeCount = unreadCount,
            onClick = { onNavigate(HomieRoutes.NOTIFICATIONS) }
        )
        MenuGlassDivider()
        ProfileMenuItem(
            icon = Icons.Rounded.Settings,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            iconBg = MaterialTheme.colorScheme.surfaceVariant,
            title = "Cài đặt & Quyền riêng tư",
            subtitle = "Giao diện Sáng/Tối, ẩn hồ sơ, danh sách chặn",
            onClick = { onNavigate(HomieRoutes.SETTINGS_PRIVACY) }
        )
        MenuGlassDivider()
        ProfileMenuItem(
            icon = Icons.AutoMirrored.Rounded.Login,
            iconTint = MaterialTheme.colorScheme.secondary,
            iconBg = MaterialTheme.colorScheme.secondaryContainer,
            title = "Onboarding & Đăng nhập",
            subtitle = "Xem lại màn hình giới thiệu / đổi tài khoản",
            onClick = { onNavigate(HomieRoutes.ONBOARDING_AUTH) }
        )
        if (isAdmin) {
            MenuGlassDivider()
            ProfileMenuItem(
                icon = Icons.Rounded.AdminPanelSettings,
                iconTint = MaterialTheme.colorScheme.tertiary,
                iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                title = "Admin Dashboard",
                subtitle = "Thống kê hệ thống & kiểm duyệt",
                onClick = { onNavigate(HomieRoutes.ADMIN_DASHBOARD) }
            )
        }
        if (onSignOut != null) {
            MenuGlassDivider()
            ProfileMenuItem(
                icon = Icons.AutoMirrored.Rounded.Logout,
                iconTint = MaterialTheme.colorScheme.error,
                iconBg = MaterialTheme.colorScheme.errorContainer,
                title = "Đăng xuất",
                subtitle = "Thoát phiên đăng nhập hiện tại",
                isDestructive = true,
                onClick = onSignOut
            )
        }
    }
}

@Composable
private fun MenuGlassDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    )
}

@Composable
private fun ProfileMenuItem(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    badgeCount: Int = 0,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val tokens = HomieTheme.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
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
                modifier = Modifier.size(21.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(tokens.accentGradient)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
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
    val tokens = HomieTheme.tokens

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(tokens.sheetCornerRadius),
        containerColor = tokens.glassSurfaceElevated,
        title = {
            Text(
                text = "Chỉnh sửa hồ sơ",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomieGlassTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Họ tên",
                    isError = name.isBlank(),
                    supportingText = if (name.isBlank()) "Họ tên không được để trống" else null
                )
                Text(
                    text = "Giới tính",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("male" to "Nam", "female" to "Nữ", "other" to "Khác").forEach { (key, label) ->
                        HomieFilterChip(
                            label = label,
                            selected = gender.equals(key, ignoreCase = true),
                            onClick = { gender = key }
                        )
                    }
                }
                HomieGlassTextField(
                    value = school,
                    onValueChange = { school = it },
                    label = "Trường / Công ty"
                )
                HomieGlassTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = "Giới thiệu bản thân",
                    singleLine = false,
                    minLines = 2
                )
                HomieGlassTextField(
                    value = hobbies,
                    onValueChange = { hobbies = it },
                    label = "Sở thích (cách nhau bởi dấu phẩy)"
                )
            }
        },
        confirmButton = {
            HomieGradientButton(
                text = "Lưu",
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name.trim(), school.trim(), bio.trim(), hobbies, gender) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy", style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}
