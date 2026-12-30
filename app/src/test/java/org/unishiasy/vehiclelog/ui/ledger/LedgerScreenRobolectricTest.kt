package org.unishiasy.vehiclelog.ui.ledger

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.room.Room
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.data.EntryInput
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.data.local.reminderConstraints
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme
import org.unishiasy.vehiclelog.ui.vehicle.VehicleViewModel

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LedgerScreenRobolectricTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val clock = Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC)
    private lateinit var database: VehicleDatabase
    private lateinit var vehicleRepo: VehicleRepository
    private lateinit var ledgerRepo: LedgerRepository
    private lateinit var vehicleVm: VehicleViewModel
    private lateinit var ledgerVm: LedgerViewModel

    private val testVehicle = VehicleEntity(
        id = "vehicle-207",
        kind = "car",
        displayLabel = "پژو ۲۰۷",
    )

    @Before
    fun setUp() = runBlocking {
        RuntimeEnvironment.setFontScale(1.0f)
        database = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(reminderConstraints)
            .build()
        database.vehicleDao().insert(testVehicle)
        vehicleRepo = VehicleRepository(database.vehicleDao())
        ledgerRepo = LedgerRepository(database)
        vehicleVm = VehicleViewModel(vehicleRepo)
        ledgerVm = LedgerViewModel(ledgerRepo, clock = clock)
    }

    @After
    fun tearDown() {
        if (::database.isInitialized) {
            database.close()
        }
        RuntimeEnvironment.setFontScale(1.0f)
    }

    private fun renderLedgerHost(
        darkTheme: Boolean = false,
        widthDp: Dp? = null,
        heightDp: Dp? = null,
        fontScale: Float = 1.0f,
    ) {
        val act = compose.activity
        act.runOnUiThread {
            act.setContent {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(baseDensity.density, fontScale),
                ) {
                    VehicleLogTheme(darkTheme = darkTheme) {
                        val content: @androidx.compose.runtime.Composable () -> Unit = {
                            LedgerHost(
                                vehicles = vehicleVm,
                                ledger = ledgerVm,
                            )
                        }
                        if (widthDp != null && heightDp != null) {
                            Box(modifier = Modifier.size(widthDp, heightDp)) { content() }
                        } else {
                            content()
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun displaysMonthlyGroupHeadersWithSummary(): Unit = runBlocking {
        // Entry 1: Aban 1405 (2026-10-25)
        ledgerRepo.create(
            id = UUID.randomUUID(),
            createdAtEpochMillis = 1000L,
            input = EntryInput(
                vehicleId = testVehicle.id,
                category = "fuel",
                occurredOn = "2026-10-25",
                amountRials = 1200000L, // 120,000 Toman
                fuelVolumeLiters = "40",
                stationName = "پمپ بنزین کاوه",
                isFullTank = true,
            ),
            kilometers = 61641L,
        )

        // Entry 2: Khordad 1405 (2026-06-10)
        ledgerRepo.create(
            id = UUID.randomUUID(),
            createdAtEpochMillis = 2000L,
            input = EntryInput(
                vehicleId = testVehicle.id,
                category = "oil_change",
                occurredOn = "2026-06-10",
                amountRials = 5000000L, // 500,000 Toman
            ),
            kilometers = 55000L,
        )

        ledgerVm.openVehicle(testVehicle)
        renderLedgerHost()

        // Month headers should be displayed
        compose.onNodeWithTag("historyMonthHeader:1405-8").assertIsDisplayed().assertTextContains("آبان ۱۴۰۵")
        compose.onNodeWithTag("historyMonthSummary:1405-8").assertIsDisplayed().assertTextContains("۱۲۰٬۰۰۰ تومان", substring = true)

        // Scroll to and verify Khordad month group
        compose.onNodeWithTag("ledgerHistoryList").performScrollToNode(hasTestTag("historyMonthHeader:1405-3"))
        compose.onNodeWithTag("historyMonthHeader:1405-3").assertIsDisplayed().assertTextContains("خرداد ۱۴۰۵")
        compose.onNodeWithTag("historyMonthSummary:1405-3").assertIsDisplayed().assertTextContains("۵۰۰٬۰۰۰ تومان", substring = true)
    }

    @Test
    fun displaysRichLogCardWithStationNameRateAndFullTankBadge(): Unit = runBlocking {
        val entryId = UUID.randomUUID()
        ledgerRepo.create(
            id = entryId,
            createdAtEpochMillis = 1000L,
            input = EntryInput(
                vehicleId = testVehicle.id,
                category = "fuel",
                occurredOn = "2026-10-25",
                amountRials = 1200000L, // 120,000 Toman
                fuelVolumeLiters = "40",
                stationName = "پمپ بنزین کاوه",
                isFullTank = true,
            ),
            kilometers = 61641L,
        )

        ledgerVm.openVehicle(testVehicle)
        renderLedgerHost()

        val entryTag = "ledgerRecent:$entryId"
        compose.waitUntil(entryTag, 5_000) {
            compose.onAllNodesWithTag(entryTag).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(entryTag).assertTextContains("سوخت")

        // Check amount inside card
        compose.onNodeWithTag("ledgerRecent:$entryId").assertIsDisplayed().assertTextContains("۱۲۰٬۰۰۰ تومان")

        // Check rate calculation (contains "لیتر ·" and "تومان/لیتر")
        compose.onNode(hasText("لیتر ·", substring = true) and hasText("تومان/لیتر", substring = true))
            .assertIsDisplayed()

        // Check station name inside card
        compose.onNodeWithTag("ledgerRecent:$entryId").assertTextContains("پمپ بنزین کاوه")

        // Check full tank badge inside card
        compose.onNodeWithTag("ledgerRecent:$entryId").assertTextContains("باک پر")
    }

    @Test
    fun handlesZeroRateAndUnpricedFuelGracefullyWithoutCrashing(): Unit = runBlocking {
        val entryId = UUID.randomUUID()
        ledgerRepo.create(
            id = entryId,
            createdAtEpochMillis = 1000L,
            input = EntryInput(
                vehicleId = testVehicle.id,
                category = "fuel",
                occurredOn = "2026-10-25",
                amountRials = 1L, // Extremely small amount that yields ratePerLiterToman == 0
                fuelVolumeLiters = "4000",
            ),
        )

        ledgerVm.openVehicle(testVehicle)
        renderLedgerHost()

        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("ledgerRecent:$entryId").fetchSemanticsNodes().isNotEmpty()
        }
        // Card should display safely with liters without crashing
        compose.onNodeWithTag("ledgerRecent:$entryId").assertIsDisplayed()
        compose.onNode(hasText("۴۰۰۰", substring = true) and hasText("لیتر", substring = true)).assertIsDisplayed()
    }

    @Test
    fun inspectingEntryInDetailSheetShowsStationAndFullTank(): Unit = runBlocking {
        val entryId = UUID.randomUUID()
        ledgerRepo.create(
            id = entryId,
            createdAtEpochMillis = 1000L,
            input = EntryInput(
                vehicleId = testVehicle.id,
                category = "fuel",
                occurredOn = "2026-10-25",
                amountRials = 1200000L,
                fuelVolumeLiters = "40",
                stationName = "پمپ بنزین کاوه",
                isFullTank = true,
            ),
            kilometers = 61641L,
        )

        ledgerVm.openVehicle(testVehicle)
        renderLedgerHost()

        val entryTag = "ledgerRecent:$entryId"
        compose.onNodeWithTag("ledgerHistoryList").performScrollToNode(hasTestTag(entryTag))
        compose.onNodeWithTag(entryTag, useUnmergedTree = true).assertIsDisplayed().performClick()
        compose.waitForIdle()

        // Detail sheet should be shown
        compose.onNodeWithTag("entryDetailSheet").assertIsDisplayed()
        compose.onNodeWithTag("entryDetailStationName").assertExists().assertTextContains("پمپ بنزین کاوه")
        compose.onNodeWithTag("entryDetailFullTank").assertIsDisplayed()
    }

    @Test
    fun fuelEntryStoresOptionalMileageAndStationName(): Unit = runBlocking {
        ledgerVm.openQuickAdd(testVehicle, EntryCategory.Fuel)
        renderLedgerHost()

        // Top bar action buttons: Close (ledgerCloseEntry) and Save (ledgerSave)
        compose.onNodeWithTag("ledgerCloseEntry").assertIsDisplayed()
        compose.onNodeWithTag("ledgerSave").assertIsDisplayed()

        // Full tank switch should be present and toggleable
        val fullTankSwitch = compose.onNodeWithTag("ledgerFullTankSwitch")
        fullTankSwitch.performScrollTo().assertIsDisplayed()
        fullTankSwitch.assertIsOff()
        fullTankSwitch.performClick()
        fullTankSwitch.assertIsOn()

        val mileage = compose.onNodeWithTag("ledgerMileage").performScrollTo().assertIsDisplayed()
        mileage.performTextInput("61641")
        val stationField = compose.onNodeWithTag("ledgerStationName").performScrollTo()
        stationField.assertIsDisplayed()
        stationField.performTextInput("پمپ بنزین آزادی")

        // Input required fields to save
        compose.onNodeWithTag("ledgerVolume").performScrollTo().performTextInput("40")
        compose.onNodeWithTag("fuelPrice:custom").performScrollTo().performClick()
        compose.onNodeWithTag("ledgerUnitPrice").performScrollTo().performTextInput("۳۰۰۰")

        // Save
        compose.onNodeWithTag("ledgerSave").performClick()
        compose.waitForIdle()

        // Verify in database that stationName and isFullTank were persisted
        val history = database.ledgerDao().observeHistoryForVehicle(testVehicle.id).first()
        val saved = history.firstOrNull()
        assertNotNull("Entry should be saved", saved)
        assertEquals("پمپ بنزین آزادی", saved?.stationName)
        assertEquals(61_641L, saved?.linkedOdometerKm)
        assertEquals(true, saved?.isFullTank)
    }

    @Test
    fun fuelMileagePrecedesStationAndTheDisclosureOnlyShowsNotes(): Unit = runBlocking {
        ledgerVm.openQuickAdd(testVehicle, EntryCategory.Fuel)
        renderLedgerHost()

        val toggle = compose.onNodeWithTag("ledgerDetailsToggle").performScrollTo().assertIsDisplayed()
        val mileage = compose.onNodeWithTag("ledgerMileage")
        val station = compose.onNodeWithTag("ledgerStationName")
        assertTrue(mileage.getUnclippedBoundsInRoot().bottom <= station.getUnclippedBoundsInRoot().top)
        assertTrue(station.getUnclippedBoundsInRoot().bottom <= toggle.getUnclippedBoundsInRoot().top)
        mileage.assertTextContains("کیلومتر خودرو")
        station.assertTextContains("نام جایگاه")
        toggle.assertTextContains("یادداشت، برچسب و عکس رسید")
        toggle.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        toggle.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "بسته‌شده"))
        compose.onNodeWithTag("ledgerNotes").assertDoesNotExist()

        toggle.performClick()
        toggle.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "بازشده"))
        compose.onNodeWithText("▲").assertDoesNotExist()
        val notes = compose.onNodeWithTag("ledgerNotes")
        notes.performScrollTo().performTextInput("یادداشت نمونه")
        toggle.performScrollTo().performClick()
        compose.onNodeWithTag("ledgerNotes").assertDoesNotExist()
        mileage.assertExists()
        station.assertExists()

        toggle.performClick()
        notes.performScrollTo().assertIsDisplayed().assertTextContains("یادداشت نمونه")
    }

    @Test
    fun serviceReminderToggleShowsOnlyForServiceCategoriesInCreateMode() = runBlocking<Unit> {
        ledgerVm.openQuickAdd(testVehicle, EntryCategory.OilChange)
        renderLedgerHost()
        compose.onNodeWithTag("entryCreateServiceReminderToggle").performScrollTo().assertIsDisplayed().assertIsOff()

        ledgerVm.changeCategory(EntryCategory.Repair)
        compose.waitForIdle()
        compose.onNodeWithTag("entryCreateServiceReminderToggle").performScrollTo().assertIsDisplayed()

        ledgerVm.changeCategory(EntryCategory.Parts)
        compose.waitForIdle()
        compose.onNodeWithTag("entryCreateServiceReminderToggle").performScrollTo().assertIsDisplayed()

        ledgerVm.changeCategory(EntryCategory.Wash)
        compose.waitForIdle()
        compose.onNodeWithTag("entryCreateServiceReminderToggle").performScrollTo().assertIsDisplayed()

        ledgerVm.changeCategory(EntryCategory.Other)
        compose.waitForIdle()
        compose.onNodeWithTag("entryCreateServiceReminderToggle").performScrollTo().assertIsDisplayed()

        for (nonService in listOf(EntryCategory.Insurance, EntryCategory.Fuel)) {
            ledgerVm.changeCategory(nonService)
            compose.waitForIdle()
            assertTrue(
                "Expected toggle absent for ${nonService.key}",
                compose.onAllNodesWithTag("entryCreateServiceReminderToggle").fetchSemanticsNodes().isEmpty(),
            )
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp")
    fun serviceReminderToggleAndChipsMeet48dpTargetsAndResolveAutoCriterionDynamically() = runBlocking<Unit> {
        RuntimeEnvironment.setFontScale(1.5f)
        ledgerVm.openQuickAdd(testVehicle, EntryCategory.OilChange)
        renderLedgerHost(darkTheme = true, widthDp = 320.dp, heightDp = 640.dp, fontScale = 1.5f)

        val toggle = compose.onNodeWithTag("entryCreateServiceReminderToggle").performScrollTo()
        val toggleBounds = toggle.getUnclippedBoundsInRoot()
        assertTrue("Toggle height >= 48dp", toggleBounds.bottom - toggleBounds.top >= 48.dp)

        // Toggle ON BEFORE entering mileage, then enter mileage -> Auto dynamically switches to Mileage
        toggle.performClick()
        compose.waitForIdle()
        toggle.assertIsOn()

        val mileageChip = compose.onNodeWithTag("serviceReminderType:mileage").performScrollTo()
        val dateChip = compose.onNodeWithTag("serviceReminderType:date").performScrollTo()
        assertTrue(mileageChip.getUnclippedBoundsInRoot().bottom - mileageChip.getUnclippedBoundsInRoot().top >= 48.dp)
        assertTrue(dateChip.getUnclippedBoundsInRoot().bottom - dateChip.getUnclippedBoundsInRoot().top >= 48.dp)

        mileageChip.performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("ledgerAmount").performScrollTo().performTextInput("800000")
        compose.onNodeWithTag("ledgerMileage").performScrollTo().performTextInput("12500")
        val kmChip = compose.onNodeWithTag("serviceReminderIntervalKm:5000").performScrollTo()
        assertTrue(kmChip.getUnclippedBoundsInRoot().bottom - kmChip.getUnclippedBoundsInRoot().top >= 48.dp)
        compose.onNodeWithTag("ledgerSave").performClick()

        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            ledgerVm.state.value.draft == null &&
                runBlocking { database.reminderDao().observeForVehicle(testVehicle.id).first().isNotEmpty() }
        }
        val created = database.reminderDao().observeForVehicle(testVehicle.id).first().single()
        assertEquals(17_500L, created.dueKilometers)
        assertNull(created.dueOn)

        // Edit mode hides the toggle
        val entryId = ledgerRepo.observeHistoryForVehicle(testVehicle.id).first().single().id
        ledgerVm.openVehicle(testVehicle)
        ledgerVm.editEntry(entryId)
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            ledgerVm.state.value.draft?.editing == true
        }
        assertTrue(compose.onAllNodesWithTag("entryCreateServiceReminderToggle").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun switchingTabsPreservesHistorySearchAndCategoryFilterState() = runBlocking<Unit> {
        ledgerRepo.create(
            UUID.randomUUID(),
            100L,
            EntryInput(testVehicle.id, "fuel", "2026-03-21", 1_500_000L, "30", stationName = "پمپ آزادی"),
        )
        ledgerRepo.create(
            UUID.randomUUID(),
            200L,
            EntryInput(testVehicle.id, "wash", "2026-03-22", 300_000L, notes = "کارواش"),
        )
        val homeVm = org.unishiasy.vehiclelog.ui.home.HomeViewModel(vehicleRepo, ledgerRepo)

        val act = compose.activity
        act.runOnUiThread {
            act.setContent {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl,
                ) {
                    org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme {
                        LedgerHost(vehicleVm, ledgerVm, home = homeVm)
                    }
                }
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("dockTab:history").fetchSemanticsNodes().isNotEmpty()
        }

        // Open History and set search query + category filter chip
        compose.onNodeWithTag("dockTab:history").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("historySearchInput").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("historySearchInput").performTextInput("آزادی")
        compose.onNodeWithTag("historyFilter:fuel").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("historyFilter:fuel").assertIsSelected()

        // Switch to Home, then back to History -> filters must be preserved
        compose.onNodeWithTag("dockTab:home").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("homeScreen").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("dockTab:history").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("historySearchInput").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("historySearchInput").assertTextContains("آزادی")
        compose.onNodeWithTag("historyFilter:fuel").assertIsSelected()
    }

    @Test
    fun historyCalendarViewTogglesFiltersByDayAndClearsCleanly(): Unit = runBlocking {
        val dayOneId = UUID.randomUUID()
        val dayTwoId = UUID.randomUUID()
        ledgerRepo.create(
            id = dayOneId,
            createdAtEpochMillis = 2000L,
            input = EntryInput(
                vehicleId = testVehicle.id,
                category = "fuel",
                occurredOn = "2026-10-25",
                amountRials = 1_200_000L,
                fuelVolumeLiters = "40",
            ),
        )
        ledgerRepo.create(
            id = dayTwoId,
            createdAtEpochMillis = 1000L,
            input = EntryInput(
                vehicleId = testVehicle.id,
                category = "repair",
                occurredOn = "2026-10-27",
                amountRials = 3_500_000L,
            ),
        )

        ledgerVm.openVehicle(testVehicle)
        renderLedgerHost()

        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("historyViewCalendar").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("historyViewList").assertIsSelected()
        compose.onNodeWithTag("historyViewCalendar").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("historyViewCalendar").assertIsSelected()
        compose.onNodeWithTag("historyCalendarCard").assertIsDisplayed()

        // Tap 2026-10-25 -> filters to dayOneId only
        compose.onNodeWithTag("historyCalendarDay:2026-10-25")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
        compose.waitForIdle()
        compose.onNodeWithTag("ledgerHistoryList").performScrollToNode(hasTestTag("ledgerRecent:$dayOneId"))
        compose.onNodeWithTag("ledgerRecent:$dayOneId").assertIsDisplayed()
        compose.onNodeWithTag("ledgerRecent:$dayTwoId").assertDoesNotExist()

        // Clear day filter -> restores both entries in the month
        compose.onNodeWithTag("ledgerHistoryList").performScrollToNode(hasTestTag("historyCalendarClearDay"))
        compose.onNodeWithTag("historyCalendarClearDay").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("ledgerHistoryList").performScrollToNode(hasTestTag("ledgerRecent:$dayTwoId"))
        compose.onNodeWithTag("ledgerRecent:$dayTwoId").assertIsDisplayed()

        // Switch back to list view
        compose.onNodeWithTag("ledgerHistoryList").performScrollToNode(hasTestTag("historyViewList"))
        compose.onNodeWithTag("historyViewList").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("historyViewList").assertIsSelected()
        compose.onNodeWithTag("historyCalendarCard").assertDoesNotExist()
    }

    @Test
    fun historyDisplaysTagPillsAndSearchFiltersByTag(): Unit = runBlocking {
        val taggedId = UUID.randomUUID()
        val untaggedId = UUID.randomUUID()
        ledgerRepo.create(
            id = taggedId,
            createdAtEpochMillis = 2000L,
            input = EntryInput(
                vehicleId = testVehicle.id,
                category = "repair",
                occurredOn = "2026-10-25",
                amountRials = 4_000_000L,
                tags = "سفر,گارانتی",
            ),
        )
        ledgerRepo.create(
            id = untaggedId,
            createdAtEpochMillis = 1000L,
            input = EntryInput(
                vehicleId = testVehicle.id,
                category = "other",
                occurredOn = "2026-10-24",
                amountRials = 1_000_000L,
            ),
        )

        ledgerVm.openVehicle(testVehicle)
        renderLedgerHost()

        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("entryTags:$taggedId", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("entryTags:$taggedId", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("historySearchInput").performTextInput("گارانتی")
        compose.waitForIdle()

        compose.onNodeWithTag("ledgerRecent:$taggedId").assertIsDisplayed()
        compose.onNodeWithTag("ledgerRecent:$untaggedId").assertDoesNotExist()
    }
}
