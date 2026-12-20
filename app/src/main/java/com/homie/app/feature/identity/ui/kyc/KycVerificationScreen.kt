package com.homie.app.feature.identity.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homie.app.core.model.VerificationStatus
import com.homie.app.core.ui.components.HomieImage
import com.homie.app.core.ui.components.LoadingState
import com.homie.app.feature.identity.ui.common.IdentityScaffold
import com.homie.app.feature.identity.ui.common.VerificationBadgeChip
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
    IdentityScaffold(
        title = "Xác minh danh tính (eKYC)",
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
            if (state.isProcessingImage) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Trạng thái xác minh hiện tại",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    VerificationBadgeChip(status = state.currentStatus)
                    Text(
                        text = "Điểm uy tín (Trust Score): ${state.trustScore}/5.0",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val reason = state.latestRequest?.rejectionReason.orEmpty()
                    if (reason.isNotBlank()) {
                        Text(
                            text = "Lý do từ chối: $reason",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Step 1: CCCD 2-sided capture + ML Kit OCR
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Bước 1: Chụp CCCD 2 mặt & Quét OCR",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    KycPhotoCaptureBlock(
                        label = "Mặt trước CCCD (tự động đọc OCR)",
                        imageUri = state.frontIdUri,
                        onCamera = onFrontCamera,
                        onGallery = onFrontGallery
                    )

                    if (!state.idCardOcrNote.isNullOrBlank()) {
                        Text(
                            text = state.idCardOcrNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    KycPhotoCaptureBlock(
                        label = "Mặt sau CCCD",
                        imageUri = state.backIdUri,
                        onCamera = onBackCamera,
                        onGallery = onBackGallery
                    )

                    OutlinedTextField(
                        value = state.idCardNumber,
                        onValueChange = onIdCardNumberChange,
                        label = { Text("Số CCCD (9–12 chữ số)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = state.extractedFullName,
                        onValueChange = onExtractedNameChange,
                        label = { Text("Họ và tên trên CCCD") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (state.dateOfBirth.isNotBlank()) {
                        Text(
                            text = "Ngày sinh (OCR): ${state.dateOfBirth}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = state.studentEmail,
                        onValueChange = onStudentEmailChange,
                        label = { Text("Email sinh viên (.edu.vn) — tuỳ chọn") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Step 2: Selfie Face Verification (ML Kit Face Detection)
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Bước 2: Xác minh khuôn mặt (Selfie)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Nhìn thẳng camera, mở mắt rõ ràng, nơi đủ sáng. Hệ thống ML Kit sẽ kiểm tra khuôn mặt thật trước khi gửi Admin đối chiếu với CCCD.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    KycPhotoCaptureBlock(
                        label = "Ảnh chân dung Selfie",
                        imageUri = state.selfieUri,
                        onCamera = onSelfieCamera,
                        onGallery = onSelfieGallery
                    )
                    val note = state.selfieVerificationNote
                    if (!note.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (state.selfieFaceVerified) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = if (state.selfieFaceVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.selfieFaceVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onSubmit,
                enabled = state.canSubmit,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Đang tải ảnh & gửi hồ sơ...")
                } else {
                    Text(
                        when (state.currentStatus) {
                            VerificationStatus.PENDING -> "Đang chờ Admin duyệt hồ sơ KYC"
                            VerificationStatus.VERIFIED -> "Tài khoản đã được xác minh KYC"
                            else -> "Gửi hồ sơ xác minh (eKYC)"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun KycPhotoCaptureBlock(
    label: String,
    imageUri: String?,
    onCamera: () -> Unit,
    onGallery: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (!imageUri.isNullOrBlank()) Icons.Default.CheckCircle else Icons.Default.CameraAlt,
                contentDescription = null,
                tint = if (!imageUri.isNullOrBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }

        if (!imageUri.isNullOrBlank()) {
            HomieImage(
                model = imageUri,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onCamera,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Chụp ảnh")
            }
            OutlinedButton(
                onClick = onGallery,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Thư viện")
            }
        }
    }
}
