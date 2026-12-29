package org.unishiasy.vehiclelog

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.time.Instant
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.data.backup.BackupCodec
import org.unishiasy.vehiclelog.data.backup.BackupRescue
import org.unishiasy.vehiclelog.data.backup.BackupResult
import org.unishiasy.vehiclelog.data.backup.BackupSnapshot
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.data.local.EntryTemplateEntity
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.data.local.TripEntity
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.FuelConsumptionCalculator
import org.unishiasy.vehiclelog.ui.ledger.DraftValidation
import org.unishiasy.vehiclelog.ui.ledger.EntryCategory
import org.unishiasy.vehiclelog.ui.ledger.EntryDraft
import org.unishiasy.vehiclelog.ui.ledger.HistoryFilterState
import org.unishiasy.vehiclelog.ui.ledger.filterAndGroupHistory
import org.unishiasy.vehiclelog.ui.reminders.ReminderThreshold
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MuseAuditRegressionTest {

    private val vehicleId = "11111111-1111-1111-1111-111111111111"
    private val fuelEntryId = "22222222-2222-2222-2222-222222222222"
    private val incomeEntryId = "33333333-3333-3333-3333-333333333333"
    private val readingId = "44444444-4444-4444-4444-444444444444"
    private val reminderId = "55555555-5555-5555-5555-555555555555"
    private val tripId = "66666666-6666-6666-6666-666666666666"
    private val templateId = "77777777-7777-7777-7777-777777777777"

    private fun richSnapshot(): BackupSnapshot = BackupSnapshot(
        exportedAt = Instant.parse("2026-05-01T10:00:00Z"),
        vehicles = listOf(
            VehicleEntity(
                id = vehicleId,
                kind = "car",
                displayLabel = "پژو ۴۰۵ دوگانه‌سوز",
                catalogKey = "peugeot_405",
                productionYear = 1399,
                productionYearCalendar = "solar_hijri",
                tankCapacityMl = 60_000L,
                isBiFuel = true,
            ),
        ),
        entries = listOf(
            EntryEntity(
                id = fuelEntryId,
                vehicleId = vehicleId,
                category = "fuel",
                occurredOn = "2026-04-20",
                createdAtEpochMillis = 1_700_000_000_000L,
                notes = "پمپ گاز",
                amountRials = 500_000L,
                fuelVolumeMl = 25_000L,
                stationName = "جایگاه آزادی",
                isFullTank = true,
                occurredAtMinute = 630,
                fuelUnitPriceRialsPerLiter = 20_000L,
                tags = "کاری",
                fuelType = "cng",
                missedPreviousFillUp = true,
            ),
            EntryEntity(
                id = incomeEntryId,
                vehicleId = vehicleId,
                category = "income",
                occurredOn = "2026-04-21",
                createdAtEpochMillis = 1_700_000_100_000L,
                notes = "شیفت عصر",
                amountRials = 12_000_000L,
                fuelVolumeMl = null,
                incomeSource = "snapp",
                workMinutes = 360,
                tripCount = 14,
                commissionRials = 2_000_000L,
            ),
        ),
        readings = listOf(
            OdometerReadingEntity(
                id = readingId,
                vehicleId = vehicleId,
                occurredOn = "2026-04-20",
                kilometers = 85_000L,
                entryId = fuelEntryId,
            ),
        ),
        reminders = listOf(
            ReminderEntity(
                id = reminderId,
                vehicleId = vehicleId,
                title = "تعویض روغن",
                dueOn = "2026-10-20",
                dueKilometers = 90_000L,
                state = "active",
                repeatIntervalMonths = 6,
                repeatIntervalKm = 5_000L,
            ),
        ),
        trips = listOf(
            TripEntity(
                id = tripId,
                vehicleId = vehicleId,
                occurredOn = "2026-04-22",
                origin = "تهران",
                destination = "کرج",
                distanceKm = 55L,
                purpose = "work",
                estimatedFuelCostRials = 150_000L,
                notes = "دربستی",
                createdAtEpochMillis = 1_700_000_200_000L,
            ),
        ),
        templates = listOf(
            EntryTemplateEntity(
                id = templateId,
                title = "کارواش روشویی",
                category = "wash",
                amountRials = 1_500_000L,
                notes = "روشویی",
                tags = "نظافت",
                createdAtEpochMillis = 1_700_000_300_000L,
            ),
        ),
    )

    @Test
    fun backupCodecPreservesAllRichFieldsTripsTemplatesAndReminderRepeats() {
        val original = richSnapshot()
        val encoded = (BackupCodec.encode(original) as BackupResult.Success).value
        val decoded = (BackupCodec.decode(encoded) as BackupResult.Success).value
        assertEquals(original, decoded)
    }

    @Test
    fun backupRescuePreservesAllRichFieldsTripsTemplatesAndReminderRepeats() {
        val original = richSnapshot()
        val out = ByteArrayOutputStream()
        assertTrue(BackupRescue.encodeStream(original, out) is BackupResult.Success)
        val decoded = (BackupRescue.decodeStream(ByteArrayInputStream(out.toByteArray())) as BackupResult.Success).value
        assertEquals(original, decoded)
    }

    @Test
    fun fuelConsumptionBreaksIntervalOnMissedPreviousFillUpAndIsolatesCng() {
        val f1 = HistoryEntry(
            id = "e1", vehicleId = vehicleId, category = "fuel", occurredOn = "2026-04-01",
            createdAtEpochMillis = 1L, notes = null, amountRials = 1_000_000L, fuelVolumeMl = 40_000L,
            linkedOdometerKm = 10_000L, isFullTank = true, fuelType = "regular",
        )
        val f2Missed = HistoryEntry(
            id = "e2", vehicleId = vehicleId, category = "fuel", occurredOn = "2026-04-10",
            createdAtEpochMillis = 2L, notes = null, amountRials = 1_000_000L, fuelVolumeMl = 40_000L,
            linkedOdometerKm = 10_500L, isFullTank = true, fuelType = "regular", missedPreviousFillUp = true,
        )
        val f3Cng = HistoryEntry(
            id = "e3", vehicleId = vehicleId, category = "fuel", occurredOn = "2026-04-15",
            createdAtEpochMillis = 3L, notes = null, amountRials = 200_000L, fuelVolumeMl = 15_000L,
            linkedOdometerKm = 10_700L, isFullTank = true, fuelType = "cng",
        )
        val f4Regular = HistoryEntry(
            id = "e4", vehicleId = vehicleId, category = "fuel", occurredOn = "2026-04-20",
            createdAtEpochMillis = 4L, notes = null, amountRials = 1_000_000L, fuelVolumeMl = 40_000L,
            linkedOdometerKm = 11_000L, isFullTank = true, fuelType = "regular",
        )
        // f1 -> f2 is skipped because f2 has missedPreviousFillUp = true.
        // f3 is CNG so it does not mix into gasoline; f2 -> f4 is 500 km, 40 L => 8.0 L/100km.
        val avg = FuelConsumptionCalculator.calculateAverageL100Km(listOf(f1, f2Missed, f3Cng, f4Regular), vehicleId)
        assertNotNull(avg)
        assertEquals(8.0, avg!!, 0.05)

        // Only f1 + f2Missed => no valid interval
        assertNull(FuelConsumptionCalculator.calculateAverageL100Km(listOf(f1, f2Missed), vehicleId))
    }

    @Test
    fun entryDraftSupportsTripModeAndBothServiceReminderThreshold() {
        val draft = EntryDraft(
            vehicleId = vehicleId,
            id = UUID.randomUUID(),
            createdAt = 1_700_000_000_000L,
            category = EntryCategory.OilChange,
            amount = "1500000",
            date = "2026-04-20",
            mileage = "350",
            mileageTripMode = true,
            createServiceReminder = true,
            serviceReminderThreshold = ReminderThreshold.Both,
            serviceReminderIntervalKm = 5_000L,
            serviceReminderIntervalMonths = 6,
        )
        val validation = draft.validate(
            fallbackMileageKm = 80_000L,
            calendar = CalendarSystem.GREGORIAN,
            language = AppLanguage.ENGLISH,
        )
        assertTrue(validation is DraftValidation.Valid)
        val valid = validation as DraftValidation.Valid
        assertEquals(80_350L, valid.kilometers)
        val reminder = valid.serviceReminder
        assertNotNull(reminder)
        assertEquals(85_350L, reminder!!.dueKilometers)
        assertEquals("2026-10-20", reminder.dueOn)
    }

    @Test
    fun historyMonthGroupExcludesIncomeWhenMixedAndSearchCoversExtendedFields() {
        val expense = HistoryEntry(
            id = "e1", vehicleId = vehicleId, category = "insurance", occurredOn = "2026-04-10",
            createdAtEpochMillis = 1L, notes = null, amountRials = 5_000_000L, fuelVolumeMl = null,
            linkedOdometerKm = null, policyInsurer = "بیمه ایران",
        )
        val income = HistoryEntry(
            id = "e2", vehicleId = vehicleId, category = "income", occurredOn = "2026-04-12",
            createdAtEpochMillis = 2L, notes = null, amountRials = 12_000_000L, fuelVolumeMl = null,
            linkedOdometerKm = null, incomeSource = "snapp",
        )
        val mixedGroups = filterAndGroupHistory(
            entries = listOf(expense, income),
            filter = HistoryFilterState(),
            categoryLabels = emptyMap(),
            fallbackGroupLabel = "Other",
            calendarSystem = CalendarSystem.GREGORIAN,
            appLanguage = AppLanguage.ENGLISH,
        )
        assertEquals(1, mixedGroups.size)
        assertEquals(BigInteger.valueOf(5_000_000L), mixedGroups.first().totalRials)

        val incomeOnlyGroups = filterAndGroupHistory(
            entries = listOf(income),
            filter = HistoryFilterState(query = "snapp"),
            categoryLabels = emptyMap(),
            fallbackGroupLabel = "Other",
            calendarSystem = CalendarSystem.GREGORIAN,
            appLanguage = AppLanguage.ENGLISH,
        )
        assertEquals(1, incomeOnlyGroups.size)
        assertEquals(BigInteger.valueOf(12_000_000L), incomeOnlyGroups.first().totalRials)

        val insurerSearch = filterAndGroupHistory(
            entries = listOf(expense, income),
            filter = HistoryFilterState(query = "ایران"),
            categoryLabels = emptyMap(),
            fallbackGroupLabel = "Other",
            calendarSystem = CalendarSystem.GREGORIAN,
            appLanguage = AppLanguage.ENGLISH,
        )
        assertEquals(1, insurerSearch.size)
        assertEquals(1, insurerSearch.first().entries.size)
    }

    @Test
    fun debugAndMainShortcutsXmlStayInParity() {
        val mainFile = File("src/main/res/xml/shortcuts.xml")
        val debugFile = File("src/debug/res/xml/shortcuts.xml")
        assertTrue("main shortcuts.xml must exist", mainFile.exists())
        assertTrue("debug shortcuts.xml must exist", debugFile.exists())

        val idRegex = Regex("""android:shortcutId="([^"]+)"""")
        val pkgRegex = Regex("""android:targetPackage="([^"]+)"""")
        val mainText = mainFile.readText()
        val debugText = debugFile.readText()

        val mainIds = idRegex.findAll(mainText).map { it.groupValues[1] }.toSet()
        val debugIds = idRegex.findAll(debugText).map { it.groupValues[1] }.toSet()
        assertEquals(mainIds, debugIds)
        assertTrue("quick_log_income" in debugIds)

        val mainPkgs = pkgRegex.findAll(mainText).map { it.groupValues[1] }.toSet()
        val debugPkgs = pkgRegex.findAll(debugText).map { it.groupValues[1] }.toSet()
        assertEquals(setOf("ir.farmoon.vehiclelog"), mainPkgs)
        assertEquals(setOf("ir.farmoon.vehiclelog.debug"), debugPkgs)
    }
}
