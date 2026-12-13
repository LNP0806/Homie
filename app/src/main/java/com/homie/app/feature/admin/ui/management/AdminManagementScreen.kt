package com.homie.app.feature.admin.ui

import android.content.res.Configuration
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import com.homie.app.core.ui.components.ErrorState
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.admin.data.AdminAgreementTemplate
import com.homie.app.feature.admin.data.AdminCategory
import com.homie.app.feature.admin.data.CategoryType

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
    AdminScaffold(
        title = "Quản lý hệ thống",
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
                    PrimaryTabRow(selectedTabIndex = state.selectedTab.ordinal) {
                        ManagementTab.entries.forEach { tab ->
                            Tab(
                                selected = state.selectedTab == tab,
                                onClick = { onSelectTab(tab) },
                                text = { Text(tab.label) }
                            )
                        }
                    }

                    when (state.selectedTab) {
                        ManagementTab.USERS -> UsersTab(
                            state = state,
                            onSearchQueryChange = onSearchQueryChange,
                            onSelectUserStatus = onSelectUserStatus,
                            onToggleRole = onToggleUserRole,
                            onToggleVisibility = onToggleUserVisibility,
                            onDeleteUser = onDeleteUser
                        )

                        ManagementTab.LISTINGS -> ListingsTab(
                            state = state,
                            onSearchQueryChange = onSearchQueryChange,
                            onSelectListingStatus = onSelectListingStatus,
                            onToggleOnlyScamFlagged = onToggleOnlyScamFlagged,
                            onToggleHidden = onToggleListingHidden,
                            onDeleteListing = onDeleteListing
                        )

                        ManagementTab.CONFIG -> ConfigTab(
                            categories = state.categories,
                            templates = state.templates,
                            onOpenAddCategory = { onOpenDialog(ManagementDialog.ADD_CATEGORY) },
                            onOpenAddTemplate = { onOpenDialog(ManagementDialog.ADD_TEMPLATE) },
                            onToggleCategoryActive = onToggleCategoryActive,
                            onDeleteCategory = onDeleteCategory,
                            onDeleteTemplate = onDeleteTemplate
                        )
                    }
                }

                ManagementDialogs(
                    dialog = state.activeDialog,
                    onDismiss = onDismissDialog,
                    onAddCategory = onAddCategory,
                    onAddTemplate = onAddTemplate
                )
            }
        }
    }
}

@Composable
private fun UsersTab(
    state: AdminManagementUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectUserStatus: (String?) -> Unit,
    onToggleRole: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onDeleteUser: (String) -> Unit
) {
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
        items(state.filteredUsers, key = { it.uid }) { user ->
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        AdminPill(
                            text = if (user.role == UserRole.ADMIN) "ADMIN" else verificationStatusLabel(user.verificationStatus),
                            containerColor = if (user.role == UserRole.ADMIN) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = if (user.role == UserRole.ADMIN) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { onToggleRole(user.uid) }) {
                            Text(if (user.role == UserRole.ADMIN) "Hạ quyền User" else "Cấp Admin")
                        }
                        IconButton(onClick = { onToggleVisibility(user.uid) }) {
                            Icon(
                                imageVector = if (user.isProfileVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Ẩn/hiện hồ sơ"
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { onDeleteUser(user.uid) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Xoá tài khoản", tint = MaterialTheme.colorScheme.error)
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
    onDeleteListing: (String) -> Unit
) {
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
                listOf(ListingStatus.ACTIVE, ListingStatus.HIDDEN, ListingStatus.MATCHED).forEach { st ->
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
        items(state.filteredListings, key = { it.id }) { listing ->
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                            modifier = Modifier.weight(1f)
                        )
                        AdminPill(
                            text = listingStatusLabel(listing.status),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Text(
                        text = "${formatAdminVnd(listing.pricePerMonthVnd)}/tháng • ${listing.district} • ${listing.viewCount} lượt xem",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (listing.aiScamFlagged) {
                        Text(
                            text = "⚠ AI cảnh báo: ${listing.aiScamReason}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { onToggleHidden(listing.id, listing.status) }) {
                            Text(if (listing.status == ListingStatus.HIDDEN) "Hiện lại" else "Ẩn tin")
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { onDeleteListing(listing.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Xoá tin", tint = MaterialTheme.colorScheme.error)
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
    onDeleteCategory: (String) -> Unit,
    onDeleteTemplate: (String) -> Unit
) {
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
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cat.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(categoryTypeLabel(cat.type), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = cat.isActive, onCheckedChange = { onToggleCategoryActive(cat.id) })
                    IconButton(onClick = { onDeleteCategory(cat.id) }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Xoá danh mục", modifier = Modifier.size(18.dp))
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
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(tpl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (tpl.description.isNotBlank()) {
                            Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Giờ yên tĩnh: ${tpl.defaultQuietHours}", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { onDeleteTemplate(tpl.id) }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Xoá mẫu", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagementDialogs(
    dialog: ManagementDialog?,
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
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = { Button(onClick = { onAddCategory(type, name) }) { Text("Thêm") } },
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
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên mẫu") })
                        OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Mô tả ngắn") })
                        OutlinedTextField(value = utility, onValueChange = { utility = it }, label = { Text("Chia điện nước") })
                        OutlinedTextField(value = quiet, onValueChange = { quiet = it }, label = { Text("Giờ yên tĩnh") })
                        OutlinedTextField(value = guest, onValueChange = { guest = it }, label = { Text("Khách qua đêm") })
                        OutlinedTextField(value = pet, onValueChange = { pet = it }, label = { Text("Thú cưng") })
                    }
                },
                confirmButton = {
                    Button(onClick = { onAddTemplate(name, desc, utility, quiet, guest, pet) }) { Text("Lưu mẫu") }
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
