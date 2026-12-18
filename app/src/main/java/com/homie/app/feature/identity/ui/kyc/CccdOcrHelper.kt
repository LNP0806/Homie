package com.homie.app.feature.identity.ui.kyc

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

data class CccdOcrResult(
    val idCardNumber: String?,
    val fullName: String?,
    val rawText: String
)

object CccdOcrHelper {

    private val id12Regex = Regex("""\b\d{12}\b""")
    private val id9Regex = Regex("""\b\d{9}\b""")

    suspend fun recognizeFromBitmap(bitmap: Bitmap): CccdOcrResult {
        val image = InputImage.fromBitmap(bitmap, 0)
        return recognize(image)
    }

    suspend fun recognizeFromUri(context: Context, uri: Uri): CccdOcrResult {
        val image = InputImage.fromFilePath(context, uri)
        return recognize(image)
    }

    private suspend fun recognize(image: InputImage): CccdOcrResult {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val visionText = recognizer.process(image).await()
        val raw = visionText.text
        val lines = raw.lines().map { it.trim() }.filter { it.isNotBlank() }

        val idNumber = id12Regex.find(raw)?.value ?: id9Regex.find(raw)?.value

        val nameAfterLabel = lines.windowed(2, 1, partialWindows = false)
            .firstOrNull { (first, _) ->
                first.contains("Họ và tên", ignoreCase = true) ||
                    first.contains("Ho va ten", ignoreCase = true) ||
                    first.contains("Full name", ignoreCase = true)
            }
            ?.get(1)

        val fallbackUpperName = lines.firstOrNull { line ->
            line.length in 6..40 &&
                line.none { it.isDigit() } &&
                line.split(" ").size >= 2 &&
                line == line.uppercase() &&
                !line.contains("CONG HOA", ignoreCase = true) &&
                !line.contains("CAN CUOC", ignoreCase = true) &&
                !line.contains("SOCIALIST", ignoreCase = true)
        }

        return CccdOcrResult(
            idCardNumber = idNumber,
            fullName = nameAfterLabel ?: fallbackUpperName,
            rawText = raw
        )
    }
}
