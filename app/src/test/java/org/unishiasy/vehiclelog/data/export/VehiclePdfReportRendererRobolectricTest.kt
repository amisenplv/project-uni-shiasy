package org.unishiasy.vehiclelog.data.export

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Looper
import android.os.ParcelFileDescriptor
import androidx.room.Room
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import org.unishiasy.vehiclelog.data.EntryInput
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.OdometerInput
import org.unishiasy.vehiclelog.data.VehicleInput
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.VehicleSaveResult
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.JalaliDates

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VehiclePdfReportRendererRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: VehicleDatabase
    private lateinit var vehicleRepo: VehicleRepository
    private lateinit var ledgerRepo: LedgerRepository
    private val tempFiles = mutableListOf<File>()

    private val fixedToday = LocalDate.of(2026, 4, 10) // 1405/01/21
    private val fixedClock = Clock.fixed(Instant.parse("2026-04-10T09:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        vehicleRepo = VehicleRepository(db.vehicleDao())
        ledgerRepo = LedgerRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
        tempFiles.forEach { it.delete() }
    }

    @Test
    fun sellerReportBuilderIsolatesVehicleAndSortsServiceLogsAscending() {
        val v1 = VehicleEntity("v1", "car", "دنا پلاس توربو", productionYear = 1403, productionYearCalendar = "solar_hijri")
        val entries = listOf(
            HistoryEntry("fuel-1", "v1", "fuel", "2026-03-21", 100L, null, 1_200_000L, 40_000L, 10_000L, isFullTank = true),
            HistoryEntry("fuel-2", "v1", "fuel", "2026-03-25", 200L, null, 1_200_000L, 40_000L, 10_500L, isFullTank = true),
            HistoryEntry("svc-late", "v1", "repair", "2026-04-02", 400L, "لنت جلو", 12_000_000L, null, 10_800L),
            HistoryEntry("svc-early", "v1", "oil_change", "2026-03-28", 300L, "روغن ۵W۳۰", 6_500_000L, null, 10_600L),
            HistoryEntry("other-veh", "v2", "repair", "2026-04-03", 500L, "خودروی دیگر", 9_000_000L, null, 20_000L),
        )
        val readings = listOf(
            OdometerReadingEntity("r1", "v1", "2026-03-21", 10_000L, "fuel-1"),
            OdometerReadingEntity("r2", "v1", "2026-03-25", 10_500L, "fuel-2"),
            OdometerReadingEntity("r3", "v1", "2026-03-28", 10_600L, "svc-early"),
            OdometerReadingEntity("r4", "v1", "2026-04-02", 10_800L, "svc-late"),
            OdometerReadingEntity("r5", "v2", "2026-04-03", 20_000L, "other-veh"),
        )

        val report = VehicleReportBuilder.buildSellerHistoryReport(v1, entries, readings, fixedToday)

        assertEquals(2, report.totalServiceCount)
        assertEquals(listOf("svc-early", "svc-late"), report.serviceLogs.map { it.id })
        assertEquals(10_800L, report.latestOdometerKm)
        assertEquals(8.0, report.averageConsumptionL100Km!!, 0.01)
        assertEquals(800L, report.totalTrackedDistanceKm)
        assertEquals(BigInteger.valueOf(18_500_000L), report.totalServiceSpentRials)
    }

    @Test
    fun annualReportHandlesLeapEsfand30AllSevenCategoriesAndBigIntegerTotals() {
        val v1 = VehicleEntity("v1", "car", "سمند سورن")
        val leapEsfand30 = JalaliDates.toLocalDate(1403, 12, 30)!!.toString()
        val entries = listOf(
            HistoryEntry("f1", "v1", "fuel", JalaliDates.toLocalDate(1403, 1, 15)!!.toString(), 10L, null, 1_500_000L, 50_000L, 10_000L),
            HistoryEntry("f2", "v1", "fuel", leapEsfand30, 20L, null, 1_500_000L, 50_000L, 12_000L),
            HistoryEntry("o1", "v1", "oil_change", JalaliDates.toLocalDate(1403, 2, 10)!!.toString(), 30L, null, 5_000_000L, null, null),
            HistoryEntry("r1", "v1", "repair", JalaliDates.toLocalDate(1403, 3, 10)!!.toString(), 40L, null, Long.MAX_VALUE / 2, null, null),
            HistoryEntry("i1", "v1", "insurance", JalaliDates.toLocalDate(1403, 4, 10)!!.toString(), 50L, null, Long.MAX_VALUE / 2, null, null),
            HistoryEntry("w1", "v1", "wash", JalaliDates.toLocalDate(1403, 5, 10)!!.toString(), 60L, null, 1_000_000L, null, null),
            HistoryEntry("p1", "v1", "parts", JalaliDates.toLocalDate(1403, 6, 10)!!.toString(), 70L, null, null, null, null),
            HistoryEntry("x1", "v1", "other", JalaliDates.toLocalDate(1403, 7, 10)!!.toString(), 80L, null, 2_000_000L, null, null),
            HistoryEntry("y-1405", "v1", "wash", "2026-03-25", 90L, null, 9_999_999L, null, null),
        )
        val readings = listOf(
            OdometerReadingEntity("rd1", "v1", JalaliDates.toLocalDate(1403, 1, 15)!!.toString(), 10_000L, "f1"),
            OdometerReadingEntity("rd2", "v1", leapEsfand30, 12_000L, "f2"),
            OdometerReadingEntity("rd3", "v1", JalaliDates.toLocalDate(1403, 12, 30)!!.toString(), 12_500L, null),
        )

        val report = VehicleReportBuilder.buildAnnualJalaliSummaryReport(v1, 1403, entries, readings, fixedToday)

        assertTrue(report.isLeapYear)
        assertEquals(8, report.entryCount)
        assertEquals(7, report.pricedEntryCount)
        assertEquals(1, report.unpricedEntryCount)
        assertEquals(2, report.fuelFillUpCount)
        assertEquals(BigInteger.valueOf(100_000L), report.totalFuelVolumeMl)
        assertEquals(2_500L, report.totalDistanceKm)
        assertTrue(report.totalSpentRials > BigInteger.valueOf(Long.MAX_VALUE))
        assertEquals(7, report.categoryTotals.size)
        assertEquals(12, report.monthlyTotals.size)
        assertEquals(12, report.monthlyTotals.last().month.month)
        assertTrue(report.highestSpendingMonth != null)
        assertTrue(report.lowestSpendingMonth != null)
        assertTrue(report.averageCostPerKmToman!! > 0.0)
    }

    @Test
    fun sellerPdfPaginatesAcross35EntriesAndDrawsStaticLayoutCleanly() {
        val v1 = VehicleEntity("v1", "car", "پژو ۴۰۵ طولانی")
        val entries = (1..35).map { idx ->
            HistoryEntry(
                id = "svc-$idx",
                vehicleId = "v1",
                category = if (idx % 2 == 0) "oil_change" else "repair",
                occurredOn = fixedToday.minusDays((36 - idx).toLong()).toString(),
                createdAtEpochMillis = 1_000L + idx,
                notes = "گزارش سرویس دوره‌ای شماره $idx با توضیحات کامل فنی خودرو",
                amountRials = 3_000_000L + idx * 100_000L,
                fuelVolumeMl = null,
                linkedOdometerKm = 50_000L + idx * 250L,
            )
        }
        val report = VehicleReportBuilder.buildSellerHistoryReport(v1, entries, emptyList(), fixedToday)
        val renderer = VehiclePdfReportRenderer(context)

        val pages = renderer.buildSellerPages(report)
        assertTrue("Expected multi-page pagination for 35 service rows, got ${pages.size}", pages.size >= 2)
        for (page in pages) {
            assertFalse(page.plainTextLines.any { it.contains("—") })
            for (cmd in page.commands) {
                when (cmd) {
                    is PdfDrawCommand.TextBlock -> {
                        assertTrue(cmd.y >= VehiclePdfReportRenderer.MARGIN_TOP - 1f)
                        assertTrue(
                            "Text block exceeds page height: ${cmd.y + cmd.layout.height}",
                            cmd.y + cmd.layout.height <= VehiclePdfReportRenderer.PAGE_HEIGHT - 4f,
                        )
                    }
                    is PdfDrawCommand.Rect -> assertTrue(cmd.bottom <= VehiclePdfReportRenderer.PAGE_HEIGHT)
                    is PdfDrawCommand.Line -> assertTrue(cmd.yEnd <= VehiclePdfReportRenderer.PAGE_HEIGHT)
                }
            }
        }

        // Verify StaticLayout + Canvas drawing on Robolectric bitmap does not crash
        val bmp = Bitmap.createBitmap(VehiclePdfReportRenderer.PAGE_WIDTH, VehiclePdfReportRenderer.PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        renderer.drawPageOnCanvas(canvas, pages.first())

        val pdfOut = ByteArrayOutputStream()
        renderer.renderSellerReport(report, pdfOut)
        assertValidPdfBytes(pdfOut.toByteArray())
    }

    @Test
    fun rendersValidPdfBytesForEmptyFuelOnlyAndAnnualSparseCases() {
        val renderer = VehiclePdfReportRenderer(context)
        val v1 = VehicleEntity("v1", "car", "خودرو تست")

        // Empty seller report
        val emptySeller = VehicleReportBuilder.buildSellerHistoryReport(v1, emptyList(), emptyList(), fixedToday)
        val out1 = ByteArrayOutputStream().also { renderer.renderSellerReport(emptySeller, it) }
        assertValidPdfBytes(out1.toByteArray())

        // Fuel-only seller report
        val fuelEntries = listOf(
            HistoryEntry("f1", "v1", "fuel", "2026-04-01", 10L, null, 1_200_000L, 40_000L, 10_000L),
        )
        val fuelSeller = VehicleReportBuilder.buildSellerHistoryReport(v1, fuelEntries, emptyList(), fixedToday)
        val out2 = ByteArrayOutputStream().also { renderer.renderSellerReport(fuelSeller, it) }
        assertValidPdfBytes(out2.toByteArray())

        // Empty year annual report
        val emptyAnnual = VehicleReportBuilder.buildAnnualJalaliSummaryReport(v1, 1404, fuelEntries, emptyList(), fixedToday)
        val out3 = ByteArrayOutputStream().also { renderer.renderAnnualSummary(emptyAnnual, it) }
        assertValidPdfBytes(out3.toByteArray())
    }

    @Test
    fun repositoryExportsEndToEndViaSafUriOffMainThreadAndHandlesErrors() = runBlocking {
        val created = vehicleRepo.create(VehicleInput(displayLabel = "پژو پارس"))
        val vehicleId = (created as VehicleSaveResult.Created).id
        ledgerRepo.create(
            UUID.randomUUID(),
            1_000L,
            EntryInput(vehicleId, "fuel", "2026-04-01", 1_200_000L, "40", "سوخت"),
            kilometers = 20_000L,
        )
        ledgerRepo.create(
            UUID.randomUUID(),
            2_000L,
            EntryInput(vehicleId, "oil_change", "2026-04-05", 5_000_000L, null, "تعویض روغن"),
            kilometers = 20_300L,
        )
        ledgerRepo.createStandaloneReading(
            UUID.randomUUID(),
            OdometerInput(vehicleId, "2026-04-09", 20_700L),
        )

        val mainThread = Looper.getMainLooper().thread
        assertEquals(mainThread, Thread.currentThread())
        val ioThreads = CopyOnWriteArrayList<Thread>()
        val computeThreads = CopyOnWriteArrayList<Thread>()
        val openFileThreads = CopyOnWriteArrayList<Thread>()
        val trackingIoDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                Dispatchers.IO.dispatch(context) {
                    ioThreads.add(Thread.currentThread())
                    block.run()
                }
            }
        }
        val trackingComputeDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                Dispatchers.Default.dispatch(context) {
                    computeThreads.add(Thread.currentThread())
                    block.run()
                }
            }
        }
        val repo = ReportExportRepository(
            context = context,
            vehicleRepository = vehicleRepo,
            ledgerRepository = ledgerRepo,
            clock = fixedClock,
            ioDispatcher = trackingIoDispatcher,
            computeDispatcher = trackingComputeDispatcher,
        )

        // Canceled / invalid scheme / missing vehicle
        assertEquals(ExportOutcome.Canceled, repo.exportFullLedgerCsv(vehicleId, null))
        assertEquals(ExportOutcome.FileUnavailable, repo.exportFullLedgerCsv(vehicleId, Uri.parse("file:///tmp/bad.csv")))
        assertEquals(
            ExportOutcome.VehicleNotFound,
            repo.exportSellerHistoryPdf("missing-id", Uri.parse("content://org.unishiasy.vehiclelog.test.export/missing.pdf")),
        )

        // Register ContentProvider SAF target
        val authority = "org.unishiasy.vehiclelog.test.export"
        val outFile = File(context.filesDir, "repo-test-${UUID.randomUUID()}.bin").also { tempFiles.add(it) }
        val provider = object : ContentProvider() {
            override fun onCreate() = true
            override fun query(u: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
            override fun getType(u: Uri) = "application/octet-stream"
            override fun insert(u: Uri, v: ContentValues?): Uri? = null
            override fun delete(u: Uri, s: String?, a: Array<out String>?) = 0
            override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
            override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
                openFileThreads.add(Thread.currentThread())
                return ParcelFileDescriptor.open(
                    outFile,
                    ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE or ParcelFileDescriptor.MODE_READ_WRITE,
                )
            }
        }
        provider.attachInfo(context, ProviderInfo().apply { this.authority = authority })
        ShadowContentResolver.registerProviderInternal(authority, provider)

        val cacheBefore = context.cacheDir.listFiles()?.toSet().orEmpty()
        val sellerUri = Uri.parse("content://$authority/seller.pdf")
        val sellerOutcome = repo.exportSellerHistoryPdf(vehicleId, sellerUri)
        assertEquals(ExportOutcome.Success(ReportExportType.SELLER_MAINTENANCE_PDF, 1), sellerOutcome)
        assertValidPdfBytes(outFile.readBytes())

        val annualUri = Uri.parse("content://$authority/annual.pdf")
        val annualOutcome = repo.exportAnnualSummaryPdf(vehicleId, 1405, annualUri)
        assertEquals(ExportOutcome.Success(ReportExportType.ANNUAL_JALALI_SUMMARY_PDF, 2), annualOutcome)
        assertValidPdfBytes(outFile.readBytes())

        val csvUri = Uri.parse("content://$authority/ledger.csv")
        val csvOutcome = repo.exportFullLedgerCsv(vehicleId, csvUri)
        assertEquals(ExportOutcome.Success(ReportExportType.FULL_LEDGER_CSV, 2), csvOutcome)
        val csvBytes = outFile.readBytes()
        assertEquals(0xEF.toByte(), csvBytes[0])
        assertTrue(String(csvBytes, 3, csvBytes.size - 3, Charsets.UTF_8).contains("تعویض روغن"))

        val cacheAfter = context.cacheDir.listFiles()?.toSet().orEmpty()
        assertEquals("Repository must not leave temp files in cacheDir", cacheBefore, cacheAfter)
        assertEquals(3, openFileThreads.size)
        openFileThreads.forEach { thread ->
            assertNotEquals("SAF openFile must execute off the main thread", mainThread, thread)
        }
        assertTrue("Expected IO dispatcher executions", ioThreads.isNotEmpty())
        ioThreads.forEach { thread ->
            assertNotEquals("IO dispatcher work must execute off the main thread", mainThread, thread)
        }
        assertTrue("Expected compute dispatcher executions", computeThreads.isNotEmpty())
        computeThreads.forEach { thread ->
            assertNotEquals("Compute dispatcher work must execute off the main thread", mainThread, thread)
        }
    }

    @Test
    fun availableJalaliYearsIsolatesTargetVehicleIdAcrossEntriesAndReadings() {
        val entries = listOf(
            HistoryEntry("e1", "v1", "fuel", JalaliDates.toLocalDate(1402, 5, 10)!!.toString(), 10L, null, 1_000_000L, 40_000L, 10_000L),
            HistoryEntry("e2", "v2", "repair", JalaliDates.toLocalDate(1399, 3, 15)!!.toString(), 20L, null, 2_000_000L, null, null),
        )
        val readings = listOf(
            OdometerReadingEntity("r1", "v1", JalaliDates.toLocalDate(1401, 11, 20)!!.toString(), 5_000L, null),
            OdometerReadingEntity("r2", "v2", JalaliDates.toLocalDate(1398, 7, 1)!!.toString(), 80_000L, null),
        )

        val years = VehicleReportBuilder.availableJalaliYears(
            entries = entries,
            readings = readings,
            today = fixedToday,
            targetVehicleId = "v1",
        )

        assertEquals(listOf(1405, 1404, 1402, 1401), years)
    }

    @Test
    fun sanitizesEmDashInUserInputsAcrossSellerAnnualPlainLinesStaticLayoutsAndFallbackPdf() {
        val v1 = VehicleEntity("v1", "car", "سمند — LX", productionYear = 1402, productionYearCalendar = "solar_hijri")
        val baseDate = fixedToday.minusDays(20) // 1405/01/01 — keeps all entries in Jalali year 1405
        val entries = (1..35).map { idx ->
            when (idx) {
                1 -> HistoryEntry(
                    id = "ins-1",
                    vehicleId = "v1",
                    category = "insurance",
                    occurredOn = baseDate.toString(),
                    createdAtEpochMillis = 1_000L + idx,
                    notes = "بیمه‌نامه — سالانه",
                    amountRials = 15_000_000L,
                    fuelVolumeMl = null,
                    linkedOdometerKm = 40_000L,
                    policyType = "third_party",
                    policyInsurer = "بیمه — ایران",
                    policyExpiresOn = "2027-04-01",
                )
                2 -> HistoryEntry(
                    id = "rep-2",
                    vehicleId = "v1",
                    category = "repair",
                    occurredOn = baseDate.plusDays(1).toString(),
                    createdAtEpochMillis = 1_000L + idx,
                    notes = "تعویض لنت — جلو",
                    amountRials = 6_500_000L,
                    fuelVolumeMl = null,
                    linkedOdometerKm = 40_250L,
                )
                else -> HistoryEntry(
                    id = "svc-$idx",
                    vehicleId = "v1",
                    category = if (idx % 2 == 0) "oil_change" else "parts",
                    occurredOn = baseDate.plusDays((idx % 20).toLong()).toString(),
                    createdAtEpochMillis = 1_000L + idx,
                    notes = "سرویس دوره‌ای — شماره $idx",
                    amountRials = 2_000_000L,
                    fuelVolumeMl = null,
                    linkedOdometerKm = 40_250L + idx * 100L,
                )
            }
        }
        val renderer = VehiclePdfReportRenderer(context)

        // 1. Seller History PDF: plainTextLines, StaticLayout commands, continuation header, and fallback PDF 1.4
        val sellerReport = VehicleReportBuilder.buildSellerHistoryReport(v1, entries, emptyList(), fixedToday)
        val sellerPages = renderer.buildSellerPages(sellerReport)
        assertTrue("Expected multi-page Seller PDF, got ${sellerPages.size}", sellerPages.size >= 2)
        for (page in sellerPages) {
            assertFalse(page.plainTextLines.any { it.contains("—") })
            page.commands.filterIsInstance<PdfDrawCommand.TextBlock>().forEach { block ->
                assertFalse(block.layout.text.toString().contains("—"))
            }
        }
        val sellerAllLines = sellerPages.flatMap { it.plainTextLines }
        assertTrue(sellerPages.first().plainTextLines.any { it.contains("سمند - LX") })
        assertTrue(sellerPages[1].plainTextLines.any { it.contains("ادامه سوابق سرویس خودرو: سمند - LX") })
        assertTrue(sellerAllLines.any { it.contains("بیمه - ایران") })
        assertTrue(sellerAllLines.any { it.contains("تعویض لنت - جلو") })

        val sellerPdfBytes = ByteArrayOutputStream().also { renderer.renderSellerReport(sellerReport, it) }.toByteArray()
        assertValidPdfBytes(sellerPdfBytes)
        val sellerDecodedHexLines = decodePdf14HexStrings(sellerPdfBytes)
        assertTrue(sellerDecodedHexLines.isNotEmpty())
        assertFalse(sellerDecodedHexLines.any { it.contains("—") })
        assertTrue(sellerDecodedHexLines.any { it.contains("سمند - LX") })
        assertTrue(sellerDecodedHexLines.any { it.contains("ادامه سوابق سرویس خودرو: سمند - LX") })
        assertTrue(sellerDecodedHexLines.any { it.contains("بیمه - ایران") })
        assertTrue(sellerDecodedHexLines.any { it.contains("تعویض لنت - جلو") })

        // 2. Annual Jalali Summary PDF: plainTextLines, StaticLayout commands, and fallback PDF 1.4
        val annualReport = VehicleReportBuilder.buildAnnualJalaliSummaryReport(v1, 1405, entries, emptyList(), fixedToday)
        val annualPages = renderer.buildAnnualPages(annualReport)
        assertTrue(annualPages.isNotEmpty())
        for (page in annualPages) {
            assertFalse(page.plainTextLines.any { it.contains("—") })
            page.commands.filterIsInstance<PdfDrawCommand.TextBlock>().forEach { block ->
                assertFalse(block.layout.text.toString().contains("—"))
            }
        }
        assertTrue(annualPages.first().plainTextLines.any { it.contains("سمند - LX") })

        val annualPdfBytes = ByteArrayOutputStream().also { renderer.renderAnnualSummary(annualReport, it) }.toByteArray()
        assertValidPdfBytes(annualPdfBytes)
        val annualDecodedHexLines = decodePdf14HexStrings(annualPdfBytes)
        assertTrue(annualDecodedHexLines.isNotEmpty())
        assertFalse(annualDecodedHexLines.any { it.contains("—") })
        assertTrue(annualDecodedHexLines.any { it.contains("سمند - LX") })
    }

    private fun decodePdf14HexStrings(pdfBytes: ByteArray): List<String> {
        val ascii = String(pdfBytes, Charsets.US_ASCII)
        return Regex("<([0-9A-Fa-f]+)>\\s*Tj")
            .findAll(ascii)
            .map { match ->
                val hex = match.groupValues[1]
                val bytes = ByteArray(hex.length / 2) { i ->
                    hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                }
                String(bytes, Charsets.UTF_16BE)
            }
            .toList()
    }

    private fun assertValidPdfBytes(bytes: ByteArray) {
        assertTrue("PDF byte length must be > 100, was ${bytes.size}", bytes.size > 100)
        val header = String(bytes.copyOfRange(0, 5), Charsets.US_ASCII)
        assertEquals("%PDF-", header)
        val tail = String(bytes.copyOfRange(maxOf(0, bytes.size - 64), bytes.size), Charsets.US_ASCII)
        assertTrue("PDF must end with %%EOF, tail=$tail", tail.contains("%%EOF"))
    }
}
