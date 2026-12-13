package com.homie.app.feature.coliving.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
internal fun ExpenseChartsCard(
    monthlyTotals: List<MonthlyExpenseTotal>,
    categoryTotals: List<CategoryExpenseTotal>,
    totalSpentVnd: Long,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Thống kê chi tiêu",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Tổng đã chi: ${formatVnd(totalSpentVnd)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )

            if (monthlyTotals.isNotEmpty()) {
                val maxVal = monthlyTotals.maxOf { it.totalVnd }.coerceAtLeast(1L)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    val count = monthlyTotals.size
                    val slotWidth = size.width / count
                    val barWidth = (slotWidth * 0.45f).coerceAtMost(48.dp.toPx())
                    monthlyTotals.forEachIndexed { idx, item ->
                        val ratio = item.totalVnd.toFloat() / maxVal.toFloat()
                        val barHeight = (size.height * ratio).coerceAtLeast(6.dp.toPx())
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(left, 0f),
                            size = Size(barWidth, size.height),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, size.height - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    monthlyTotals.forEach { item ->
                        Text(
                            text = item.monthLabel,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (categoryTotals.isNotEmpty() && totalSpentVnd > 0L) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    categoryTotals.forEach { item ->
                        val fraction = item.totalVnd.toFloat() / totalSpentVnd.toFloat()
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = expenseCategoryLabel(item.category),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "${formatVnd(item.totalVnd)} (${(fraction * 100).toInt()}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}
