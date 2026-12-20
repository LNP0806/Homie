package com.homie.app.feature.identity.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.core.ui.designsystem.HomieGlassButton
import com.homie.app.core.ui.designsystem.HomieGlassCard
import com.homie.app.core.ui.designsystem.HomieGlassTextField
import com.homie.app.core.ui.designsystem.HomieGradientButton
import com.homie.app.core.ui.designsystem.HomieScaffold
import com.homie.app.core.ui.designsystem.HomieStatusPill
import com.homie.app.core.ui.designsystem.HomieVerificationBadge
import com.homie.app.core.ui.theme.HomieTheme
import com.homie.app.feature.identity.ui.kyc.KycVerificationUiState
import com.homie.app.feature.identity.ui.kyc.KycVerificationViewModel

@Composable
fun KycVerificationScreen(onBack: () -> Unit) {
    val viewModel: KycVerificationViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val frontCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) viewModel.processFrontIdBitmap(context, bitmap)
    }
    val frontGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) viewModel.processFrontIdUri(context, uri)
    }

    val backCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) viewModel.processBackIdBitmap(context, bitmap)
    }
    val backGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) viewModel.processBackIdUri(uri)
    }

    val selfieCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) viewModel.processSelfieBitmap(context, bitmap)
    }
    val selfieGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) viewModel.processSelfieUri(context, uri)
    }

    KycVerificationContent(
        state = state,
        onBack = onBack,
        onStudentEmailChange = viewModel::onStudentEmailChange,
        onIdCardNumberChange = viewModel::onIdCardNumberChange,
        onExtractedNameChange = viewModel::onExtractedNameChange,
        onFrontCamera = { frontCameraLauncher.launch(null) },
        onFrontGallery = { frontGalleryLauncher.launch("image/*") },
        onBackCamera = { backCameraLauncher.launch(null) },
        onBackGallery = { backGalleryLauncher.launch("image/*") },
        onSelfieCamera = { selfieCameraLauncher.launch(null) },
        onSelfieGallery = { selfieGalleryLauncher.launch("image/*") },
        onSubmit = viewModel::submit,
        onMessageShown = viewModel::onMessageShown
    )
}

