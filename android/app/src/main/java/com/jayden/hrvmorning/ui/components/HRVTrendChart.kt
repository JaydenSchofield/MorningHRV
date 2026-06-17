package com.jayden.hrvmorning.ui.components

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jayden.hrvmorning.data.db.HRVReading
import com.jayden.hrvmorning.hrv.BaselineStats
import com.jayden.hrvmorning.ui.theme.BaselineBand
import com.jayden.hrvmorning.ui.theme.ChartFill
import com.jayden.hrvmorning.ui.theme.ChartLine
import com.jayden.hrvmorning.ui.theme.GapLine
import com.jayden.hrvmorning.ui.theme.MissedDayMarker
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * Data class representing a reading's position on the time-scaled x-axis
 */
private data class ChartDataPoint(
    val reading: HRVReading,
    val xPosition: Float,  // Normalized position (0.0 to 1.0) based on actual date
    val value: Float,
    val date: LocalDate? = null
)

/**
 * Data class representing a gap between consecutive readings
 */
private data class GapInfo(
    val startPoint: ChartDataPoint,
    val endPoint: ChartDataPoint,
    val missedDates: List<LocalDate>
)

@Composable
fun HRVTrendChart(
    readings: List<HRVReading>,
    baseline: BaselineStats?,
    modifier: Modifier = Modifier,
    lineColor: Color = ChartLine,
    fillColor: Color = ChartFill,
    baselineBandColor: Color = BaselineBand,
    showDateLabels: Boolean = true,
    showGapLines: Boolean = true,
    showMissedDayMarkers: Boolean = true,
    gapLineColor: Color = GapLine,
    missedDayMarkerColor: Color = MissedDayMarker
) {
    val sortedReadings = remember(readings) {
        readings.sortedBy { it.timestamp }
    }

    if (sortedReadings.isEmpty()) return

    // Calculate date-based positions for each reading
    // This ensures gaps in measurements are visually represented
    val chartDataPoints = remember(sortedReadings) {
        calculateDateBasedPositions(sortedReadings)
    }

    // Calculate gaps between consecutive readings (for gap lines and markers)
    val gapInfos = remember(chartDataPoints) {
        calculateGaps(chartDataPoints)
    }

    val rmssdValues = remember(chartDataPoints) {
        chartDataPoints.map { it.value }
    }

    val minValue = remember(rmssdValues, baseline) {
        val dataMin = rmssdValues.minOrNull() ?: 0f
        val baselineMin = baseline?.let { (it.mean - it.sd * 2).toFloat() } ?: dataMin
        minOf(dataMin, baselineMin) * 0.9f
    }

    val maxValue = remember(rmssdValues, baseline) {
        val dataMax = rmssdValues.maxOrNull() ?: 100f
        val baselineMax = baseline?.let { (it.mean + it.sd * 2).toFloat() } ?: dataMax
        maxOf(dataMax, baselineMax) * 1.1f
    }

    // Calculate text paint for date labels
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(if (showDateLabels) 180.dp else 150.dp)
    ) {
        val width = size.width
        val height = size.height
        val padding = 8.dp.toPx()
        val bottomPadding = if (showDateLabels) 28.dp.toPx() else padding

        val chartWidth = width - padding * 2
        val chartHeight = height - padding - bottomPadding

        // Draw baseline band if available
        baseline?.let { stats ->
            val upperBound = ((stats.mean + stats.sd).toFloat() - minValue) / (maxValue - minValue)
            val lowerBound = ((stats.mean - stats.sd).toFloat() - minValue) / (maxValue - minValue)

            val upperY = height - bottomPadding - (upperBound * chartHeight)
            val lowerY = height - bottomPadding - (lowerBound * chartHeight)

            drawRect(
                color = baselineBandColor,
                topLeft = Offset(padding, upperY),
                size = androidx.compose.ui.geometry.Size(chartWidth, lowerY - upperY)
            )

            // Draw baseline mean line
            val meanY = height - bottomPadding - (((stats.mean.toFloat() - minValue) / (maxValue - minValue)) * chartHeight)
            drawLine(
                color = baselineBandColor.copy(alpha = 0.8f),
                start = Offset(padding, meanY),
                end = Offset(width - padding, meanY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 5f))
            )
        }

        // Draw gap lines (dashed lines connecting points across missed days)
        if (showGapLines && gapInfos.isNotEmpty()) {
            drawGapLines(
                gapInfos = gapInfos,
                minValue = minValue,
                maxValue = maxValue,
                padding = padding,
                bottomPadding = bottomPadding,
                chartWidth = chartWidth,
                chartHeight = chartHeight,
                gapLineColor = gapLineColor
            )
        }

        // Draw the data points and line with date-scaled x positions
        if (chartDataPoints.size > 1) {
            drawDateScaledDataLine(
                dataPoints = chartDataPoints,
                minValue = minValue,
                maxValue = maxValue,
                padding = padding,
                bottomPadding = bottomPadding,
                chartWidth = chartWidth,
                chartHeight = chartHeight,
                lineColor = lineColor,
                fillColor = fillColor
            )
        }

        // Draw data points at date-scaled positions
        chartDataPoints.forEach { dataPoint ->
            val x = padding + dataPoint.xPosition * chartWidth
            val normalizedValue = (dataPoint.value - minValue) / (maxValue - minValue)
            val y = height - bottomPadding - (normalizedValue * chartHeight)

            drawCircle(
                color = lineColor,
                radius = 4.dp.toPx(),
                center = Offset(x, y)
            )
        }

        // Draw missed day markers (small dots below x-axis for each missed day)
        if (showMissedDayMarkers && gapInfos.isNotEmpty()) {
            drawMissedDayMarkers(
                gapInfos = gapInfos,
                padding = padding,
                bottomPadding = bottomPadding,
                chartWidth = chartWidth,
                chartHeight = chartHeight,
                markerColor = missedDayMarkerColor
            )
        }

        // Draw date labels on x-axis
        if (showDateLabels && chartDataPoints.isNotEmpty()) {
            drawDateLabels(
                dataPoints = chartDataPoints,
                padding = padding,
                bottomPadding = bottomPadding,
                chartWidth = chartWidth,
                chartHeight = chartHeight,
                labelColor = labelColor
            )
        }
    }
}

