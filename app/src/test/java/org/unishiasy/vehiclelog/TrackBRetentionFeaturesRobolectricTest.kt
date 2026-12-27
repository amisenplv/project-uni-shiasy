package org.unishiasy.vehiclelog

import android.app.Application
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.util.UUID
import kotlinx.coroutines.runBlocking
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.VehicleInput
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.catalog.VehicleCatalogLoader
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.reminders.ReminderNotifications
import org.unishiasy.vehiclelog.ui.ledger.EntryCategory
import org.unishiasy.vehiclelog.ui.ledger.FuelPrice
import org.unishiasy.vehiclelog.ui.ledger.LedgerViewModel
import org.unishiasy.vehiclelog.ui.ledger.inferCategoryFromReminderTitle
import org.unishiasy.vehiclelog.ui.reminders.ReminderNotificationOptions
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme
import org.unishiasy.vehiclelog.ui.vehicle.VehicleViewModel

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrackBRetentionFeaturesRobolectricTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private lateinit var context: Application
    private lateinit var db: VehicleDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun bundledIranianCatalogLoadsSearchesAndAutoFillsOnlyBlankTankCapacity() = runBlocking {
        val catalog = checkNotNull(
            VehicleCatalogLoader.loadIfAvailable("vehicle_catalog_ir.json") { path ->
                context.assets.open(path).bufferedReader(Charsets.UTF_8)
            },
        )
        assertFalse(catalog.isEmpty)
        assertTrue(catalog.search("206").isNotEmpty())
        assertTrue(catalog.search("پراید").isNotEmpty())
        assertTrue(catalog.search("دنا").isNotEmpty())
        assertTrue(catalog.search("شاهین").isNotEmpty())
        assertTrue(catalog.search("quick").isNotEmpty())
        assertTrue(catalog.search("l90").isNotEmpty())

        val p206 = catalog.search("ikco-peugeot-206-t2").singleOrNull()
            ?: catalog.search("206 تیپ 2").first()
        assertEquals(50.0, p206.tankCapacityLiters!!, 0.001)

        val vm = VehicleViewModel(
            repository = VehicleRepository(db.vehicleDao()),
            loadCatalog = { catalog },
        )
        val deadline = System.currentTimeMillis() + 3_000L
        while (vm.state.value.catalog == null && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        assertNotNull(vm.state.value.catalog)

        // Blank tank capacity -> auto-fills 50
        vm.addVehicle()
        vm.selectCatalogEntry(p206)
        assertEquals("50", vm.state.value.draft?.input?.tankCapacityLiters)

        // Subsequent catalog pick without manual edit -> updates tank capacity automatically
        val pride = catalog.search("پراید ۱۱۱").first()
        val expectedPrideTank = java.math.BigDecimal.valueOf(pride.tankCapacityLiters!!)
            .stripTrailingZeros().toPlainString()
        vm.selectCatalogEntry(pride)
        assertEquals(expectedPrideTank, vm.state.value.draft?.input?.tankCapacityLiters)

        // Manual user edit -> preserved on subsequent catalog selection
        vm.changeInput { it.copy(tankCapacityLiters = "42") }
        vm.selectCatalogEntry(p206)
        assertEquals("42", vm.state.value.draft?.input?.tankCapacityLiters)
    }

    @Test
    fun ledgerPreFillsLastFuelPriceAndSeparatesFuelAndWashStationSuggestions() = runBlocking {
        val vehicle = VehicleEntity(UUID.randomUUID().toString(), "car", "سمند", null, 1400, "solar_hijri")
        db.vehicleDao().insert(vehicle)
        db.ledgerDao().insert(
            EntryEntity(
                id = UUID.randomUUID().toString(),
                vehicleId = vehicle.id,
                category = "fuel",
                occurredOn = "2026-03-20",
                createdAtEpochMillis = 100L,
                notes = null,
                amountRials = 1_500_000L,
                fuelVolumeMl = 30_000L,
                stationName = "جایگاه کاوه",
                fuelUnitPriceRialsPerLiter = FuelPrice.Standard.rialsPerLiter,
            ),
        )
        db.ledgerDao().insert(
            EntryEntity(
                id = UUID.randomUUID().toString(),
                vehicleId = vehicle.id,
                category = "wash",
                occurredOn = "2026-03-21",
                createdAtEpochMillis = 200L,
                notes = null,
                amountRials = 2_000_000L,
                fuelVolumeMl = null,
                stationName = "کارواش بهار",
            ),
        )
        val ledgerRepo = LedgerRepository(db)
        val vm = LedgerViewModel(ledgerRepo)
        vm.openQuickAdd(vehicle, EntryCategory.Fuel)

        val deadline = System.currentTimeMillis() + 3_000L
        while (vm.state.value.recentFuelStations.isEmpty() && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        assertEquals(FuelPrice.Standard, vm.state.value.draft?.fuelPrice)
        assertEquals(listOf("جایگاه کاوه"), vm.state.value.recentFuelStations)
        assertEquals(listOf("کارواش بهار"), vm.state.value.recentWashStations)
    }

    @Test
    fun infersExpenseCategoryFromPersianAndEnglishReminderTitles() {
        assertEquals(EntryCategory.OilChange, inferCategoryFromReminderTitle("تعویض روغن موتور"))
        assertEquals(EntryCategory.OilChange, inferCategoryFromReminderTitle("Next oil change"))
        assertEquals(EntryCategory.Insurance, inferCategoryFromReminderTitle("انقضای بیمه شخص ثالث"))
        assertEquals(EntryCategory.Insurance, inferCategoryFromReminderTitle("Insurance renewal"))
        assertEquals(EntryCategory.Wash, inferCategoryFromReminderTitle("کارواش بعدی"))
        assertEquals(EntryCategory.Parts, inferCategoryFromReminderTitle("تعویض لنت ترمز جلو"))
        assertEquals(EntryCategory.Parts, inferCategoryFromReminderTitle("Replace air filter"))
        assertEquals(EntryCategory.Repair, inferCategoryFromReminderTitle("سرویس دوره‌ای"))
        assertNull(inferCategoryFromReminderTitle("یادآور عمومی"))
    }

    @Test
    fun batteryGuidanceRendersAndOpensApplicationDetailsSettings() {
        val notifications = ReminderNotifications(context, activeDateReminders = { emptyList() })
        compose.runOnUiThread {
            compose.activity.setContent {
                VehicleLogTheme {
                    ReminderNotificationOptions(notifications = notifications, reconcile = {})
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("settingsBatteryGuidance").assertIsDisplayed()
        compose.onNodeWithTag("settingsBatteryAppSettings").performClick()

        val started = shadowOf(compose.activity).nextStartedActivity
        assertNotNull(started)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started.action)
        assertEquals(context.packageName, started.data?.schemeSpecificPart)
    }
}
