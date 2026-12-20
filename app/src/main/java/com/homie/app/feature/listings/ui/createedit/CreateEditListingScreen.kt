package com.homie.app.feature.listings.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationSearching
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingType
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.listings.model.HcmLandmark
import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingWithMeta
import com.homie.app.feature.listings.ui.common.ListingCard
import com.homie.app.feature.listings.ui.common.ListingFormatters
import com.homie.app.feature.listings.ui.common.ListingsScaffold
import com.homie.app.feature.listings.ui.common.ScamWarningBanner
import java.util.Locale

@Composable
fun CreateEditListingScreen(onBack: () -> Unit) {
    val viewModel: CreateEditListingViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.saveSucceeded) {
        if (state.saveSucceeded) {
            onBack()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addImages(uris.map { it.toString() })
        }
    }

    CreateEditListingContent(
        state = state,
        onBack = onBack,
        onSelectType = viewModel::selectType,
        onTitleChange = viewModel::onTitleChange,
        onDescriptionChange = viewModel::onDescriptionChange,
        onPriceChange = viewModel::onPriceChange,
        onDepositChange = viewModel::onDepositChange,
        onAreaChange = viewModel::onAreaChange,
        onSelectRoomType = viewModel::selectRoomType,
        onAdjustCurrentOccupants = viewModel::adjustCurrentOccupants,
        onAdjustMaxOccupants = viewModel::adjustMaxOccupants,
        onToggleAmenity = viewModel::toggleAmenity,
        onPickPhotos = {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onAddSamplePhoto = {
            viewModel.addImages(listOf("https://images.unsplash.com/photo-1522708323590-d24dbb6b0267?w=800"))
        },
        onRemovePhoto = viewModel::removeImage,
        onSelectDistrict = viewModel::selectDistrict,
        onAddressChange = viewModel::onAddressChange,
        onApplyLandmark = viewModel::applyLandmark,
        onGenderChange = viewModel::onPreferredGenderChange,
        onAgeRangeChange = viewModel::setAgeRange,
        onLifestyleNotesChange = viewModel::onLifestyleNotesChange,
        onPrevStep = viewModel::previousStep,
        onNextStep = viewModel::nextStep,
        onSaveDraft = viewModel::saveDraft,
        onPublish = viewModel::publish,
        onMessageShown = viewModel::onMessageShown
    )
}

