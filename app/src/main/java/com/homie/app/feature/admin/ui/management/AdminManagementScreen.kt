package com.homie.app.feature.admin.ui

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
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
import com.homie.app.core.ui.components.LoadingState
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

    AdminScaffold(
        title = "Quản trị hệ thống",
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
                    PrimaryTabRow(
                        selectedTabIndex = state.selectedTab.ordinal,
                        containerColor = MaterialTheme.colorScheme.background
                    ) {
                        ManagementTab.entries.forEach { tab ->
                            Tab(
                                selected = state.selectedTab == tab,
                                onClick = { onSelectTab(tab) },
                                text = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }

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
                    AdminConfirmDialog(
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
                    AdminConfirmDialog(
                        title = title,
                        message = message,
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
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChange,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Xoá tìm kiếm")
                        }
                    }
                },
                placeholder = { Text("Tìm theo tên, email, trường/công ty...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = state.selectedUserStatus == null,
                        onClick = { onSelectUserStatus(null) },
                        label = { Text("Tất cả (${state.users.size})") }
                    )
                }
                listOf(
                    VerificationStatus.VERIFIED,
                    VerificationStatus.PENDING,
                    VerificationStatus.REJECTED,
                    VerificationStatus.UNVERIFIED
                ).forEach { st ->
                    item {
                        FilterChip(
                            selected = state.selectedUserStatus == st,
                            onClick = { onSelectUserStatus(st) },
                            label = { Text(verificationStatusLabel(st)) }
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
            val (pillBg, pillFg) = when {
                user.role == UserRole.ADMIN -> scheme.primaryContainer to scheme.onPrimaryContainer
                user.verificationStatus == VerificationStatus.VERIFIED -> scheme.secondaryContainer to scheme.onSecondaryContainer
                user.verificationStatus == VerificationStatus.PENDING -> scheme.tertiaryContainer to scheme.onTertiaryContainer
                user.verificationStatus == VerificationStatus.REJECTED -> scheme.errorContainer to scheme.onErrorContainer
                else -> scheme.surfaceVariant to scheme.onSurfaceVariant
            }
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = AdminCardShape,
                colors = CardDefaults.outlinedCardColors(containerColor = scheme.surface),
                border = BorderStroke(1.dp, scheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                        Spacer(Modifier.width(8.dp))
                        AdminPill(
                            text = if (user.role == UserRole.ADMIN) "ADMIN" else verificationStatusLabel(user.verificationStatus),
                            containerColor = pillBg,
                            contentColor = pillFg
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onRequestToggleRole(user) },
                            enabled = !isSelf && !state.isSubmitting
                        ) {
                            Text(if (user.role == UserRole.ADMIN) "Hạ quyền User" else "Cấp Admin", maxLines = 1)
                        }
                        IconButton(
                            onClick = { onToggleVisibility(user.uid) },
                            enabled = !isSelf && !state.isSubmitting
                        ) {
                            Icon(
                                imageVector = if (user.isProfileVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (user.isProfileVisible) "Ẩn hồ sơ" else "Hiện hồ sơ"
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = { onRequestDeleteUser(user) },
                            enabled = !isSelf && !state.isSubmitting
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Xoá tài khoản",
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
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChange,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Xoá tìm kiếm")
                        }
                    }
                },
                placeholder = { Text("Tìm theo tiêu đề, quận, địa chỉ...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = state.onlyScamFlagged,
                        onClick = onToggleOnlyScamFlagged,
                        label = { Text("AI cảnh báo lừa đảo") },
                        leadingIcon = { Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.selectedListingStatus == null,
                        onClick = { onSelectListingStatus(null) },
                        label = { Text("Tất cả (${state.listings.size})") }
                    )
                }
                listOf(
                    ListingStatus.ACTIVE,
                    ListingStatus.HIDDEN,
                    ListingStatus.MATCHED,
                    ListingStatus.DRAFT
                ).forEach { st ->
                    item {
                        FilterChip(
                            selected = state.selectedListingStatus == st,
                            onClick = { onSelectListingStatus(st) },
                            label = { Text(listingStatusLabel(st)) }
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
            val (statusBg, statusFg) = when (listing.status) {
                ListingStatus.ACTIVE -> scheme.secondaryContainer to scheme.onSecondaryContainer
                ListingStatus.HIDDEN -> scheme.errorContainer to scheme.onErrorContainer
                ListingStatus.MATCHED -> scheme.primaryContainer to scheme.onPrimaryContainer
                else -> scheme.surfaceVariant to scheme.onSurfaceVariant
            }
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = AdminCardShape,
                colors = CardDefaults.outlinedCardColors(containerColor = scheme.surface),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (listing.aiScamFlagged) scheme.error.copy(alpha = 0.45f) else scheme.outlineVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = listing.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(8.dp))
                        AdminPill(
                            text = listingStatusLabel(listing.status),
                            containerColor = statusBg,
                            contentColor = statusFg
                        )
                    }
                    Text(
                        text = "${formatAdminVnd(listing.pricePerMonthVnd)}/tháng • ${listing.district} • ${listing.viewCount} lượt xem",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                    if (listing.aiScamFlagged) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = scheme.error
                            )
                            Text(
                                text = "AI cảnh báo: ${listing.aiScamReason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onToggleHidden(listing.id, listing.status) },
                            enabled = !state.isSubmitting
                        ) {
                            Text(if (listing.status == ListingStatus.HIDDEN) "Hiện lại" else "Ẩn tin", maxLines = 1)
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = { onRequestDeleteListing(listing) },
                            enabled = !state.isSubmitting
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Xoá tin", tint = scheme.error)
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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Danh mục động (${categories.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = onOpenAddCategory) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Thêm danh mục")
                }
            }
        }
        items(categories, key = { it.id }) { cat ->
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = AdminCardShape,
                colors = CardDefaults.outlinedCardColors(containerColor = scheme.surface),
                border = BorderStroke(1.dp, scheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cat.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(categoryTypeLabel(cat.type), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                    Switch(checked = cat.isActive, onCheckedChange = { onToggleCategoryActive(cat.id) })
                    IconButton(onClick = { onRequestDeleteCategory(cat) }) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Xoá danh mục",
                            modifier = Modifier.size(18.dp),
                            tint = scheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Mẫu thoả thuận (${templates.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = onOpenAddTemplate) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Thêm mẫu")
                }
            }
        }
        items(templates, key = { it.id }) { tpl ->
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = AdminCardShape,
                colors = CardDefaults.outlinedCardColors(containerColor = scheme.surface),
                border = BorderStroke(1.dp, scheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(tpl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (tpl.description.isNotBlank()) {
                            Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        Text("Giờ yên tĩnh: ${tpl.defaultQuietHours}", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onRequestDeleteTemplate(tpl) }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Xoá mẫu", tint = scheme.error)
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
    when (dialog) {
        ManagementDialog.ADD_CATEGORY -> {
            var type by remember { mutableStateOf(CategoryType.AMENITY) }
            var name by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Thêm danh mục mới") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(CategoryType.all) { t ->
                                FilterChip(
                                    selected = type == t,
                                    onClick = { type = t },
                                    label = { Text(categoryTypeLabel(t)) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Tên danh mục") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onAddCategory(type, name) },
                        enabled = name.isNotBlank() && !isSubmitting
                    ) { Text("Thêm") }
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
                title = { Text("Thêm mẫu thoả thuận mới") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên mẫu") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Mô tả ngắn") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = utility, onValueChange = { utility = it }, label = { Text("Chia điện nước") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = quiet, onValueChange = { quiet = it }, label = { Text("Giờ yên tĩnh") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = guest, onValueChange = { guest = it }, label = { Text("Khách qua đêm") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = pet, onValueChange = { pet = it }, label = { Text("Thú cưng") }, modifier = Modifier.fillMaxWidth())
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onAddTemplate(name, desc, utility, quiet, guest, pet) },
                        enabled = name.isNotBlank() && !isSubmitting
                    ) { Text("Lưu mẫu") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
            )
        }

        null -> Unit
    }
}

@Preview(name = "Admin Management Light", showBackground = true)
@Preview(name = "Admin Management Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AdminManagementPreview() {
    HomieTheme {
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