@Composable
internal fun KycVerificationContent(
    state: KycVerificationUiState,
    onBack: () -> Unit,
    onStudentEmailChange: (String) -> Unit,
    onIdCardNumberChange: (String) -> Unit,
    onExtractedNameChange: (String) -> Unit,
    onFrontCamera: () -> Unit,
    onFrontGallery: () -> Unit,
    onBackCamera: () -> Unit,
    onBackGallery: () -> Unit,
    onSelfieCamera: () -> Unit,
    onSelfieGallery: () -> Unit,
    onSubmit: () -> Unit,
    onMessageShown: () -> Unit
) {
    val tokens = HomieTheme.tokens
    val frontDone = !state.frontIdUri.isNullOrBlank()
    val backDone = !state.backIdUri.isNullOrBlank()
    val selfieDone = !state.selfieUri.isNullOrBlank() && state.selfieFaceVerified

    HomieScaffold(
        title = "Xác minh danh tính",
        subtitle = "eKYC · OCR & Nhận diện khuôn mặt",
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
            if (state.isProcessingImage) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // 3-step Visual Glass Stepper
            KycGlassStepperCard(
                frontDone = frontDone,
                backDone = backDone,
                selfieDone = selfieDone
            )

            // Current Status Card
            HomieGlassCard(
                modifier = Modifier.fillMaxWidth(),
                elevated = true,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Trạng thái xác minh",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        HomieStatusPill(
                            text = "Uy tín ${state.trustScore}/5.0",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    HomieVerificationBadge(status = state.currentStatus)
                    val reason = state.latestRequest?.rejectionReason.orEmpty()
                    if (reason.isNotBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Lý do từ chối: $reason",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }

            // Step 1: Front CCCD
            HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StepHeaderRow(
                        stepNumber = 1,
                        title = "Mặt trước CCCD (Quét OCR)",
                        completed = frontDone
                    )
                    KycPhotoCaptureBlock(
                        label = "Chụp rõ mặt trước CCCD để hệ thống tự động điền thông tin",
                        imageUri = state.frontIdUri,
                        placeholderIcon = Icons.Rounded.Badge,
                        onCamera = onFrontCamera,
                        onGallery = onFrontGallery
                    )
                    if (!state.idCardOcrNote.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = state.idCardOcrNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            // Step 2: Back CCCD
            HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StepHeaderRow(
                        stepNumber = 2,
                        title = "Mặt sau CCCD",
                        completed = backDone
                    )
                    KycPhotoCaptureBlock(
                        label = "Chụp rõ mặt sau CCCD không bị lóa sáng hoặc che khuất",
                        imageUri = state.backIdUri,
                        placeholderIcon = Icons.Rounded.Badge,
                        onCamera = onBackCamera,
                        onGallery = onBackGallery
                    )
                }
            }

            // OCR Verification Result Card
            HomieGlassCard(
                modifier = Modifier.fillMaxWidth(),
                elevated = true
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Thông tin trích xuất OCR",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (state.dateOfBirth.isNotBlank()) {
                            HomieStatusPill(
                                text = "NS: ${state.dateOfBirth}",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    Text(
                        text = "Kiểm tra lại thông tin đã quét và chỉnh sửa nếu cần trước khi gửi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HomieGlassTextField(
                        value = state.idCardNumber,
                        onValueChange = onIdCardNumberChange,
                        label = "Số CCCD (9–12 chữ số)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Badge,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                    HomieGlassTextField(
                        value = state.extractedFullName,
                        onValueChange = onExtractedNameChange,
                        label = "Họ và tên trên CCCD",
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                    HomieGlassTextField(
                        value = state.studentEmail,
                        onValueChange = onStudentEmailChange,
                        label = "Email sinh viên (.edu.vn) — tuỳ chọn",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Email,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    )
                }
            }

            // Step 3: Selfie Face Verification
            HomieGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StepHeaderRow(
                        stepNumber = 3,
                        title = "Selfie khuôn mặt",
                        completed = selfieDone
                    )
                    Text(
                        text = "Nhìn thẳng camera, mở mắt rõ ràng, nơi đủ sáng. Hệ thống ML Kit sẽ kiểm tra khuôn mặt thật trước khi gửi Admin đối chiếu với CCCD.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    KycPhotoCaptureBlock(
                        label = "Ảnh chân dung Selfie",
                        imageUri = state.selfieUri,
                        placeholderIcon = Icons.Rounded.Face,
                        onCamera = onSelfieCamera,
                        onGallery = onSelfieGallery
                    )
                    val note = state.selfieVerificationNote
                    if (!note.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = if (state.selfieFaceVerified) {
                                tokens.successContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.selfieFaceVerified) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.ErrorOutline
                                    },
                                    contentDescription = null,
                                    tint = if (state.selfieFaceVerified) {
                                        tokens.onSuccessContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (state.selfieFaceVerified) {
                                        tokens.onSuccessContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    }
                                )
                            }
                        }
                    }
                }
            }

            HomieGradientButton(
                text = if (state.isSubmitting) {
                    "Đang tải ảnh & gửi hồ sơ..."
                } else {
                    when (state.currentStatus) {
                        VerificationStatus.PENDING -> "Đang chờ Admin duyệt hồ sơ KYC"
                        VerificationStatus.VERIFIED -> "Tài khoản đã được xác minh KYC"
                        else -> "Gửi hồ sơ xác minh (eKYC)"
                    }
                },
                onClick = onSubmit,
                enabled = state.canSubmit,
                loading = state.isSubmitting,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun KycGlassStepperCard(
    frontDone: Boolean,
    backDone: Boolean,
    selfieDone: Boolean
) {
    val activeStep = when {
        !frontDone -> 1
        !backDone -> 2
        else -> 3
    }

    HomieGlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StepperNode(
                number = 1,
                label = "Mặt trước\nCCCD",
                completed = frontDone,
                active = activeStep == 1,
                modifier = Modifier.weight(1f)
            )
            StepperConnector(completed = frontDone, modifier = Modifier.weight(0.45f))
            StepperNode(
                number = 2,
                label = "Mặt sau\nCCCD",
                completed = backDone,
                active = activeStep == 2,
                modifier = Modifier.weight(1f)
            )
            StepperConnector(completed = backDone, modifier = Modifier.weight(0.45f))
            StepperNode(
                number = 3,
                label = "Selfie\nkhuôn mặt",
                completed = selfieDone,
                active = activeStep == 3,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StepperNode(
    number: Int,
    label: String,
    completed: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = HomieTheme.tokens
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .then(
                    when {
                        completed -> Modifier.background(tokens.accentGradient)
                        active -> Modifier
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        else -> Modifier
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (completed) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Text(
                    text = number.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (completed || active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StepperConnector(
    completed: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = HomieTheme.tokens
    Box(
        modifier = modifier
            .padding(bottom = 26.dp)
            .height(3.dp)
            .clip(CircleShape)
            .then(
                if (completed) {
                    Modifier.background(tokens.accentGradient)
                } else {
                    Modifier.background(MaterialTheme.colorScheme.outlineVariant)
                }
            )
    )
}

@Composable
private fun StepHeaderRow(
    stepNumber: Int,
    title: String,
    completed: Boolean
) {
    val tokens = HomieTheme.tokens
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .then(
                    if (completed) {
                        Modifier.background(tokens.accentGradient)
                    } else {
                        Modifier.background(MaterialTheme.colorScheme.primaryContainer)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (completed) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    text = stepNumber.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (completed) {
            HomieStatusPill(
                text = "Đã tải",
                containerColor = tokens.successContainer,
                contentColor = tokens.onSuccessContainer
            )
        }
    }
}

@Composable
private fun KycPhotoCaptureBlock(
    label: String,
    imageUri: String?,
    placeholderIcon: ImageVector,
    onCamera: () -> Unit,
    onGallery: () -> Unit
) {
    val tokens = HomieTheme.tokens
    val frameShape = RoundedCornerShape(20.dp)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!imageUri.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(frameShape)
                    .border(1.5.dp, tokens.glassBorder, frameShape)
            ) {
                HomieImage(
                    model = imageUri,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    shape = CircleShape,
                    color = tokens.overlaySheet,
                    border = BorderStroke(1.dp, tokens.overlayBorder),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = tokens.success,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Đã chọn ảnh",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
        } else {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
                shape = frameShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = placeholderIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HomieGlassButton(
                text = "Chụp ảnh",
                onClick = onCamera,
                modifier = Modifier.weight(1f),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            )
            HomieGlassButton(
                text = "Thư viện",
                onClick = onGallery,
                modifier = Modifier.weight(1f),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            )
        }
    }
}
