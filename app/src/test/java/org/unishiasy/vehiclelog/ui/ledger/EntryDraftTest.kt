package org.unishiasy.vehiclelog.ui.ledger

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.EntryWithReading
import org.unishiasy.vehiclelog.data.LinkedReadingEdit
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.parseFuelVolumeMl
import org.unishiasy.vehiclelog.ui.reminders.ReminderThreshold

class EntryDraftTest {
    private val instant = Instant.parse("2026-03-20T20:30:00Z")
    private val clock = Clock.fixed(instant, ZoneId.of("America/New_York"))
    private val vehicleId = "vehicle-a"

    @Test
    fun capturesTehranDateAndSeparateTimestampAndConvertsExactValues() {
        val draft = EntryDraft.create(vehicleId, clock)
        assertEquals("۱۴۰۵/۰۱/۰۱", draft.date)
        assertEquals(instant.toEpochMilli(), draft.createdAt)
        val edited = draft.copy(fuelPrice = FuelPrice.Quota, volume = "۳٢٫۴۵۰", mileage = "۱٢0۰")
        val validation = edited.validate() as DraftValidation.Valid
        assertEquals(draft.id, edited.id)
        assertEquals(draft.createdAt, edited.createdAt)
        assertEquals("2026-03-21", validation.input.occurredOn)
        assertEquals(486750L, validation.input.amountRials)
        assertEquals(32450L, parseFuelVolumeMl(checkNotNull(validation.input.fuelVolumeLiters)))
        assertEquals(1200L, validation.kilometers)
    }

    @Test
    fun distinguishesBlankServiceAmountFromInvalidAmountAndValidatesAllFuelFields() {
        val draft = EntryDraft.create(vehicleId, clock)
        val invalid = draft.copy(date = "۱۴۰۴/۱۲/۳۰", mileage = "۱۲٫۱", volume = "bad", fuelPrice = FuelPrice.Custom, customFuelPrice = "0").validate() as DraftValidation.Invalid
        assertEquals(
            mapOf(
                EntryField.Amount to R.string.ledger_amount_required,
                EntryField.UnitPrice to R.string.ledger_fuel_price_invalid,
                EntryField.Date to R.string.ledger_date_invalid,
                EntryField.Volume to R.string.ledger_volume_invalid,
                EntryField.Mileage to R.string.ledger_mileage_invalid,
            ),
            invalid.errors,
        )
        val totalOnly = draft.copy(amount = "۴۸٬۰۰۰").validate() as DraftValidation.Valid
        assertEquals(480_000L, totalOnly.input.amountRials)
        assertNull(totalOnly.input.fuelVolumeLiters)
        assertNull(totalOnly.input.fuelUnitPriceRialsPerLiter)

        val mismatchedDetailed = draft.copy(amount = "۳۰۰٬۰۰۰٫۱", volume = "۲۰", fuelPrice = FuelPrice.Quota).validate() as DraftValidation.Valid
        assertEquals(3_000_001L, mismatchedDetailed.input.amountRials)
        assertEquals("۲۰", mismatchedDetailed.input.fuelVolumeLiters)
        assertEquals(15_000L, mismatchedDetailed.input.fuelUnitPriceRialsPerLiter)

        val service = draft.copy(category = EntryCategory.Parts, volume = "invalid")
        val valid = service.validate() as DraftValidation.Valid
        assertNull(valid.input.amountRials)
        assertNull(valid.input.fuelVolumeLiters)
        assertEquals(
            mapOf(EntryField.Amount to R.string.ledger_amount_invalid),
            (service.copy(amount = "۱۲٫۰۰").validate() as DraftValidation.Invalid).errors,
        )
    }