/**
 * Calculate x-axis positions based on actual calendar dates.
 * This ensures that gaps in measurements (missed days) are visually represented.
 *
 * For example, if readings are on Day 1, Day 3, and Day 7:
 * - Day 1 would be at position 0.0
 * - Day 3 would be at position ~0.33 (2/6 days)
 * - Day 7 would be at position 1.0
 */
private fun calculateDateBasedPositions(readings: List<HRVReading>): List<ChartDataPoint> {
    if (readings.isEmpty()) return emptyList()
    if (readings.size == 1) {
        return listOf(
            ChartDataPoint(
                reading = readings[0],
                xPosition = 0.5f, // Center single point
                value = readings[0].rmssd.toFloat()
            )
        )
    }

    val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    // Parse dates from readings
    val datedReadings = readings.mapNotNull { reading ->
        try {
            val date = LocalDate.parse(reading.date, dateFormatter)
            date to reading
        } catch (e: Exception) {
            null
        }
    }.sortedBy { it.first }

    if (datedReadings.isEmpty()) return emptyList()

    val firstDate = datedReadings.first().first
    val lastDate = datedReadings.last().first
    val totalDays = ChronoUnit.DAYS.between(firstDate, lastDate).toFloat()

    return datedReadings.map { (date, reading) ->
        val daysFromStart = ChronoUnit.DAYS.between(firstDate, date).toFloat()
        val xPosition = if (totalDays > 0) daysFromStart / totalDays else 0.5f

        ChartDataPoint(
            reading = reading,
            xPosition = xPosition,
            value = reading.rmssd.toFloat(),
            date = date
        )
    }
}

