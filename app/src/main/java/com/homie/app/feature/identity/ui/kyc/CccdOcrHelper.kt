package com.homie.app.feature.identity.ui.kyc

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class CccdOcrResult(
    val idCardNumber: String?,
    val fullName: String?,
    val dateOfBirth: String?,
    val looksLikeIdCard: Boolean,
    val rawText: String
)

object CccdOcrHelper {

    private val id12Regex = Regex("""\b\d{12}\b""")
    private val id9Regex = Regex("""\b\d{9}\b""")
    private val dobRegex = Regex("""\b\d{2}/\d{2}/\d{4}\b""")

    private val idKeywords = listOf(
        "CAN CUOC", "CĂN CƯỚC", "CONG HOA", "CỘNG HÒA",
        "VIET NAM", "VIỆT NAM", "HO VA TEN", "HỌ VÀ TÊN",
        "FULL NAME", "CITIZEN IDENTITY", "NO.", "SỐ"
    )

    suspend fun saveBitmapToKycCache(context: Context, bitmap: Bitmap, prefix: String): Uri =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "kyc").apply { mkdirs() }
            val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            Uri.fromFile(file)
        }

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
        val dob = dobRegex.find(raw)?.value
        val keywordHits = idKeywords.count { raw.contains(it, ignoreCase = true) }
        val looksLikeId = keywordHits >= 1 || idNumber != null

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
                !line.contains("SOCIALIST", ignoreCase = true) &&
                !line.contains("VIET NAM", ignoreCase = true)
        }

        return CccdOcrResult(
            idCardNumber = idNumber,
            fullName = nameAfterLabel ?: fallbackUpperName,
            dateOfBirth = dob,
            looksLikeIdCard = looksLikeId,
            rawText = raw
        )
    }
}
