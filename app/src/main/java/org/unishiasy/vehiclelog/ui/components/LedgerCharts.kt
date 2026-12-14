package org.unishiasy.vehiclelog.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong
import org.unishiasy.vehiclelog.domain.ConsumptionChartPoint
import org.unishiasy.vehiclelog.domain.FuelPricePoint
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.domain.MonthlySpendingBar
import org.unishiasy.vehiclelog.domain.withPersianDigits
import org.unishiasy.vehiclelog.ui.theme.LocalVehicleLogSemanticColors
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes

internal class NormalizedLineSeries(
    val normalizedY: FloatArray,
    val normalizedAverage: Float?,
    val minValue: Double,
    val maxValue: Double,
    val validIndices: IntArray,
)

internal data class NormalizedStackedBar(
    val fuelFraction: Float,
    val otherFraction: Float,
    val monthLabel: String,
)

internal fun normalizeLineSeries(
    values: List<Double>,
    average: Double?,
    clampMinToZero: Boolean,
): NormalizedLineSeries {
    val validValues = ArrayList<Double>(values.size)
    val validIdx = ArrayList<Int>(values.size)
    for (i in values.indices) {
        val v = values[i]
        if (v.isFinite() && (!clampMinToZero || v >= 0.0)) {
            validValues.add(v)
            validIdx.add(i)
        }
    }
    if (validValues.isEmpty()) {
        return NormalizedLineSeries(
            normalizedY = FloatArray(0),
            normalizedAverage = null,
            minValue = 0.0,
            maxValue = 0.0,
            validIndices = IntArray(0),
        )
    }

    val safeAverage = average?.takeIf { it.isFinite() && (!clampMinToZero || it >= 0.0) }
    var rawMin = validValues[0]
    var rawMax = validValues[0]
    for (i in 1 until validValues.size) {
        val v = validValues[i]
        if (v < rawMin) rawMin = v
        if (v > rawMax) rawMax = v
    }
    if (safeAverage != null) {
        if (safeAverage < rawMin) rawMin = safeAverage
        if (safeAverage > rawMax) rawMax = safeAverage
    }

    val span = rawMax - rawMin
    val (yMin, yMax) = if (span < 1e-6) {
        val pad = maxOf(abs(rawMin) * 0.15, 1.0)
        val minBounded = if (clampMinToZero) (rawMin - pad).coerceAtLeast(0.0) else rawMin - pad
        val maxBounded = maxOf(rawMax + pad, minBounded + 1.0)
        minBounded to maxBounded
    } else {
        val pad = span * 0.1
        val minBounded = if (clampMinToZero) (rawMin - pad).coerceAtLeast(0.0) else rawMin - pad
        val maxBounded = rawMax + pad
        minBounded to maxBounded
    }
    val effectiveSpan = (yMax - yMin).coerceAtLeast(1e-9)

    val normY = FloatArray(validValues.size)
    if (validValues.size == 1 && (safeAverage == null || abs(safeAverage - validValues[0]) < 1e-9)) {
        normY[0] = 0.5f
    } else {
        for (i in validValues.indices) {
            val fraction = ((validValues[i] - yMin) / effectiveSpan).toFloat()
            normY[i] = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0.5f
        }
    }

    val normAvg = safeAverage?.let { avg ->
        if (validValues.size == 1 && abs(avg - validValues[0]) < 1e-9) {
            0.5f
        } else {
            val fraction = ((avg - yMin) / effectiveSpan).toFloat()
            if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else null
        }
    }

    return NormalizedLineSeries(
        normalizedY = normY,
        normalizedAverage = normAvg,
        minValue = yMin,
        maxValue = yMax,
        validIndices = validIdx.toIntArray(),
    )
}

internal fun normalizeStackedBars(
    bars: List<MonthlySpendingBar>,
): Pair<BigInteger, List<NormalizedStackedBar>> {
    if (bars.isEmpty()) return BigInteger.ZERO to emptyList()
    var maxTotal = BigInteger.ZERO
    for (bar in bars) {
        val fuel = bar.fuelRials.coerceAtLeast(BigInteger.ZERO)
        val other = bar.otherRials.coerceAtLeast(BigInteger.ZERO)
        val total = fuel + other
        if (total > maxTotal) maxTotal = total
    }
    if (maxTotal <= BigInteger.ZERO) {
        return BigInteger.ZERO to bars.map {
            NormalizedStackedBar(fuelFraction = 0f, otherFraction = 0f, monthLabel = it.monthLabel)
        }
    }
    val maxDec = BigDecimal(maxTotal)
    val result = ArrayList<NormalizedStackedBar>(bars.size)
    for (bar in bars) {
        val fuel = bar.fuelRials.coerceAtLeast(BigInteger.ZERO)
        val other = bar.otherRials.coerceAtLeast(BigInteger.ZERO)
        val fuelFrac = BigDecimal(fuel)
            .divide(maxDec, MathContext.DECIMAL64)
            .toFloat()
            .let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
        val otherFrac = BigDecimal(other)
            .divide(maxDec, MathContext.DECIMAL64)
            .toFloat()
            .let { if (it.isFinite()) it.coerceIn(0f, (1f - fuelFrac).coerceAtLeast(0f)) else 0f }
        result.add(
            NormalizedStackedBar(
                fuelFraction = fuelFrac,
                otherFraction = otherFrac,
                monthLabel = bar.monthLabel,
            ),
        )
    }
    return maxTotal to result
}

