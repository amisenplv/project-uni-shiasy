package org.unishiasy.vehiclelog.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAbsoluteAlignment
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.ConsumptionChartPoint
import org.unishiasy.vehiclelog.domain.FuelPricePoint
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.domain.MonthlyIncomeExpenseBar
import org.unishiasy.vehiclelog.domain.MonthlySpendingBar
import org.unishiasy.vehiclelog.domain.toLocaleGroupedDigits
import org.unishiasy.vehiclelog.domain.withLocaleDigits
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.theme.LocalAppLanguage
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

internal fun resolveLineChartIndex(
    touchX: Float,
    plotLeft: Float,
    plotRight: Float,
    count: Int,
): Int? {
    if (count <= 0 || plotRight <= plotLeft) return null
    if (count == 1) return 0
    val fraction = ((touchX - plotLeft) / (plotRight - plotLeft)).coerceIn(0f, 1f)
    return (fraction * (count - 1)).roundToInt().coerceIn(0, count - 1)
}

internal fun resolveBarChartIndex(
    touchX: Float,
    plotLeft: Float,
    plotRight: Float,
    count: Int,
): Int? {
    if (count <= 0 || plotRight <= plotLeft) return null
    val slotWidth = (plotRight - plotLeft) / count.toFloat()
    return ((touchX - plotLeft) / slotWidth).toInt().coerceIn(0, count - 1)
}

internal fun computePlotHorizontalBounds(
    canvasWidth: Float,
    maxYTickWidth: Float,
    yTickGapPx: Float,
    edgePadPx: Float,
    isRtl: Boolean,
): Pair<Float, Float> {
    val yAxisWidth = minOf(maxYTickWidth + yTickGapPx, canvasWidth * 0.42f)
    val plotLeft = if (isRtl) edgePadPx else yAxisWidth
    val plotRight = if (isRtl) canvasWidth - yAxisWidth else canvasWidth - edgePadPx
    return plotLeft to plotRight
}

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

internal fun formatChartDecimal(
    value: Double,
    decimals: Int = 1,
    language: AppLanguage = AppLanguage.PERSIAN,
): String {
    if (!value.isFinite()) return AppFormatters.formatDigits(0, language)
    return AppFormatters.formatDecimal(value, decimals, language)
}

internal fun formatCompactTomanFromRials(
    rials: BigInteger,
    language: AppLanguage = AppLanguage.PERSIAN,
): String {
    val absRials = rials.abs()
    if (absRials == BigInteger.ZERO) return AppFormatters.formatDigits(0, language)
    val toman = BigDecimal(absRials).divide(BigDecimal.TEN, MathContext.DECIMAL64)
    val sign = if (rials.signum() < 0) (if (language == AppLanguage.PERSIAN) "−" else "-") else ""
    val body = when {
        toman < BigDecimal.ONE -> if (language == AppLanguage.PERSIAN) "کمتر از ۱" else "< 1"
        toman < BigDecimal(1_000L) ->
            toman.setScale(0, RoundingMode.HALF_EVEN).toPlainString().withLocaleDigits(language)
        toman < BigDecimal(1_000_000L) -> {
            val v = formatScaledBigDecimal(toman, BigDecimal(1_000L), language)
            if (language == AppLanguage.PERSIAN) "$v هزار" else "${v}K"
        }
        toman < BigDecimal(1_000_000_000L) -> {
            val v = formatScaledBigDecimal(toman, BigDecimal(1_000_000L), language)
            if (language == AppLanguage.PERSIAN) "$v میلیون" else "${v}M"
        }
        toman < BigDecimal(1_000_000_000_000L) -> {
            val v = formatScaledBigDecimal(toman, BigDecimal(1_000_000_000L), language)
            if (language == AppLanguage.PERSIAN) "$v میلیارد" else "${v}B"
        }
        toman < BigDecimal("1000000000000000") -> {
            val v = formatScaledBigDecimal(toman, BigDecimal("1000000000000"), language)
            if (language == AppLanguage.PERSIAN) "$v هزار میلیارد" else "${v}T"
        }
        else -> {
            val integerStr = toman.toBigInteger().toString()
            val exp = integerStr.length - 1
            val lead = integerStr.first()
            val second = integerStr.getOrNull(1)?.takeIf { it != '0' }
            val decSep = if (language == AppLanguage.PERSIAN) "٫" else "."
            val mantissa = if (second != null) "$lead$decSep$second" else "$lead"
            if (language == AppLanguage.PERSIAN) {
                "${mantissa}×۱۰^$exp".withLocaleDigits(language)
            } else {
                "${mantissa}e$exp"
            }
        }
    }
    return "$sign$body"
}

private fun formatScaledBigDecimal(
    value: BigDecimal,
    divisor: BigDecimal,
    language: AppLanguage = AppLanguage.PERSIAN,
): String {
    val scaled = value.divide(divisor, 1, RoundingMode.HALF_EVEN)
    val stripped = scaled.stripTrailingZeros()
    val decSep = if (language == AppLanguage.PERSIAN) "٫" else "."
    val text = if (stripped.scale() <= 0) {
        stripped.toBigInteger().toString()
    } else {
        scaled.toPlainString().replace(".", decSep)
    }
    return text.withLocaleDigits(language)
}

