package com.homie.app.feature.coliving.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.util.Locale

/**
 * Encodes normalized strokes ([0..1] coordinates) into a compact string stored in Firestore
 * without requiring Firebase Storage: strokes separated by '|', points by ';', x and y by ','.
 */
internal object SignatureCodec {
    fun encode(strokes: List<List<Offset>>): String =
        strokes
            .filter { it.size >= 2 }
            .joinToString("|") { stroke ->
                stroke.joinToString(";") { pt ->
                    String.format(Locale.US, "%.3f,%.3f", pt.x.coerceIn(0f, 1f), pt.y.coerceIn(0f, 1f))
                }
            }

    fun decode(data: String): List<List<Offset>> {
        if (data.isBlank()) return emptyList()
        return data.split("|").mapNotNull { strokeStr ->
            val pts = strokeStr.split(";").mapNotNull { ptStr ->
                val parts = ptStr.split(",")
                if (parts.size != 2) return@mapNotNull null
                val x = parts[0].toFloatOrNull() ?: return@mapNotNull null
                val y = parts[1].toFloatOrNull() ?: return@mapNotNull null
                Offset(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
            }
            pts.takeIf { it.size >= 2 }
        }
    }
}

@Composable
internal fun SignaturePad(
    onSignatureChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var strokes by remember { mutableStateOf<List<List<Offset>>>(emptyList()) }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val strokeColor = MaterialTheme.colorScheme.onSurface

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ký tên vào khung bên dưới",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = {
                    strokes = emptyList()
                    currentStroke = emptyList()
                    onSignatureChanged("")
                }
            ) {
                Text("Xoá vẽ lại")
            }
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (strokes.isEmpty() && currentStroke.isEmpty()) {
                    Text(
                        text = "Vẽ chữ ký tại đây",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    if (canvasSize.width > 0 && canvasSize.height > 0) {
                                        val norm = Offset(
                                            (offset.x / canvasSize.width).coerceIn(0f, 1f),
                                            (offset.y / canvasSize.height).coerceIn(0f, 1f)
                                        )
                                        currentStroke = listOf(norm)
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    if (canvasSize.width > 0 && canvasSize.height > 0) {
                                        val offset = change.position
                                        val norm = Offset(
                                            (offset.x / canvasSize.width).coerceIn(0f, 1f),
                                            (offset.y / canvasSize.height).coerceIn(0f, 1f)
                                        )
                                        currentStroke = currentStroke + norm
                                    }
                                },
                                onDragEnd = {
                                    if (currentStroke.size >= 2) {
                                        strokes = strokes + listOf(currentStroke)
                                        onSignatureChanged(SignatureCodec.encode(strokes))
                                    }
                                    currentStroke = emptyList()
                                },
                                onDragCancel = {
                                    currentStroke = emptyList()
                                }
                            )
                        }
                ) {
                    val all = if (currentStroke.size >= 2) strokes + listOf(currentStroke) else strokes
                    drawNormalizedStrokes(all, strokeColor, 2.5.dp.toPx())
                }
            }
        }
    }
}

@Composable
internal fun SignaturePreviewBox(
    signatureData: String,
    modifier: Modifier = Modifier
) {
    val strokes = remember(signatureData) { SignatureCodec.decode(signatureData) }
    val strokeColor = MaterialTheme.colorScheme.primary
    Surface(
        modifier = modifier
            .height(48.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawNormalizedStrokes(strokes, strokeColor, 1.75.dp.toPx())
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNormalizedStrokes(
    strokes: List<List<Offset>>,
    color: Color,
    strokeWidth: Float
) {
    strokes.forEach { pts ->
        if (pts.size < 2) return@forEach
        val path = Path().apply {
            moveTo(pts.first().x * size.width, pts.first().y * size.height)
            pts.drop(1).forEach { pt ->
                lineTo(pt.x * size.width, pt.y * size.height)
            }
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
