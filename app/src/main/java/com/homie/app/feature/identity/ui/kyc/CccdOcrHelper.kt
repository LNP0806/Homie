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
import java.text.Normalizer

data class CccdOcrResult(
    val idCardNumber: String?,
    val fullName: String?,
    val dateOfBirth: String?,
    val looksLikeIdCard: Boolean,
    val rawText: String
)

object CccdOcrHelper {

    private val id12Regex = Regex("""(?<!\d)\d{12}(?!\d)""")
    private val spacedId12Regex = Regex("""(?<!\d)(?:\d[\s-]?){11}\d(?!\d)""")
    private val id9Regex = Regex("""(?<!\d)\d{9}(?!\d)""")
    private val dobRegex = Regex("""\b\d{2}/\d{2}/\d{4}\b""")
    private val diacriticsRegex = Regex("""\p{InCombiningDiacriticalMarks}+""")

    private val idKeywordsNormalized = listOf(
        "CAN CUOC", "CONG HOA", "VIET NAM", "HO VA TEN",
        "FULL NAME", "CITIZEN IDENTITY", "NO.", "SO:", "CHUNG MINH"
    )

    private val headerExclusionsNormalized = listOf(
        "CONG HOA", "XA HOI", "CHU NGHIA", "VIET NAM",
        "DOC LAP", "TU DO", "HANH PHUC", "CAN CUOC", "CONG DAN",
        "SOCIALIST", "REPUBLIC", "CITIZEN", "IDENTITY", "CARD",
        "INDEPENDENCE", "FREEDOM", "HAPPINESS", "CHUNG MINH", "NHAN DAN"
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
        val raw = try {
            recognizer.process(image).await().text
        } finally {
            recognizer.close()
        }
        return parseCccdText(raw)
    }

    internal fun parseCccdText(raw: String): CccdOcrResult {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotBlank() }
        val normalizedRaw = normalizeForMatch(raw)

        val idNumber = id12Regex.find(raw)?.value
            ?: spacedId12Regex.find(raw)?.value?.filter(Char::isDigit)?.takeIf { it.length == 12 }
            ?: id9Regex.find(raw)?.value
        val dob = dobRegex.find(raw)?.value
        val keywordHits = idKeywordsNormalized.count { normalizedRaw.contains(it) }
        val looksLikeId = keywordHits >= 1 || idNumber != null

        val nameAfterLabel = lines.windowed(2, 1, partialWindows = false)
            .firstOrNull { (first, second) ->
                val normFirst = normalizeForMatch(first)
                val isLabel = normFirst.contains("HO VA TEN") || normFirst.contains("FULL NAME")
                isLabel && second.none(Char::isDigit) && !isHeaderLine(second)
            }
            ?.get(1)

        val fallbackUpperName = lines.firstOrNull { line ->
            val words = line.split(Regex("""\s+""")).filter { it.isNotBlank() }
            line.length in 6..45 &&
                line.none(Char::isDigit) &&
                words.size >= 2 &&
                line == line.uppercase() &&
                !isHeaderLine(line)
        }

        return CccdOcrResult(
            idCardNumber = idNumber,
            fullName = nameAfterLabel ?: fallbackUpperName,
            dateOfBirth = dob,
            looksLikeIdCard = looksLikeId,
            rawText = raw
        )
    }

    private fun isHeaderLine(line: String): Boolean {
        val normalized = normalizeForMatch(line)
        return headerExclusionsNormalized.any { normalized.contains(it) }
    }

    internal fun normalizeForMatch(input: String): String {
        val replaced = input.replace('Đ', 'D').replace('đ', 'd')
        val decomposed = Normalizer.normalize(replaced, Normalizer.Form.NFD)
        return diacriticsRegex.replace(decomposed, "").uppercase()
    }
}