internal fun formatCompactTomanPerLiter(
    toman: Double,
    language: AppLanguage = AppLanguage.PERSIAN,
): String {
    if (!toman.isFinite() || toman <= 0.0) return AppFormatters.formatDigits(0, language)
    val rounded = toman.roundToLong()
    val groupSep = if (language == AppLanguage.PERSIAN) "٬" else ","
    val grouped = rounded.toString().reversed().chunked(3).joinToString(groupSep).reversed()
    return grouped.withLocaleDigits(language)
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

    val language = LocalAppLanguage.current
    val summaryDescription = remember(normalized, points, average, language) {
        val count = normalized.normalizedY.size
        if (count == 0) {
            if (language == AppLanguage.PERSIAN) {
                "نمودار روند مصرف سوخت: داده‌ای برای نمایش وجود ندارد."
            } else {
                "Fuel economy trend chart: no data to display."
            }
        } else {
            val latestRaw = points[normalized.validIndices[count - 1]]
            val countStr = AppFormatters.formatDigits(count, language)
            val latestStr = formatChartDecimal(latestRaw, language = language)
            val safeAvg = average?.takeIf { it.isFinite() && it >= 0.0 }
            if (language == AppLanguage.PERSIAN) {
                val base = "نمودار روند مصرف سوخت با $countStr نقطه، آخرین مقدار $latestStr لیتر در صد کیلومتر"
                if (safeAvg != null) {
                    "$base، میانگین ${formatChartDecimal(safeAvg, language = language)} لیتر در صد کیلومتر"
                } else {
                    base
                }
            } else {
                val base = "Fuel economy trend with $countStr points, latest $latestStr L/100 km"
                if (safeAvg != null) {
                    "$base, average ${formatChartDecimal(safeAvg, language = language)} L/100 km"
                } else {
                    base
                }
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

    val language = LocalAppLanguage.current
    Column(modifier = modifier.fillMaxWidth()) {
        if (normalized.normalizedY.isEmpty()) {
            ChartEmptyStateCard(
                message = if (language == AppLanguage.PERSIAN) {
                    "دادهٔ کافی برای نمایش روند مصرف سوخت وجود ندارد."
                } else {
                    "Not enough data to display fuel economy trend."
                },
                accessibilitySummary = if (language == AppLanguage.PERSIAN) {
                    "نمودار روند مصرف سوخت: دادهٔ کافی برای نمایش وجود ندارد."
                } else {
                    "Fuel economy trend chart: not enough data to display."
                },
            )
            return@Column
        }

        val yTopLayout = remember(normalized.maxValue, labelStyle, textMeasurer, language) {
            textMeasurer.measure(formatChartDecimal(normalized.maxValue, language = language), style = labelStyle, maxLines = 1, softWrap = false)
        }
        val yMidLayout = remember(normalized.minValue, normalized.maxValue, labelStyle, textMeasurer, language) {
            val mid = (normalized.minValue + normalized.maxValue) * 0.5
            textMeasurer.measure(formatChartDecimal(mid, language = language), style = labelStyle, maxLines = 1, softWrap = false)
        }
        val yBotLayout = remember(normalized.minValue, labelStyle, textMeasurer, language) {
            textMeasurer.measure(formatChartDecimal(normalized.minValue, language = language), style = labelStyle, maxLines = 1, softWrap = false)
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

        val summary = remember(normalized, points, safeAverage, language) {
            val firstIdx = normalized.validIndices[0]
            val lastIdx = normalized.validIndices[count - 1]
            var minCons = points[firstIdx].consumptionL100Km
            var maxCons = minCons
            for (i in 1 until count) {
                val c = points[normalized.validIndices[i]].consumptionL100Km
                if (c < minCons) minCons = c
                if (c > maxCons) maxCons = c
            }
            val countStr = AppFormatters.formatDigits(count, language)
            val minStr = formatChartDecimal(minCons, language = language)
            val maxStr = formatChartDecimal(maxCons, language = language)
            if (language == AppLanguage.PERSIAN) {
                val base = "نمودار روند مصرف سوخت با $countStr بازه " +
                    "از ${points[firstIdx].jalaliLabel} تا ${points[lastIdx].jalaliLabel}، " +
                    "کمینه $minStr و بیشینه $maxStr لیتر در صد کیلومتر"
                if (safeAverage != null) {
                    "$base، میانگین ${formatChartDecimal(safeAverage, language = language)} لیتر"
                } else {
                    base
                }
            } else {
                val base = "Fuel economy trend with $countStr intervals " +
                    "from ${points[firstIdx].jalaliLabel} to ${points[lastIdx].jalaliLabel}, " +
                    "min $minStr and max $maxStr L/100 km"
                if (safeAverage != null) {
                    "$base, average ${formatChartDecimal(safeAverage, language = language)} L"
                } else {
                    base
                }
            }
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ChartLegendSwatch(
                color = lineColor,
                label = if (language == AppLanguage.PERSIAN) "مصرف (لیتر/۱۰۰ کیلومتر)" else "Economy (L/100 km)",
                isDashed = false,
            )
            if (safeAverage != null) {
                val avgStr = formatChartDecimal(safeAverage, language = language)
                ChartLegendSwatch(
                    color = avgColor,
                    label = if (language == AppLanguage.PERSIAN) "میانگین: $avgStr لیتر" else "Average: $avgStr L",
                    isDashed = true,
                )
            }
        }

        val animationsEnabled = rememberAnimationsEnabled()
        val haptics = rememberFarmoonHaptics()
        val revealProgress = remember(points) { Animatable(if (animationsEnabled) 0f else 1f) }
        LaunchedEffect(points, animationsEnabled) {
            if (animationsEnabled) {
                revealProgress.snapTo(0f)
                revealProgress.animateTo(1f, tween(durationMillis = 340, easing = FarmoonEaseOut))
            } else {
                revealProgress.snapTo(1f)
            }
        }
        var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
        var containerWidthPx by remember { mutableIntStateOf(0) }
        val maxYTickWidth = maxOf(
            yTopLayout.size.width.toFloat(),
            yMidLayout.size.width.toFloat(),
            yBotLayout.size.width.toFloat(),
        )
        val yTickGapPx = with(density) { 8.dp.toPx() }
        val edgePadPx = with(density) { 6.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { containerWidthPx = it.width },
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(188.dp)
                    .pointerInput(count, isRtl, maxYTickWidth, containerWidthPx) {
                        detectTapGestures { offset ->
                            val (plotLeft, plotRight) = computePlotHorizontalBounds(
                                canvasWidth = size.width.toFloat(),
                                maxYTickWidth = maxYTickWidth,
                                yTickGapPx = yTickGapPx,
                                edgePadPx = edgePadPx,
                                isRtl = isRtl,
                            )
                            val hit = resolveLineChartIndex(offset.x, plotLeft, plotRight, count)
                            selectedIndex = if (selectedIndex == hit) null else hit
                            if (selectedIndex != null) haptics.tick()
                        }
                    }
                    .pointerInput(count, isRtl, maxYTickWidth, containerWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val (plotLeft, plotRight) = computePlotHorizontalBounds(
                                    canvasWidth = size.width.toFloat(),
                                    maxYTickWidth = maxYTickWidth,
                                    yTickGapPx = yTickGapPx,
                                    edgePadPx = edgePadPx,
                                    isRtl = isRtl,
                                )
                                val hit = resolveLineChartIndex(offset.x, plotLeft, plotRight, count)
                                if (hit != null && hit != selectedIndex) {
                                    selectedIndex = hit
                                    haptics.tick()
                                }
                            },
                            onHorizontalDrag = { change, _ ->
                                val (plotLeft, plotRight) = computePlotHorizontalBounds(
                                    canvasWidth = size.width.toFloat(),
                                    maxYTickWidth = maxYTickWidth,
                                    yTickGapPx = yTickGapPx,
                                    edgePadPx = edgePadPx,
                                    isRtl = isRtl,
                                )
                                val hit = resolveLineChartIndex(change.position.x, plotLeft, plotRight, count)
                                if (hit != null && hit != selectedIndex) {
                                    selectedIndex = hit
                                    haptics.tick()
                                }
                            },
                        )
                    }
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
                    revealProgress = revealProgress.value,
                    selectedIndex = selectedIndex,
                )
            }

            selectedIndex?.takeIf { it in 0 until count }?.let { idx ->
                val point = points[normalized.validIndices[idx]]
                val (plotLeft, plotRight) = computePlotHorizontalBounds(
                    canvasWidth = containerWidthPx.toFloat(),
                    maxYTickWidth = maxYTickWidth,
                    yTickGapPx = yTickGapPx,
                    edgePadPx = edgePadPx,
                    isRtl = isRtl,
                )
                val anchorX = if (count == 1) {
                    (plotLeft + plotRight) * 0.5f
                } else {
                    plotLeft + idx * (plotRight - plotLeft) / (count - 1).toFloat()
                }
                val consStr = formatChartDecimal(point.consumptionL100Km, language = language)
                val distStr = point.distanceKm.toLocaleGroupedDigits(language)
                val detailLine = if (language == AppLanguage.PERSIAN) {
                    "$consStr لیتر/۱۰۰ کیلومتر · $distStr کیلومتر"
                } else {
                    "$consStr L/100 km · $distStr km"
                }
                ChartTooltipBubble(
                    title = point.jalaliLabel,
                    detail = detailLine,
                    anchorXPx = anchorX,
                    containerWidthPx = containerWidthPx,
                    testTag = "consumptionChartTooltip",
                    onDismiss = { selectedIndex = null },
                    modifier = Modifier.align(BiasAbsoluteAlignment(-1f, -1f)),
                )
            }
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

        val (rawMaxTotalRials, normalizedBars) = remember(bars) {
            normalizeStackedBars(bars)
        }
        val maxTotalRials = remember(rawMaxTotalRials) { niceChartCeilingRials(rawMaxTotalRials) }

    val language = LocalAppLanguage.current
    Column(modifier = modifier.fillMaxWidth()) {
        if (normalizedBars.isEmpty() || maxTotalRials <= BigInteger.ZERO) {
            ChartEmptyStateCard(
                message = if (language == AppLanguage.PERSIAN) {
                    "هزینه‌ای در این بازه ثبت نشده است."
                } else {
                    "No expenses recorded in this period."
                },
                accessibilitySummary = if (language == AppLanguage.PERSIAN) {
                    "نمودار ستونی هزینهٔ ماهانه: هزینه‌ای در این بازه ثبت نشده است."
                } else {
                    "Monthly spending bar chart: no expenses recorded in this period."
                },
            )
            return@Column
        }

        val midRials = remember(maxTotalRials) { maxTotalRials.divide(BigInteger.valueOf(2L)) }
        val yTopLayout = remember(maxTotalRials, labelStyle, textMeasurer, language) {
            textMeasurer.measure(formatCompactTomanFromRials(maxTotalRials, language), style = labelStyle, maxLines = 1, softWrap = false)
        }
        val yMidLayout = remember(midRials, labelStyle, textMeasurer, language) {
            textMeasurer.measure(formatCompactTomanFromRials(midRials, language), style = labelStyle, maxLines = 1, softWrap = false)
        }
        val yBotLayout = remember(labelStyle, textMeasurer, language) {
            textMeasurer.measure(AppFormatters.formatDigits(0, language), style = labelStyle, maxLines = 1, softWrap = false)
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

        val summary = remember(normalizedBars, maxTotalRials, language) {
            val firstMonth = normalizedBars.first().monthLabel
            val lastMonth = normalizedBars.last().monthLabel
            val countStr = AppFormatters.formatDigits(count, language)
            val maxStr = Money.formatTomanTotal(maxTotalRials, language)
            if (language == AppLanguage.PERSIAN) {
                "نمودار ستونی هزینهٔ ماهانه برای $countStr ماه از $firstMonth تا $lastMonth، بیشترین هزینهٔ ماهانه $maxStr تومان"
            } else {
                "Monthly spending bar chart for $countStr months from $firstMonth to $lastMonth, highest monthly spend $maxStr Toman"
            }
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ChartLegendSwatch(
                color = fuelColor,
                label = if (language == AppLanguage.PERSIAN) "سوخت" else "Fuel",
                isDashed = false,
            )
            ChartLegendSwatch(
                color = otherColor,
                label = if (language == AppLanguage.PERSIAN) "سایر هزینه‌ها" else "Other expenses",
                isDashed = false,
            )
        }

        val animationsEnabled = rememberAnimationsEnabled()
        val haptics = rememberFarmoonHaptics()
        val density = LocalDensity.current
        val revealProgress = remember(bars) { Animatable(if (animationsEnabled) 0f else 1f) }
        LaunchedEffect(bars, animationsEnabled) {
            if (animationsEnabled) {
                revealProgress.snapTo(0f)
                revealProgress.animateTo(1f, tween(durationMillis = 340, easing = FarmoonEaseOut))
            } else {
                revealProgress.snapTo(1f)
            }
        }
        var selectedIndex by remember(bars) { mutableStateOf<Int?>(null) }
        var containerWidthPx by remember { mutableIntStateOf(0) }
        val maxYTickWidth = maxOf(
            yTopLayout.size.width.toFloat(),
            yMidLayout.size.width.toFloat(),
            yBotLayout.size.width.toFloat(),
        )
        val yTickGapPx = with(density) { 8.dp.toPx() }
        val edgePadPx = with(density) { 4.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { containerWidthPx = it.width },
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
                    .pointerInput(count, isRtl, maxYTickWidth, containerWidthPx) {
                        detectTapGestures { offset ->
                            val (plotLeft, plotRight) = computePlotHorizontalBounds(
                                canvasWidth = size.width.toFloat(),
                                maxYTickWidth = maxYTickWidth,
                                yTickGapPx = yTickGapPx,
                                edgePadPx = edgePadPx,
                                isRtl = isRtl,
                            )
                            val hit = resolveBarChartIndex(offset.x, plotLeft, plotRight, count)
                            selectedIndex = if (selectedIndex == hit) null else hit
                            if (selectedIndex != null) haptics.tick()
                        }
                    }
                    .pointerInput(count, isRtl, maxYTickWidth, containerWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val (plotLeft, plotRight) = computePlotHorizontalBounds(
                                    canvasWidth = size.width.toFloat(),
                                    maxYTickWidth = maxYTickWidth,
                                    yTickGapPx = yTickGapPx,
                                    edgePadPx = edgePadPx,
                                    isRtl = isRtl,
                                )
                                val hit = resolveBarChartIndex(offset.x, plotLeft, plotRight, count)
                                if (hit != null && hit != selectedIndex) {
                                    selectedIndex = hit
                                    haptics.tick()
                                }
                            },
                            onHorizontalDrag = { change, _ ->
                                val (plotLeft, plotRight) = computePlotHorizontalBounds(
                                    canvasWidth = size.width.toFloat(),
                                    maxYTickWidth = maxYTickWidth,
                                    yTickGapPx = yTickGapPx,
                                    edgePadPx = edgePadPx,
                                    isRtl = isRtl,
                                )
                                val hit = resolveBarChartIndex(change.position.x, plotLeft, plotRight, count)
                                if (hit != null && hit != selectedIndex) {
                                    selectedIndex = hit
                                    haptics.tick()
                                }
                            },
                        )
                    }
                    .semantics { contentDescription = summary },
            ) {
                val (plotLeft, plotRight) = computePlotHorizontalBounds(
                    canvasWidth = size.width,
                    maxYTickWidth = maxYTickWidth,
                    yTickGapPx = yTickGapPx,
                    edgePadPx = edgePadPx,
                    isRtl = isRtl,
                )
                val xLabelHeight = maxOf(
                    xFirstLayout.size.height.toFloat(),
                    xLastLayout?.size?.height?.toFloat() ?: 0f,
                )
                val topPad = (yTopLayout.size.height * 0.5f).coerceAtLeast(6.dp.toPx())
                val bottomPad = xLabelHeight + 10.dp.toPx()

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
                val progress = revealProgress.value.coerceIn(0f, 1f)

                for (i in 0 until count) {
                    val bar = normalizedBars[i]
                    val slotCenterX = plotLeft + (i + 0.5f) * slotWidth
                    val barLeft = (slotCenterX - barWidth * 0.5f).coerceIn(plotLeft, (plotRight - barWidth).coerceAtLeast(plotLeft))
                    val fuelHeight = bar.fuelFraction * plotHeight * progress
                    val otherHeight = bar.otherFraction * plotHeight * progress
                    val alphaMultiplier = if (selectedIndex != null && selectedIndex != i) 0.45f else 1f

                    if (selectedIndex == i) {
                        drawLine(
                            color = gridColor,
                            start = Offset(slotCenterX, plotTop),
                            end = Offset(slotCenterX, plotBottom),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }

                    if (fuelHeight > 0.5f) {
                        val fuelTop = (plotBottom - fuelHeight).coerceIn(plotTop, plotBottom)
                        val corner = if (otherHeight <= 0.5f && fuelHeight >= minRoundHeight) radiusPx else 0f
                        drawRoundRect(
                            color = fuelColor.copy(alpha = alphaMultiplier),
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
                            color = otherColor.copy(alpha = alphaMultiplier),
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

            selectedIndex?.takeIf { it in 0 until count }?.let { idx ->
                val rawBar = bars[idx]
                val (plotLeft, plotRight) = computePlotHorizontalBounds(
                    canvasWidth = containerWidthPx.toFloat(),
                    maxYTickWidth = maxYTickWidth,
                    yTickGapPx = yTickGapPx,
                    edgePadPx = edgePadPx,
                    isRtl = isRtl,
                )
                val slotWidth = (plotRight - plotLeft) / count.toFloat()
                val anchorX = plotLeft + (idx + 0.5f) * slotWidth
                val fuelFormatted = Money.formatTomanTotal(rawBar.fuelRials.coerceAtLeast(BigInteger.ZERO), language)
                val otherFormatted = Money.formatTomanTotal(rawBar.otherRials.coerceAtLeast(BigInteger.ZERO), language)
                val detailLine = if (language == AppLanguage.PERSIAN) {
                    "سوخت: $fuelFormatted تومان\nسایر: $otherFormatted تومان"
                } else {
                    "Fuel: $fuelFormatted Toman\nOther: $otherFormatted Toman"
                }
                ChartTooltipBubble(
                    title = rawBar.monthLabel,
                    detail = detailLine,
                    anchorXPx = anchorX,
                    containerWidthPx = containerWidthPx,
                    testTag = "spendingChartTooltip",
                    onDismiss = { selectedIndex = null },
                    modifier = Modifier.align(BiasAbsoluteAlignment(-1f, -1f)),
                )
            }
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
        val raw = normalizeLineSeries(
            values = validPoints.map { it.unitPriceTomanPerLiter },
            average = null,
            clampMinToZero = true,
        )
        // Avoid visually exaggerating flat or near-flat fuel prices by starting Y-axis at 0.
        if (raw.normalizedY.isNotEmpty() && (raw.maxValue - raw.minValue) <= raw.maxValue * 0.08) {
            val niceMax = (raw.maxValue * 1.25).coerceAtLeast(1.0)
            val reNormalized = FloatArray(raw.validIndices.size) { pos ->
                (validPoints[raw.validIndices[pos]].unitPriceTomanPerLiter / niceMax).toFloat().coerceIn(0f, 1f)
            }
            NormalizedLineSeries(
                normalizedY = reNormalized,
                normalizedAverage = raw.normalizedAverage,
                minValue = 0.0,
                maxValue = niceMax,
                validIndices = raw.validIndices,
            )
        } else {
            raw
        }
    }

    val language = LocalAppLanguage.current
    Column(modifier = modifier.fillMaxWidth()) {
        if (normalized.normalizedY.isEmpty()) {
            ChartEmptyStateCard(
                message = if (language == AppLanguage.PERSIAN) {
                    "قیمتی در این بازه ثبت نشده است."
                } else {
                    "No fuel prices recorded in this period."
                },
                accessibilitySummary = if (language == AppLanguage.PERSIAN) {
                    "نمودار روند قیمت سوخت: قیمتی در این بازه ثبت نشده است."
                } else {
                    "Fuel price trend chart: no prices recorded in this period."
                },
            )
            return@Column
        }

        val yTopLayout = remember(normalized.maxValue, labelStyle, textMeasurer, language) {
            textMeasurer.measure(formatCompactTomanPerLiter(normalized.maxValue, language), style = labelStyle, maxLines = 1, softWrap = false)
        }
        val yMidLayout = remember(normalized.minValue, normalized.maxValue, labelStyle, textMeasurer, language) {
            val mid = (normalized.minValue + normalized.maxValue) * 0.5
            textMeasurer.measure(formatCompactTomanPerLiter(mid, language), style = labelStyle, maxLines = 1, softWrap = false)
        }
        val yBotLayout = remember(normalized.minValue, labelStyle, textMeasurer, language) {
            textMeasurer.measure(formatCompactTomanPerLiter(normalized.minValue, language), style = labelStyle, maxLines = 1, softWrap = false)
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

        val latestFormatted = remember(lastPoint, language) {
            Money.formatTomanInput(lastPoint.unitPriceRialsPerLiter, language)
        }
        val summary = remember(count, firstPoint, lastPoint, latestFormatted, language) {
            val countStr = AppFormatters.formatDigits(count, language)
            if (language == AppLanguage.PERSIAN) {
                "نمودار روند قیمت هر لیتر سوخت با $countStr رکورد " +
                    "از ${firstPoint.jalaliLabel} تا ${lastPoint.jalaliLabel}، آخرین قیمت $latestFormatted تومان"
            } else {
                "Fuel price per liter trend with $countStr entries " +
                    "from ${firstPoint.jalaliLabel} to ${lastPoint.jalaliLabel}, latest price $latestFormatted Toman"
            }
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ChartLegendSwatch(
                color = lineColor,
                label = if (language == AppLanguage.PERSIAN) "قیمت هر لیتر (تومان)" else "Price per liter (Toman)",
                isDashed = false,
            )
            Text(
                text = if (language == AppLanguage.PERSIAN) {
                    "آخرین: \u2066$latestFormatted\u2069 تومان"
                } else {
                    "Latest: $latestFormatted Toman"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val animationsEnabled = rememberAnimationsEnabled()
        val haptics = rememberFarmoonHaptics()
        val revealProgress = remember(validPoints) { Animatable(if (animationsEnabled) 0f else 1f) }
        LaunchedEffect(validPoints, animationsEnabled) {
            if (animationsEnabled) {
                revealProgress.snapTo(0f)
                revealProgress.animateTo(1f, tween(durationMillis = 340, easing = FarmoonEaseOut))
            } else {
                revealProgress.snapTo(1f)
            }
        }
        var selectedIndex by remember(validPoints) { mutableStateOf<Int?>(null) }
        var containerWidthPx by remember { mutableIntStateOf(0) }
        val maxYTickWidth = maxOf(
            yTopLayout.size.width.toFloat(),
            yMidLayout.size.width.toFloat(),
            yBotLayout.size.width.toFloat(),
        )
        val yTickGapPx = with(density) { 8.dp.toPx() }
        val edgePadPx = with(density) { 6.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { containerWidthPx = it.width },
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .pointerInput(count, isRtl, maxYTickWidth, containerWidthPx) {
                        detectTapGestures { offset ->
                            val (plotLeft, plotRight) = computePlotHorizontalBounds(
                                canvasWidth = size.width.toFloat(),
                                maxYTickWidth = maxYTickWidth,
                                yTickGapPx = yTickGapPx,
                                edgePadPx = edgePadPx,
                                isRtl = isRtl,
                            )
                            val hit = resolveLineChartIndex(offset.x, plotLeft, plotRight, count)
                            selectedIndex = if (selectedIndex == hit) null else hit
                            if (selectedIndex != null) haptics.tick()
                        }
                    }
                    .pointerInput(count, isRtl, maxYTickWidth, containerWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val (plotLeft, plotRight) = computePlotHorizontalBounds(
                                    canvasWidth = size.width.toFloat(),
                                    maxYTickWidth = maxYTickWidth,
                                    yTickGapPx = yTickGapPx,
                                    edgePadPx = edgePadPx,
                                    isRtl = isRtl,
                                )
                                val hit = resolveLineChartIndex(offset.x, plotLeft, plotRight, count)
                                if (hit != null && hit != selectedIndex) {
                                    selectedIndex = hit
                                    haptics.tick()
                                }
                            },
                            onHorizontalDrag = { change, _ ->
                                val (plotLeft, plotRight) = computePlotHorizontalBounds(
                                    canvasWidth = size.width.toFloat(),
                                    maxYTickWidth = maxYTickWidth,
                                    yTickGapPx = yTickGapPx,
                                    edgePadPx = edgePadPx,
                                    isRtl = isRtl,
                                )
                                val hit = resolveLineChartIndex(change.position.x, plotLeft, plotRight, count)
                                if (hit != null && hit != selectedIndex) {
                                    selectedIndex = hit
                                    haptics.tick()
                                }
                            },
                        )
                    }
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
                    revealProgress = revealProgress.value,
                    selectedIndex = selectedIndex,
                )
            }

            selectedIndex?.takeIf { it in 0 until count }?.let { idx ->
                val point = validPoints[normalized.validIndices[idx]]
                val (plotLeft, plotRight) = computePlotHorizontalBounds(
                    canvasWidth = containerWidthPx.toFloat(),
                    maxYTickWidth = maxYTickWidth,
                    yTickGapPx = yTickGapPx,
                    edgePadPx = edgePadPx,
                    isRtl = isRtl,
                )
                val anchorX = if (count == 1) {
                    (plotLeft + plotRight) * 0.5f
                } else {
                    plotLeft + idx * (plotRight - plotLeft) / (count - 1).toFloat()
                }
                val rateStr = Money.formatTomanInput(point.unitPriceRialsPerLiter, language)
                val detailLine = if (language == AppLanguage.PERSIAN) {
                    "$rateStr تومان/لیتر"
                } else {
                    "$rateStr Toman/L"
                }
                ChartTooltipBubble(
                    title = point.jalaliLabel,
                    detail = detailLine,
                    anchorXPx = anchorX,
                    containerWidthPx = containerWidthPx,
                    testTag = "priceChartTooltip",
                    onDismiss = { selectedIndex = null },
                    modifier = Modifier.align(BiasAbsoluteAlignment(-1f, -1f)),
                )
            }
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
    revealProgress: Float = 1f,
    selectedIndex: Int? = null,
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

    val progress = revealProgress.coerceIn(0f, 1f)
    clipRect(
        left = plotLeft - 8.dp.toPx(),
        top = 0f,
        right = plotLeft + plotWidth * progress + 8.dp.toPx(),
        bottom = size.height,
    ) {
        if (count == 1) {
            val cx = plotLeft + plotWidth * 0.5f
            val cy = plotBottom - normalized.normalizedY[0] * plotHeight
            if (selectedIndex == 0) {
                drawLine(
                    color = lineColor.copy(alpha = 0.45f),
                    start = Offset(cx, plotTop),
                    end = Offset(cx, plotBottom),
                    strokeWidth = 1.25.dp.toPx(),
                    pathEffect = dashEffect,
                )
            }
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
                if (dense && i != 0 && i != count - 1 && i % 4 != 0 && i != selectedIndex) continue
                val x = plotLeft + i * stepX
                val y = plotBottom - normalized.normalizedY[i] * plotHeight
                drawCircle(color = lineColor, radius = outerRadius, center = Offset(x, y))
                if (!dense) {
                    drawCircle(color = dotCenterColor, radius = innerRadius, center = Offset(x, y))
                }
            }

            if (selectedIndex != null && selectedIndex in 0 until count) {
                val sx = plotLeft + selectedIndex * stepX
                val sy = plotBottom - normalized.normalizedY[selectedIndex] * plotHeight
                drawLine(
                    color = lineColor.copy(alpha = 0.45f),
                    start = Offset(sx, plotTop),
                    end = Offset(sx, plotBottom),
                    strokeWidth = 1.25.dp.toPx(),
                    pathEffect = dashEffect,
                )
                drawCircle(color = lineColor.copy(alpha = 0.24f), radius = 8.dp.toPx(), center = Offset(sx, sy))
                drawCircle(color = lineColor, radius = 4.75.dp.toPx(), center = Offset(sx, sy))
                drawCircle(color = dotCenterColor, radius = 2.dp.toPx(), center = Offset(sx, sy))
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
private fun ChartTooltipBubble(
    title: String,
    detail: String,
    anchorXPx: Float,
    containerWidthPx: Int,
    testTag: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val edgeMarginPx = with(density) { 4.dp.roundToPx() }
    val topOffsetPx = with(density) { 4.dp.roundToPx() }
    var tooltipWidthPx by remember { mutableIntStateOf(0) }
    val maxLeft = (containerWidthPx - tooltipWidthPx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
    val clampedLeftPx = if (containerWidthPx > 0) {
        (anchorXPx - tooltipWidthPx * 0.5f).roundToInt().coerceIn(edgeMarginPx, maxLeft)
    } else {
        edgeMarginPx
    }

    Surface(
        onClick = onDismiss,
        modifier = modifier
            .absoluteOffset { IntOffset(x = clampedLeftPx, y = topOffsetPx) }
            .widthIn(max = 220.dp)
            .onSizeChanged { tooltipWidthPx = it.width }
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag(testTag),
        shape = VehicleLogShapes.small,
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shadowElevation = 4.dp,
    ) {
        val tooltipDirection = if (LocalAppLanguage.current == AppLanguage.PERSIAN) {
            TextDirection.Rtl
        } else {
            TextDirection.Ltr
        }
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    textDirection = tooltipDirection,
                ),
                maxLines = 1,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall.copy(textDirection = tooltipDirection),
            )
        }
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
            .heightIn(min = 84.dp)
            .semantics { contentDescription = accessibilitySummary },
        shape = VehicleLogShapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, semanticColors.rule),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularIconBadge(
                painter = painterResource(R.drawable.ic_chart),
                backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun niceChartCeilingRials(rawMax: BigInteger): BigInteger {
    if (rawMax <= BigInteger.ZERO) return BigInteger.ZERO
    // Work in Toman (rials / 10) and snap up to a clean 2-step grid (1, 2, 5, 10 * 10^k)
    val toman = rawMax.divide(BigInteger.TEN).coerceAtLeast(BigInteger.ONE)
    val digits = toman.toString().length
    val base = BigInteger.TEN.pow((digits - 1).coerceAtLeast(0))
    val halfBase = if (digits >= 2) base.divide(BigInteger.TWO) else BigInteger.ONE
    val step = when {
        toman <= base.multiply(BigInteger.TWO) -> halfBase
        else -> base
    }.coerceAtLeast(BigInteger.ONE)
    val snappedToman = toman.add(step.subtract(BigInteger.ONE)).divide(step).multiply(step)
    return snappedToman.multiply(BigInteger.TEN)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthlyIncomeVsExpenseChart(
    bars: List<MonthlyIncomeExpenseBar>,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val incomeColor = semanticColors.onSuccess
    val expenseColor = semanticColors.chartColor("repair")
    val gridColor = semanticColors.rule
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelSmall
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val textMeasurer = rememberTextMeasurer()
    val language = LocalAppLanguage.current

    Column(modifier = modifier.fillMaxWidth()) {
        if (bars.isEmpty()) {
            ChartEmptyStateCard(
                message = if (language == AppLanguage.PERSIAN) {
                    "دادهٔ کافی برای نمایش نمودار درآمد در برابر هزینه وجود ندارد."
                } else {
                    "Not enough data to display income vs. expense chart."
                },
                accessibilitySummary = if (language == AppLanguage.PERSIAN) {
                    "نمودار درآمد در برابر هزینه: دادهٔ کافی وجود ندارد."
                } else {
                    "Income vs. expense chart: not enough data."
                },
            )
            return@Column
        }

        val maxRials = remember(bars) {
            val raw = bars.maxOf { maxOf(it.incomeRials, it.expenseRials) }.coerceAtLeast(BigInteger.ONE)
            niceChartCeilingRials(raw).coerceAtLeast(BigInteger.ONE)
        }
        val midRials = remember(maxRials) { maxRials.divide(BigInteger.valueOf(2L)) }
        val yTopLayout = remember(maxRials, labelStyle, textMeasurer, language) {
            textMeasurer.measure(formatCompactTomanFromRials(maxRials, language), style = labelStyle, maxLines = 1, softWrap = false)
        }
        val yMidLayout = remember(midRials, labelStyle, textMeasurer, language) {
            textMeasurer.measure(formatCompactTomanFromRials(midRials, language), style = labelStyle, maxLines = 1, softWrap = false)
        }
        val yBotLayout = remember(labelStyle, textMeasurer, language) {
            textMeasurer.measure(AppFormatters.formatDigits(0, language), style = labelStyle, maxLines = 1, softWrap = false)
        }

        val count = bars.size
        val firstLabel = bars.first().monthLabel
        val midLabel = if (count >= 3) bars[count / 2].monthLabel else null
        val lastLabel = if (count >= 2) bars.last().monthLabel else null

        val xFirstLayout = remember(firstLabel, labelStyle, textMeasurer) {
            textMeasurer.measure(firstLabel, style = labelStyle, maxLines = 1, softWrap = false)
        }
        val xMidLayout = remember(midLabel, labelStyle, textMeasurer) {
            midLabel?.let { textMeasurer.measure(it, style = labelStyle, maxLines = 1, softWrap = false) }
        }
        val xLastLayout = remember(lastLabel, labelStyle, textMeasurer) {
            lastLabel?.let { textMeasurer.measure(it, style = labelStyle, maxLines = 1, softWrap = false) }
        }

        val summary = remember(bars, language) {
            val countStr = AppFormatters.formatDigits(count, language)
            if (language == AppLanguage.PERSIAN) {
                "نمودار درآمد در برابر هزینه برای $countStr ماه از ${bars.first().monthLabel} تا ${bars.last().monthLabel}"
            } else {
                "Income vs. expense chart for $countStr months from ${bars.first().monthLabel} to ${bars.last().monthLabel}"
            }
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ChartLegendSwatch(
                color = incomeColor,
                label = if (language == AppLanguage.PERSIAN) "درآمد" else "Income",
                isDashed = false,
            )
            ChartLegendSwatch(
                color = expenseColor,
                label = if (language == AppLanguage.PERSIAN) "هزینه" else "Expense",
                isDashed = false,
            )
        }

        val animationsEnabled = rememberAnimationsEnabled()
        val haptics = rememberFarmoonHaptics()
        val revealProgress = remember(bars) { Animatable(if (animationsEnabled) 0f else 1f) }
        LaunchedEffect(bars, animationsEnabled) {
            if (animationsEnabled) {
                revealProgress.snapTo(0f)
                revealProgress.animateTo(1f, tween(durationMillis = 340, easing = FarmoonEaseOut))
            } else {
                revealProgress.snapTo(1f)
            }
        }
        var selectedIndex by remember(bars) { mutableStateOf<Int?>(null) }
        var containerWidthPx by remember { mutableIntStateOf(0) }
        val maxYTickWidth = maxOf(
            yTopLayout.size.width.toFloat(),
            yMidLayout.size.width.toFloat(),
            yBotLayout.size.width.toFloat(),
        )
        val yTickGapPx = with(density) { 8.dp.toPx() }
        val edgePadPx = with(density) { 4.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { containerWidthPx = it.width },
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
                    .testTag("chartIncomeVsExpense")
                    .pointerInput(count, isRtl, maxYTickWidth, containerWidthPx) {
                        detectTapGestures { offset ->
                            val (plotLeft, plotRight) = computePlotHorizontalBounds(
                                canvasWidth = size.width.toFloat(),
                                maxYTickWidth = maxYTickWidth,
                                yTickGapPx = yTickGapPx,
                                edgePadPx = edgePadPx,
                                isRtl = isRtl,
                            )
                            val hit = resolveBarChartIndex(offset.x, plotLeft, plotRight, count)
                            selectedIndex = if (selectedIndex == hit) null else hit
                            if (selectedIndex != null) haptics.tick()
                        }
                    }
                    .pointerInput(count, isRtl, maxYTickWidth, containerWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val (plotLeft, plotRight) = computePlotHorizontalBounds(
                                    canvasWidth = size.width.toFloat(),
                                    maxYTickWidth = maxYTickWidth,
                                    yTickGapPx = yTickGapPx,
                                    edgePadPx = edgePadPx,
                                    isRtl = isRtl,
                                )
                                val hit = resolveBarChartIndex(offset.x, plotLeft, plotRight, count)
                                if (hit != null && hit != selectedIndex) {
                                    selectedIndex = hit
                                    haptics.tick()
                                }
                            },
                            onHorizontalDrag = { change, _ ->
                                val (plotLeft, plotRight) = computePlotHorizontalBounds(
                                    canvasWidth = size.width.toFloat(),
                                    maxYTickWidth = maxYTickWidth,
                                    yTickGapPx = yTickGapPx,
                                    edgePadPx = edgePadPx,
                                    isRtl = isRtl,
                                )
                                val hit = resolveBarChartIndex(change.position.x, plotLeft, plotRight, count)
                                if (hit != null && hit != selectedIndex) {
                                    selectedIndex = hit
                                    haptics.tick()
                                }
                            },
                        )
                    }
                    .semantics { contentDescription = summary },
            ) {
                val (plotLeft, plotRight) = computePlotHorizontalBounds(
                    canvasWidth = size.width,
                    maxYTickWidth = maxYTickWidth,
                    yTickGapPx = yTickGapPx,
                    edgePadPx = edgePadPx,
                    isRtl = isRtl,
                )
                val xLabelHeight = maxOf(
                    xFirstLayout.size.height.toFloat(),
                    xLastLayout?.size?.height?.toFloat() ?: 0f,
                )
                val topPad = (yTopLayout.size.height * 0.5f).coerceAtLeast(6.dp.toPx())
                val bottomPad = xLabelHeight + 10.dp.toPx()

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
                val pairGap = 4.dp.toPx()
                val singleBarWidth = ((slotWidth * 0.68f - pairGap) * 0.5f).coerceIn(8.dp.toPx(), 20.dp.toPx())
                val minVisibleBarPx = 8.dp.toPx()
                val radiusPx = 4.dp.toPx()
                val progress = revealProgress.value.coerceIn(0f, 1f)
                val maxDouble = maxRials.toDouble()

                for (i in 0 until count) {
                    val bar = bars[i]
                    val slotCenterX = plotLeft + (i + 0.5f) * slotWidth
                    val alphaMultiplier = if (selectedIndex != null && selectedIndex != i) 0.45f else 1f
                    if (selectedIndex == i) {
                        drawLine(
                            color = gridColor,
                            start = Offset(slotCenterX, plotTop),
                            end = Offset(slotCenterX, plotBottom),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    val incFraction = (bar.incomeRials.toDouble() / maxDouble).toFloat().coerceIn(0f, 1f)
                    val expFraction = (bar.expenseRials.toDouble() / maxDouble).toFloat().coerceIn(0f, 1f)
                    val incHeight = if (bar.incomeRials > BigInteger.ZERO) {
                        (incFraction * plotHeight).coerceAtLeast(minVisibleBarPx) * progress
                    } else 0f
                    val expHeight = if (bar.expenseRials > BigInteger.ZERO) {
                        (expFraction * plotHeight).coerceAtLeast(minVisibleBarPx) * progress
                    } else 0f

                    val leftBarX = (slotCenterX - pairGap * 0.5f - singleBarWidth).coerceAtLeast(plotLeft)
                    val rightBarX = (slotCenterX + pairGap * 0.5f).coerceAtMost((plotRight - singleBarWidth).coerceAtLeast(plotLeft))

                    if (incHeight > 0.5f) {
                        val top = (plotBottom - incHeight).coerceIn(plotTop, plotBottom)
                        drawRoundRect(
                            color = incomeColor.copy(alpha = alphaMultiplier),
                            topLeft = Offset(leftBarX, top),
                            size = Size(singleBarWidth, plotBottom - top),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                        )
                        if (count <= 6 && progress >= 0.95f) {
                            val lbl = formatCompactTomanFromRials(bar.incomeRials, language)
                            val measured = textMeasurer.measure(lbl, style = labelStyle, maxLines = 1, softWrap = false)
                            val tx = (leftBarX + (singleBarWidth - measured.size.width) * 0.5f)
                                .coerceIn(plotLeft, (plotRight - measured.size.width).coerceAtLeast(plotLeft))
                            val ty = (top - measured.size.height - 2.dp.toPx()).coerceAtLeast(0f)
                            drawText(measured, color = incomeColor.copy(alpha = alphaMultiplier), topLeft = Offset(tx, ty))
                        }
                    }
                    if (expHeight > 0.5f) {
                        val top = (plotBottom - expHeight).coerceIn(plotTop, plotBottom)
                        drawRoundRect(
                            color = expenseColor.copy(alpha = alphaMultiplier),
                            topLeft = Offset(rightBarX, top),
                            size = Size(singleBarWidth, plotBottom - top),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                        )
                        if (count <= 6 && progress >= 0.95f) {
                            val lbl = formatCompactTomanFromRials(bar.expenseRials, language)
                            val measured = textMeasurer.measure(lbl, style = labelStyle, maxLines = 1, softWrap = false)
                            val tx = (rightBarX + (singleBarWidth - measured.size.width) * 0.5f)
                                .coerceIn(plotLeft, (plotRight - measured.size.width).coerceAtLeast(plotLeft))
                            val ty = (top - measured.size.height - 2.dp.toPx()).coerceAtLeast(0f)
                            drawText(measured, color = expenseColor.copy(alpha = alphaMultiplier), topLeft = Offset(tx, ty))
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

            selectedIndex?.takeIf { it in 0 until count }?.let { idx ->
                val rawBar = bars[idx]
                val (plotLeft, plotRight) = computePlotHorizontalBounds(
                    canvasWidth = containerWidthPx.toFloat(),
                    maxYTickWidth = maxYTickWidth,
                    yTickGapPx = yTickGapPx,
                    edgePadPx = edgePadPx,
                    isRtl = isRtl,
                )
                val slotWidth = (plotRight - plotLeft) / count.toFloat()
                val anchorX = plotLeft + (idx + 0.5f) * slotWidth
                val net = rawBar.netRials
                val detailLine = if (language == AppLanguage.PERSIAN) {
                    val incStr = Money.formatTomanTotal(rawBar.incomeRials, language)
                    val expStr = Money.formatTomanTotal(rawBar.expenseRials, language)
                    val netStr = Money.formatTomanTotal(net.abs(), language)
                    val netSigned = if (net >= BigInteger.ZERO) netStr else "− $netStr"
                    "درآمد: $incStr تومان\nهزینه: $expStr تومان\nسود خالص: $netSigned تومان"
                } else {
                    val incStr = Money.formatTomanTotal(rawBar.incomeRials, language)
                    val expStr = Money.formatTomanTotal(rawBar.expenseRials, language)
                    val netStr = Money.formatTomanTotal(net.abs(), language)
                    val netSigned = if (net >= BigInteger.ZERO) netStr else "-$netStr"
                    "Income: $incStr Toman\nExpense: $expStr Toman\nNet: $netSigned Toman"
                }
                ChartTooltipBubble(
                    title = rawBar.monthLabel,
                    detail = detailLine,
                    anchorXPx = anchorX,
                    containerWidthPx = containerWidthPx,
                    testTag = "chartIncomeVsExpenseTooltip",
                    onDismiss = { selectedIndex = null },
                    modifier = Modifier.align(BiasAbsoluteAlignment(-1f, -1f)),
                )
            }
        }
    }
}
