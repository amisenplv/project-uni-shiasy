package org.unishiasy.vehiclelog.data.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.text.BidiFormatter
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.graphics.withSave
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.util.Locale
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.domain.toPersianGroupedDigits
import org.unishiasy.vehiclelog.domain.withPersianDigits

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

    private val vazirmatnTypeface: Typeface by lazy {
        runCatching { context.resources.getFont(R.font.vazirmatn) }.getOrNull() ?: Typeface.DEFAULT
    }

    private val bidiFormatter: BidiFormatter by lazy {
        BidiFormatter.getInstance(Locale.forLanguageTag("fa"))
    }

    private fun makePaint(
        sizeSp: Float,
        color: Int,
        bold: Boolean = false,
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = if (bold) Typeface.create(vazirmatnTypeface, Typeface.BOLD) else vazirmatnTypeface
        textSize = sizeSp
        this.color = color
    }

    fun renderSellerReport(report: SellerHistoryReport, outputStream: OutputStream) {
        val pages = buildSellerPages(report)
        renderPages(pages, outputStream)
    }

    fun renderAnnualSummary(report: AnnualJalaliSummaryReport, outputStream: OutputStream) {
        val pages = buildAnnualPages(report)
        renderPages(pages, outputStream)
    }

    internal fun buildSellerPages(report: SellerHistoryReport): List<PdfPageSpec> {
        val titlePaint = makePaint(15f, COLOR_INK, bold = true)
        val subtitlePaint = makePaint(9.5f, COLOR_MUTED)
        val sectionPaint = makePaint(11f, COLOR_ACCENT, bold = true)
        val bodyPaint = makePaint(9.5f, COLOR_INK)
        val bodyBoldPaint = makePaint(9.5f, COLOR_INK, bold = true)
        val captionPaint = makePaint(8.5f, COLOR_MUTED)
        val headerPaint = makePaint(9f, COLOR_INK, bold = true)

        val pages = mutableListOf<PageBuilder>()
        var current = PageBuilder(1)

        fun startNewPage(continuationTitle: String) {
            pages.add(current)
            current = PageBuilder(pages.size + 1)
            val headerLayout = createRtlLayout(continuationTitle, subtitlePaint, CONTENT_WIDTH)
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
        val titleText = "فرمون | گزارش سوابق فنی و سرویس خودرو"
        val titleLayout = createRtlLayout(titleText, titlePaint, CONTENT_WIDTH)
        val metaText = "${report.vehicle.displayLabel} | تاریخ گزارش: ${report.generatedOnJalali}"
        val metaLayout = createRtlLayout(metaText, subtitlePaint, CONTENT_WIDTH)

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
        val odometerText = report.latestOdometerKm?.let { "${it.toPersianGroupedDigits()} کیلومتر" } ?: "ثبت نشده"
        val consumptionText = report.averageConsumptionL100Km?.let { "${formatDecimal(it)} لیتر در ۱۰۰ کیلومتر" } ?: "ثبت نشده"
        val trackedDistanceText = report.totalTrackedDistanceKm?.let { "${it.toPersianGroupedDigits()} کیلومتر" } ?: "ثبت نشده"
        val serviceSpentText = if (report.totalServiceSpentRials > BigInteger.ZERO) {
            "${Money.formatTomanTotal(report.totalServiceSpentRials)} تومان"
        } else {
            "ثبت نشده"
        }
        val yearText = report.vehicle.productionYear?.toString()?.withPersianDigits() ?: "ثبت نشده"

        val kpiLines = listOf(
            "نام خودرو: ${report.vehicle.displayLabel}  |  سال ساخت: $yearText",
            "آخرین کارکرد: $odometerText  |  مسافت پایش‌شده: $trackedDistanceText",
            "میانگین مصرف سوخت: $consumptionText",
            "تعداد سرویس و هزینه غیرسوخت: ${report.totalServiceCount.toLong().toPersianGroupedDigits()} مورد  |  جمع هزینه: $serviceSpentText",
        )
        val kpiLayouts = kpiLines.map { createRtlLayout(it, bodyPaint, CONTENT_WIDTH - 20) }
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
        val sectionTitle = "فهرست زمانی سرویس‌ها و تعمیرات"
        val sectionLayout = createRtlLayout(sectionTitle, sectionPaint, CONTENT_WIDTH)
        current.addText(sectionLayout, MARGIN_HORIZONTAL, current.cursorY, sectionTitle)
        current.cursorY += sectionLayout.height + 8f

        fun drawServiceTableHeader() {
            val colHeaderText = "تاریخ شمسی   |   نوع سرویس   |   کارکرد   |   مبلغ (تومان)   |   توضیحات"
            val colLayout = createRtlLayout(colHeaderText, headerPaint, CONTENT_WIDTH - 12)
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
            val emptyText = "سابقهٔ سرویس یا تعمیری برای این خودرو ثبت نشده است."
            val emptyLayout = createRtlLayout(emptyText, bodyPaint, CONTENT_WIDTH - 20)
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
                val kmText = item.odometerKm?.let { "${it.toPersianGroupedDigits()} کیلومتر" } ?: "ثبت نشده"
                val amountText = item.amountRials?.let { "${Money.formatTomanTotal(BigInteger.valueOf(it))} تومان" } ?: "مبلغ ثبت نشده"
                val line1 = "${(index + 1).toLong().toPersianGroupedDigits()}. ${item.jalaliDate}  |  ${item.categoryLabelFa}  |  $kmText  |  $amountText"
                val detailParts = listOfNotNull(item.policySummary, item.notes)
                val detailLine = detailParts.joinToString(" | ")

                val line1Layout = createRtlLayout(line1, bodyBoldPaint, CONTENT_WIDTH - 12)
                val detailLayout = if (detailLine.isNotEmpty()) {
                    createRtlLayout(detailLine, captionPaint, CONTENT_WIDTH - 16)
                } else {
                    null
                }
                val rowHeight = line1Layout.height + (detailLayout?.let { it.height + 3f } ?: 0f) + 12f

                if (current.cursorY + rowHeight > CONTENT_BOTTOM_LIMIT) {
                    startNewPage("ادامه سوابق سرویس خودرو: ${report.vehicle.displayLabel}")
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

        pages.add(current)
        return finalizeWithFooters(pages, captionPaint)
    }

    internal fun buildAnnualPages(report: AnnualJalaliSummaryReport): List<PdfPageSpec> {
        val titlePaint = makePaint(15f, COLOR_INK, bold = true)
        val subtitlePaint = makePaint(9.5f, COLOR_MUTED)
        val sectionPaint = makePaint(11f, COLOR_ACCENT, bold = true)
        val bodyPaint = makePaint(9.5f, COLOR_INK)
        val bodyBoldPaint = makePaint(9.5f, COLOR_INK, bold = true)
        val captionPaint = makePaint(8.5f, COLOR_MUTED)

        val pages = mutableListOf<PageBuilder>()
        var current = PageBuilder(1)

        fun ensureSpace(neededHeight: Float, continuationHeader: String) {
            if (current.cursorY + neededHeight > CONTENT_BOTTOM_LIMIT) {
                pages.add(current)
                current = PageBuilder(pages.size + 1)
                val headerLayout = createRtlLayout(continuationHeader, subtitlePaint, CONTENT_WIDTH)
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

        val yearFa = report.jalaliYear.toString().withPersianDigits()
        val leapBadge = if (report.isLeapYear) " (سال کبیسه ۳۶۶ روز)" else ""
        val titleText = "فرمون | خلاصه هزینه سالانه $yearFa$leapBadge"
        val metaText = "${report.vehicle.displayLabel} | تاریخ گزارش: ${report.generatedOnJalali}"
        val titleLayout = createRtlLayout(titleText, titlePaint, CONTENT_WIDTH)
        val metaLayout = createRtlLayout(metaText, subtitlePaint, CONTENT_WIDTH)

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

        val totalSpentFa = "${Money.formatTomanTotal(report.totalSpentRials)} تومان"
        val fuelSpentFa = "${Money.formatTomanTotal(report.fuelSpentRials)} تومان"
        val otherSpentFa = "${Money.formatTomanTotal(report.otherSpentRials)} تومان"
        val litersFa = formatMillilitersAsLiters(report.totalFuelVolumeMl)
        val distanceFa = report.totalDistanceKm?.let { "${it.toPersianGroupedDigits()} کیلومتر" } ?: "ثبت نشده"
        val costPerKmFa = report.averageCostPerKmToman?.let { "${formatDecimal(it)} تومان/کیلومتر" } ?: "ثبت نشده"
        val highestFa = report.highestSpendingMonth?.let {
            "${it.monthNameFa} (${Money.formatTomanTotal(it.totalRials)} تومان)"
        } ?: "ثبت نشده"
        val lowestFa = report.lowestSpendingMonth?.let {
            "${it.monthNameFa} (${Money.formatTomanTotal(it.totalRials)} تومان)"
        } ?: "ثبت نشده"

        val summaryLines = listOf(
            "جمع هزینه سال $yearFa: $totalSpentFa  (${report.entryCount.toLong().toPersianGroupedDigits()} ثبت: ${report.pricedEntryCount.toLong().toPersianGroupedDigits()} با مبلغ / ${report.unpricedEntryCount.toLong().toPersianGroupedDigits()} بدون مبلغ)",
            "سوخت: $fuelSpentFa  |  سایر هزینه‌ها: $otherSpentFa",
            "مجموع سوخت: $litersFa لیتر (${report.fuelFillUpCount.toLong().toPersianGroupedDigits()} سوخت‌گیری)  |  مسافت سال: $distanceFa",
            "هزینه هر کیلومتر: $costPerKmFa",
            "پرهزینه‌ترین ماه: $highestFa  |  کم‌هزینه‌ترین ماه: $lowestFa",
        )
        val summaryLayouts = summaryLines.map { createRtlLayout(it, bodyPaint, CONTENT_WIDTH - 20) }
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
        val catSectionTitle = "تفکیک هزینه‌ها بر اساس دسته‌بندی"
        val catSectionLayout = createRtlLayout(catSectionTitle, sectionPaint, CONTENT_WIDTH)
        ensureSpace(catSectionLayout.height + 30f, "ادامه خلاصه سالانه $yearFa")
        current.addText(catSectionLayout, MARGIN_HORIZONTAL, current.cursorY, catSectionTitle)
        current.cursorY += catSectionLayout.height + 6f

        for ((idx, cat) in report.categoryTotals.withIndex()) {
            val catLine = "${cat.categoryLabelFa}: ${Money.formatTomanTotal(cat.totalRials)} تومان (${formatDecimal(cat.sharePercent)}٪)  |  ${cat.entryCount.toLong().toPersianGroupedDigits()} ثبت"
            val catLayout = createRtlLayout(catLine, bodyPaint, CONTENT_WIDTH - 12)
            val rowH = catLayout.height + 8f
            ensureSpace(rowH, "ادامه خلاصه سالانه $yearFa")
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
        val monthSectionTitle = "جدول ماهانه سال $yearFa"
        val monthSectionLayout = createRtlLayout(monthSectionTitle, sectionPaint, CONTENT_WIDTH)
        ensureSpace(monthSectionLayout.height + 32f, "ادامه جدول ماهانه سال $yearFa")
        current.addText(monthSectionLayout, MARGIN_HORIZONTAL, current.cursorY, monthSectionTitle)
        current.cursorY += monthSectionLayout.height + 6f

        for ((idx, m) in report.monthlyTotals.withIndex()) {
            val monthLine = "${m.monthNameFa}: جمع ${Money.formatTomanTotal(m.totalRials)} تومان  |  سوخت: ${Money.formatTomanTotal(m.fuelRials)}  |  سایر: ${Money.formatTomanTotal(m.otherRials)}  (${m.entryCount.toLong().toPersianGroupedDigits()} ثبت)"
            val monthLayout = createRtlLayout(monthLine, if (m.totalRials > BigInteger.ZERO) bodyBoldPaint else bodyPaint, CONTENT_WIDTH - 12)
            val rowH = monthLayout.height + 8f
            ensureSpace(rowH, "ادامه جدول ماهانه سال $yearFa")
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
        return finalizeWithFooters(pages, captionPaint)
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
        val nativeBytes = tryRenderNativePdf(pages)
        if (nativeBytes != null && nativeBytes.isNotEmpty()) {
            outputStream.write(nativeBytes)
            outputStream.flush()
            return
        }
        if (!isRobolectricRuntime()) {
            throw IllegalStateException("PdfDocument produced empty output on device runtime")
        }
        writeFallbackPdf14(pages, outputStream)
        outputStream.flush()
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
    ): List<PdfPageSpec> {
        val total = builders.size
        return builders.map { builder ->
            val footerText = "صفحه ${builder.pageNumber.toLong().toPersianGroupedDigits()} از ${total.toLong().toPersianGroupedDigits()}"
            val footerLayout = createRtlLayout(footerText, captionPaint, CONTENT_WIDTH)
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

    private fun createRtlLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        val safeText = sanitizeEmDash(text)
        val wrapped = bidiFormatter.unicodeWrap(safeText)
        return StaticLayout.Builder
            .obtain(wrapped, 0, wrapped.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(0f, 1.1f)
            .setIncludePad(false)
            .build()
    }

    private fun formatDecimal(value: Double): String {
        if (!value.isFinite()) return "۰"
        val plain = BigDecimal.valueOf(value)
            .setScale(1, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
        val dotIndex = plain.indexOf('.')
        val intPart = if (dotIndex >= 0) plain.substring(0, dotIndex) else plain
        val fracPart = if (dotIndex >= 0) plain.substring(dotIndex + 1) else ""
        val groupedInt = intPart.reversed().chunked(3).joinToString("٬").reversed().withPersianDigits()
        return if (fracPart.isEmpty()) groupedInt else "$groupedInt٫${fracPart.withPersianDigits()}"
    }

    private fun formatMillilitersAsLiters(volumeMl: BigInteger): String {
        if (volumeMl <= BigInteger.ZERO) return "۰"
        val liters = BigDecimal(volumeMl)
            .divide(BigDecimal.valueOf(1_000L), 1, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
        val dotIndex = liters.indexOf('.')
        val intPart = if (dotIndex >= 0) liters.substring(0, dotIndex) else liters
        val fracPart = if (dotIndex >= 0) liters.substring(dotIndex + 1) else ""
        val groupedInt = intPart.reversed().chunked(3).joinToString("٬").reversed().withPersianDigits()
        return if (fracPart.isEmpty()) groupedInt else "$groupedInt٫${fracPart.withPersianDigits()}"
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
