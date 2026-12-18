package com.homie.app.feature.identity.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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

    val cameraOcrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            viewModel.processFrontIdBitmap(bitmap)
        }
    }

    val galleryOcrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.processFrontIdUri(context, uri)
        }
    }

    val backPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            viewModel.toggleBackPhoto()
        }
    }

    val selfiePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            viewModel.toggleSelfiePhoto()
        }
    }

    KycVerificationContent(
        state = state,
        onBack = onBack,
        onStudentEmailChange = viewModel::onStudentEmailChange,
        onIdCardNumberChange = viewModel::onIdCardNumberChange,
        onExtractedNameChange = viewModel::onExtractedNameChange,
        onCaptureFront = { cameraOcrLauncher.launch(null) },
        onCaptureBack = { backPhotoLauncher.launch(null) },
        onCaptureSelfie = { selfiePhotoLauncher.launch(null) },
        onPickFrontGallery = { galleryOcrLauncher.launch("image/*") },
        onRunOcrSample = viewModel::runOcrSample,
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
    onCaptureFront: () -> Unit,
    onCaptureBack: () -> Unit,
    onCaptureSelfie: () -> Unit,
    onPickFrontGallery: () -> Unit,
    onRunOcrSample: () -> Unit,
    onSubmit: () -> Unit,
    onMessageShown: () -> Unit
) {
    IdentityScaffold(
        title = "Xác minh danh tính (KYC)",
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

            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "1. Thông tin sinh viên & CCCD",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = state.studentEmail,
                        onValueChange = onStudentEmailChange,
                        label = { Text("Email sinh viên (.edu.vn) — tuỳ chọn") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = state.idCardNumber,
                        onValueChange = onIdCardNumberChange,
                        label = { Text("Số CCCD (9–12 số)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = state.extractedFullName,
                        onValueChange = onExtractedNameChange,
                        label = { Text("Họ tên trên CCCD") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = onCaptureFront,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null)
                        Text("Quét OCR CCCD bằng Camera (ML Kit)", modifier = Modifier.padding(start = 8.dp))
                    }
                    OutlinedButton(
                        onClick = onPickFrontGallery,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Text("Chọn ảnh CCCD từ Thư viện (ML Kit)", modifier = Modifier.padding(start = 8.dp))
                    }
                    TextButton(
                        onClick = onRunOcrSample,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Điền nhanh thông tin")
                    }
                }
            }

            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "2. Ảnh giấy tờ & Selfie đối chiếu",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    CaptureStepRow("Mặt trước CCCD", state.hasFrontIdPhoto, onCaptureFront)
                    CaptureStepRow("Mặt sau CCCD", state.hasBackIdPhoto, onCaptureBack)
                    CaptureStepRow("Ảnh Selfie chân dung", state.hasSelfiePhoto, onCaptureSelfie)
                }
            }

            Button(
                onClick = onSubmit,
                enabled = !state.isSubmitting,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state.isSubmitting) "Đang gửi..." else "Gửi hồ sơ xác minh")
            }
        }
    }
}

@Composable
private fun CaptureStepRow(
    label: String,
    captured: Boolean,
    onCapture: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (captured) Icons.Default.CheckCircle else Icons.Default.CameraAlt,
                contentDescription = null,
                tint = if (captured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
        OutlinedButton(onClick = onCapture) {
            Text(if (captured) "Đã chụp" else "Chụp ảnh")
        }
    }
}