internal fun formatChartDecimal(value: Double, decimals: Int = 1): String {
    if (!value.isFinite()) return "۰"
    val formatted = String.format(Locale.US, "%.${decimals}f", value)
        .replace('.', '٫')
    return formatted.withPersianDigits()
}

internal fun formatCompactTomanFromRials(rials: BigInteger): String {
    val absRials = rials.abs()
    if (absRials == BigInteger.ZERO) return "۰"
    val toman = BigDecimal(absRials).divide(BigDecimal.TEN, MathContext.DECIMAL64)
    val sign = if (rials.signum() < 0) "−" else ""
    val body = when {
        toman < BigDecimal.ONE -> "کمتر از ۱"
        toman < BigDecimal(1_000L) ->
            toman.setScale(0, RoundingMode.HALF_EVEN).toPlainString().withPersianDigits()
        toman < BigDecimal(1_000_000L) ->
            "${formatScaledBigDecimal(toman, BigDecimal(1_000L))} هزار"
        toman < BigDecimal(1_000_000_000L) ->
            "${formatScaledBigDecimal(toman, BigDecimal(1_000_000L))} میلیون"
        toman < BigDecimal(1_000_000_000_000L) ->
            "${formatScaledBigDecimal(toman, BigDecimal(1_000_000_000L))} میلیارد"
        toman < BigDecimal("1000000000000000") ->
            "${formatScaledBigDecimal(toman, BigDecimal("1000000000000"))} هزار میلیارد"
        else -> {
            val integerStr = toman.toBigInteger().toString()
            val exp = integerStr.length - 1
            val lead = integerStr.first()
            val second = integerStr.getOrNull(1)?.takeIf { it != '0' }
            val mantissa = if (second != null) "$lead٫$second" else "$lead"
            "${mantissa}×۱۰^$exp".withPersianDigits()
        }
    }
    return "$sign$body"
}

private fun formatScaledBigDecimal(value: BigDecimal, divisor: BigDecimal): String {
    val scaled = value.divide(divisor, 1, RoundingMode.HALF_EVEN)
    val stripped = scaled.stripTrailingZeros()
    val text = if (stripped.scale() <= 0) {
        stripped.toBigInteger().toString()
    } else {
        scaled.toPlainString().replace('.', '٫')
    }
    return text.withPersianDigits()
}

internal fun formatCompactTomanPerLiter(toman: Double): String {
    if (!toman.isFinite() || toman <= 0.0) return "۰"
    val rounded = toman.roundToLong()
    val grouped = rounded.toString().reversed().chunked(3).joinToString("٬").reversed()
    return grouped.withPersianDigits()
}

