package org.unishiasy.vehiclelog.ui.tools

import android.app.Activity
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import org.robolectric.shadows.ShadowLooper
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.EntryInput
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.VehicleInput
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.VehicleSaveResult
import org.unishiasy.vehiclelog.data.export.ReportExportRepository
import org.unishiasy.vehiclelog.data.export.ReportExportType
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReportsExportRobolectricTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private lateinit var context: Context
    private lateinit var db: VehicleDatabase
    private lateinit var vehicleRepo: VehicleRepository
    private lateinit var ledgerRepo: LedgerRepository
    private lateinit var exportRepo: ReportExportRepository
    private val tempFiles = mutableListOf<File>()

    private val fixedClock = Clock.fixed(Instant.parse("2026-04-10T09:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        context = compose.activity.applicationContext
        db = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        vehicleRepo = VehicleRepository(db.vehicleDao())
        ledgerRepo = LedgerRepository(db)
        exportRepo = ReportExportRepository(context, vehicleRepo, ledgerRepo, clock = fixedClock)
    }

    @After
    fun tearDown() {
        db.close()
        tempFiles.forEach { it.delete() }
    }

    private fun createVm(
        handle: SavedStateHandle? = null,
        computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    ) = ReportsExportViewModel(
        exportRepository = exportRepo,
        vehicleRepository = vehicleRepo,
        ledgerRepository = ledgerRepo,
        resolver = context.contentResolver,
        clock = fixedClock,
        savedStateHandle = handle,
        computeDispatcher = computeDispatcher,
    )

    private fun registerExportProvider(
        authority: String,
        fileProvider: () -> File,
    ) {
        val provider = object : ContentProvider() {
            override fun onCreate() = true
            override fun query(u: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
            override fun getType(u: Uri) = "application/octet-stream"
            override fun insert(u: Uri, v: ContentValues?): Uri? = null
            override fun delete(u: Uri, s: String?, a: Array<out String>?) = 0
            override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
            override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
                ParcelFileDescriptor.open(
                    fileProvider(),
                    ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE or ParcelFileDescriptor.MODE_READ_WRITE,
                )
        }
        provider.attachInfo(context, ProviderInfo().apply { this.authority = authority })
        ShadowContentResolver.registerProviderInternal(authority, provider)
    }

    private fun setTestContent(
        darkTheme: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        val act = compose.activity
        act.runOnUiThread {
            act.setContent {
                VehicleLogTheme(darkTheme = darkTheme) {
                    content()
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun loadsVehicleCountsAndAvailableYearsSortedDescendingIncludingHistoricalEntries() {
        val v1Id = runBlocking {
            val id = (vehicleRepo.create(VehicleInput(displayLabel = "دنا پلاس")) as VehicleSaveResult.Created).id
            val date1403 = JalaliDates.toLocalDate(1403, 12, 30)!!.toString()
            ledgerRepo.create(UUID.randomUUID(), 1_000L, EntryInput(id, "fuel", "2026-04-01", 1_500_000L, "50"))
            ledgerRepo.create(UUID.randomUUID(), 2_000L, EntryInput(id, "oil_change", date1403, 6_000_000L))
            id
        }

        val vm = createVm()
        vm.setVehicleId(v1Id)
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            !vm.state.value.isLoading
        }

        val state = vm.state.value
        assertEquals(2, state.entryCount)
        assertEquals(1, state.serviceEntryCount)
        assertTrue(state.availableYears.containsAll(listOf(1405, 1404, 1403)))
        assertEquals(listOf(1405, 1404, 1403), state.availableYears)
        assertEquals(1405, state.selectedAnnualYear)
    }

    @Test
    fun selectAnnualYearUpdatesStateAndSuggestedFilename() {
        val v1Id = runBlocking {
            val id = (vehicleRepo.create(VehicleInput(displayLabel = "Tara")) as VehicleSaveResult.Created).id
            val date1403 = JalaliDates.toLocalDate(1403, 6, 15)!!.toString()
            ledgerRepo.create(UUID.randomUUID(), 1_000L, EntryInput(id, "repair", date1403, 4_000_000L))
            id
        }

        val vm = createVm()
        vm.setVehicleId(v1Id)
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            !vm.state.value.isLoading
        }

        vm.selectAnnualYear(1403)
        assertEquals(1403, vm.state.value.selectedAnnualYear)

        val filename = vm.prepareExport(ReportExportType.ANNUAL_JALALI_SUMMARY_PDF)
        assertNotNull(filename)
        assertTrue(filename!!.startsWith("farmoon-annual-1403-"))
        assertTrue(filename.endsWith(".pdf"))
    }

    @Test
    fun safCancelSetsCanceledStatusAndLeavesDbIntact() {
        val v1Id = runBlocking {
            val id = (vehicleRepo.create(VehicleInput(displayLabel = "پژو پارس")) as VehicleSaveResult.Created).id
            ledgerRepo.create(UUID.randomUUID(), 1_000L, EntryInput(id, "wash", "2026-04-05", 2_000_000L))
            id
        }

        val vm = createVm()
        vm.setVehicleId(v1Id)
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            !vm.state.value.isLoading
        }

        vm.onSafDocumentSelected(ReportExportType.FULL_LEDGER_CSV, null)
        val banner = vm.state.value.statusBanner
        assertNotNull(banner)
        assertEquals(R.string.export_status_canceled, banner!!.messageRes)
        assertFalse(vm.state.value.isExporting)
    }

    @Test
    fun nonContentUriSchemeReportsFileUnavailable() {
        val v1Id = runBlocking {
            (vehicleRepo.create(VehicleInput(displayLabel = "سمند")) as VehicleSaveResult.Created).id
        }
        val vm = createVm()
        vm.setVehicleId(v1Id)
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            !vm.state.value.isLoading
        }

        vm.onSafDocumentSelected(ReportExportType.FULL_LEDGER_CSV, Uri.parse("file:///tmp/bad.csv"))
        val banner = vm.state.value.statusBanner
        assertNotNull(banner)
        assertEquals(R.string.export_status_file_unavailable, banner!!.messageRes)
    }

    @Test
    fun vehicleSwitchIsolatesExportsAndClearsStaleStatus() {
        val (v1Id, v2Id) = runBlocking {
            val id1 = (vehicleRepo.create(VehicleInput(displayLabel = "خودرو یک")) as VehicleSaveResult.Created).id
            val id2 = (vehicleRepo.create(VehicleInput(displayLabel = "خودرو دو")) as VehicleSaveResult.Created).id
            ledgerRepo.create(UUID.randomUUID(), 1_000L, EntryInput(id1, "repair", "2026-04-01", 3_000_000L, notes = "فقط اول"))
            ledgerRepo.create(UUID.randomUUID(), 2_000L, EntryInput(id2, "oil_change", "2026-04-02", 5_000_000L, notes = "فقط دوم"))
            id1 to id2
        }

        val vm = createVm()
        vm.setVehicleId(v1Id)
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            !vm.state.value.isLoading
        }

        vm.onSafDocumentSelected(ReportExportType.FULL_LEDGER_CSV, null)
        assertNotNull(vm.state.value.statusBanner)

        vm.setVehicleId(v2Id)
        assertNull(vm.state.value.statusBanner)
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            vm.state.value.vehicle?.id == v2Id && !vm.state.value.isLoading
        }
        assertEquals(1, vm.state.value.entryCount)
        assertEquals("خودرو دو", vm.state.value.vehicle?.displayLabel)
    }

    @Test
    fun savedStateHandleRestoresYearAndRecoversFromProcessDeathDuringIo() {
        val v1Id = runBlocking {
            val id = (vehicleRepo.create(VehicleInput(displayLabel = "دنا پلاس")) as VehicleSaveResult.Created).id
            val date1403 = JalaliDates.toLocalDate(1403, 7, 12)!!.toString()
            ledgerRepo.create(UUID.randomUUID(), 1_000L, EntryInput(id, "repair", date1403, 5_000_000L))
            id
        }
        val handle = SavedStateHandle(
            mapOf(
                ReportsExportViewModel.KEY_VEHICLE_ID to v1Id,
                ReportsExportViewModel.KEY_SELECTED_YEAR to 1403,
                ReportsExportViewModel.KEY_EXPORTING to true,
            ),
        )
        val vm = createVm(handle)
        val initialState = vm.state.value
        assertEquals(v1Id, initialState.vehicleId)
        assertEquals(1403, initialState.selectedAnnualYear)
        assertFalse(initialState.isExporting)
        assertEquals(R.string.export_status_storage_failure, initialState.statusBanner?.messageRes)

        vm.setVehicleId(v1Id)
        assertEquals(R.string.export_status_storage_failure, vm.state.value.statusBanner?.messageRes)

        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            !vm.state.value.isLoading
        }
        val loadedState = vm.state.value
        assertEquals(v1Id, loadedState.vehicle?.id)
        assertEquals(1403, loadedState.selectedAnnualYear)
        assertEquals(R.string.export_status_storage_failure, loadedState.statusBanner?.messageRes)
    }

    @Test
    fun safReturnAfterProcessDeathSucceedsWhileVehicleIsStillLoading() {
        val v1Id = runBlocking {
            val id = (vehicleRepo.create(VehicleInput(displayLabel = "تارا اتومات")) as VehicleSaveResult.Created).id
            val date1403 = JalaliDates.toLocalDate(1403, 9, 20)!!.toString()
            ledgerRepo.create(UUID.randomUUID(), 1_000L, EntryInput(id, "repair", date1403, 8_000_000L, notes = "تعمیر سال ۱۴۰۳"))
            id
        }
        val authority = "org.unishiasy.vehiclelog.ui.test.processdeath.loading"
        val outFile = File(context.cacheDir, "ui-pd-loading-${UUID.randomUUID()}.pdf").also { tempFiles.add(it) }
        registerExportProvider(authority) { outFile }

        val handle = SavedStateHandle(
            mapOf(
                ReportsExportViewModel.KEY_VEHICLE_ID to v1Id,
                ReportsExportViewModel.KEY_SELECTED_YEAR to 1403,
                ReportsExportViewModel.KEY_PENDING_TYPE to ReportExportType.ANNUAL_JALALI_SUMMARY_PDF.name,
            ),
        )
        val pausedCompute = StandardTestDispatcher()
        val vm = createVm(handle = handle, computeDispatcher = pausedCompute)

        vm.setVehicleId(v1Id)
        assertTrue(vm.state.value.isLoading)
        assertNull(vm.state.value.vehicle)
        assertFalse(vm.state.value.canTriggerExport)
        assertEquals(v1Id, vm.state.value.vehicleId)

        vm.onSafDocumentSelected(
            ReportExportType.ANNUAL_JALALI_SUMMARY_PDF,
            Uri.parse("content://$authority/recovered-annual.pdf"),
        )
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            outFile.exists() && outFile.length() > 100L && !vm.state.value.isExporting
        }

        val pdfBytes = outFile.readBytes()
        assertEquals("%PDF-", String(pdfBytes.copyOfRange(0, 5), Charsets.US_ASCII))
        assertEquals(R.string.export_status_success, vm.state.value.statusBanner?.messageRes)
        assertNull(vm.state.value.pendingReportType)

        compose.waitUntil(5_000) {
            pausedCompute.scheduler.advanceUntilIdle()
            ShadowLooper.idleMainLooper()
            !vm.state.value.isLoading
        }
        assertEquals(v1Id, vm.state.value.vehicle?.id)
        assertEquals(1403, vm.state.value.selectedAnnualYear)
        assertEquals(R.string.export_status_success, vm.state.value.statusBanner?.messageRes)
    }

    @Test
    fun safReturnAfterProcessDeathBeforeSetVehicleIdCompletesAndPreservesBanner() {
        val v1Id = runBlocking {
            val id = (vehicleRepo.create(VehicleInput(displayLabel = "پژو پارس")) as VehicleSaveResult.Created).id
            ledgerRepo.create(UUID.randomUUID(), 1_000L, EntryInput(id, "wash", "2026-04-02", 2_000_000L, notes = "بازگشت زودهنگام"))
            id
        }
        val authority = "org.unishiasy.vehiclelog.ui.test.processdeath.early"
        val outFile = File(context.cacheDir, "ui-pd-early-${UUID.randomUUID()}.csv").also { tempFiles.add(it) }
        registerExportProvider(authority) { outFile }

        val handle = SavedStateHandle(
            mapOf(
                ReportsExportViewModel.KEY_VEHICLE_ID to v1Id,
                ReportsExportViewModel.KEY_PENDING_TYPE to ReportExportType.FULL_LEDGER_CSV.name,
            ),
        )
        val vm = createVm(handle = handle)

        vm.onSafDocumentSelected(
            ReportExportType.FULL_LEDGER_CSV,
            Uri.parse("content://$authority/early-return.csv"),
        )
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            outFile.exists() && outFile.length() > 10L && !vm.state.value.isExporting
        }

        val csvBytes = outFile.readBytes()
        assertEquals(0xEF.toByte(), csvBytes[0])
        assertEquals(0xBB.toByte(), csvBytes[1])
        assertEquals(0xBF.toByte(), csvBytes[2])
        assertTrue(String(csvBytes, 3, csvBytes.size - 3, Charsets.UTF_8).contains("بازگشت زودهنگام"))
        assertEquals(R.string.export_status_success, vm.state.value.statusBanner?.messageRes)

        vm.setVehicleId(v1Id)
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            !vm.state.value.isLoading
        }
        assertEquals(R.string.export_status_success, vm.state.value.statusBanner?.messageRes)
        assertEquals(v1Id, handle.get<String>(ReportsExportViewModel.KEY_VEHICLE_ID))
    }

    @Test
    fun setVehicleIdNullPreservesBannerAndClearsVehicleOnlyUntilNextNonNullSwitch() {
        val (v1Id, v2Id) = runBlocking {
            val id1 = (vehicleRepo.create(VehicleInput(displayLabel = "خودرو اول")) as VehicleSaveResult.Created).id
            val id2 = (vehicleRepo.create(VehicleInput(displayLabel = "خودرو دوم")) as VehicleSaveResult.Created).id
            id1 to id2
        }

        val handle = SavedStateHandle(
            mapOf(
                ReportsExportViewModel.KEY_VEHICLE_ID to v1Id,
                ReportsExportViewModel.KEY_EXPORTING to true,
            ),
        )
        val vm = createVm(handle)
        vm.setVehicleId(null)
        assertFalse(vm.state.value.isLoading)
        assertNull(vm.state.value.vehicleId)
        assertNull(handle.get<String>(ReportsExportViewModel.KEY_VEHICLE_ID))
        assertEquals(R.string.export_status_storage_failure, vm.state.value.statusBanner?.messageRes)

        vm.setVehicleId(null)
        assertEquals(R.string.export_status_storage_failure, vm.state.value.statusBanner?.messageRes)

        vm.onSafDocumentSelected(
            ReportExportType.FULL_LEDGER_CSV,
            Uri.parse("content://org.unishiasy.vehiclelog.ui.test.missing/file.csv"),
        )
        assertEquals(R.string.export_status_vehicle_missing, vm.state.value.statusBanner?.messageRes)

        vm.setVehicleId(v1Id)
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            !vm.state.value.isLoading
        }
        vm.onSafDocumentSelected(ReportExportType.FULL_LEDGER_CSV, null)
        assertEquals(R.string.export_status_canceled, vm.state.value.statusBanner?.messageRes)

        vm.setVehicleId(null)
        assertNull(vm.state.value.vehicle)
        assertEquals(R.string.export_status_canceled, vm.state.value.statusBanner?.messageRes)

        vm.setVehicleId(v1Id)
        assertEquals(R.string.export_status_canceled, vm.state.value.statusBanner?.messageRes)
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            !vm.state.value.isLoading
        }
        assertEquals(R.string.export_status_canceled, vm.state.value.statusBanner?.messageRes)

        vm.setVehicleId(v2Id)
        assertNull(vm.state.value.statusBanner)
        assertNull(vm.state.value.vehicle)
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            vm.state.value.vehicle?.id == v2Id && !vm.state.value.isLoading
        }
    }

    @Test
    fun rendersAllExportControlsAndEmptyLedgerNotice() {
        val v1Id = runBlocking {
            (vehicleRepo.create(VehicleInput(displayLabel = "تارا خالی")) as VehicleSaveResult.Created).id
        }
        val vm = createVm()
        vm.setVehicleId(v1Id)

        setTestContent {
            ReportsExportScreen(viewModel = vm, onBack = {})
        }

        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            !vm.state.value.isLoading
        }
        compose.waitForIdle()

        compose.onNodeWithTag("reportsExportScreen").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.export_empty_ledger_notice)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("exportSellerPdfButton").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("exportAnnualYearSelector").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("exportAnnualPdfButton").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("exportFullCsvButton").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun selectingYearAndTriggeringSafExportsValidPdfAndUtf8BomCsv() {
        val v1Id = runBlocking {
            val id = (vehicleRepo.create(VehicleInput(displayLabel = "پژو ۲۰۷")) as VehicleSaveResult.Created).id
            val date1403 = JalaliDates.toLocalDate(1403, 12, 30)!!.toString()
            ledgerRepo.create(UUID.randomUUID(), 1_000L, EntryInput(id, "fuel", date1403, 1_500_000L, "50"), kilometers = 10_000L)
            ledgerRepo.create(UUID.randomUUID(), 2_000L, EntryInput(id, "repair", "2026-04-05", 7_000_000L, notes = "سرویس ترمز"), kilometers = 11_000L)
            id
        }

        val authority = "org.unishiasy.vehiclelog.ui.test.export"
        var activeFile = File(context.cacheDir, "ui-export-${UUID.randomUUID()}.bin").also { tempFiles.add(it) }
        registerExportProvider(authority) { activeFile }

        val vm = createVm()
        vm.setVehicleId(v1Id)
        setTestContent {
            ReportsExportScreen(viewModel = vm, onBack = {})
        }
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            !vm.state.value.isLoading
        }
        compose.waitForIdle()

        // Select 1403
        compose.onNodeWithTag("exportAnnualYearSelector").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("exportAnnualYearOption:1403").performClick()
        compose.waitForIdle()
        assertEquals(1403, vm.state.value.selectedAnnualYear)

        // Trigger Annual PDF SAF
        val shadowAct = Shadows.shadowOf(compose.activity)
        compose.onNodeWithTag("exportAnnualPdfButton").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            shadowAct.peekNextStartedActivityForResult() != null
        }
        val pdfStarted = shadowAct.nextStartedActivityForResult
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, pdfStarted.intent.action)
        assertEquals("application/pdf", pdfStarted.intent.type)
        compose.activity.runOnUiThread {
            shadowAct.receiveResult(pdfStarted.intent, Activity.RESULT_OK, Intent().setData(Uri.parse("content://$authority/annual.pdf")))
        }
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            activeFile.exists() && activeFile.length() > 100L && !vm.state.value.isExporting
        }
        val pdfBytes = activeFile.readBytes()
        assertEquals("%PDF-", String(pdfBytes.copyOfRange(0, 5), Charsets.US_ASCII))
        compose.onNodeWithTag("exportStatusBanner").assertIsDisplayed()

        // Trigger Full CSV SAF
        activeFile = File(context.cacheDir, "ui-export-csv-${UUID.randomUUID()}.csv").also { tempFiles.add(it) }
        compose.onNodeWithTag("exportFullCsvButton").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            shadowAct.peekNextStartedActivityForResult() != null
        }
        val csvStarted = shadowAct.nextStartedActivityForResult
        assertEquals("text/csv", csvStarted.intent.type)
        compose.activity.runOnUiThread {
            shadowAct.receiveResult(csvStarted.intent, Activity.RESULT_OK, Intent().setData(Uri.parse("content://$authority/ledger.csv")))
        }
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            activeFile.exists() && activeFile.length() > 10L && !vm.state.value.isExporting
        }
        val csvBytes = activeFile.readBytes()
        assertEquals(0xEF.toByte(), csvBytes[0])
        assertEquals(0xBB.toByte(), csvBytes[1])
        assertEquals(0xBF.toByte(), csvBytes[2])
        assertTrue(String(csvBytes, 3, csvBytes.size - 3, Charsets.UTF_8).contains("سرویس ترمز"))

        // Dismiss status banner
        compose.onNodeWithText(context.getString(R.string.export_status_dismiss)).performClick()
        compose.waitForIdle()
        assertTrue(compose.onAllNodesWithTag("exportStatusBanner").fetchSemanticsNodes().isEmpty())
    }

    @Test
    @Config(sdk = [36], qualifiers = "fa-rIR-w320dp-h640dp")
    fun compact320dp150PercentFontScaleRtlLightAndDarkMeet48dpTargets() {
        val state = ReportsExportUiState(
            vehicleId = "v1",
            vehicle = org.unishiasy.vehiclelog.data.local.VehicleEntity(id = "v1", kind = "car", displayLabel = "تارا"),
            isLoading = false,
            entryCount = 3,
            serviceEntryCount = 1,
            availableYears = listOf(1405, 1404, 1403),
            selectedAnnualYear = 1405,
        )

        for (dark in listOf(false, true)) {
            setTestContent(darkTheme = dark) {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(baseDensity.density, fontScale = 1.5f),
                ) {
                    Box(Modifier.size(320.dp, 640.dp)) {
                        ReportsExportScreen(
                            state = state,
                            onSelectAnnualYear = {},
                            onRequestSellerPdf = {},
                            onRequestAnnualPdf = {},
                            onRequestFullCsv = {},
                            onDismissStatus = {},
                            onBack = {},
                        )
                    }
                }
            }

            compose.onNodeWithTag("exportBackButton")
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
            compose.onNodeWithTag("exportSellerPdfButton")
                .performScrollTo()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
            val yearSelectorNode = compose.onNodeWithTag("exportAnnualYearSelector")
                .performScrollTo()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
            val selectorBounds = yearSelectorNode.getUnclippedBoundsInRoot()
            val labelBounds = compose.onNodeWithText("سال انتخابی: ۱۴۰۵", useUnmergedTree = true)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            val arrowBounds = compose.onNodeWithTag("exportAnnualYearChevron", useUnmergedTree = true)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            assertFalse(
                "Year label ($labelBounds) overlaps dropdown arrow ($arrowBounds)",
                rectsOverlap(labelBounds, arrowBounds),
            )
            assertTrue(
                "Year label ($labelBounds) outside selector bounds ($selectorBounds)",
                labelBounds.isContainedIn(selectorBounds),
            )
            assertTrue(
                "Dropdown arrow ($arrowBounds) outside selector bounds ($selectorBounds)",
                arrowBounds.isContainedIn(selectorBounds),
            )
            compose.onNodeWithTag("exportAnnualPdfButton")
                .performScrollTo()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
            compose.onNodeWithTag("exportFullCsvButton")
                .performScrollTo()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }
    }

    private fun rectsOverlap(a: DpRect, b: DpRect): Boolean =
        a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top

    private fun DpRect.isContainedIn(container: DpRect): Boolean =
        left >= container.left - 0.5.dp &&
            right <= container.right + 0.5.dp &&
            top >= container.top - 0.5.dp &&
            bottom <= container.bottom + 0.5.dp
}
