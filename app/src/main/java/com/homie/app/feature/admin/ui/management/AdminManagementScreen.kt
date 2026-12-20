package com.homie.app.feature.admin.ui

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.User
import com.homie.app.core.model.UserRole
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.EmptyState
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieAvatar
import com.homie.app.core.ui.designsystem.HomieConfirmDialog
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieScamWarningBanner
import com.homie.app.core.ui.designsystem.HomieSectionHeader
import com.homie.app.core.ui.designsystem.HomieSegmentedControl
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.admin.data.AdminAgreementTemplate
import com.homie.app.feature.admin.data.AdminCategory
import com.homie.app.feature.admin.data.CategoryType

private sealed interface PendingAdminDelete {
    data class UserItem(val uid: String, val name: String) : PendingAdminDelete
    data class ListingItem(val id: String, val title: String) : PendingAdminDelete
    data class CategoryItem(val id: String, val name: String) : PendingAdminDelete
    data class TemplateItem(val id: String, val name: String) : PendingAdminDelete
}

private data class PendingRoleChange(
    val uid: String,
    val name: String,
    val isCurrentlyAdmin: Boolean
)

@Composable
fun AdminManagementScreen(
    onBack: () -> Unit,
    viewModel: AdminManagementViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AdminManagementContent(
        state = state,
        onBack = onBack,
        onSelectTab = viewModel::selectTab,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onSelectUserStatus = viewModel::selectUserStatus,
        onSelectListingStatus = viewModel::selectListingStatus,
        onToggleOnlyScamFlagged = viewModel::toggleOnlyScamFlagged,
        onOpenDialog = viewModel::openDialog,
        onDismissDialog = viewModel::dismissDialog,
        onToggleUserRole = viewModel::toggleUserRole,
        onToggleUserVisibility = viewModel::toggleUserVisibility,
        onDeleteUser = viewModel::deleteUser,
        onToggleListingHidden = viewModel::toggleListingHidden,
        onDeleteListing = viewModel::deleteListing,
        onAddCategory = viewModel::addCategory,
        onToggleCategoryActive = viewModel::toggleCategoryActive,
        onDeleteCategory = viewModel::deleteCategory,
        onAddTemplate = viewModel::addTemplate,
        onDeleteTemplate = viewModel::deleteTemplate,
        onMessageShown = viewModel::onMessageShown,
        onRetry = viewModel::retry
    )
}