    @Test
    fun editPreservesUnsupportedDateAndReadingUntilExplicitReplacementOrRemoval() {
        val id = UUID.randomUUID()
        val entry = EntryEntity(id.toString(), vehicleId, "fuel", "2120-03-21", 15L, null, Long.MAX_VALUE, Long.MAX_VALUE)
        val reading = OdometerReadingEntity(UUID.randomUUID().toString(), vehicleId, entry.occurredOn, 700L, entry.id)
        val draft = checkNotNull(EntryDraft.edit(EntryWithReading(entry, reading)))
        assertEquals("", draft.date)
        assertEquals(id, draft.id)
        assertEquals(15L, draft.createdAt)
        val kept = draft.copy(notes = "بازبینی").validate() as DraftValidation.Valid
        assertEquals(LinkedReadingEdit.Keep, kept.readingEdit)
        assertEquals(entry.occurredOn, kept.input.occurredOn)
        assertEquals(Long.MAX_VALUE, kept.input.amountRials)
        assertEquals(Long.MAX_VALUE, parseFuelVolumeMl(checkNotNull(kept.input.fuelVolumeLiters)))
        val set = draft.copy(date = "۱۴۰۵/۰۱/۰۱", mileage = "۰").validate() as DraftValidation.Valid
        assertEquals("2026-03-21", set.input.occurredOn)
        assertEquals(LinkedReadingEdit.Set(0), set.readingEdit)
        val removed = draft.copy(omitMileage = true).validate() as DraftValidation.Valid
        assertEquals(LinkedReadingEdit.Remove, removed.readingEdit)
        val cleared = draft.copy(mileage = "", time = "۱۴:۳۰").validate() as DraftValidation.Valid
        assertEquals(LinkedReadingEdit.Remove, cleared.readingEdit)
        assertEquals(870, cleared.input.occurredAtMinute)
        assertEquals(null, kept.input.occurredAtMinute)

    }
    @Test
    fun calculatesPresetsAndCustomPriceInRialsAndRejectsInvalidTotals() {
        val draft = EntryDraft.create(vehicleId, clock).copy(volume = "۲٫۵")
        assertEquals(37_500L, draft.copy(fuelPrice = FuelPrice.Quota).fuelAmountRials())
        assertEquals(125_000L, draft.copy(fuelPrice = FuelPrice.Standard).fuelAmountRials())
        assertEquals(250_000L, draft.copy(fuelPrice = FuelPrice.Higher).fuelAmountRials())

        val custom = draft.copy(fuelPrice = FuelPrice.Custom, customFuelPrice = "۱٫۵", volume = "۰٫۳")
        assertEquals(4L, (custom.validate() as DraftValidation.Valid).input.amountRials)
        val invalid = custom.copy(customFuelPrice = "۰").validate() as DraftValidation.Invalid
        assertEquals(R.string.ledger_fuel_price_invalid, invalid.errors[EntryField.UnitPrice])
        val overflow = draft.copy(fuelPrice = FuelPrice.Higher, volume = "۹۲۲۳۳۷۲۰۳۶۸۵۴۷۷۵٫۸۰۷")
            .validate() as DraftValidation.Invalid
        assertEquals(R.string.ledger_fuel_total_invalid, overflow.errors[EntryField.UnitPrice])
    }

    @Test
    fun editingLegacyFuelKeepsTheAmountUnlessVolumeOrPriceChanges() {
        val entry = EntryEntity(
            UUID.randomUUID().toString(), vehicleId, "fuel", "2026-03-21", 15L, null, 123_451, 7_250,
        )
        val draft = checkNotNull(EntryDraft.edit(EntryWithReading(entry, null)))
        assertNull(draft.fuelPrice)
        assertEquals(123_451L, draft.copy(notes = "یادداشت", volume = "7.250").fuelAmountRials())
        assertEquals(246_902L, draft.copy(volume = "۱۴٫۵").fuelAmountRials())
        assertEquals(108_750L, draft.copy(fuelPrice = FuelPrice.Quota).fuelAmountRials())
    }

    @Test
    fun derivesUnitPriceAndPreservesTypedTotalWithoutExplicitRate() {
        val draft = EntryDraft.create(vehicleId, clock).copy(amount = "۱۲۰٬۰۰۰", volume = "۴۰")
        assertEquals(1_200_000L, draft.displayFuelTotalRials)
        assertEquals("۳٬۰۰۰", draft.derivedFuelRate)
        val valid = draft.validate() as DraftValidation.Valid
        assertEquals(1_200_000L, valid.input.amountRials)
        assertNull(valid.input.fuelUnitPriceRialsPerLiter)
    }

