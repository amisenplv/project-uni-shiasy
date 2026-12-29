package org.unishiasy.vehiclelog.data.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.fonts.Font as SystemFont
import android.graphics.fonts.FontFamily as SystemFontFamily
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.text.BidiFormatter
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.graphics.withSave
import java.io.ByteArrayOutputStream
import java.io.FilterOutputStream
import java.io.OutputStream
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.util.Locale
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.domain.toLocaleGroupedDigits
import org.unishiasy.vehiclelog.domain.withLocaleDigits
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

internal sealed interface PdfDrawCommand {
    data class TextBlock(
        val layout: StaticLayout,
        val x: Float,
        val y: Float,
    ) : PdfDrawCommand

    data class Line(
        val xStart: Float,
        val yStart: Float,
        val xEnd: Float,
        val yEnd: Float,
        val color: Int,
        val strokeWidth: Float,
    ) : PdfDrawCommand

    data class Rect(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val fillColor: Int,
        val strokeColor: Int? = null,
        val strokeWidth: Float = 1f,
    ) : PdfDrawCommand
}

internal data class PdfPageSpec(
    val pageNumber: Int,
    val commands: List<PdfDrawCommand>,
    val plainTextLines: List<String>,
)

internal class VehiclePdfReportRenderer(private val context: Context) {

    private val estedadTypeface: Typeface by lazy {
        loadStaticTypeface(R.font.estedad_regular, fallback = Typeface.DEFAULT)
    }

    private val estedadBoldTypeface: Typeface by lazy {
        loadStaticTypeface(R.font.estedad_bold, fallback = Typeface.create(estedadTypeface, Typeface.BOLD))
    }

    private val interTypeface: Typeface by lazy {
        loadVariableTypeface(R.font.inter, weight = 400, fallback = Typeface.SANS_SERIF)
    }

    private val interBoldTypeface: Typeface by lazy {
        loadVariableTypeface(R.font.inter, weight = 700, fallback = Typeface.create(interTypeface, Typeface.BOLD))
    }

    private fun loadStaticTypeface(fontRes: Int, fallback: Typeface): Typeface =
        runCatching { context.resources.getFont(fontRes) }.getOrNull() ?: fallback

