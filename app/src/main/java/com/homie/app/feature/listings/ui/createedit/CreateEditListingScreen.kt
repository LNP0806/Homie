package com.homie.app.feature.listings.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationSearching
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.homie.app.core.ui.designsystem.HomieAuroraBackground
import com.homie.app.core.ui.designsystem.HomieFilterChip
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieIconGlassButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieScamWarningBanner
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.listings.model.HcmLandmark
import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingWithMeta
import com.homie.app.feature.listings.ui.common.ListingCard
import com.homie.app.feature.listings.ui.common.ListingFormatters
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
    val tokens = HomieTheme.tokens
    val stepTitles = listOf(
        "Bước 1/4: Loại tin đăng",
        "Bước 2/4: Thông tin phòng & Vị trí",
        "Bước 3/4: Tiêu chí bạn ở ghép",
        "Bước 4/4: Xem trước & Đăng tin"
    )

    HomieScaffold(
        title = if (state.isEditMode) "Chỉnh sửa tin đăng" else "Đăng tin ở ghép",
        subtitle = "BƯỚC ${state.currentStep + 1} / ${state.totalSteps}",
        userMessage = state.userMessage,
        onMessageShown = onMessageShown,
        onBack = onBack,
        bottomBar = {
            Surface(
                color = tokens.glassSurfaceElevated,
                border = BorderStroke(1.dp, tokens.glassBorder),
                shadowElevation = if (tokens.isDark) 0.dp else 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.currentStep > 0) {
                        HomieGlassButton(
                            text = "Quay lại",
                            onClick = onPrevStep,
                            enabled = !state.isSubmitting
                        )
                    }
                    HomieGlassButton(
                        text = "Lưu nháp",
                        onClick = onSaveDraft,
                        enabled = !state.isSubmitting
                    )
                    if (state.currentStep < state.totalSteps - 1) {
                        HomieGradientButton(
                            text = "Tiếp tục",
                            onClick = onNextStep,
                            enabled = !state.isSubmitting,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        HomieGradientButton(
                            text = when {
                                state.isSubmitting -> "Đang lưu..."
                                state.isEditMode -> "Lưu thay đổi"
                                else -> "Đăng tin ngay"
                            },
                            onClick = onPublish,
                            enabled = !state.isSubmitting,
                            loading = state.isSubmitting,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    ) { padding ->
        if (state.isLoading) {
            LoadingState(Modifier.padding(padding))
            return@HomieScaffold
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HomieGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stepTitles[state.currentStep],
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LinearProgressIndicator(
                        progress = { (state.currentStep + 1) / state.totalSteps.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }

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
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        TypeOptionCard(
            selected = selectedType == ListingType.HAS_ROOM,
            icon = Icons.Rounded.Home,
            title = "Có phòng – tìm người ở ghép",
            subtitle = "Bạn đã có phòng trọ / căn hộ và muốn tìm thêm bạn vào ở chung để chia chi phí.",
            onClick = { onSelectType(ListingType.HAS_ROOM) }
        )
        TypeOptionCard(
            selected = selectedType == ListingType.SEEKING_ROOM,
            icon = Icons.Rounded.PersonSearch,
            title = "Tìm phòng – tìm bạn cùng thuê",
            subtitle = "Bạn đang tìm phòng trống hoặc muốn lập nhóm bạn hợp lối sống cùng đi thuê phòng mới.",
            onClick = { onSelectType(ListingType.SEEKING_ROOM) }
        )
    }
}

@Composable
private fun TypeOptionCard(
    selected: Boolean,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val tokens = HomieTheme.tokens
    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        elevated = selected,
        borderColor = if (selected) MaterialTheme.colorScheme.primary else tokens.glassBorder
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .then(
                        if (selected) {
                            Modifier.background(tokens.accentGradient)
                        } else {
                            Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Đã chọn",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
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

    // Basic info & pricing glass card
    HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Thông tin cơ bản", style = MaterialTheme.typography.titleMedium)

            HomieGlassTextField(
                value = state.title,
                onValueChange = onTitleChange,
                label = "Tiêu đề tin đăng *",
                placeholder = "VD: Phòng trọ ban công gần ĐH KHTN Quận 5",
                singleLine = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomieGlassTextField(
                    value = state.priceText,
                    onValueChange = onPriceChange,
                    label = "Giá/tháng (VNĐ) *",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                HomieGlassTextField(
                    value = state.depositText,
                    onValueChange = onDepositChange,
                    label = "Tiền cọc (VNĐ)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }

            HomieGlassTextField(
                value = state.areaText,
                onValueChange = onAreaChange,
                label = "Diện tích (m²) *",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Số người hiện tại / tối đa", style = MaterialTheme.typography.labelLarge)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactStepper(
                        value = state.currentOccupants,
                        onDecrement = { onAdjustCurrentOccupants(-1) },
                        onIncrement = { onAdjustCurrentOccupants(+1) }
                    )
                    Text("/", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    CompactStepper(
                        value = state.maxOccupants,
                        onDecrement = { onAdjustMaxOccupants(-1) },
                        onIncrement = { onAdjustMaxOccupants(+1) }
                    )
                }
            }

            Text("Loại chỗ ở", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ListingCatalog.roomTypes.forEach { (code, label) ->
                    HomieFilterChip(
                        label = label,
                        selected = state.roomType == code,
                        onClick = { onSelectRoomType(code) }
                    )
                }
            }

            HomieGlassTextField(
                value = state.description,
                onValueChange = onDescriptionChange,
                label = "Mô tả chi tiết",
                placeholder = "Thông tin giờ giấc, chi phí điện nước, môi trường xung quanh...",
                singleLine = false,
                minLines = 3
            )
        }
    }

    // Amenities & Photos glass card
    HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Tiện ích", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ListingCatalog.amenities.forEach { amenity ->
                    HomieFilterChip(
                        label = amenity,
                        selected = amenity in state.selectedAmenities,
                        onClick = { onToggleAmenity(amenity) }
                    )
                }
            }

            Text(
                text = "Hình ảnh (${state.imageUris.size}/10)",
                style = MaterialTheme.typography.titleMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomieGlassButton(
                    text = "Chọn ảnh",
                    onClick = onPickPhotos,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                HomieGlassButton(
                    text = "+ Ảnh mẫu",
                    onClick = onAddSamplePhoto
                )
            }

            if (state.imageUris.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            HomieIconGlassButton(
                                onClick = { onRemovePhoto(uri) },
                                contentDescription = "Xóa ảnh",
                                size = 28.dp,
                                darkOverlay = true,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Location glass card
    HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Khu vực & Vị trí", style = MaterialTheme.typography.titleMedium)

            Box {
                HomieGlassButton(
                    text = "Quận/Huyện: ${state.district}",
                    onClick = { districtMenuOpen = true },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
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

            HomieGlassTextField(
                value = state.address,
                onValueChange = onAddressChange,
                label = "Địa chỉ cụ thể *",
                placeholder = "Số nhà, tên đường, phường...",
                singleLine = true
            )

            Text(
                text = "Ghim nhanh theo địa điểm gợi ý:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ListingCatalog.landmarks, key = { it.id }) { landmark ->
                    HomieFilterChip(
                        label = landmark.name,
                        selected = false,
                        onClick = { onApplyLandmark(landmark) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.LocationSearching,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    )
                }
            }
            Text(
                text = "Tọa độ đã chọn: ${String.format(Locale.US, "%.4f, %.4f", state.latitude, state.longitude)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CompactStepper(
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HomieIconGlassButton(
            onClick = onDecrement,
            contentDescription = "Giảm",
            size = 34.dp
        ) {
            Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
        }
        Text(
            text = "$value",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        HomieIconGlassButton(
            onClick = onIncrement,
            contentDescription = "Tăng",
            size = 34.dp
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepThreeCriteria(
    state: CreateEditListingUiState,
    onGenderChange: (String) -> Unit,
    onAgeRangeChange: (Int, Int) -> Unit,
    onLifestyleNotesChange: (String) -> Unit
) {
    HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Giới tính bạn ở ghép mong muốn", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("any" to "Không yêu cầu", "female" to "Nữ", "male" to "Nam").forEach { (code, label) ->
                        HomieFilterChip(
                            label = label,
                            selected = state.preferredGender == code,
                            onClick = { onGenderChange(code) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Độ tuổi phù hợp: ${state.minAge} – ${state.maxAge} tuổi",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                RangeSlider(
                    value = state.minAge.toFloat()..state.maxAge.toFloat(),
                    onValueChange = { range ->
                        onAgeRangeChange(range.start.toInt(), range.endInclusive.toInt())
                    },
                    valueRange = 18f..40f
                )
            }

            HomieGlassTextField(
                value = state.lifestyleNotes,
                onValueChange = onLifestyleNotesChange,
                label = "Yêu cầu thêm về lối sống",
                placeholder = "VD: Ngủ trước 23h, không hút thuốc, giữ vệ sinh chung...",
                singleLine = false,
                minLines = 3
            )
        }
    }
}

@Composable
private fun StepFourPreview(state: CreateEditListingUiState) {
    if (state.scamWarningReasons.isNotEmpty()) {
        HomieScamWarningBanner(reason = state.scamWarningReasons.joinToString("; "))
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
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground
    )
    ListingCard(
        item = ListingWithMeta(listing = previewListing),
        onClick = {},
        onToggleSave = {},
        showSaveButton = false
    )

    HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Tóm tắt tiêu chí", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "• Loại tin: ${ListingFormatters.formatTypeLabel(state.type)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "• Địa chỉ: ${state.address}, ${state.district}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "• Yêu cầu bạn ở ghép: ${ListingFormatters.formatGenderPreference(state.preferredGender)}, ${state.minAge}–${state.maxAge} tuổi",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (state.selectedAmenities.isNotEmpty()) {
                Text(
                    text = "• Tiện ích: ${state.selectedAmenities.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.lifestyleNotes.isNotBlank()) {
                Text(
                    text = "• Yêu cầu lối sống: ${state.lifestyleNotes.trim()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
        HomieAuroraBackground {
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