@Composable
fun TrendsSparkline(
    points: List<Double>,
    average: Double?,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val avgColor = semanticColors.onWarning
    val emptyRuleColor = semanticColors.rule
    val density = LocalDensity.current

    val normalized = remember(points, average) {
        normalizeLineSeries(values = points, average = average, clampMinToZero = true)
    }

    val linePath = remember { Path() }
    val areaPath = remember { Path() }
    val lineStroke = remember(density) {
        Stroke(
            width = with(density) { 2.dp.toPx() },
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
    }
    val dashEffect = remember(density) {
        val on = with(density) { 5.dp.toPx() }
        val off = with(density) { 3.5.dp.toPx() }
        PathEffect.dashPathEffect(floatArrayOf(on, off), 0f)
    }
    val areaBrush = remember(primaryColor) {
        Brush.verticalGradient(
            colors = listOf(
                primaryColor.copy(alpha = 0.22f),
                primaryColor.copy(alpha = 0.02f),
            ),
        )
    }

    val summaryDescription = remember(normalized, points, average) {
        val count = normalized.normalizedY.size
        if (count == 0) {
            "نمودار روند مصرف سوخت: داده‌ای برای نمایش وجود ندارد."
        } else {
            val latestRaw = points[normalized.validIndices[count - 1]]
            val base = "نمودار روند مصرف سوخت با ${count.toString().withPersianDigits()} نقطه، " +
                "آخرین مقدار ${formatChartDecimal(latestRaw)} لیتر در صد کیلومتر"
            val safeAvg = average?.takeIf { it.isFinite() && it >= 0.0 }
            if (safeAvg != null) {
                "$base، میانگین ${formatChartDecimal(safeAvg)} لیتر در صد کیلومتر"
            } else {
                base
            }
        }
    }

    Canvas(
        modifier = modifier
            .defaultMinSize(minWidth = 96.dp, minHeight = 48.dp)
            .semantics { contentDescription = summaryDescription },
    ) {
        val count = normalized.normalizedY.size
        val padH = 4.dp.toPx()
        val padV = 6.dp.toPx()
        val plotLeft = padH
        val plotRight = size.width - padH
        val plotTop = padV
        val plotBottom = size.height - padV
        val plotWidth = plotRight - plotLeft
        val plotHeight = plotBottom - plotTop
        if (plotWidth <= 4f || plotHeight <= 4f) return@Canvas

        if (count == 0) {
            val midY = plotTop + plotHeight * 0.5f
            drawLine(
                color = emptyRuleColor,
                start = Offset(plotLeft, midY),
                end = Offset(plotRight, midY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = dashEffect,
            )
            return@Canvas
        }

        val normAvg = normalized.normalizedAverage
        if (normAvg != null) {
            val avgY = plotBottom - normAvg * plotHeight
            drawLine(
                color = avgColor,
                start = Offset(plotLeft, avgY),
                end = Offset(plotRight, avgY),
                strokeWidth = 1.25.dp.toPx(),
                pathEffect = dashEffect,
            )
        }

        if (count == 1) {
            val cx = plotLeft + plotWidth * 0.5f
            val cy = plotBottom - normalized.normalizedY[0] * plotHeight
            drawCircle(color = primaryColor.copy(alpha = 0.25f), radius = 6.dp.toPx(), center = Offset(cx, cy))
            drawCircle(color = primaryColor, radius = 3.5.dp.toPx(), center = Offset(cx, cy))
            return@Canvas
        }

        linePath.reset()
        areaPath.reset()
        val stepX = plotWidth / (count - 1).toFloat()
        var lastX = plotLeft
        var lastY = plotBottom
        for (i in 0 until count) {
            val x = plotLeft + i * stepX
            val y = plotBottom - normalized.normalizedY[i] * plotHeight
            if (i == 0) {
                linePath.moveTo(x, y)
                areaPath.moveTo(x, plotBottom)
                areaPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                areaPath.lineTo(x, y)
            }
            lastX = x
            lastY = y
        }
        areaPath.lineTo(lastX, plotBottom)
        areaPath.close()

        drawPath(path = areaPath, brush = areaBrush)
        drawPath(path = linePath, color = primaryColor, style = lineStroke)
        drawCircle(color = primaryColor, radius = 3.dp.toPx(), center = Offset(lastX, lastY))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConsumptionTrendChart(
    points: List<ConsumptionChartPoint>,
    averageL100Km: Double?,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val lineColor = MaterialTheme.colorScheme.primary
    val avgColor = semanticColors.onWarning
    val gridColor = semanticColors.rule
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dotCenterColor = MaterialTheme.colorScheme.surface
    val labelStyle = MaterialTheme.typography.labelSmall
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val textMeasurer = rememberTextMeasurer()

    val normalized = remember(points, averageL100Km) {
        normalizeLineSeries(
            values = points.map { it.consumptionL100Km },
            average = averageL100Km,
            clampMinToZero = true,
        )
    }

    val safeAverage = remember(averageL100Km) {
        averageL100Km?.takeIf { it.isFinite() && it >= 0.0 }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (normalized.normalizedY.isEmpty()) {
            ChartEmptyStateCard(
                message = "دادهٔ کافی برای نمایش روند مصرف سوخت وجود ندارد.",
                accessibilitySummary = "نمودار روند مصرف سوخت: دادهٔ کافی برای نمایش وجود ندارد.",
            )
            return@Column
        }

        val yTopLayout = remember(normalized.maxValue, labelStyle, textMeasurer) {
            textMeasurer.measure(formatChartDecimal(normalized.maxValue), style = labelStyle, maxLines = 1, softWrap = false)
        }
        val yMidLayout = remember(normalized.minValue, normalized.maxValue, labelStyle, textMeasurer) {
            val mid = (normalized.minValue + normalized.maxValue) * 0.5
            textMeasurer.measure(formatChartDecimal(mid), style = labelStyle, maxLines = 1, softWrap = false)
        }
        val yBotLayout = remember(normalized.minValue, labelStyle, textMeasurer) {
            textMeasurer.measure(formatChartDecimal(normalized.minValue), style = labelStyle, maxLines = 1, softWrap = false)
        }

        val count = normalized.normalizedY.size
        val firstLabel = points[normalized.validIndices[0]].jalaliLabel
        val midLabel = if (count >= 3) points[normalized.validIndices[count / 2]].jalaliLabel else null
        val lastLabel = if (count >= 2) points[normalized.validIndices[count - 1]].jalaliLabel else null

        val xFirstLayout = remember(firstLabel, labelStyle, textMeasurer) {
            textMeasurer.measure(firstLabel, style = labelStyle, maxLines = 1, softWrap = false)
        }
        val xMidLayout = remember(midLabel, labelStyle, textMeasurer) {
            midLabel?.let { textMeasurer.measure(it, style = labelStyle, maxLines = 1, softWrap = false) }
        }
        val xLastLayout = remember(lastLabel, labelStyle, textMeasurer) {
            lastLabel?.let { textMeasurer.measure(it, style = labelStyle, maxLines = 1, softWrap = false) }
        }

        val linePath = remember { Path() }
        val areaPath = remember { Path() }
        val lineStroke = remember(density) {
            Stroke(
                width = with(density) { 2.25.dp.toPx() },
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
        }
        val dashEffect = remember(density) {
            val on = with(density) { 6.dp.toPx() }
            val off = with(density) { 4.dp.toPx() }
            PathEffect.dashPathEffect(floatArrayOf(on, off), 0f)
        }
        val areaBrush = remember(lineColor) {
            Brush.verticalGradient(
                colors = listOf(
                    lineColor.copy(alpha = 0.22f),
                    lineColor.copy(alpha = 0.02f),
                ),
            )
        }

        val summary = remember(normalized, points, safeAverage) {
            val firstIdx = normalized.validIndices[0]
            val lastIdx = normalized.validIndices[count - 1]
            var minCons = points[firstIdx].consumptionL100Km
            var maxCons = minCons
            for (i in 1 until count) {
                val c = points[normalized.validIndices[i]].consumptionL100Km
                if (c < minCons) minCons = c
                if (c > maxCons) maxCons = c
            }
            val base = "نمودار روند مصرف سوخت با ${count.toString().withPersianDigits()} بازه " +
                "از ${points[firstIdx].jalaliLabel} تا ${points[lastIdx].jalaliLabel}، " +
                "کمینه ${formatChartDecimal(minCons)} و بیشینه ${formatChartDecimal(maxCons)} لیتر در صد کیلومتر"
            if (safeAverage != null) {
                "$base، میانگین ${formatChartDecimal(safeAverage)} لیتر"
            } else {
                base
            }
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ChartLegendSwatch(color = lineColor, label = "مصرف (لیتر/۱۰۰ کیلومتر)", isDashed = false)
            if (safeAverage != null) {
                ChartLegendSwatch(
                    color = avgColor,
                    label = "میانگین: ${formatChartDecimal(safeAverage)} لیتر",
                    isDashed = true,
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(188.dp)
                .semantics { contentDescription = summary },
        ) {
            drawLineChartGeometry(
                normalized = normalized,
                isRtl = isRtl,
                yTopLayout = yTopLayout,
                yMidLayout = yMidLayout,
                yBotLayout = yBotLayout,
                xFirstLayout = xFirstLayout,
                xMidLayout = xMidLayout,
                xLastLayout = xLastLayout,
                lineColor = lineColor,
                avgColor = avgColor,
                gridColor = gridColor,
                labelColor = labelColor,
                dotCenterColor = dotCenterColor,
                linePath = linePath,
                areaPath = areaPath,
                lineStroke = lineStroke,
                dashEffect = dashEffect,
                areaBrush = areaBrush,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthlySpendingStackedBarChart(
    bars: List<MonthlySpendingBar>,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val fuelColor = semanticColors.chartColor("fuel")
    val otherColor = semanticColors.chartColor("oil_change")
    val gridColor = semanticColors.rule
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelSmall
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val textMeasurer = rememberTextMeasurer()

    val (maxTotalRials, normalizedBars) = remember(bars) {
        normalizeStackedBars(bars)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (normalizedBars.isEmpty() || maxTotalRials <= BigInteger.ZERO) {
            ChartEmptyStateCard(
                message = "هزینه‌ای در این بازه ثبت نشده است.",
                accessibilitySummary = "نمودار ستونی هزینهٔ ماهانه: هزینه‌ای در این بازه ثبت نشده است.",
            )
            return@Column
        }

        val midRials = remember(maxTotalRials) { maxTotalRials.divide(BigInteger.valueOf(2L)) }
        val yTopLayout = remember(maxTotalRials, labelStyle, textMeasurer) {
            textMeasurer.measure(formatCompactTomanFromRials(maxTotalRials), style = labelStyle, maxLines = 1, softWrap = false)
        }
        val yMidLayout = remember(midRials, labelStyle, textMeasurer) {
            textMeasurer.measure(formatCompactTomanFromRials(midRials), style = labelStyle, maxLines = 1, softWrap = false)
        }
        val yBotLayout = remember(labelStyle, textMeasurer) {
            textMeasurer.measure("۰", style = labelStyle, maxLines = 1, softWrap = false)
        }

        val count = normalizedBars.size
        val firstLabel = normalizedBars[0].monthLabel
        val midLabel = if (count >= 3) normalizedBars[count / 2].monthLabel else null
        val lastLabel = if (count >= 2) normalizedBars[count - 1].monthLabel else null

        val xFirstLayout = remember(firstLabel, labelStyle, textMeasurer) {
            textMeasurer.measure(firstLabel, style = labelStyle, maxLines = 1, softWrap = false)
        }
        val xMidLayout = remember(midLabel, labelStyle, textMeasurer) {
            midLabel?.let { textMeasurer.measure(it, style = labelStyle, maxLines = 1, softWrap = false) }
        }
        val xLastLayout = remember(lastLabel, labelStyle, textMeasurer) {
            lastLabel?.let { textMeasurer.measure(it, style = labelStyle, maxLines = 1, softWrap = false) }
        }

        val summary = remember(normalizedBars, maxTotalRials) {
            val firstMonth = normalizedBars.first().monthLabel
            val lastMonth = normalizedBars.last().monthLabel
            "نمودار ستونی هزینهٔ ماهانه برای ${count.toString().withPersianDigits()} ماه " +
                "از $firstMonth تا $lastMonth، بیشترین هزینهٔ ماهانه ${Money.formatTomanTotal(maxTotalRials)} تومان"
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ChartLegendSwatch(color = fuelColor, label = "سوخت", isDashed = false)
            ChartLegendSwatch(color = otherColor, label = "سایر هزینه‌ها", isDashed = false)
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
                .semantics { contentDescription = summary },
        ) {
            val yTickGapPx = 8.dp.toPx()
            val maxYTickWidth = maxOf(
                yTopLayout.size.width.toFloat(),
                yMidLayout.size.width.toFloat(),
                yBotLayout.size.width.toFloat(),
            )
            val yAxisWidth = minOf(maxYTickWidth + yTickGapPx, size.width * 0.42f)
            val xLabelHeight = maxOf(
                xFirstLayout.size.height.toFloat(),
                xLastLayout?.size?.height?.toFloat() ?: 0f,
            )
            val topPad = (yTopLayout.size.height * 0.5f).coerceAtLeast(6.dp.toPx())
            val bottomPad = xLabelHeight + 10.dp.toPx()
            val edgePad = 4.dp.toPx()

            val plotLeft = if (isRtl) edgePad else yAxisWidth
            val plotRight = if (isRtl) size.width - yAxisWidth else size.width - edgePad
            val plotTop = topPad
            val plotBottom = size.height - bottomPad
            val plotWidth = plotRight - plotLeft
            val plotHeight = plotBottom - plotTop
            if (plotWidth <= 4f || plotHeight <= 4f) return@Canvas

            drawHorizontalGridAndYAxis(
                plotLeft = plotLeft,
                plotRight = plotRight,
                plotTop = plotTop,
                plotBottom = plotBottom,
                canvasWidth = size.width,
                isRtl = isRtl,
                yTickGapPx = yTickGapPx,
                gridColor = gridColor,
                labelColor = labelColor,
                yTopLayout = yTopLayout,
                yMidLayout = yMidLayout,
                yBotLayout = yBotLayout,
            )

            val slotWidth = plotWidth / count.toFloat()
            val barWidth = (slotWidth * 0.58f).coerceIn(2.dp.toPx(), 40.dp.toPx())
            val radiusPx = 4.dp.toPx()
            val minRoundHeight = 6.dp.toPx()

            for (i in 0 until count) {
                val bar = normalizedBars[i]
                val slotCenterX = plotLeft + (i + 0.5f) * slotWidth
                val barLeft = (slotCenterX - barWidth * 0.5f).coerceIn(plotLeft, (plotRight - barWidth).coerceAtLeast(plotLeft))
                val fuelHeight = bar.fuelFraction * plotHeight
                val otherHeight = bar.otherFraction * plotHeight

                if (fuelHeight > 0.5f) {
                    val fuelTop = (plotBottom - fuelHeight).coerceIn(plotTop, plotBottom)
                    val corner = if (otherHeight <= 0.5f && fuelHeight >= minRoundHeight) radiusPx else 0f
                    drawRoundRect(
                        color = fuelColor,
                        topLeft = Offset(barLeft, fuelTop),
                        size = Size(barWidth, plotBottom - fuelTop),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                }
                if (otherHeight > 0.5f) {
                    val otherBottom = (plotBottom - fuelHeight).coerceIn(plotTop, plotBottom)
                    val otherTop = (otherBottom - otherHeight).coerceIn(plotTop, otherBottom)
                    val corner = if (otherHeight >= minRoundHeight) radiusPx else 0f
                    drawRoundRect(
                        color = otherColor,
                        topLeft = Offset(barLeft, otherTop),
                        size = Size(barWidth, (otherBottom - otherTop).coerceAtLeast(0f)),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                }
            }

            drawXAxisLabels(
                count = count,
                plotLeft = plotLeft,
                plotRight = plotRight,
                plotBottom = plotBottom,
                canvasWidth = size.width,
                canvasHeight = size.height,
                labelColor = labelColor,
                xFirstLayout = xFirstLayout,
                xMidLayout = xMidLayout,
                xLastLayout = xLastLayout,
                gapPx = 8.dp.toPx(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FuelPriceTrendChart(
    points: List<FuelPricePoint>,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val lineColor = semanticColors.information
    val gridColor = semanticColors.rule
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dotCenterColor = MaterialTheme.colorScheme.surface
    val labelStyle = MaterialTheme.typography.labelSmall
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val textMeasurer = rememberTextMeasurer()

    val validPoints = remember(points) {
        points.filter { it.unitPriceRialsPerLiter > 0L && it.unitPriceTomanPerLiter.isFinite() }
    }
    val normalized = remember(validPoints) {
        normalizeLineSeries(
            values = validPoints.map { it.unitPriceTomanPerLiter },
            average = null,
            clampMinToZero = true,
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (normalized.normalizedY.isEmpty()) {
            ChartEmptyStateCard(
                message = "قیمتی در این بازه ثبت نشده است.",
                accessibilitySummary = "نمودار روند قیمت سوخت: قیمتی در این بازه ثبت نشده است.",
            )
            return@Column
        }

        val yTopLayout = remember(normalized.maxValue, labelStyle, textMeasurer) {
            textMeasurer.measure(formatCompactTomanPerLiter(normalized.maxValue), style = labelStyle, maxLines = 1, softWrap = false)
        }
        val yMidLayout = remember(normalized.minValue, normalized.maxValue, labelStyle, textMeasurer) {
            val mid = (normalized.minValue + normalized.maxValue) * 0.5
            textMeasurer.measure(formatCompactTomanPerLiter(mid), style = labelStyle, maxLines = 1, softWrap = false)
        }
        val yBotLayout = remember(normalized.minValue, labelStyle, textMeasurer) {
            textMeasurer.measure(formatCompactTomanPerLiter(normalized.minValue), style = labelStyle, maxLines = 1, softWrap = false)
        }

        val count = normalized.normalizedY.size
        val firstPoint = validPoints[normalized.validIndices[0]]
        val lastPoint = validPoints[normalized.validIndices[count - 1]]
        val firstLabel = firstPoint.jalaliLabel
        val midLabel = if (count >= 3) validPoints[normalized.validIndices[count / 2]].jalaliLabel else null
        val lastLabel = if (count >= 2) lastPoint.jalaliLabel else null

        val xFirstLayout = remember(firstLabel, labelStyle, textMeasurer) {
            textMeasurer.measure(firstLabel, style = labelStyle, maxLines = 1, softWrap = false)
        }
        val xMidLayout = remember(midLabel, labelStyle, textMeasurer) {
            midLabel?.let { textMeasurer.measure(it, style = labelStyle, maxLines = 1, softWrap = false) }
        }
        val xLastLayout = remember(lastLabel, labelStyle, textMeasurer) {
            lastLabel?.let { textMeasurer.measure(it, style = labelStyle, maxLines = 1, softWrap = false) }
        }

        val linePath = remember { Path() }
        val areaPath = remember { Path() }
        val lineStroke = remember(density) {
            Stroke(
                width = with(density) { 2.25.dp.toPx() },
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
        }
        val dashEffect = remember(density) {
            val on = with(density) { 6.dp.toPx() }
            val off = with(density) { 4.dp.toPx() }
            PathEffect.dashPathEffect(floatArrayOf(on, off), 0f)
        }
        val areaBrush = remember(lineColor) {
            Brush.verticalGradient(
                colors = listOf(
                    lineColor.copy(alpha = 0.18f),
                    lineColor.copy(alpha = 0.02f),
                ),
            )
        }

        val latestFormatted = remember(lastPoint) {
            Money.formatTomanInput(lastPoint.unitPriceRialsPerLiter)
        }
        val summary = remember(count, firstPoint, lastPoint, latestFormatted) {
            "نمودار روند قیمت هر لیتر سوخت با ${count.toString().withPersianDigits()} رکورد " +
                "از ${firstPoint.jalaliLabel} تا ${lastPoint.jalaliLabel}، آخرین قیمت $latestFormatted تومان"
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ChartLegendSwatch(color = lineColor, label = "قیمت هر لیتر (تومان)", isDashed = false)
            Text(
                text = "آخرین: \u2066$latestFormatted\u2069 تومان",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .semantics { contentDescription = summary },
        ) {
            drawLineChartGeometry(
                normalized = normalized,
                isRtl = isRtl,
                yTopLayout = yTopLayout,
                yMidLayout = yMidLayout,
                yBotLayout = yBotLayout,
                xFirstLayout = xFirstLayout,
                xMidLayout = xMidLayout,
                xLastLayout = xLastLayout,
                lineColor = lineColor,
                avgColor = lineColor,
                gridColor = gridColor,
                labelColor = labelColor,
                dotCenterColor = dotCenterColor,
                linePath = linePath,
                areaPath = areaPath,
                lineStroke = lineStroke,
                dashEffect = dashEffect,
                areaBrush = areaBrush,
            )
        }
    }
}

private fun DrawScope.drawLineChartGeometry(
    normalized: NormalizedLineSeries,
    isRtl: Boolean,
    yTopLayout: TextLayoutResult,
    yMidLayout: TextLayoutResult,
    yBotLayout: TextLayoutResult,
    xFirstLayout: TextLayoutResult,
    xMidLayout: TextLayoutResult?,
    xLastLayout: TextLayoutResult?,
    lineColor: Color,
    avgColor: Color,
    gridColor: Color,
    labelColor: Color,
    dotCenterColor: Color,
    linePath: Path,
    areaPath: Path,
    lineStroke: Stroke,
    dashEffect: PathEffect,
    areaBrush: Brush,
) {
    val count = normalized.normalizedY.size
    if (count == 0) return

    val yTickGapPx = 8.dp.toPx()
    val maxYTickWidth = maxOf(
        yTopLayout.size.width.toFloat(),
        yMidLayout.size.width.toFloat(),
        yBotLayout.size.width.toFloat(),
    )
    val yAxisWidth = minOf(maxYTickWidth + yTickGapPx, size.width * 0.42f)
    val xLabelHeight = maxOf(
        xFirstLayout.size.height.toFloat(),
        xLastLayout?.size?.height?.toFloat() ?: 0f,
    )
    val topPad = (yTopLayout.size.height * 0.5f).coerceAtLeast(8.dp.toPx())
    val bottomPad = xLabelHeight + 10.dp.toPx()
    val edgePad = 6.dp.toPx()

    val plotLeft = if (isRtl) edgePad else yAxisWidth
    val plotRight = if (isRtl) size.width - yAxisWidth else size.width - edgePad
    val plotTop = topPad
    val plotBottom = size.height - bottomPad
    val plotWidth = plotRight - plotLeft
    val plotHeight = plotBottom - plotTop
    if (plotWidth <= 4f || plotHeight <= 4f) return

    drawHorizontalGridAndYAxis(
        plotLeft = plotLeft,
        plotRight = plotRight,
        plotTop = plotTop,
        plotBottom = plotBottom,
        canvasWidth = size.width,
        isRtl = isRtl,
        yTickGapPx = yTickGapPx,
        gridColor = gridColor,
        labelColor = labelColor,
        yTopLayout = yTopLayout,
        yMidLayout = yMidLayout,
        yBotLayout = yBotLayout,
    )

    val normAvg = normalized.normalizedAverage
    if (normAvg != null) {
        val avgY = plotBottom - normAvg * plotHeight
        drawLine(
            color = avgColor,
            start = Offset(plotLeft, avgY),
            end = Offset(plotRight, avgY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = dashEffect,
        )
    }

    if (count == 1) {
        val cx = plotLeft + plotWidth * 0.5f
        val cy = plotBottom - normalized.normalizedY[0] * plotHeight
        drawCircle(color = lineColor.copy(alpha = 0.2f), radius = 7.dp.toPx(), center = Offset(cx, cy))
        drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(cx, cy))
        drawCircle(color = dotCenterColor, radius = 1.75.dp.toPx(), center = Offset(cx, cy))
    } else {
        linePath.reset()
        areaPath.reset()
        val stepX = plotWidth / (count - 1).toFloat()
        var lastX = plotLeft
        for (i in 0 until count) {
            val x = plotLeft + i * stepX
            val y = plotBottom - normalized.normalizedY[i] * plotHeight
            if (i == 0) {
                linePath.moveTo(x, y)
                areaPath.moveTo(x, plotBottom)
                areaPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                areaPath.lineTo(x, y)
            }
            lastX = x
        }
        areaPath.lineTo(lastX, plotBottom)
        areaPath.close()

        drawPath(path = areaPath, brush = areaBrush)
        drawPath(path = linePath, color = lineColor, style = lineStroke)

        val dense = count > 32
        val outerRadius = if (dense) 2.dp.toPx() else 3.5.dp.toPx()
        val innerRadius = 1.5.dp.toPx()
        for (i in 0 until count) {
            if (dense && i != 0 && i != count - 1 && i % 4 != 0) continue
            val x = plotLeft + i * stepX
            val y = plotBottom - normalized.normalizedY[i] * plotHeight
            drawCircle(color = lineColor, radius = outerRadius, center = Offset(x, y))
            if (!dense) {
                drawCircle(color = dotCenterColor, radius = innerRadius, center = Offset(x, y))
            }
        }
    }

    drawXAxisLabels(
        count = count,
        plotLeft = plotLeft,
        plotRight = plotRight,
        plotBottom = plotBottom,
        canvasWidth = size.width,
        canvasHeight = size.height,
        labelColor = labelColor,
        xFirstLayout = xFirstLayout,
        xMidLayout = xMidLayout,
        xLastLayout = xLastLayout,
        gapPx = 8.dp.toPx(),
    )
}

private fun DrawScope.drawHorizontalGridAndYAxis(
    plotLeft: Float,
    plotRight: Float,
    plotTop: Float,
    plotBottom: Float,
    canvasWidth: Float,
    isRtl: Boolean,
    yTickGapPx: Float,
    gridColor: Color,
    labelColor: Color,
    yTopLayout: TextLayoutResult,
    yMidLayout: TextLayoutResult,
    yBotLayout: TextLayoutResult,
) {
    val midY = (plotTop + plotBottom) * 0.5f
    val strokeW = 1.dp.toPx()
    drawLine(color = gridColor, start = Offset(plotLeft, plotTop), end = Offset(plotRight, plotTop), strokeWidth = strokeW)
    drawLine(color = gridColor, start = Offset(plotLeft, midY), end = Offset(plotRight, midY), strokeWidth = strokeW)
    drawLine(color = gridColor, start = Offset(plotLeft, plotBottom), end = Offset(plotRight, plotBottom), strokeWidth = strokeW)

    fun drawTick(layout: TextLayoutResult, centerY: Float) {
        val w = layout.size.width.toFloat()
        val h = layout.size.height.toFloat()
        val rawX = if (isRtl) {
            (canvasWidth - w).coerceAtLeast(plotRight + yTickGapPx * 0.5f)
        } else {
            (plotLeft - yTickGapPx - w).coerceAtLeast(0f)
        }
        val clampedX = rawX.coerceIn(0f, (canvasWidth - w).coerceAtLeast(0f))
        val clampedY = (centerY - h * 0.5f).coerceIn(0f, (size.height - h).coerceAtLeast(0f))
        drawText(textLayoutResult = layout, color = labelColor, topLeft = Offset(clampedX, clampedY))
    }

    drawTick(yTopLayout, plotTop)
    drawTick(yMidLayout, midY)
    drawTick(yBotLayout, plotBottom)
}

private fun DrawScope.drawXAxisLabels(
    count: Int,
    plotLeft: Float,
    plotRight: Float,
    plotBottom: Float,
    canvasWidth: Float,
    canvasHeight: Float,
    labelColor: Color,
    xFirstLayout: TextLayoutResult,
    xMidLayout: TextLayoutResult?,
    xLastLayout: TextLayoutResult?,
    gapPx: Float,
) {
    val plotWidth = plotRight - plotLeft
    val maxXTop = (canvasHeight - xFirstLayout.size.height.toFloat()).coerceAtLeast(0f)
    val labelY = (plotBottom + 6.dp.toPx()).coerceIn(0f, maxXTop)

    if (count == 1 || xLastLayout == null) {
        val w = xFirstLayout.size.width.toFloat()
        val x = (plotLeft + (plotWidth - w) * 0.5f).coerceIn(0f, (canvasWidth - w).coerceAtLeast(0f))
        drawText(textLayoutResult = xFirstLayout, color = labelColor, topLeft = Offset(x, labelY))
        return
    }

    val firstW = xFirstLayout.size.width.toFloat()
    val firstX = plotLeft.coerceIn(0f, (canvasWidth - firstW).coerceAtLeast(0f))
    val lastW = xLastLayout.size.width.toFloat()
    val lastX = (plotRight - lastW).coerceIn(0f, (canvasWidth - lastW).coerceAtLeast(0f))

    drawText(textLayoutResult = xFirstLayout, color = labelColor, topLeft = Offset(firstX, labelY))
    val firstRight = firstX + firstW
    if (lastX >= firstRight + gapPx) {
        drawText(textLayoutResult = xLastLayout, color = labelColor, topLeft = Offset(lastX, labelY))
    }

    if (xMidLayout != null && count >= 3) {
        val midW = xMidLayout.size.width.toFloat()
        val midX = (plotLeft + (plotWidth - midW) * 0.5f).coerceIn(0f, (canvasWidth - midW).coerceAtLeast(0f))
        if (midX >= firstRight + gapPx && midX + midW <= lastX - gapPx) {
            drawText(textLayoutResult = xMidLayout, color = labelColor, topLeft = Offset(midX, labelY))
        }
    }
}

@Composable
private fun ChartLegendSwatch(
    color: Color,
    label: String,
    isDashed: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isDashed) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.width(5.dp).height(2.dp).background(color))
                Box(Modifier.width(5.dp).height(2.dp).background(color))
            }
        } else {
            Box(Modifier.size(8.dp).background(color, CircleShape))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ChartEmptyStateCard(
    message: String,
    accessibilitySummary: String,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 160.dp)
            .semantics { contentDescription = accessibilitySummary },
        shape = VehicleLogShapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, semanticColors.rule),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp)
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