/**
 * Calculate gaps between consecutive readings.
 * Returns list of GapInfo objects containing start/end points and missed dates.
 */
private fun calculateGaps(dataPoints: List<ChartDataPoint>): List<GapInfo> {
    if (dataPoints.size < 2) return emptyList()

    val gaps = mutableListOf<GapInfo>()

    for (i in 0 until dataPoints.size - 1) {
        val currentPoint = dataPoints[i]
        val nextPoint = dataPoints[i + 1]

        val currentDate = currentPoint.date ?: continue
        val nextDate = nextPoint.date ?: continue

        val daysBetween = ChronoUnit.DAYS.between(currentDate, nextDate).toInt()

        if (daysBetween > 1) {
            // There's a gap - collect the missed dates
            val missedDates = (1 until daysBetween).map { currentDate.plusDays(it.toLong()) }
            gaps.add(
                GapInfo(
                    startPoint = currentPoint,
                    endPoint = nextPoint,
                    missedDates = missedDates
                )
            )
        }
    }

    return gaps
}

/**
 * Draw dashed lines connecting points across gaps (missed days).
 * Makes it visually obvious that there were missed measurements.
 */
private fun DrawScope.drawGapLines(
    gapInfos: List<GapInfo>,
    minValue: Float,
    maxValue: Float,
    padding: Float,
    bottomPadding: Float,
    chartWidth: Float,
    chartHeight: Float,
    gapLineColor: Color
) {
    val height = size.height

    gapInfos.forEach { gap ->
        val startX = padding + gap.startPoint.xPosition * chartWidth
        val startNormalized = (gap.startPoint.value - minValue) / (maxValue - minValue)
        val startY = height - bottomPadding - (startNormalized * chartHeight)

        val endX = padding + gap.endPoint.xPosition * chartWidth
        val endNormalized = (gap.endPoint.value - minValue) / (maxValue - minValue)
        val endY = height - bottomPadding - (endNormalized * chartHeight)

        drawLine(
            color = gapLineColor,
            start = Offset(startX, startY),
            end = Offset(endX, endY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Draw small marker dots for each missed day.
 * Positioned below the x-axis to indicate which specific days were missed.
 */
private fun DrawScope.drawMissedDayMarkers(
    gapInfos: List<GapInfo>,
    padding: Float,
    bottomPadding: Float,
    chartWidth: Float,
    chartHeight: Float,
    markerColor: Color
) {
    val height = size.height
    val markerY = height - bottomPadding + 8.dp.toPx()

    // Calculate the total date range to position missed days correctly
    val allDates = gapInfos.flatMap { listOf(it.startPoint.date, it.endPoint.date) }.filterNotNull()
    if (allDates.isEmpty()) return

    val firstDate = allDates.minOrNull() ?: return
    val lastDate = allDates.maxOrNull() ?: return
    val totalDays = ChronoUnit.DAYS.between(firstDate, lastDate).toFloat()

    if (totalDays <= 0) return

    gapInfos.forEach { gap ->
        gap.missedDates.forEach { missedDate ->
            val daysFromStart = ChronoUnit.DAYS.between(firstDate, missedDate).toFloat()
            val xPosition = daysFromStart / totalDays
            val x = padding + xPosition * chartWidth

            drawCircle(
                color = markerColor,
                radius = 3.dp.toPx(),
                center = Offset(x, markerY)
            )
        }
    }
}

/**
 * Draw date labels on the x-axis for context.
 * Shows first date, last date, and optionally middle dates depending on space.
 */
private fun DrawScope.drawDateLabels(
    dataPoints: List<ChartDataPoint>,
    padding: Float,
    bottomPadding: Float,
    chartWidth: Float,
    chartHeight: Float,
    labelColor: Color
) {
    val height = size.height
    val labelY = height - 6.dp.toPx()

    val dateFormatter = DateTimeFormatter.ofPattern("M/d")

    val textPaint = Paint().apply {
        color = labelColor.toArgb()
        textSize = 10.sp.toPx()
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
    }

    // Get unique dates with positions
    val datedPoints = dataPoints.filter { it.date != null }
    if (datedPoints.isEmpty()) return

    // Always show first and last dates
    val first = datedPoints.first()
    val last = datedPoints.last()

    // Draw first date (left-aligned)
    first.date?.let { date ->
        val x = padding + first.xPosition * chartWidth
        textPaint.textAlign = Paint.Align.LEFT
        drawContext.canvas.nativeCanvas.drawText(
            date.format(dateFormatter),
            x.coerceAtLeast(padding),
            labelY,
            textPaint
        )
    }

    // Draw last date (right-aligned) if different from first
    if (last != first) {
        last.date?.let { date ->
            val x = padding + last.xPosition * chartWidth
            textPaint.textAlign = Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText(
                date.format(dateFormatter),
                x.coerceAtMost(padding + chartWidth),
                labelY,
                textPaint
            )
        }
    }

    // If there are enough points and space, show a middle date
    if (datedPoints.size >= 5 && chartWidth > 200.dp.toPx()) {
        val middleIndex = datedPoints.size / 2
        val middle = datedPoints[middleIndex]
        middle.date?.let { date ->
            val x = padding + middle.xPosition * chartWidth
            // Only draw if it's not too close to the edges
            if (middle.xPosition > 0.25f && middle.xPosition < 0.75f) {
                textPaint.textAlign = Paint.Align.CENTER
                drawContext.canvas.nativeCanvas.drawText(
                    date.format(dateFormatter),
                    x,
                    labelY,
                    textPaint
                )
            }
        }
    }
}

/**
 * Draw the data line using date-scaled x positions.
 * Lines are only drawn between consecutive data points (gaps are shown visually).
 */
private fun DrawScope.drawDateScaledDataLine(
    dataPoints: List<ChartDataPoint>,
    minValue: Float,
    maxValue: Float,
    padding: Float,
    bottomPadding: Float,
    chartWidth: Float,
    chartHeight: Float,
    lineColor: Color,
    fillColor: Color
) {
    val path = Path()
    val fillPath = Path()

    val height = size.height

    // Use the date from ChartDataPoint directly
    val datedPoints = dataPoints.filter { it.date != null }

    datedPoints.forEachIndexed { index, point ->
        val x = padding + point.xPosition * chartWidth
        val normalizedValue = (point.value - minValue) / (maxValue - minValue)
        val y = height - bottomPadding - (normalizedValue * chartHeight)

        // Check if there's a gap (more than 1 day) from previous reading
        val hasGap = if (index > 0) {
            val prevDate = datedPoints[index - 1].date!!
            val currentDate = point.date!!
            ChronoUnit.DAYS.between(prevDate, currentDate) > 1
        } else false

        if (index == 0) {
            path.moveTo(x, y)
            fillPath.moveTo(x, height - bottomPadding)
            fillPath.lineTo(x, y)
        } else if (hasGap) {
            // Gap detected: complete current fill segment and start new one
            val prevX = padding + datedPoints[index - 1].xPosition * chartWidth
            fillPath.lineTo(prevX, height - bottomPadding)

            // Start new segment
            path.moveTo(x, y)
            fillPath.moveTo(x, height - bottomPadding)
            fillPath.lineTo(x, y)
        } else {
            path.lineTo(x, y)
            fillPath.lineTo(x, y)
        }
    }

    // Complete fill path for last segment
    if (datedPoints.isNotEmpty()) {
        val lastX = padding + datedPoints.last().xPosition * chartWidth
        fillPath.lineTo(lastX, height - bottomPadding)
        fillPath.close()
    }

    // Draw fill
    drawPath(
        path = fillPath,
        color = fillColor
    )

    // Draw line
    drawPath(
        path = path,
        color = lineColor,
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
    )
}