    private fun loadVariableTypeface(fontRes: Int, weight: Int, fallback: Typeface): Typeface {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val font = SystemFont.Builder(context.resources, fontRes)
                    .setWeight(weight)
                    .setFontVariationSettings("'wght' $weight")
                    .build()
                val family = SystemFontFamily.Builder(font).build()
                return Typeface.CustomFallbackBuilder(family).build()
            }
        }
        val base = runCatching { context.resources.getFont(fontRes) }.getOrNull() ?: return fallback
        return if (weight >= 700) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                Typeface.create(base, weight, false)
            } else {
                Typeface.create(base, Typeface.BOLD)
            }
        } else {
            base
        }
    }

    private val bidiFormatterFa: BidiFormatter by lazy {
        BidiFormatter.getInstance(Locale.forLanguageTag("fa"))
    }
    private val bidiFormatterEn: BidiFormatter by lazy {
        BidiFormatter.getInstance(Locale.ENGLISH)
    }

    private fun bidiFor(language: AppLanguage): BidiFormatter =
        if (language == AppLanguage.PERSIAN) bidiFormatterFa else bidiFormatterEn

    private fun makePaint(
        sizeSp: Float,
        color: Int,
        bold: Boolean = false,
        language: AppLanguage = AppLanguage.PERSIAN,
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = when {
            language == AppLanguage.PERSIAN && bold -> estedadBoldTypeface
            language == AppLanguage.PERSIAN -> estedadTypeface
            bold -> interBoldTypeface
            else -> interTypeface
        }
        // Keep `tnum` off for Persian Estedad to avoid wide U+066C/U+066B separator glyphs (740/761 upm).
        fontFeatureSettings = if (language == AppLanguage.ENGLISH) "tnum" else null
        textSize = sizeSp
        this.color = color
    }

    fun renderSellerReport(
        report: SellerHistoryReport,
        outputStream: OutputStream,
        language: AppLanguage = AppLanguage.PERSIAN,
        calendarSystem: CalendarSystem = CalendarSystem.JALALI,
    ) {
        val pages = buildSellerPages(report, language, calendarSystem)
        renderPages(pages, outputStream)
    }

    fun renderAnnualSummary(
        report: AnnualJalaliSummaryReport,
        outputStream: OutputStream,
        language: AppLanguage = AppLanguage.PERSIAN,
    ) {
        val pages = buildAnnualPages(report, language)
        renderPages(pages, outputStream)
    }

    internal fun buildSellerPages(
        report: SellerHistoryReport,
        language: AppLanguage = AppLanguage.PERSIAN,
        calendarSystem: CalendarSystem = CalendarSystem.JALALI,
    ): List<PdfPageSpec> {
        val isFa = language == AppLanguage.PERSIAN
        val notRecorded = if (isFa) "ثبت نشده" else "Not recorded"
        val titlePaint = makePaint(15f, COLOR_INK, bold = true, language = language)
        val subtitlePaint = makePaint(9.5f, COLOR_MUTED, language = language)
        val sectionPaint = makePaint(11f, COLOR_ACCENT, bold = true, language = language)
        val bodyPaint = makePaint(9.5f, COLOR_INK, language = language)
        val bodyBoldPaint = makePaint(9.5f, COLOR_INK, bold = true, language = language)
        val captionPaint = makePaint(8.5f, COLOR_MUTED, language = language)
        val headerPaint = makePaint(9f, COLOR_INK, bold = true, language = language)

        val pages = mutableListOf<PageBuilder>()
        var current = PageBuilder(1)

        fun startNewPage(continuationTitle: String) {
            pages.add(current)
            current = PageBuilder(pages.size + 1)
            val headerLayout = createLayout(continuationTitle, subtitlePaint, CONTENT_WIDTH, language)
            current.addText(headerLayout, MARGIN_HORIZONTAL, current.cursorY, continuationTitle)
            current.cursorY += headerLayout.height + 6f
            current.addCommand(
                PdfDrawCommand.Line(
                    MARGIN_HORIZONTAL,
                    current.cursorY,
                    PAGE_WIDTH - MARGIN_HORIZONTAL,
                    current.cursorY,
                    COLOR_BORDER,
                    1f,
                ),
            )
            current.cursorY += 10f
        }

        // Page 1 header block
        val titleText = if (report.isCustomFiltered) {
            if (isFa) {
                "فرمون | گزارش سفارشی هزینه‌ها و ثبت‌ها"
            } else {
                "Farmoon | Custom Expense & Activity Report"
            }
        } else if (isFa) {
            "فرمون | گزارش سوابق فنی و سرویس خودرو"
        } else {
            "Farmoon | Vehicle Service & Maintenance Report"
        }
        val titleLayout = createLayout(titleText, titlePaint, CONTENT_WIDTH, language)
        val metaText = if (isFa) {
            "${report.vehicle.displayLabel} | تاریخ گزارش: ${report.generatedOnJalali}"
        } else {
            "${report.vehicle.displayLabel} | Report date: ${report.generatedOnJalali}"
        }
        val metaLayout = createLayout(metaText, subtitlePaint, CONTENT_WIDTH, language)

        current.addText(titleLayout, MARGIN_HORIZONTAL, current.cursorY, titleText)
        current.cursorY += titleLayout.height + 4f
        current.addText(metaLayout, MARGIN_HORIZONTAL, current.cursorY, metaText)
        current.cursorY += metaLayout.height + 10f
        current.addCommand(
            PdfDrawCommand.Line(
                MARGIN_HORIZONTAL,
                current.cursorY,
                PAGE_WIDTH - MARGIN_HORIZONTAL,
                current.cursorY,
                COLOR_ACCENT,
                1.5f,
            ),
        )
        current.cursorY += 12f

        // Vehicle & KPI summary card
        val kmUnit = if (isFa) "کیلومتر" else "km"
        val odometerText = report.latestOdometerKm?.let { "${it.toLocaleGroupedDigits(language)} $kmUnit" } ?: notRecorded
        val consumptionText = report.averageConsumptionL100Km?.let {
            if (isFa) "${formatDecimal(it, language)} لیتر در ۱۰۰ کیلومتر" else "${formatDecimal(it, language)} L/100 km"
        } ?: notRecorded
        val trackedDistanceText = report.totalTrackedDistanceKm?.let { "${it.toLocaleGroupedDigits(language)} $kmUnit" } ?: notRecorded
        val serviceSpentText = if (report.totalServiceSpentRials > BigInteger.ZERO) {
            if (isFa) {
                "${Money.formatTomanTotal(report.totalServiceSpentRials, language)} تومان"
            } else {
                "${Money.formatTomanTotal(report.totalServiceSpentRials, language)} Toman"
            }
        } else {
            notRecorded
        }
        val yearText = report.vehicle.productionYear?.let { AppFormatters.formatDigits(it, language) } ?: notRecorded

        val kpiLines = buildList {
            if (isFa) {
                add("نام خودرو: ${report.vehicle.displayLabel}  |  سال ساخت: $yearText")
                add("آخرین کارکرد: $odometerText  |  مسافت پایش‌شده: $trackedDistanceText")
                add("میانگین مصرف سوخت: $consumptionText")
                val countLabelFa = if (report.isCustomFiltered) {
                    "تعداد ثبت‌های انتخاب‌شده"
                } else {
                    "تعداد سرویس و هزینه غیرسوخت"
                }
                add("$countLabelFa: ${report.totalServiceCount.toLong().toLocaleGroupedDigits(language)} مورد  |  جمع هزینه: $serviceSpentText")
                if (report.totalIncomeRials > BigInteger.ZERO) {
                    val incomeStr = "${Money.formatTomanTotal(report.totalIncomeRials, language)} تومان"
                    val netRials = report.totalIncomeRials.subtract(report.totalServiceSpentRials)
                    val netStr = "${Money.formatTomanTotal(netRials.abs(), language)} تومان"
                    val netSigned = if (netRials >= BigInteger.ZERO) netStr else "− $netStr"
                    add("جمع درآمد: $incomeStr  |  سود خالص: $netSigned")
                }
            } else {
                add("Vehicle: ${report.vehicle.displayLabel}  |  Model year: $yearText")
                add("Latest odometer: $odometerText  |  Tracked distance: $trackedDistanceText")
                add("Average fuel economy: $consumptionText")
                val countLabelEn = if (report.isCustomFiltered) {
                    "Selected entries"
                } else {
                    "Service & non-fuel entries"
                }
                add("$countLabelEn: ${report.totalServiceCount.toLong().toLocaleGroupedDigits(language)}  |  Total spend: $serviceSpentText")
                if (report.totalIncomeRials > BigInteger.ZERO) {
                    val incomeStr = "${Money.formatTomanTotal(report.totalIncomeRials, language)} Toman"
                    val netRials = report.totalIncomeRials.subtract(report.totalServiceSpentRials)
                    val netStr = "${Money.formatTomanTotal(netRials.abs(), language)} Toman"
                    val netSigned = if (netRials >= BigInteger.ZERO) netStr else "-$netStr"
                    add("Total income: $incomeStr  |  Net profit: $netSigned")
                }
            }
        }
        val kpiLayouts = kpiLines.map { createLayout(it, bodyPaint, CONTENT_WIDTH - 20, language) }
        val kpiHeight = kpiLayouts.sumOf { it.height } + (kpiLayouts.size - 1) * 5f + 20f
        current.addCommand(
            PdfDrawCommand.Rect(
                left = MARGIN_HORIZONTAL,
                top = current.cursorY,
                right = PAGE_WIDTH - MARGIN_HORIZONTAL,
                bottom = current.cursorY + kpiHeight,
                fillColor = COLOR_SURFACE_TINT,
                strokeColor = COLOR_BORDER,
                strokeWidth = 1f,
            ),
        )
        var cardY = current.cursorY + 10f
        kpiLines.forEachIndexed { idx, line ->
            val layout = kpiLayouts[idx]
            current.addText(layout, MARGIN_HORIZONTAL + 10f, cardY, line)
            cardY += layout.height + 5f
        }
        current.cursorY += kpiHeight + 14f

        // Service table section title
        val sectionTitle = if (report.isCustomFiltered) {
            if (isFa) "فهرست زمانی ثبت‌های انتخاب‌شده" else "Chronological Selected Entries"
        } else if (isFa) {
            "فهرست زمانی سرویس‌ها و تعمیرات"
        } else {
            "Chronological Service & Repair Log"
        }
        val sectionLayout = createLayout(sectionTitle, sectionPaint, CONTENT_WIDTH, language)
        current.addText(sectionLayout, MARGIN_HORIZONTAL, current.cursorY, sectionTitle)
        current.cursorY += sectionLayout.height + 8f

        fun drawServiceTableHeader() {
            val colHeaderText = if (isFa) {
                val dateCol = if (calendarSystem == CalendarSystem.GREGORIAN) "تاریخ میلادی" else "تاریخ شمسی"
                "$dateCol   |   نوع سرویس   |   کارکرد   |   مبلغ (تومان)   |   توضیحات"
            } else {
                "Date   |   Category   |   Odometer   |   Amount (Toman)   |   Notes"
            }
            val colLayout = createLayout(colHeaderText, headerPaint, CONTENT_WIDTH - 12, language)
            val headerH = colLayout.height + 12f
            current.addCommand(
                PdfDrawCommand.Rect(
                    left = MARGIN_HORIZONTAL,
                    top = current.cursorY,
                    right = PAGE_WIDTH - MARGIN_HORIZONTAL,
                    bottom = current.cursorY + headerH,
                    fillColor = COLOR_HEADER_BG,
                    strokeColor = COLOR_BORDER,
                    strokeWidth = 0.8f,
                ),
            )
            current.addText(colLayout, MARGIN_HORIZONTAL + 6f, current.cursorY + 6f, colHeaderText)
            current.cursorY += headerH + 4f
        }

        if (report.serviceLogs.isEmpty()) {
            val emptyText = if (isFa) {
                "سابقهٔ سرویس یا تعمیری برای این خودرو ثبت نشده است."
            } else {
                "No service or repair history recorded for this vehicle."
            }
            val emptyLayout = createLayout(emptyText, bodyPaint, CONTENT_WIDTH - 20, language)
            val boxH = emptyLayout.height + 20f
            current.addCommand(
                PdfDrawCommand.Rect(
                    left = MARGIN_HORIZONTAL,
                    top = current.cursorY,
                    right = PAGE_WIDTH - MARGIN_HORIZONTAL,
                    bottom = current.cursorY + boxH,
                    fillColor = COLOR_SURFACE_TINT,
                    strokeColor = COLOR_BORDER,
                ),
            )
            current.addText(emptyLayout, MARGIN_HORIZONTAL + 10f, current.cursorY + 10f, emptyText)
            current.cursorY += boxH
        } else {
            drawServiceTableHeader()
            for ((index, item) in report.serviceLogs.withIndex()) {
                val kmText = item.odometerKm?.let { "${it.toLocaleGroupedDigits(language)} $kmUnit" } ?: notRecorded
                val amountText = item.amountRials?.let {
                    if (isFa) {
                        "${Money.formatTomanTotal(BigInteger.valueOf(it), language)} تومان"
                    } else {
                        "${Money.formatTomanTotal(BigInteger.valueOf(it), language)} Toman"
                    }
                } ?: if (isFa) "مبلغ ثبت نشده" else "Amount not set"
                val line1 = "${(index + 1).toLong().toLocaleGroupedDigits(language)}. ${item.jalaliDate}  |  ${item.categoryLabelFa}  |  $kmText  |  $amountText"
                val detailParts = listOfNotNull(item.policySummary, item.notes)
                val detailLine = detailParts.joinToString(" | ")

                val contTitle = if (report.isCustomFiltered) {
                    if (isFa) {
                        "ادامه گزارش سفارشی: ${report.vehicle.displayLabel}"
                    } else {
                        "Custom report continued: ${report.vehicle.displayLabel}"
                    }
                } else if (isFa) {
                    "ادامه سوابق سرویس خودرو: ${report.vehicle.displayLabel}"
                } else {
                    "Service log continued: ${report.vehicle.displayLabel}"
                }

                val line1Layout = createLayout(line1, bodyBoldPaint, CONTENT_WIDTH - 12, language)
                val detailLayout = if (detailLine.isNotEmpty()) {
                    createLayout(detailLine, captionPaint, CONTENT_WIDTH - 16, language)
                } else {
                    null
                }
                val rowHeight = line1Layout.height + (detailLayout?.let { it.height + 3f } ?: 0f) + 12f
                val maxSinglePageHeight = CONTENT_BOTTOM_LIMIT - (MARGIN_TOP + 48f)

                if (detailLayout != null && rowHeight > maxSinglePageHeight) {
                    // Paginate extra-long detail rows line-by-line so nothing clips past the footer.
                    val headerOnlyHeight = line1Layout.height + 10f
                    if (current.cursorY + headerOnlyHeight > CONTENT_BOTTOM_LIMIT) {
                        startNewPage(contTitle)
                        drawServiceTableHeader()
                    }
                    if (index % 2 == 1) {
                        current.addCommand(
                            PdfDrawCommand.Rect(
                                left = MARGIN_HORIZONTAL,
                                top = current.cursorY,
                                right = PAGE_WIDTH - MARGIN_HORIZONTAL,
                                bottom = current.cursorY + headerOnlyHeight,
                                fillColor = COLOR_ROW_ALT,
                            ),
                        )
                    }
                    current.addText(line1Layout, MARGIN_HORIZONTAL + 6f, current.cursorY + 5f, line1)
                    current.cursorY += headerOnlyHeight

                    var startLine = 0
                    val totalLines = detailLayout.lineCount
                    while (startLine < totalLines) {
                        val available = CONTENT_BOTTOM_LIMIT - current.cursorY - 8f
                        val firstLineHeight = (detailLayout.getLineBottom(startLine) - detailLayout.getLineTop(startLine)).toFloat()
                        if (available < firstLineHeight) {
                            startNewPage(contTitle)
                            drawServiceTableHeader()
                        }
                        val pageAvailable = (CONTENT_BOTTOM_LIMIT - current.cursorY - 8f).coerceAtLeast(firstLineHeight)
                        var endLine = startLine
                        val topOfChunk = detailLayout.getLineTop(startLine)
                        while (endLine < totalLines) {
                            val chunkH = (detailLayout.getLineBottom(endLine) - topOfChunk).toFloat()
                            if (chunkH > pageAvailable && endLine > startLine) break
                            endLine++
                        }
                        val charStart = detailLayout.getLineStart(startLine)
                        val charEnd = detailLayout.getLineEnd(endLine - 1)
                        val chunkText = detailLine.substring(charStart, charEnd).trimEnd('\n')
                        val chunkLayout = createLayout(chunkText, captionPaint, CONTENT_WIDTH - 16, language)
                        val chunkBoxH = chunkLayout.height + 6f
                        if (index % 2 == 1) {
                            current.addCommand(
                                PdfDrawCommand.Rect(
                                    left = MARGIN_HORIZONTAL,
                                    top = current.cursorY,
                                    right = PAGE_WIDTH - MARGIN_HORIZONTAL,
                                    bottom = current.cursorY + chunkBoxH,
                                    fillColor = COLOR_ROW_ALT,
                                ),
                            )
                        }
                        current.addText(chunkLayout, MARGIN_HORIZONTAL + 8f, current.cursorY + 2f, chunkText)
                        current.cursorY += chunkBoxH
                        startLine = endLine
                    }
                    current.addCommand(
                        PdfDrawCommand.Line(
                            MARGIN_HORIZONTAL,
                            current.cursorY,
                            PAGE_WIDTH - MARGIN_HORIZONTAL,
                            current.cursorY,
                            COLOR_BORDER,
                            0.5f,
                        ),
                    )
                } else {
                    if (current.cursorY + rowHeight > CONTENT_BOTTOM_LIMIT) {
                        startNewPage(contTitle)
                        drawServiceTableHeader()
                    }

                    if (index % 2 == 1) {
                        current.addCommand(
                            PdfDrawCommand.Rect(
                                left = MARGIN_HORIZONTAL,
                                top = current.cursorY,
                                right = PAGE_WIDTH - MARGIN_HORIZONTAL,
                                bottom = current.cursorY + rowHeight,
                                fillColor = COLOR_ROW_ALT,
                            ),
                        )
                    }
                    current.addText(line1Layout, MARGIN_HORIZONTAL + 6f, current.cursorY + 5f, line1)
                    if (detailLayout != null) {
                        current.addText(detailLayout, MARGIN_HORIZONTAL + 8f, current.cursorY + 5f + line1Layout.height + 3f, detailLine)
                    }
                    current.addCommand(
                        PdfDrawCommand.Line(
                            MARGIN_HORIZONTAL,
                            current.cursorY + rowHeight,
                            PAGE_WIDTH - MARGIN_HORIZONTAL,
                            current.cursorY + rowHeight,
                            COLOR_BORDER,
                            0.5f,
                        ),
                    )
                    current.cursorY += rowHeight
                }
            }
        }

        pages.add(current)
        return finalizeWithFooters(pages, captionPaint, language)
    }

    internal fun buildAnnualPages(
        report: AnnualJalaliSummaryReport,
        language: AppLanguage = AppLanguage.PERSIAN,
    ): List<PdfPageSpec> {
        val isFa = language == AppLanguage.PERSIAN
        val notRecorded = if (isFa) "ثبت نشده" else "Not recorded"
        val titlePaint = makePaint(15f, COLOR_INK, bold = true, language = language)
        val subtitlePaint = makePaint(9.5f, COLOR_MUTED, language = language)
        val sectionPaint = makePaint(11f, COLOR_ACCENT, bold = true, language = language)
        val bodyPaint = makePaint(9.5f, COLOR_INK, language = language)
        val bodyBoldPaint = makePaint(9.5f, COLOR_INK, bold = true, language = language)
        val captionPaint = makePaint(8.5f, COLOR_MUTED, language = language)

        val pages = mutableListOf<PageBuilder>()
        var current = PageBuilder(1)

        fun ensureSpace(neededHeight: Float, continuationHeader: String) {
            if (current.cursorY + neededHeight > CONTENT_BOTTOM_LIMIT) {
                pages.add(current)
                current = PageBuilder(pages.size + 1)
                val headerLayout = createLayout(continuationHeader, subtitlePaint, CONTENT_WIDTH, language)
                current.addText(headerLayout, MARGIN_HORIZONTAL, current.cursorY, continuationHeader)
                current.cursorY += headerLayout.height + 6f
                current.addCommand(
                    PdfDrawCommand.Line(
                        MARGIN_HORIZONTAL,
                        current.cursorY,
                        PAGE_WIDTH - MARGIN_HORIZONTAL,
                        current.cursorY,
                        COLOR_BORDER,
                        1f,
                    ),
                )
                current.cursorY += 10f
            }
        }

        val yearLabel = AppFormatters.formatDigits(report.jalaliYear, language)
        val leapBadge = if (report.isLeapYear) {
            if (isFa) " (سال کبیسه ۳۶۶ روز)" else " (Leap year · 366 days)"
        } else {
            ""
        }
        val titleText = if (isFa) {
            "فرمون | خلاصه هزینه سالانه $yearLabel$leapBadge"
        } else {
            "Farmoon | Annual Expense Summary $yearLabel$leapBadge"
        }
        val metaText = if (isFa) {
            "${report.vehicle.displayLabel} | تاریخ گزارش: ${report.generatedOnJalali}"
        } else {
            "${report.vehicle.displayLabel} | Report date: ${report.generatedOnJalali}"
        }
        val titleLayout = createLayout(titleText, titlePaint, CONTENT_WIDTH, language)
        val metaLayout = createLayout(metaText, subtitlePaint, CONTENT_WIDTH, language)

        current.addText(titleLayout, MARGIN_HORIZONTAL, current.cursorY, titleText)
        current.cursorY += titleLayout.height + 4f
        current.addText(metaLayout, MARGIN_HORIZONTAL, current.cursorY, metaText)
        current.cursorY += metaLayout.height + 10f
        current.addCommand(
            PdfDrawCommand.Line(
                MARGIN_HORIZONTAL,
                current.cursorY,
                PAGE_WIDTH - MARGIN_HORIZONTAL,
                current.cursorY,
                COLOR_ACCENT,
                1.5f,
            ),
        )
        current.cursorY += 12f

        val tomanUnit = if (isFa) "تومان" else "Toman"
        val totalSpentText = "${Money.formatTomanTotal(report.totalSpentRials, language)} $tomanUnit"
        val fuelSpentText = "${Money.formatTomanTotal(report.fuelSpentRials, language)} $tomanUnit"
        val otherSpentText = "${Money.formatTomanTotal(report.otherSpentRials, language)} $tomanUnit"
        val litersText = formatMillilitersAsLiters(report.totalFuelVolumeMl, language)
        val distanceText = report.totalDistanceKm?.let {
            if (isFa) "${it.toLocaleGroupedDigits(language)} کیلومتر" else "${it.toLocaleGroupedDigits(language)} km"
        } ?: notRecorded
        val costPerKmText = report.averageCostPerKmToman?.let {
            if (isFa) "${formatDecimal(it, language)} تومان/کیلومتر" else "${formatDecimal(it, language)} Toman/km"
        } ?: notRecorded
        val highestText = report.highestSpendingMonth?.let {
            "${it.monthNameFa} (${Money.formatTomanTotal(it.totalRials, language)} $tomanUnit)"
        } ?: notRecorded
        val lowestText = report.lowestSpendingMonth?.let {
            "${it.monthNameFa} (${Money.formatTomanTotal(it.totalRials, language)} $tomanUnit)"
        } ?: notRecorded

        val summaryLines = if (isFa) {
            listOf(
                "جمع هزینه سال $yearLabel: $totalSpentText  (${report.entryCount.toLong().toLocaleGroupedDigits(language)} ثبت: ${report.pricedEntryCount.toLong().toLocaleGroupedDigits(language)} با مبلغ / ${report.unpricedEntryCount.toLong().toLocaleGroupedDigits(language)} بدون مبلغ)",
                "سوخت: $fuelSpentText  |  سایر هزینه‌ها: $otherSpentText",
                "مجموع سوخت: $litersText لیتر (${report.fuelFillUpCount.toLong().toLocaleGroupedDigits(language)} سوخت‌گیری)  |  مسافت سال: $distanceText",
                "هزینه هر کیلومتر: $costPerKmText",
                "پرهزینه‌ترین ماه: $highestText  |  کم‌هزینه‌ترین ماه: $lowestText",
            )
        } else {
            listOf(
                "Total $yearLabel spend: $totalSpentText  (${report.entryCount.toLong().toLocaleGroupedDigits(language)} entries: ${report.pricedEntryCount.toLong().toLocaleGroupedDigits(language)} priced / ${report.unpricedEntryCount.toLong().toLocaleGroupedDigits(language)} unpriced)",
                "Fuel: $fuelSpentText  |  Other expenses: $otherSpentText",
                "Total fuel: $litersText L (${report.fuelFillUpCount.toLong().toLocaleGroupedDigits(language)} fill-ups)  |  Distance: $distanceText",
                "Cost per km: $costPerKmText",
                "Highest month: $highestText  |  Lowest month: $lowestText",
            )
        }.let { baseLines ->
            if (report.totalIncomeRials > BigInteger.ZERO) {
                val netRials = report.totalIncomeRials.subtract(report.totalSpentRials)
                val pnlLine = if (isFa) {
                    val incStr = "${Money.formatTomanTotal(report.totalIncomeRials, language)} تومان"
                    val netAbs = "${Money.formatTomanTotal(netRials.abs(), language)} تومان"
                    val netSigned = if (netRials >= BigInteger.ZERO) netAbs else "− $netAbs"
                    "جمع درآمد سال: $incStr  |  سود خالص سال: $netSigned"
                } else {
                    val incStr = "${Money.formatTomanTotal(report.totalIncomeRials, language)} Toman"
                    val netAbs = "${Money.formatTomanTotal(netRials.abs(), language)} Toman"
                    val netSigned = if (netRials >= BigInteger.ZERO) netAbs else "-$netAbs"
                    "Annual income: $incStr  |  Annual net profit: $netSigned"
                }
                baseLines + pnlLine
            } else {
                baseLines
            }
        }
        val summaryLayouts = summaryLines.map { createLayout(it, bodyPaint, CONTENT_WIDTH - 20, language) }
        val summaryHeight = summaryLayouts.sumOf { it.height } + (summaryLayouts.size - 1) * 5f + 20f
        current.addCommand(
            PdfDrawCommand.Rect(
                left = MARGIN_HORIZONTAL,
                top = current.cursorY,
                right = PAGE_WIDTH - MARGIN_HORIZONTAL,
                bottom = current.cursorY + summaryHeight,
                fillColor = COLOR_SURFACE_TINT,
                strokeColor = COLOR_BORDER,
                strokeWidth = 1f,
            ),
        )
        var sy = current.cursorY + 10f
        summaryLines.forEachIndexed { idx, text ->
            val layout = summaryLayouts[idx]
            current.addText(layout, MARGIN_HORIZONTAL + 10f, sy, text)
            sy += layout.height + 5f
        }
        current.cursorY += summaryHeight + 14f

        // 7-category breakdown section
        val catSectionTitle = if (isFa) "تفکیک هزینه‌ها بر اساس دسته‌بندی" else "Expense Breakdown by Category"
        val contSummaryTitle = if (isFa) "ادامه خلاصه سالانه $yearLabel" else "Annual summary continued · $yearLabel"
        val catSectionLayout = createLayout(catSectionTitle, sectionPaint, CONTENT_WIDTH, language)
        ensureSpace(catSectionLayout.height + 30f, contSummaryTitle)
        current.addText(catSectionLayout, MARGIN_HORIZONTAL, current.cursorY, catSectionTitle)
        current.cursorY += catSectionLayout.height + 6f

        for ((idx, cat) in report.categoryTotals.withIndex()) {
            val catLine = if (isFa) {
                "${cat.categoryLabelFa}: ${Money.formatTomanTotal(cat.totalRials, language)} تومان (${formatDecimal(cat.sharePercent, language)}٪)  |  ${cat.entryCount.toLong().toLocaleGroupedDigits(language)} ثبت"
            } else {
                "${cat.categoryLabelFa}: ${Money.formatTomanTotal(cat.totalRials, language)} Toman (${formatDecimal(cat.sharePercent, language)}%)  |  ${cat.entryCount.toLong().toLocaleGroupedDigits(language)} entries"
            }
            val catLayout = createLayout(catLine, bodyPaint, CONTENT_WIDTH - 12, language)
            val rowH = catLayout.height + 8f
            ensureSpace(rowH, contSummaryTitle)
            if (idx % 2 == 1) {
                current.addCommand(
                    PdfDrawCommand.Rect(
                        MARGIN_HORIZONTAL,
                        current.cursorY,
                        PAGE_WIDTH - MARGIN_HORIZONTAL,
                        current.cursorY + rowH,
                        COLOR_ROW_ALT,
                    ),
                )
            }
            current.addText(catLayout, MARGIN_HORIZONTAL + 6f, current.cursorY + 4f, catLine)
            current.cursorY += rowH
        }

        current.cursorY += 12f

        // 12-month table section
        val monthSectionTitle = if (isFa) "جدول ماهانه سال $yearLabel" else "Monthly Breakdown · $yearLabel"
        val contMonthTitle = if (isFa) "ادامه جدول ماهانه سال $yearLabel" else "Monthly breakdown continued · $yearLabel"
        val monthSectionLayout = createLayout(monthSectionTitle, sectionPaint, CONTENT_WIDTH, language)
        ensureSpace(monthSectionLayout.height + 32f, contMonthTitle)
        current.addText(monthSectionLayout, MARGIN_HORIZONTAL, current.cursorY, monthSectionTitle)
        current.cursorY += monthSectionLayout.height + 6f

        for ((idx, m) in report.monthlyTotals.withIndex()) {
            val monthLine = if (isFa) {
                "${m.monthNameFa}: جمع ${Money.formatTomanTotal(m.totalRials, language)} تومان  |  سوخت: ${Money.formatTomanTotal(m.fuelRials, language)}  |  سایر: ${Money.formatTomanTotal(m.otherRials, language)}  (${m.entryCount.toLong().toLocaleGroupedDigits(language)} ثبت)"
            } else {
                "${m.monthNameFa}: Total ${Money.formatTomanTotal(m.totalRials, language)} Toman  |  Fuel: ${Money.formatTomanTotal(m.fuelRials, language)}  |  Other: ${Money.formatTomanTotal(m.otherRials, language)}  (${m.entryCount.toLong().toLocaleGroupedDigits(language)} entries)"
            }
            val monthLayout = createLayout(monthLine, if (m.totalRials > BigInteger.ZERO) bodyBoldPaint else bodyPaint, CONTENT_WIDTH - 12, language)
            val rowH = monthLayout.height + 8f
            ensureSpace(rowH, contMonthTitle)
            if (idx % 2 == 1) {
                current.addCommand(
                    PdfDrawCommand.Rect(
                        MARGIN_HORIZONTAL,
                        current.cursorY,
                        PAGE_WIDTH - MARGIN_HORIZONTAL,
                        current.cursorY + rowH,
                        COLOR_ROW_ALT,
                    ),
                )
            }
            current.addText(monthLayout, MARGIN_HORIZONTAL + 6f, current.cursorY + 4f, monthLine)
            current.cursorY += rowH
        }

        pages.add(current)
        return finalizeWithFooters(pages, captionPaint, language)
    }

    internal fun drawPageOnCanvas(canvas: Canvas, pageSpec: PdfPageSpec) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rectPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (cmd in pageSpec.commands) {
            when (cmd) {
                is PdfDrawCommand.Rect -> {
                    rectPaint.style = Paint.Style.FILL
                    rectPaint.color = cmd.fillColor
                    canvas.drawRect(cmd.left, cmd.top, cmd.right, cmd.bottom, rectPaint)
                    if (cmd.strokeColor != null) {
                        rectPaint.style = Paint.Style.STROKE
                        rectPaint.color = cmd.strokeColor
                        rectPaint.strokeWidth = cmd.strokeWidth
                        canvas.drawRect(cmd.left, cmd.top, cmd.right, cmd.bottom, rectPaint)
                    }
                }
                is PdfDrawCommand.Line -> {
                    linePaint.style = Paint.Style.STROKE
                    linePaint.color = cmd.color
                    linePaint.strokeWidth = cmd.strokeWidth
                    canvas.drawLine(cmd.xStart, cmd.yStart, cmd.xEnd, cmd.yEnd, linePaint)
                }
                is PdfDrawCommand.TextBlock -> {
                    canvas.withSave {
                        translate(cmd.x, cmd.y)
                        cmd.layout.draw(this)
                    }
                }
            }
        }
    }

    internal fun renderPages(pages: List<PdfPageSpec>, outputStream: OutputStream) {
        if (!isRobolectricRuntime()) {
            val bytesWritten = streamNativePdf(pages, outputStream)
            if (bytesWritten <= 0L) {
                throw IllegalStateException("PdfDocument produced empty output on device runtime")
            }
            outputStream.flush()
            return
        }
        val nativeBytes = tryRenderNativePdf(pages)
        if (nativeBytes != null && nativeBytes.isNotEmpty()) {
            outputStream.write(nativeBytes)
            outputStream.flush()
            return
        }
        writeFallbackPdf14(pages, outputStream)
        outputStream.flush()
    }

    private fun streamNativePdf(pages: List<PdfPageSpec>, outputStream: OutputStream): Long {
        val document = PdfDocument()
        try {
            for (spec in pages) {
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, spec.pageNumber).create()
                val page = document.startPage(pageInfo)
                drawPageOnCanvas(page.canvas, spec)
                document.finishPage(page)
            }
            val counting = CountingOutputStream(outputStream)
            document.writeTo(counting)
            return counting.bytesWritten
        } finally {
            runCatching { document.close() }
        }
    }

    private class CountingOutputStream(target: OutputStream) : FilterOutputStream(target) {
        var bytesWritten: Long = 0L
            private set

        override fun write(b: Int) {
            out.write(b)
            bytesWritten++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            bytesWritten += len
        }
    }

    private fun tryRenderNativePdf(pages: List<PdfPageSpec>): ByteArray? {
        val document = PdfDocument()
        try {
            for (spec in pages) {
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, spec.pageNumber).create()
                val page = document.startPage(pageInfo)
                drawPageOnCanvas(page.canvas, spec)
                document.finishPage(page)
            }
            val buffer = ByteArrayOutputStream()
            document.writeTo(buffer)
            return buffer.toByteArray()
        } catch (ise: IllegalStateException) {
            if (isRobolectricRuntime() && ise.message?.contains("closed", ignoreCase = true) == true) {
                return null
            }
            throw ise
        } finally {
            runCatching { document.close() }
        }
    }

    private fun writeFallbackPdf14(pages: List<PdfPageSpec>, outputStream: OutputStream) {
        // Pure-Kotlin multi-page PDF 1.4 serializer used strictly when Robolectric 4.16.1
        // leaves android.graphics.pdf.PdfDocument unshadowed (nativeCreateDocument() == 0L).
        val pageCount = pages.size.coerceAtLeast(1)
        val fontObjId = 3
        val firstPageObjId = 4
        val pageIds = (0 until pageCount).map { firstPageObjId + it * 2 }
        val contentIds = (0 until pageCount).map { firstPageObjId + it * 2 + 1 }

        val objects = linkedMapOf<Int, ByteArray>()
        objects[1] = "<< /Type /Catalog /Pages 2 0 R >>".toByteArray(Charsets.US_ASCII)
        val kids = pageIds.joinToString(" ") { "$it 0 R" }
        objects[2] = "<< /Type /Pages /Count $pageCount /Kids [ $kids ] >>".toByteArray(Charsets.US_ASCII)
        objects[fontObjId] = "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>".toByteArray(Charsets.US_ASCII)

        for (index in 0 until pageCount) {
            val pageObjId = pageIds[index]
            val contentObjId = contentIds[index]
            val pageSpec = pages.getOrNull(index)
            val streamText = buildString {
                append("BT\n/F1 10 Tf\n36 800 Td\n14 TL\n")
                val lines = pageSpec?.plainTextLines?.take(45).orEmpty()
                for ((lineIdx, line) in lines.withIndex()) {
                    if (lineIdx > 0) append("T*\n")
                    append("<")
                    val utf16 = line.toByteArray(Charsets.UTF_16BE)
                    for (b in utf16) {
                        append(String.format(Locale.US, "%02X", b.toInt() and 0xFF))
                    }
                    append("> Tj\n")
                }
                append("ET\n")
            }
            val streamBytes = streamText.toByteArray(Charsets.US_ASCII)
            objects[pageObjId] = (
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PAGE_WIDTH $PAGE_HEIGHT] " +
                    "/Resources << /Font << /F1 $fontObjId 0 R >> >> " +
                    "/Contents $contentObjId 0 R >>"
                ).toByteArray(Charsets.US_ASCII)
            objects[contentObjId] = (
                "<< /Length ${streamBytes.size} >>\nstream\n" +
                    streamText +
                    "endstream"
                ).toByteArray(Charsets.US_ASCII)
        }

        val buffer = ByteArrayOutputStream()
        buffer.write("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n".toByteArray(Charsets.ISO_8859_1))

        val totalObjects = objects.size
        val offsets = IntArray(totalObjects + 1)
        for (objId in 1..totalObjects) {
            offsets[objId] = buffer.size()
            buffer.write("$objId 0 obj\n".toByteArray(Charsets.US_ASCII))
            buffer.write(objects.getValue(objId))
            buffer.write("\nendobj\n".toByteArray(Charsets.US_ASCII))
        }

        val xrefOffset = buffer.size()
        buffer.write("xref\n0 ${totalObjects + 1}\n".toByteArray(Charsets.US_ASCII))
        buffer.write("0000000000 65535 f \n".toByteArray(Charsets.US_ASCII))
        for (objId in 1..totalObjects) {
            val line = String.format(Locale.US, "%010d 00000 n \n", offsets[objId])
            buffer.write(line.toByteArray(Charsets.US_ASCII))
        }
        buffer.write(
            (
                "trailer\n<< /Size ${totalObjects + 1} /Root 1 0 R >>\n" +
                    "startxref\n$xrefOffset\n%%EOF\n"
                ).toByteArray(Charsets.US_ASCII),
        )
        outputStream.write(buffer.toByteArray())
    }

    private fun finalizeWithFooters(
        builders: List<PageBuilder>,
        captionPaint: TextPaint,
        language: AppLanguage = AppLanguage.PERSIAN,
    ): List<PdfPageSpec> {
        val total = builders.size
        return builders.map { builder ->
            val footerText = if (language == AppLanguage.PERSIAN) {
                "صفحه ${builder.pageNumber.toLong().toLocaleGroupedDigits(language)} از ${total.toLong().toLocaleGroupedDigits(language)}"
            } else {
                "Page ${builder.pageNumber.toLong().toLocaleGroupedDigits(language)} of ${total.toLong().toLocaleGroupedDigits(language)}"
            }
            val footerLayout = createLayout(footerText, captionPaint, CONTENT_WIDTH, language)
            val footerY = (PAGE_HEIGHT - MARGIN_BOTTOM + 8f).coerceAtMost(PAGE_HEIGHT - footerLayout.height - 8f)
            builder.addCommand(
                PdfDrawCommand.Line(
                    MARGIN_HORIZONTAL,
                    footerY - 6f,
                    PAGE_WIDTH - MARGIN_HORIZONTAL,
                    footerY - 6f,
                    COLOR_BORDER,
                    0.5f,
                ),
            )
            builder.addText(footerLayout, MARGIN_HORIZONTAL, footerY, footerText)
            PdfPageSpec(
                pageNumber = builder.pageNumber,
                commands = builder.commands.toList(),
                plainTextLines = builder.plainLines.toList(),
            )
        }
    }

    private fun createLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        language: AppLanguage = AppLanguage.PERSIAN,
    ): StaticLayout {
        val safeText = sanitizeEmDash(text)
        val wrapped = bidiFor(language).unicodeWrap(safeText)
        val direction = if (language == AppLanguage.PERSIAN) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR
        return StaticLayout.Builder
            .obtain(wrapped, 0, wrapped.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(direction)
            .setLineSpacing(0f, 1.1f)
            .setIncludePad(false)
            .build()
    }

    private fun formatDecimal(value: Double, language: AppLanguage = AppLanguage.PERSIAN): String {
        if (!value.isFinite()) return AppFormatters.formatDigits(0, language)
        val plain = BigDecimal.valueOf(value)
            .setScale(1, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
        val dotIndex = plain.indexOf('.')
        val intPart = if (dotIndex >= 0) plain.substring(0, dotIndex) else plain
        val fracPart = if (dotIndex >= 0) plain.substring(dotIndex + 1) else ""
        val groupSep = if (language == AppLanguage.PERSIAN) "٬" else ","
        val decSep = if (language == AppLanguage.PERSIAN) "٫" else "."
        val groupedInt = intPart.reversed().chunked(3).joinToString(groupSep).reversed().withLocaleDigits(language)
        return if (fracPart.isEmpty()) groupedInt else "$groupedInt$decSep${fracPart.withLocaleDigits(language)}"
    }

    private fun formatMillilitersAsLiters(
        volumeMl: BigInteger,
        language: AppLanguage = AppLanguage.PERSIAN,
    ): String {
        if (volumeMl <= BigInteger.ZERO) return AppFormatters.formatDigits(0, language)
        val liters = BigDecimal(volumeMl)
            .divide(BigDecimal.valueOf(1_000L), 1, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
        val dotIndex = liters.indexOf('.')
        val intPart = if (dotIndex >= 0) liters.substring(0, dotIndex) else liters
        val fracPart = if (dotIndex >= 0) liters.substring(dotIndex + 1) else ""
        val groupSep = if (language == AppLanguage.PERSIAN) "٬" else ","
        val decSep = if (language == AppLanguage.PERSIAN) "٫" else "."
        val groupedInt = intPart.reversed().chunked(3).joinToString(groupSep).reversed().withLocaleDigits(language)
        return if (fracPart.isEmpty()) groupedInt else "$groupedInt$decSep${fracPart.withLocaleDigits(language)}"
    }

    private class PageBuilder(val pageNumber: Int) {
        var cursorY: Float = MARGIN_TOP
        val commands = mutableListOf<PdfDrawCommand>()
        val plainLines = mutableListOf<String>()

        fun addCommand(command: PdfDrawCommand) {
            commands.add(command)
        }

        fun addText(layout: StaticLayout, x: Float, y: Float, plainText: String) {
            commands.add(PdfDrawCommand.TextBlock(layout, x, y))
            plainLines.add(sanitizeEmDash(plainText))
        }
    }

    companion object {
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        const val MARGIN_HORIZONTAL = 36f
        const val MARGIN_TOP = 36f
        const val MARGIN_BOTTOM = 42f
        val CONTENT_WIDTH: Int = PAGE_WIDTH - (MARGIN_HORIZONTAL * 2).toInt()
        private val CONTENT_BOTTOM_LIMIT: Float = PAGE_HEIGHT - MARGIN_BOTTOM - 16f

        private val COLOR_INK = Color.rgb(24, 28, 36)
        private val COLOR_MUTED = Color.rgb(92, 100, 114)
        private val COLOR_ACCENT = Color.rgb(22, 95, 138)
        private val COLOR_BORDER = Color.rgb(208, 214, 222)
        private val COLOR_SURFACE_TINT = Color.rgb(244, 247, 250)
        private val COLOR_HEADER_BG = Color.rgb(232, 238, 245)
        private val COLOR_ROW_ALT = Color.rgb(248, 250, 252)

        private fun sanitizeEmDash(text: String): String = text.replace("—", "-")

        private fun isRobolectricRuntime(): Boolean =
            Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
                runCatching { Class.forName("org.robolectric.RobolectricTestRunner") }.isSuccess
    }
}
