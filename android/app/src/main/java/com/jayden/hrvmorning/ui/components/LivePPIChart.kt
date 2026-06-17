package com.jayden.hrvmorning.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.jayden.hrvmorning.ui.theme.ChartLine

@Composable
fun LivePPIChart(
    ppiValues: List<Int>,
    modifier: Modifier = Modifier,
    lineColor: Color = ChartLine,
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    val displayValues = remember(ppiValues) {
        ppiValues.takeLast(100)
    }

    // Dynamic range based on visible values
    val minValue = remember(displayValues) {
        (displayValues.minOrNull() ?: 600) - 50
    }

    val maxValue = remember(displayValues) {
        (displayValues.maxOrNull() ?: 1200) + 50
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(backgroundColor)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val width = size.width
            val height = size.height
            val padding = 8.dp.toPx()

            val chartWidth = width - padding * 2
            val chartHeight = height - padding * 2

            if (displayValues.size < 2) return@Canvas

            // Draw center line (average RR)
            val avgValue = displayValues.average().toFloat()
            val normalizedAvg = (avgValue - minValue) / (maxValue - minValue)
            val avgY = height - padding - (normalizedAvg * chartHeight)

            drawLine(
                color = lineColor.copy(alpha = 0.2f),
                start = Offset(padding, avgY),
                end = Offset(width - padding, avgY),
                strokeWidth = 1.dp.toPx()
            )

            // Draw the PPI line
            val path = Path()

            displayValues.forEachIndexed { index, value ->
                val x = padding + (index.toFloat() / (displayValues.size - 1).coerceAtLeast(1)) * chartWidth
                val normalizedValue = (value.toFloat() - minValue) / (maxValue - minValue)
                val y = height - padding - (normalizedValue * chartHeight)

                if (index == 0) {
                    path.moveTo(x, y)
                } else {
                    path.lineTo(x, y)
                }
            }

            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )

            // Draw dots at each point
            displayValues.forEachIndexed { index, value ->
                val x = padding + (index.toFloat() / (displayValues.size - 1).coerceAtLeast(1)) * chartWidth
                val normalizedValue = (value.toFloat() - minValue) / (maxValue - minValue)
                val y = height - padding - (normalizedValue * chartHeight)

                drawCircle(
                    color = lineColor,
                    radius = 3.dp.toPx(),
                    center = Offset(x, y)
                )
            }
        }
    }
}