    @Test
    fun supportsServiceReminderOnlyForServiceCategories() {
        assertTrue(EntryCategory.OilChange.supportsServiceReminder)
        assertTrue(EntryCategory.Repair.supportsServiceReminder)
        assertTrue(EntryCategory.Parts.supportsServiceReminder)
        assertFalse(EntryCategory.Fuel.supportsServiceReminder)
        assertFalse(EntryCategory.Insurance.supportsServiceReminder)
        assertFalse(EntryCategory.Wash.supportsServiceReminder)
        assertFalse(EntryCategory.Other.supportsServiceReminder)
    }

    @Test
    fun serviceReminderAutoSelectsMileageWhenPresentAndFallsBackToDateWhenAbsent() {
        val base = EntryDraft.create(vehicleId, clock).copy(
            category = EntryCategory.OilChange,
            createServiceReminder = true,
            mileage = "۴۱٬۰۰۰".replace("٬", ""),
        )
        val withKm = base.validate() as DraftValidation.Valid
        val kmReminder = checkNotNull(withKm.serviceReminder)
        assertNull(kmReminder.dueOn)
        assertEquals(46_000L, kmReminder.dueKilometers)
        assertEquals("تعویض روغن بعدی", kmReminder.title)

        val withoutKm = base.copy(category = EntryCategory.Repair, mileage = "").validate() as DraftValidation.Valid
        val dateReminder = checkNotNull(withoutKm.serviceReminder)
        assertNull(dateReminder.dueKilometers)
        assertEquals("2026-09-23", dateReminder.dueOn)
        assertEquals("پیگیری تعمیر بعدی", dateReminder.title)
    }

    @Test
    fun serviceReminderExplicitCriterionHandlesFallbackOverflowLeapDayAndEditMode() {
        val repairDraft = EntryDraft.create(vehicleId, clock).copy(
            category = EntryCategory.Parts,
            createServiceReminder = true,
            serviceReminderThreshold = ReminderThreshold.Mileage,
            serviceReminderIntervalKm = 10_000L,
        )
        // Missing entry mileage & fallback -> invalid EntryField.ServiceReminder
        val missingKm = repairDraft.validate(fallbackMileageKm = null) as DraftValidation.Invalid
        assertEquals(R.string.entry_service_reminder_mileage_required, missingKm.errors[EntryField.ServiceReminder])

        // Fallback vehicle mileage used when provided
        val withFallback = repairDraft.validate(fallbackMileageKm = 80_000L) as DraftValidation.Valid
        assertEquals(90_000L, withFallback.serviceReminder?.dueKilometers)
        assertNull(withFallback.serviceReminder?.dueOn)

        // Explicit Date keeps dueKilometers == null even when entry mileage is entered (strict XOR)
        val explicitDate = repairDraft.copy(
            mileage = "50000",
            serviceReminderThreshold = ReminderThreshold.Date,
            serviceReminderIntervalMonths = 12,
        ).validate() as DraftValidation.Valid
        assertNull(explicitDate.serviceReminder?.dueKilometers)
        assertEquals("2027-03-21", explicitDate.serviceReminder?.dueOn)

        // Saturating mileage addition on Long.MAX_VALUE
        val saturated = repairDraft.copy(mileage = Long.MAX_VALUE.toString()).validate() as DraftValidation.Valid
        assertEquals(Long.MAX_VALUE, saturated.serviceReminder?.dueKilometers)

        // Jalali leap-day clamping: 1403/12/30 (2025-03-20) + 12 months -> 1404/12/29 (2026-03-20)
        val leapDay = repairDraft.copy(
            date = "۱۴۰۳/۱۲/۳۰",
            serviceReminderThreshold = ReminderThreshold.Date,
            serviceReminderIntervalMonths = 12,
        ).validate() as DraftValidation.Valid
        assertEquals("2026-03-20", leapDay.serviceReminder?.dueOn)

        // Year > 9999 overflow yields EntryField.ServiceReminder error
        val overflowDate = repairDraft.copy(
            date = "",
            originalGregorianDate = "9999-10-01",
            serviceReminderThreshold = ReminderThreshold.Date,
            serviceReminderIntervalMonths = 6,
        ).validate() as DraftValidation.Invalid
        assertEquals(R.string.entry_service_reminder_date_overflow, overflowDate.errors[EntryField.ServiceReminder])

        // Edit mode never emits serviceReminder even if createServiceReminder = true
        val edited = repairDraft.copy(editing = true, mileage = "50000").validate() as DraftValidation.Valid
        assertNull(edited.serviceReminder)
    }

}
