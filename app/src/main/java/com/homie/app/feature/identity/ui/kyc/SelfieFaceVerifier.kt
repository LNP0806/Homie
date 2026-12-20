package com.homie.app.feature.identity.ui.kyc

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

data class SelfieVerificationResult(
    val passed: Boolean,
    val summary: String
)

object SelfieFaceVerifier {

    private val detectorOptions = FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
        .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
        .setMinFaceSize(0.2f)
        .build()

    suspend fun verifyBitmap(bitmap: Bitmap): SelfieVerificationResult =
        verify(InputImage.fromBitmap(bitmap, 0))

    suspend fun verifyUri(context: Context, uri: Uri): SelfieVerificationResult =
        verify(InputImage.fromFilePath(context, uri))

    private suspend fun verify(image: InputImage): SelfieVerificationResult {
        val detector = FaceDetection.getClient(detectorOptions)
        val faces = try {
            detector.process(image).await()
        } finally {
            detector.close()
        }
        val first = faces.firstOrNull()
        return evaluateFace(
            faceCount = faces.size,
            yaw = first?.headEulerAngleY ?: 0f,
            pitch = first?.headEulerAngleX ?: 0f,
            roll = first?.headEulerAngleZ ?: 0f,
            leftEyeOpen = first?.leftEyeOpenProbability,
            rightEyeOpen = first?.rightEyeOpenProbability
        )
    }

    internal fun evaluateFace(
        faceCount: Int,
        yaw: Float,
        pitch: Float,
        roll: Float,
        leftEyeOpen: Float?,
        rightEyeOpen: Float?
    ): SelfieVerificationResult = when {
        faceCount == 0 -> SelfieVerificationResult(
            passed = false,
            summary = "Không phát hiện khuôn mặt. Vui lòng chụp lại nơi đủ sáng."
        )
        faceCount > 1 -> SelfieVerificationResult(
            passed = false,
            summary = "Phát hiện $faceCount khuôn mặt. Ảnh selfie chỉ được có 1 người."
        )
        abs(yaw) > 25f || abs(pitch) > 20f || abs(roll) > 20f -> SelfieVerificationResult(
            passed = false,
            summary = "Vui lòng nhìn thẳng vào camera để hệ thống xác nhận rõ khuôn mặt."
        )
        leftEyeOpen == null || rightEyeOpen == null -> SelfieVerificationResult(
            passed = false,
            summary = "Không nhận diện rõ mắt (tránh đeo kính râm hoặc che khuất mặt)."
        )
        leftEyeOpen < 0.35f || rightEyeOpen < 0.35f -> SelfieVerificationResult(
            passed = false,
            summary = "Vui lòng mở mắt rõ ràng khi chụp ảnh selfie xác minh."
        )
        else -> SelfieVerificationResult(
            passed = true,
            summary = "Đã xác nhận 1 khuôn mặt thật (nhìn thẳng, mở mắt, rõ nét)."
        )
    }
}
