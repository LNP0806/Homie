package com.homie.app.feature.coliving.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.homie.app.core.model.Household
import com.homie.app.core.model.RoommateAgreement
import com.homie.app.core.model.User
import java.io.File
import java.io.FileOutputStream

/**
 * Exports a [RoommateAgreement] with rendered member vector signatures to a cached PDF file
 * and returns a shareable Intent via [FileProvider].
 */
internal object AgreementPdfExporter {

    fun exportAndCreateShareIntent(
        context: Context,
        household: Household,
        agreement: RoommateAgreement,
        members: List<User>
    ): Intent {
        val pdf = PdfDocument()
        val file = try {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 @ 72dpi
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.BLACK
                textSize = 18f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val headingPaint = Paint().apply {
                color = Color.DKGRAY
                textSize = 13f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.BLACK
                textSize = 11f
                isAntiAlias = true
            }
            val sigPaint = Paint().apply {
                color = Color.rgb(25, 65, 145)
                style = Paint.Style.STROKE
                strokeWidth = 2f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                isAntiAlias = true
            }
            val boxPaint = Paint().apply {
                color = Color.LTGRAY
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }

            var y = 48f
            canvas.drawText("THOẢ THUẬN Ở GHÉP ĐIỆN TỬ - HOMIE", 40f, y, titlePaint)
            y += 24f
            canvas.drawText("Phòng: ${household.name}", 40f, y, bodyPaint)
            y += 18f
            canvas.drawText("Địa chỉ: ${household.address}", 40f, y, bodyPaint)
            y += 18f
            canvas.drawText(
                "Phiên bản: v${agreement.version}  |  Trạng thái: ${agreementStatusLabel(agreement.status)}",
                40f,
                y,
                bodyPaint
            )

            y += 28f
            canvas.drawText("1. ĐIỀU KHOẢN TÀI CHÍNH & SINH HOẠT", 40f, y, headingPaint)
            y += 20f
            val lines = listOf(
                "• Tiền phòng hàng tháng: ${formatVnd(agreement.monthlyRentVnd)}",
                "• Tiền cọc: ${formatVnd(agreement.depositVnd)}",
                "• Quy tắc chia điện nước: ${agreement.utilitySplitRule}",
                "• Giờ yên tĩnh: ${agreement.quietHours}",
                "• Chính sách khách qua đêm: ${agreement.overnightGuestPolicy}",
                "• Chính sách thú cưng: ${agreement.petPolicy}"
            )
            lines.forEach { line ->
                canvas.drawText(line, 44f, y, bodyPaint)
                y += 18f
            }

            y += 22f
            canvas.drawText("2. CHỮ KÝ XÁC NHẬN CỦA THÀNH VIÊN", 40f, y, headingPaint)
            y += 18f

            var x = 40f
            val boxWidth = 155f
            val boxHeight = 65f
            members.forEachIndexed { idx, member ->
                if (idx > 0 && idx % 3 == 0) {
                    x = 40f
                    y += boxHeight + 40f
                }
                canvas.drawText(member.displayName, x, y, bodyPaint)
                val top = y + 6f
                canvas.drawRect(x, top, x + boxWidth, top + boxHeight, boxPaint)

                val sigData = agreement.signaturesByUser[member.uid]
                if (!sigData.isNullOrBlank()) {
                    val strokes = SignatureCodec.decode(sigData)
                    strokes.forEach { pts ->
                        if (pts.size < 2) return@forEach
                        val path = Path().apply {
                            moveTo(x + pts.first().x * boxWidth, top + pts.first().y * boxHeight)
                            pts.drop(1).forEach { pt ->
                                lineTo(x + pt.x * boxWidth, top + pt.y * boxHeight)
                            }
                        }
                        canvas.drawPath(path, sigPaint)
                    }
                } else {
                    canvas.drawText("(Chưa ký)", x + 48f, top + 36f, bodyPaint)
                }
                x += boxWidth + 20f
            }

            pdf.finishPage(page)

            val dir = File(context.cacheDir, "agreements").apply { mkdirs() }
            val outFile = File(dir, "homie_agreement_v${agreement.version}.pdf")
            FileOutputStream(outFile).use { pdf.writeTo(it) }
            outFile
        } finally {
            pdf.close()
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Thoả thuận ở ghép: ${household.name} (v${agreement.version})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