@Composable
internal fun AdminManagementContent(
    state: AdminManagementUiState,
    onBack: () -> Unit,
    onSelectTab: (ManagementTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectUserStatus: (String?) -> Unit,
    onSelectListingStatus: (String?) -> Unit,
    onToggleOnlyScamFlagged: () -> Unit,
    onOpenDialog: (ManagementDialog) -> Unit,
    onDismissDialog: () -> Unit,
    onToggleUserRole: (String) -> Unit,
    onToggleUserVisibility: (String) -> Unit,
    onDeleteUser: (String) -> Unit,
    onToggleListingHidden: (String, String) -> Unit,
    onDeleteListing: (String) -> Unit,
    onAddCategory: (String, String) -> Unit,
    onToggleCategoryActive: (String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onAddTemplate: (String, String, String, String, String, String) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onMessageShown: () -> Unit,
    onRetry: () -> Unit
) {
    var pendingDelete by remember { mutableStateOf<PendingAdminDelete?>(null) }
    var pendingRoleChange by remember { mutableStateOf<PendingRoleChange?>(null) }

    HomieScaffold(
        title = "Quản trị hệ thống",
        subtitle = "${state.users.size} tài khoản • ${state.listings.size} tin đăng",
        onBack = onBack,
        userMessage = state.userMessage,
        onMessageShown = onMessageShown
    ) { padding ->
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            state.errorMessage != null -> ErrorState(
                message = state.errorMessage,
                onRetry = onRetry,
                modifier = Modifier.padding(padding)
            )
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    HomieSegmentedControl(
                        options = listOf("Người dùng", "Tin đăng", "Danh mục"),
                        selectedIndex = state.selectedTab.ordinal,
                        onSelect = { idx -> onSelectTab(ManagementTab.entries[idx]) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )

                    when (state.selectedTab) {
                        ManagementTab.USERS -> UsersTab(
                            state = state,
                            onSearchQueryChange = onSearchQueryChange,
                            onSelectUserStatus = onSelectUserStatus,
                            onRequestToggleRole = { user ->
                                pendingRoleChange = PendingRoleChange(
                                    uid = user.uid,
                                    name = user.displayName.ifBlank { user.email },
                                    isCurrentlyAdmin = user.role == UserRole.ADMIN
                                )
                            },
                            onToggleVisibility = onToggleUserVisibility,
                            onRequestDeleteUser = { user ->
                                pendingDelete = PendingAdminDelete.UserItem(user.uid, user.displayName)
                            }
                        )

                        ManagementTab.LISTINGS -> ListingsTab(
                            state = state,
                            onSearchQueryChange = onSearchQueryChange,
                            onSelectListingStatus = onSelectListingStatus,
                            onToggleOnlyScamFlagged = onToggleOnlyScamFlagged,
                            onToggleHidden = onToggleListingHidden,
                            onRequestDeleteListing = { listing ->
                                pendingDelete = PendingAdminDelete.ListingItem(listing.id, listing.title)
                            }
                        )

                        ManagementTab.CONFIG -> ConfigTab(
                            categories = state.categories,
                            templates = state.templates,
                            onOpenAddCategory = { onOpenDialog(ManagementDialog.ADD_CATEGORY) },
                            onOpenAddTemplate = { onOpenDialog(ManagementDialog.ADD_TEMPLATE) },
                            onToggleCategoryActive = onToggleCategoryActive,
                            onRequestDeleteCategory = { cat ->
                                pendingDelete = PendingAdminDelete.CategoryItem(cat.id, cat.name)
                            },
                            onRequestDeleteTemplate = { tpl ->
                                pendingDelete = PendingAdminDelete.TemplateItem(tpl.id, tpl.name)
                            }
                        )
                    }
                }

                ManagementDialogs(
                    dialog = state.activeDialog,
                    isSubmitting = state.isSubmitting,
                    onDismiss = onDismissDialog,
                    onAddCategory = onAddCategory,
                    onAddTemplate = onAddTemplate
                )

                pendingRoleChange?.let { target ->
                    val title = if (target.isCurrentlyAdmin) "Hạ quyền quản trị?" else "Cấp quyền quản trị?"
                    val message = if (target.isCurrentlyAdmin) {
                        "\"${target.name}\" sẽ trở về quyền người dùng thông thường."
                    } else {
                        "\"${target.name}\" sẽ có toàn quyền quản trị hệ thống."
                    }
                    HomieConfirmDialog(
                        title = title,
                        message = message,
                        confirmLabel = if (target.isCurrentlyAdmin) "Hạ quyền" else "Cấp Admin",
                        isDestructive = target.isCurrentlyAdmin,
                        onConfirm = {
                            onToggleUserRole(target.uid)
                            pendingRoleChange = null
                        },
                        onDismiss = { pendingRoleChange = null }
                    )
                }

                pendingDelete?.let { target ->
                    val (title, message) = when (target) {
                        is PendingAdminDelete.UserItem -> "Xoá tài khoản?" to "Tài khoản \"${target.name}\" sẽ bị xoá khỏi hệ thống."
                        is PendingAdminDelete.ListingItem -> "Xoá tin đăng?" to "Tin \"${target.title}\" sẽ bị xoá vĩnh viễn."
                        is PendingAdminDelete.CategoryItem -> "Xoá danh mục?" to "Danh mục \"${target.name}\" sẽ bị gỡ khỏi cấu hình."
                        is PendingAdminDelete.TemplateItem -> "Xoá mẫu thoả thuận?" to "Mẫu \"${target.name}\" sẽ bị xoá khỏi danh sách."
                    }
                    HomieConfirmDialog(
                        title = title,
                        message = message,
                        confirmLabel = "Xoá",
                        isDestructive = true,
                        onConfirm = {
                            when (target) {
                                is PendingAdminDelete.UserItem -> onDeleteUser(target.uid)
                                is PendingAdminDelete.ListingItem -> onDeleteListing(target.id)
                                is PendingAdminDelete.CategoryItem -> onDeleteCategory(target.id)
                                is PendingAdminDelete.TemplateItem -> onDeleteTemplate(target.id)
                            }
                            pendingDelete = null
                        },
                        onDismiss = { pendingDelete = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun UsersTab(
    state: AdminManagementUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectUserStatus: (String?) -> Unit,
    onRequestToggleRole: (User) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onRequestDeleteUser: (User) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = HomieTheme.tokens

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HomieGlassTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChange,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (state.searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Xoá tìm kiếm")
                        }
                    }
                } else {
                    null
                },
                placeholder = "Tìm theo tên, email, trường/công ty...",
                singleLine = true
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    HomieFilterChip(
                        label = "Tất cả (${state.users.size})",
                        selected = state.selectedUserStatus == null,
                        onClick = { onSelectUserStatus(null) }
                    )
                }
                listOf(
                    VerificationStatus.VERIFIED,
                    VerificationStatus.PENDING,
                    VerificationStatus.REJECTED,
                    VerificationStatus.UNVERIFIED
                ).forEach { st ->
                    item {
                        HomieFilterChip(
                            label = verificationStatusLabel(st),
                            selected = state.selectedUserStatus == st,
                            onClick = { onSelectUserStatus(st) }
                        )
                    }
                }
            }
        }
        if (state.filteredUsers.isEmpty()) {
            item {
                EmptyState("Không tìm thấy người dùng phù hợp.")
            }
        }
        items(state.filteredUsers, key = { it.uid }) { user ->
            val isSelf = user.uid == state.currentUserId
            val isAdmin = user.role == UserRole.ADMIN
            val actionsEnabled = !isSelf && !state.isSubmitting
            val (pillBg, pillFg) = when {
                isAdmin -> scheme.primaryContainer to scheme.onPrimaryContainer
                user.verificationStatus == VerificationStatus.VERIFIED -> tokens.successContainer to tokens.onSuccessContainer
                user.verificationStatus == VerificationStatus.PENDING -> scheme.tertiaryContainer to scheme.onTertiaryContainer
                user.verificationStatus == VerificationStatus.REJECTED -> scheme.errorContainer to scheme.onErrorContainer
                else -> scheme.surfaceVariant to scheme.onSurfaceVariant
            }
            HomieGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HomieAvatar(
                            name = user.displayName,
                            photoUrl = user.avatarUrl,
                            size = 42.dp,
                            showGradientRing = isAdmin,
                            isVerified = user.verificationStatus == VerificationStatus.VERIFIED
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSelf) "${user.displayName} (Bạn)" else user.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = user.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        HomieStatusPill(
                            text = if (isAdmin) "ADMIN" else verificationStatusLabel(user.verificationStatus),
                            containerColor = pillBg,
                            contentColor = pillFg
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HomieGlassButton(
                            text = if (isAdmin) "Hạ quyền User" else "Cấp Admin",
                            onClick = { onRequestToggleRole(user) },
                            modifier = Modifier.alpha(if (actionsEnabled) 1f else 0.45f),
                            enabled = actionsEnabled,
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.AdminPanelSettings,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                        AdminIconGlassButton(
                            onClick = { onToggleVisibility(user.uid) },
                            contentDescription = if (user.isProfileVisible) "Ẩn hồ sơ" else "Hiện hồ sơ",
                            enabled = actionsEnabled,
                            size = 44.dp
                        ) {
                            Icon(
                                imageVector = if (user.isProfileVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = if (user.isProfileVisible) scheme.primary else scheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        AdminIconGlassButton(
                            onClick = { onRequestDeleteUser(user) },
                            contentDescription = "Xoá tài khoản",
                            enabled = actionsEnabled,
                            size = 44.dp
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = if (isSelf) scheme.onSurfaceVariant.copy(alpha = 0.38f) else scheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ListingsTab(
    state: AdminManagementUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectListingStatus: (String?) -> Unit,
    onToggleOnlyScamFlagged: () -> Unit,
    onToggleHidden: (String, String) -> Unit,
    onRequestDeleteListing: (Listing) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = HomieTheme.tokens

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HomieGlassTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChange,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (state.searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Xoá tìm kiếm")
                        }
                    }
                } else {
                    null
                },
                placeholder = "Tìm theo tiêu đề, quận, địa chỉ...",
                singleLine = true
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    HomieFilterChip(
                        label = "AI cảnh báo",
                        selected = state.onlyScamFlagged,
                        onClick = onToggleOnlyScamFlagged,
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = if (state.onlyScamFlagged) Color.White else scheme.error
                            )
                        }
                    )
                }
                item {
                    HomieFilterChip(
                        label = "Tất cả (${state.listings.size})",
                        selected = state.selectedListingStatus == null,
                        onClick = { onSelectListingStatus(null) }
                    )
                }
                listOf(
                    ListingStatus.ACTIVE,
                    ListingStatus.HIDDEN,
                    ListingStatus.MATCHED,
                    ListingStatus.DRAFT
                ).forEach { st ->
                    item {
                        HomieFilterChip(
                            label = listingStatusLabel(st),
                            selected = state.selectedListingStatus == st,
                            onClick = { onSelectListingStatus(st) }
                        )
                    }
                }
            }
        }
        if (state.filteredListings.isEmpty()) {
            item {
                EmptyState("Không tìm thấy tin đăng phù hợp.")
            }
        }
        items(state.filteredListings, key = { it.id }) { listing ->
            val (stBg, stFg) = when (listing.status) {
                ListingStatus.ACTIVE -> tokens.successContainer to tokens.onSuccessContainer
                ListingStatus.HIDDEN -> scheme.errorContainer to scheme.onErrorContainer
                ListingStatus.MATCHED -> scheme.primaryContainer to scheme.onPrimaryContainer
                else -> scheme.surfaceVariant to scheme.onSurfaceVariant
            }
            HomieGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (listing.aiScamFlagged) scheme.error.copy(alpha = 0.5f) else tokens.glassBorder,
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        if (listing.imageUrls.isNotEmpty()) {
                            HomieImage(
                                model = listing.imageUrls.first(),
                                contentDescription = listing.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = listing.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(6.dp))
                                HomieStatusPill(
                                    text = listingStatusLabel(listing.status),
                                    containerColor = stBg,
                                    contentColor = stFg
                                )
                            }
                            Text(
                                text = "${formatAdminVnd(listing.pricePerMonthVnd)}/tháng • ${listing.district} • ${listing.viewCount} lượt xem",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }

                    if (listing.aiScamFlagged) {
                        HomieScamWarningBanner(reason = listing.aiScamReason)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HomieGlassButton(
                            text = if (listing.status == ListingStatus.HIDDEN) "Hiện lại" else "Ẩn tin",
                            onClick = { onToggleHidden(listing.id, listing.status) },
                            modifier = Modifier.alpha(if (!state.isSubmitting) 1f else 0.45f),
                            enabled = !state.isSubmitting,
                            leadingIcon = {
                                Icon(
                                    imageVector = if (listing.status == ListingStatus.HIDDEN) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                        Spacer(Modifier.weight(1f))
                        AdminIconGlassButton(
                            onClick = { onRequestDeleteListing(listing) },
                            contentDescription = "Xoá tin",
                            enabled = !state.isSubmitting,
                            size = 44.dp
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = scheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfigTab(
    categories: List<AdminCategory>,
    templates: List<AdminAgreementTemplate>,
    onOpenAddCategory: () -> Unit,
    onOpenAddTemplate: () -> Unit,
    onToggleCategoryActive: (String) -> Unit,
    onRequestDeleteCategory: (AdminCategory) -> Unit,
    onRequestDeleteTemplate: (AdminAgreementTemplate) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HomieSectionHeader(
                title = "Danh mục động (${categories.size})",
                actionLabel = "+ Thêm danh mục",
                onActionClick = onOpenAddCategory
            )
        }
        items(categories, key = { it.id }) { cat ->
            HomieGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(cat.name, style = MaterialTheme.typography.titleSmall)
                        HomieStatusPill(
                            text = categoryTypeLabel(cat.type),
                            containerColor = scheme.secondaryContainer,
                            contentColor = scheme.onSecondaryContainer
                        )
                    }
                    Switch(checked = cat.isActive, onCheckedChange = { onToggleCategoryActive(cat.id) })
                    IconButton(onClick = { onRequestDeleteCategory(cat) }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Xoá danh mục",
                            modifier = Modifier.size(20.dp),
                            tint = scheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            HomieSectionHeader(
                title = "Mẫu thoả thuận (${templates.size})",
                actionLabel = "+ Thêm mẫu",
                onActionClick = onOpenAddTemplate,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        items(templates, key = { it.id }) { tpl ->
            HomieGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(tpl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (tpl.description.isNotBlank()) {
                            Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        Text(
                            text = "Giờ yên tĩnh: ${tpl.defaultQuietHours}",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.primary
                        )
                    }
                    HomieIconGlassButton(
                        onClick = { onRequestDeleteTemplate(tpl) },
                        contentDescription = "Xoá mẫu",
                        size = 40.dp
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                            tint = scheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagementDialogs(
    dialog: ManagementDialog?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onAddCategory: (String, String) -> Unit,
    onAddTemplate: (String, String, String, String, String, String) -> Unit
) {
    val tokens = HomieTheme.tokens
    val dialogShape = RoundedCornerShape(tokens.sheetCornerRadius)

    when (dialog) {
        ManagementDialog.ADD_CATEGORY -> {
            var type by remember { mutableStateOf(CategoryType.AMENITY) }
            var name by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = dialogShape,
                containerColor = tokens.glassSurfaceElevated,
                title = { Text("Thêm danh mục mới", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(CategoryType.all) { t ->
                                HomieFilterChip(
                                    label = categoryTypeLabel(t),
                                    selected = type == t,
                                    onClick = { type = t }
                                )
                            }
                        }
                        HomieGlassTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = "Tên danh mục",
                            singleLine = true
                        )
                    }
                },
                confirmButton = {
                    HomieGradientButton(
                        text = "Thêm",
                        enabled = name.isNotBlank() && !isSubmitting,
                        onClick = { onAddCategory(type, name) }
                    )
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        ManagementDialog.ADD_TEMPLATE -> {
            var name by remember { mutableStateOf("") }
            var desc by remember { mutableStateOf("") }
            var utility by remember { mutableStateOf("Chia đều theo đầu người") }
            var quiet by remember { mutableStateOf("22:30 - 06:30") }
            var guest by remember { mutableStateOf("Báo trước 24 giờ") }
            var pet by remember { mutableStateOf("Không nuôi thú cưng") }
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = dialogShape,
                containerColor = tokens.glassSurfaceElevated,
                title = { Text("Thêm mẫu thoả thuận mới", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomieGlassTextField(value = name, onValueChange = { name = it }, label = "Tên mẫu", singleLine = true)
                        HomieGlassTextField(value = desc, onValueChange = { desc = it }, label = "Mô tả ngắn", singleLine = false)
                        HomieGlassTextField(value = utility, onValueChange = { utility = it }, label = "Chia điện nước", singleLine = false)
                        HomieGlassTextField(value = quiet, onValueChange = { quiet = it }, label = "Giờ yên tĩnh", singleLine = false)
                        HomieGlassTextField(value = guest, onValueChange = { guest = it }, label = "Khách qua đêm", singleLine = false)
                        HomieGlassTextField(value = pet, onValueChange = { pet = it }, label = "Thú cưng", singleLine = false)
                    }
                },
                confirmButton = {
                    HomieGradientButton(
                        text = "Lưu mẫu",
                        enabled = name.isNotBlank() && !isSubmitting,
                        onClick = { onAddTemplate(name, desc, utility, quiet, guest, pet) }
                    )
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        null -> Unit
    }
}

@Composable
private fun AdminIconGlassButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 44.dp,
    content: @Composable () -> Unit
) {
    val tokens = HomieTheme.tokens
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.45f)
            .semantics { this.contentDescription = contentDescription },
        shape = CircleShape,
        color = tokens.glassSurfaceElevated,
        border = BorderStroke(1.dp, tokens.glassBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                content()
            }
        }
    }
}

@Preview(name = "Admin Management Light", showBackground = true)
@Preview(name = "Admin Management Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AdminManagementPreview() {
    HomieTheme {
        HomieAuroraBackground {
            AdminManagementContent(
                state = AdminManagementUiState(
                    isLoading = false,
                    users = FakeDataset.users.take(3),
                    listings = listOf(Listing(id = "l1", title = "Phòng Q.5", pricePerMonthVnd = 2_500_000L, district = "Quận 5"))
                ),
                onBack = {},
                onSelectTab = {},
                onSearchQueryChange = {},
                onSelectUserStatus = {},
                onSelectListingStatus = {},
                onToggleOnlyScamFlagged = {},
                onOpenDialog = {},
                onDismissDialog = {},
                onToggleUserRole = {},
                onToggleUserVisibility = {},
                onDeleteUser = {},
                onToggleListingHidden = { _, _ -> },
                onDeleteListing = {},
                onAddCategory = { _, _ -> },
                onToggleCategoryActive = {},
                onDeleteCategory = {},
                onAddTemplate = { _, _, _, _, _, _ -> },
                onDeleteTemplate = {},
                onMessageShown = {},
                onRetry = {}
            )
        }
    }
}
