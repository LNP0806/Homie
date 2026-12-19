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
        val faces = detector.process(image).await()
        return when {
            faces.isEmpty() -> SelfieVerificationResult(
                passed = false,
                summary = "Không phát hiện khuôn mặt. Vui lòng chụp lại nơi đủ sáng."
            )
            faces.size > 1 -> SelfieVerificationResult(
                passed = false,
                summary = "Phát hiện ${faces.size} khuôn mặt. Ảnh selfie chỉ được có 1 người."
            )
            else -> {
                val face = faces.first()
                val yaw = abs(face.headEulerAngleY)
                val roll = abs(face.headEulerAngleZ)
                val leftEye = face.leftEyeOpenProbability
                val rightEye = face.rightEyeOpenProbability
                val eyesClosed = (leftEye != null && leftEye < 0.35f) ||
                    (rightEye != null && rightEye < 0.35f)
                when {
                    yaw > 25f || roll > 20f -> SelfieVerificationResult(
                        passed = false,
                        summary = "Vui lòng nhìn thẳng vào camera để hệ thống xác nhận rõ khuôn mặt."
                    )
                    eyesClosed -> SelfieVerificationResult(
                        passed = false,
                        summary = "Vui lòng mở mắt rõ ràng khi chụp ảnh selfie xác minh."
                    )
                    else -> SelfieVerificationResult(
                        passed = true,
                        summary = "Đã xác nhận 1 khuôn mặt thật (nhìn thẳng, mở mắt, rõ nét)."
                    )
                }
            }
        }
    }
}