@Composable
internal fun CreateEditListingContent(
    state: CreateEditListingUiState,
    onBack: () -> Unit,
    onSelectType: (String) -> Unit,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onDepositChange: (String) -> Unit,
    onAreaChange: (String) -> Unit,
    onSelectRoomType: (String) -> Unit,
    onAdjustCurrentOccupants: (Int) -> Unit,
    onAdjustMaxOccupants: (Int) -> Unit,
    onToggleAmenity: (String) -> Unit,
    onPickPhotos: () -> Unit,
    onAddSamplePhoto: () -> Unit,
    onRemovePhoto: (String) -> Unit,
    onSelectDistrict: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onApplyLandmark: (HcmLandmark) -> Unit,
    onGenderChange: (String) -> Unit,
    onAgeRangeChange: (Int, Int) -> Unit,
    onLifestyleNotesChange: (String) -> Unit,
    onPrevStep: () -> Unit,
    onNextStep: () -> Unit,
    onSaveDraft: () -> Unit,
    onPublish: () -> Unit,
    onMessageShown: () -> Unit
) {
    val stepTitles = listOf(
        "Bước 1/4: Loại tin đăng",
        "Bước 2/4: Thông tin phòng & Vị trí",
        "Bước 3/4: Tiêu chí bạn ở ghép",
        "Bước 4/4: Xem trước & Đăng tin"
    )

    ListingsScaffold(
        title = if (state.isEditMode) "Chỉnh sửa tin đăng" else "Đăng tin ở ghép",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        bottomBar = {
            Surface(tonalElevation = 4.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.currentStep > 0) {
                        OutlinedButton(
                            onClick = onPrevStep,
                            enabled = !state.isSubmitting
                        ) {
                            Text("Quay lại")
                        }
                    }
                    OutlinedButton(
                        onClick = onSaveDraft,
                        enabled = !state.isSubmitting
                    ) {
                        Text("Lưu nháp")
                    }
                    if (state.currentStep < state.totalSteps - 1) {
                        Button(
                            onClick = onNextStep,
                            modifier = Modifier.weight(1f),
                            enabled = !state.isSubmitting
                        ) {
                            Text("Tiếp tục")
                        }
                    } else {
                        Button(
                            onClick = onPublish,
                            modifier = Modifier.weight(1f),
                            enabled = !state.isSubmitting
                        ) {
                            Text(
                                when {
                                    state.isSubmitting -> "Đang lưu..."
                                    state.isEditMode -> "Lưu thay đổi"
                                    else -> "Đăng tin ngay"
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (state.isLoading) {
            LoadingState(Modifier.padding(padding))
            return@ListingsScaffold
        }

        val scrollState = rememberScrollState()
        LaunchedEffect(state.currentStep) {
            scrollState.scrollTo(0)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stepTitles[state.currentStep],
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            LinearProgressIndicator(
                progress = { (state.currentStep + 1) / state.totalSteps.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            when (state.currentStep) {
                0 -> StepOneType(state.type, onSelectType)
                1 -> StepTwoRoomAndLocation(
                    state = state,
                    onTitleChange = onTitleChange,
                    onDescriptionChange = onDescriptionChange,
                    onPriceChange = onPriceChange,
                    onDepositChange = onDepositChange,
                    onAreaChange = onAreaChange,
                    onSelectRoomType = onSelectRoomType,
                    onAdjustCurrentOccupants = onAdjustCurrentOccupants,
                    onAdjustMaxOccupants = onAdjustMaxOccupants,
                    onToggleAmenity = onToggleAmenity,
                    onPickPhotos = onPickPhotos,
                    onAddSamplePhoto = onAddSamplePhoto,
                    onRemovePhoto = onRemovePhoto,
                    onSelectDistrict = onSelectDistrict,
                    onAddressChange = onAddressChange,
                    onApplyLandmark = onApplyLandmark
                )
                2 -> StepThreeCriteria(
                    state = state,
                    onGenderChange = onGenderChange,
                    onAgeRangeChange = onAgeRangeChange,
                    onLifestyleNotesChange = onLifestyleNotesChange
                )
                else -> StepFourPreview(state = state)
            }
        }
    }
}

@Composable
private fun StepOneType(
    selectedType: String,
    onSelectType: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Bạn muốn đăng loại tin nào?",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        TypeOptionCard(
            selected = selectedType == ListingType.HAS_ROOM,
            icon = Icons.Default.Home,
            title = "Có phòng – tìm người ở ghép",
            subtitle = "Bạn đã có phòng trọ / căn hộ và muốn tìm thêm bạn vào ở chung để chia chi phí.",
            onClick = { onSelectType(ListingType.HAS_ROOM) }
        )
        TypeOptionCard(
            selected = selectedType == ListingType.SEEKING_ROOM,
            icon = Icons.Default.PersonSearch,
            title = "Tìm phòng – tìm bạn cùng thuê",
            subtitle = "Bạn đang tìm phòng trống hoặc muốn lập nhóm bạn hợp lối sống cùng đi thuê phòng mới.",
            onClick = { onSelectType(ListingType.SEEKING_ROOM) }
        )
    }
}

@Composable
private fun TypeOptionCard(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepTwoRoomAndLocation(
    state: CreateEditListingUiState,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onDepositChange: (String) -> Unit,
    onAreaChange: (String) -> Unit,
    onSelectRoomType: (String) -> Unit,
    onAdjustCurrentOccupants: (Int) -> Unit,
    onAdjustMaxOccupants: (Int) -> Unit,
    onToggleAmenity: (String) -> Unit,
    onPickPhotos: () -> Unit,
    onAddSamplePhoto: () -> Unit,
    onRemovePhoto: (String) -> Unit,
    onSelectDistrict: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onApplyLandmark: (HcmLandmark) -> Unit
) {
    var districtMenuOpen by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = state.title,
        onValueChange = onTitleChange,
        label = { Text("Tiêu đề tin đăng *") },
        placeholder = { Text("VD: Phòng trọ ban công gần ĐH KHTN Quận 5") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = state.priceText,
            onValueChange = onPriceChange,
            label = { Text("Giá/tháng (VNĐ) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
            singleLine = true
        )
        OutlinedTextField(
            value = state.depositText,
            onValueChange = onDepositChange,
            label = { Text("Tiền cọc (VNĐ)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
            singleLine = true
        )
    }

    OutlinedTextField(
        value = state.areaText,
        onValueChange = onAreaChange,
        label = { Text("Diện tích (m²) *") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Số người hiện tại", style = MaterialTheme.typography.labelSmall)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(onClick = { onAdjustCurrentOccupants(-1) }, label = { Text("-") })
                Text("${state.currentOccupants}", fontWeight = FontWeight.SemiBold)
                AssistChip(onClick = { onAdjustCurrentOccupants(+1) }, label = { Text("+") })
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Số người tối đa", style = MaterialTheme.typography.labelSmall)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(onClick = { onAdjustMaxOccupants(-1) }, label = { Text("-") })
                Text("${state.maxOccupants}", fontWeight = FontWeight.SemiBold)
                AssistChip(onClick = { onAdjustMaxOccupants(+1) }, label = { Text("+") })
            }
        }
    }

    Text("Loại chỗ ở", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ListingCatalog.roomTypes.forEach { (code, label) ->
            FilterChip(
                selected = state.roomType == code,
                onClick = { onSelectRoomType(code) },
                label = { Text(label) }
            )
        }
    }

    OutlinedTextField(
        value = state.description,
        onValueChange = onDescriptionChange,
        label = { Text("Mô tả chi tiết") },
        placeholder = { Text("Thông tin giờ giấc, chi phí điện nước, môi trường xung quanh...") },
        modifier = Modifier.fillMaxWidth(),
        minLines = 3
    )

    Text("Tiện ích", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ListingCatalog.amenities.forEach { amenity ->
            FilterChip(
                selected = amenity in state.selectedAmenities,
                onClick = { onToggleAmenity(amenity) },
                label = { Text(amenity) }
            )
        }
    }

    Text(
        text = "Hình ảnh (${state.imageUris.size}/10)",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Medium
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onPickPhotos) {
            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Chọn ảnh từ máy")
        }
        OutlinedButton(onClick = onAddSamplePhoto) {
            Text("+ Ảnh mẫu")
        }
    }
    if (state.imageUris.isNotEmpty()) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(state.imageUris, key = { it }) { uri ->
                Box(modifier = Modifier.size(92.dp)) {
                    HomieImage(
                        model = uri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(36.dp)
                            .clickable { onRemovePhoto(uri) }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .background(
                                    MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f),
                                    CircleShape
                                )
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Xóa ảnh",
                                tint = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    Text("Khu vực & Vị trí", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
    Box {
        OutlinedButton(onClick = { districtMenuOpen = true }) {
            Text("Quận/Huyện: ${state.district}")
        }
        DropdownMenu(
            expanded = districtMenuOpen,
            onDismissRequest = { districtMenuOpen = false }
        ) {
            ListingCatalog.districts.forEach { district ->
                DropdownMenuItem(
                    text = { Text(district) },
                    onClick = {
                        districtMenuOpen = false
                        onSelectDistrict(district)
                    }
                )
            }
        }
    }

    OutlinedTextField(
        value = state.address,
        onValueChange = onAddressChange,
        label = { Text("Địa chỉ cụ thể *") },
        placeholder = { Text("Số nhà, tên đường, phường...") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )

    Text("Ghim nhanh theo địa điểm gợi ý:", style = MaterialTheme.typography.labelSmall)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(ListingCatalog.landmarks, key = { it.id }) { landmark ->
            AssistChip(
                onClick = { onApplyLandmark(landmark) },
                leadingIcon = { Icon(Icons.Default.LocationSearching, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(landmark.name) }
            )
        }
    }
    Text(
        text = "Tọa độ đã chọn: ${String.format(Locale.US, "%.4f, %.4f", state.latitude, state.longitude)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepThreeCriteria(
    state: CreateEditListingUiState,
    onGenderChange: (String) -> Unit,
    onAgeRangeChange: (Int, Int) -> Unit,
    onLifestyleNotesChange: (String) -> Unit
) {
    Text("Giới tính bạn ở ghép mong muốn", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("any" to "Không yêu cầu", "female" to "Nữ", "male" to "Nam").forEach { (code, label) ->
            FilterChip(
                selected = state.preferredGender == code,
                onClick = { onGenderChange(code) },
                label = { Text(label) }
            )
        }
    }

    Text(
        text = "Độ tuổi phù hợp: ${state.minAge} – ${state.maxAge} tuổi",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Medium
    )
    RangeSlider(
        value = state.minAge.toFloat()..state.maxAge.toFloat(),
        onValueChange = { range ->
            onAgeRangeChange(range.start.toInt(), range.endInclusive.toInt())
        },
        valueRange = 18f..40f
    )

    OutlinedTextField(
        value = state.lifestyleNotes,
        onValueChange = onLifestyleNotesChange,
        label = { Text("Yêu cầu thêm về lối sống") },
        placeholder = { Text("VD: Ngủ trước 23h, không hút thuốc, giữ vệ sinh chung...") },
        modifier = Modifier.fillMaxWidth(),
        minLines = 3
    )
}

@Composable
private fun StepFourPreview(state: CreateEditListingUiState) {
    if (state.scamWarningReasons.isNotEmpty()) {
        ScamWarningBanner(reason = state.scamWarningReasons.joinToString("; "))
    }

    val combinedDescription = buildString {
        append(state.description.trim())
        if (state.lifestyleNotes.isNotBlank()) {
            if (isNotEmpty()) append("\n\n")
            append("Tiêu chí lối sống: ")
            append(state.lifestyleNotes.trim())
        }
    }
    val previewListing = Listing(
        id = "preview",
        ownerId = "preview_owner",
        type = state.type,
        title = state.title.ifBlank { "(Chưa nhập tiêu đề)" },
        description = combinedDescription,
        pricePerMonthVnd = state.priceText.toLongOrNull() ?: 0L,
        depositVnd = state.depositText.toLongOrNull() ?: 0L,
        areaSqm = state.areaText.toDoubleOrNull() ?: 20.0,
        roomType = state.roomType,
        currentOccupants = state.currentOccupants,
        maxOccupants = state.maxOccupants,
        amenities = state.selectedAmenities,
        imageUrls = state.imageUris,
        address = state.address,
        district = state.district,
        latitude = state.latitude,
        longitude = state.longitude,
        preferredGender = state.preferredGender,
        minAge = state.minAge,
        maxAge = state.maxAge,
        aiScamFlagged = state.scamWarningReasons.isNotEmpty(),
        aiScamReason = state.scamWarningReasons.joinToString("; ")
    )

    Text(
        text = "Xem trước thẻ tin đăng",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold
    )
    ListingCard(
        item = ListingWithMeta(listing = previewListing),
        onClick = {},
        onToggleSave = {},
        showSaveButton = false
    )

    Card(shape = RoundedCornerShape(14.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Tóm tắt tiêu chí", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("• Loại tin: ${ListingFormatters.formatTypeLabel(state.type)}", style = MaterialTheme.typography.bodySmall)
            Text("• Địa chỉ: ${state.address}, ${state.district}", style = MaterialTheme.typography.bodySmall)
            Text("• Yêu cầu bạn ở ghép: ${ListingFormatters.formatGenderPreference(state.preferredGender)}, ${state.minAge}–${state.maxAge} tuổi", style = MaterialTheme.typography.bodySmall)
            if (state.selectedAmenities.isNotEmpty()) {
                Text("• Tiện ích: ${state.selectedAmenities.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
            }
            if (state.lifestyleNotes.isNotBlank()) {
                Text("• Yêu cầu lối sống: ${state.lifestyleNotes.trim()}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Preview(name = "CreateEdit Light", showBackground = true)
@Preview(
    name = "CreateEdit Dark",
    showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun CreateEditListingPreview() {
    HomieTheme {
        Surface {
            CreateEditListingContent(
                state = CreateEditListingUiState(
                    currentStep = 1,
                    title = "Phòng trọ ban công Quận 5",
                    address = "227 Nguyễn Văn Cừ"
                ),
                onBack = {},
                onSelectType = {},
                onTitleChange = {},
                onDescriptionChange = {},
                onPriceChange = {},
                onDepositChange = {},
                onAreaChange = {},
                onSelectRoomType = {},
                onAdjustCurrentOccupants = {},
                onAdjustMaxOccupants = {},
                onToggleAmenity = {},
                onPickPhotos = {},
                onAddSamplePhoto = {},
                onRemovePhoto = {},
                onSelectDistrict = {},
                onAddressChange = {},
                onApplyLandmark = {},
                onGenderChange = {},
                onAgeRangeChange = { _, _ -> },
                onLifestyleNotesChange = {},
                onPrevStep = {},
                onNextStep = {},
                onSaveDraft = {},
                onPublish = {},
                onMessageShown = {}
            )
        }
    }
}
