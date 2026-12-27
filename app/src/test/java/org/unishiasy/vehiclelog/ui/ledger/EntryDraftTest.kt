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

        val service = draft.copy(category = EntryCategory.Parts, volume = "invalid", mileage = "50000")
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
        assertEquals(75_000L, draft.copy(fuelPrice = FuelPrice.Standard).fuelAmountRials())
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
    fun supportsServiceReminderForServiceWashAndOtherCategories() {
        assertTrue(EntryCategory.OilChange.supportsServiceReminder)
        assertTrue(EntryCategory.Repair.supportsServiceReminder)
        assertTrue(EntryCategory.Parts.supportsServiceReminder)
        assertTrue(EntryCategory.Wash.supportsServiceReminder)
        assertTrue(EntryCategory.Other.supportsServiceReminder)
        assertFalse(EntryCategory.Fuel.supportsServiceReminder)
        assertFalse(EntryCategory.Insurance.supportsServiceReminder)
        assertEquals("کارواش بعدی", EntryCategory.Wash.defaultServiceReminderTitle())
        assertEquals("یادآور هزینه بعدی", EntryCategory.Other.defaultServiceReminderTitle())
    }

    @Test
    fun fuelTwoOfThreeAutoCalculationComputesMissingFieldAndRespectsManualOverride() {
        val base = EntryDraft.create(vehicleId, clock).copy(category = EntryCategory.Fuel)

        // 1. Volume + UnitPrice -> auto-fills Amount
        val withVolAndRate = base
            .copy(volume = "40").withFuelAutoCalculation(EntryField.Volume)
            .copy(fuelPrice = FuelPrice.Quota).withFuelAutoCalculation(EntryField.UnitPrice)
        assertEquals("۶۰٬۰۰۰", withVolAndRate.amount)
        assertEquals(EntryField.Amount, withVolAndRate.autoFilledFuelField)

        // Manual override of Amount preserves Volume and UnitPrice and clears autoFilledFuelField
        val overridden = withVolAndRate.copy(amount = "65000").withFuelAutoCalculation(EntryField.Amount)
        assertEquals("40", overridden.volume)
        assertEquals(FuelPrice.Quota, overridden.fuelPrice)
        assertNull(overridden.autoFilledFuelField)

        // 2. UnitPrice + Amount -> auto-fills Volume
        val withRateAndAmt = base
            .copy(fuelPrice = FuelPrice.Standard).withFuelAutoCalculation(EntryField.UnitPrice)
            .copy(amount = "150000").withFuelAutoCalculation(EntryField.Amount)
        assertEquals("۵۰", withRateAndAmt.volume)
        assertEquals(EntryField.Volume, withRateAndAmt.autoFilledFuelField)

        // 3. Volume + Amount -> auto-fills UnitPrice (preset match or Custom)
        val withVolAndAmt = base
            .copy(volume = "40").withFuelAutoCalculation(EntryField.Volume)
            .copy(amount = "120000").withFuelAutoCalculation(EntryField.Amount)
        assertEquals(FuelPrice.Standard, withVolAndAmt.fuelPrice)
        assertEquals(EntryField.UnitPrice, withVolAndAmt.autoFilledFuelField)
    }

    @Test
    fun fuelVolumeExceedingTankCapacityFailsValidation() {
        val draft = EntryDraft.create(vehicleId, clock).copy(
            category = EntryCategory.Fuel,
            volume = "55",
            fuelPrice = FuelPrice.Standard,
        )
        val invalid = draft.validate(tankCapacityMl = 50_000L) as DraftValidation.Invalid
        assertEquals(R.string.ledger_volume_exceeds_tank, invalid.errors[EntryField.Volume])

        val valid = draft.copy(volume = "50").validate(tankCapacityMl = 50_000L) as DraftValidation.Valid
        assertEquals("50", valid.input.fuelVolumeLiters)
    }

    @Test
    fun findOdometerConflictDetectsLowerThanEarlierAndHigherThanLater() {
        val readings = listOf(
            org.unishiasy.vehiclelog.data.local.OdometerReadingEntity("r1", vehicleId, "2026-03-10", 50_000L, "e1"),
            org.unishiasy.vehiclelog.data.local.OdometerReadingEntity("r2", vehicleId, "2026-03-20", 52_000L, "e2"),
        )
        val lower = findOdometerConflict(readings, "2026-03-25", 51_500L)
        assertEquals(OdometerConflictDetail.LowerThanEarlier(52_000L, "2026-03-20"), lower)

        val higher = findOdometerConflict(readings, "2026-03-15", 53_000L)
        assertEquals(OdometerConflictDetail.HigherThanLater(52_000L, "2026-03-20"), higher)

        assertNull(findOdometerConflict(readings, "2026-03-15", 51_000L))
    }

    @Test
    fun insurancePolicyDetailsValidateAndSerializeCorrectly() {
        val base = EntryDraft.create(vehicleId, clock).copy(
            category = EntryCategory.Insurance,
            amount = "9000000",
            policyType = "third_party",
            policyInsurer = "بیمه ایران",
            policyNumber = "1405123456",
            policyDiscountPercent = "35",
            policyCoverage = "100000000",
        )
        val valid = base.validate() as DraftValidation.Valid
        assertEquals("1405123456", valid.input.policyNumber)
        assertEquals(35, valid.input.policyDiscountPercent)
        assertEquals(1_000_000_000L, valid.input.policyCoverageRials)

        val badDiscount = base.copy(policyDiscountPercent = "120").validate() as DraftValidation.Invalid
        assertEquals(R.string.ledger_policy_discount_invalid, badDiscount.errors[EntryField.PolicyDiscount])

        val badCoverage = base.copy(policyCoverage = "0").validate() as DraftValidation.Invalid
        assertEquals(R.string.ledger_policy_coverage_invalid, badCoverage.errors[EntryField.PolicyCoverage])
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

        val washWithoutKm = base.copy(category = EntryCategory.Wash, amount = "200000", mileage = "").validate() as DraftValidation.Valid
        val dateReminder = checkNotNull(washWithoutKm.serviceReminder)
        assertNull(dateReminder.dueKilometers)
        assertEquals("2026-09-23", dateReminder.dueOn)
        assertEquals("کارواش بعدی", dateReminder.title)
    }

    @Test
    fun serviceReminderExplicitCriterionHandlesFallbackOverflowLeapDayAndEditMode() {
        val repairDraft = EntryDraft.create(vehicleId, clock).copy(
            category = EntryCategory.Wash,
            amount = "200000",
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

    @Test
    fun partNameRoundTripsInNotesAndPopulatesServiceReminderTitle() {
        val partsDraft = EntryDraft.create(vehicleId, clock).copy(
            category = EntryCategory.Parts,
            partName = "تسمه تایم",
            mileage = "60000",
            notes = "جنس اصلی",
            createServiceReminder = true,
            serviceReminderThreshold = ReminderThreshold.Date,
        )
        val valid = partsDraft.validate() as DraftValidation.Valid
        assertEquals("قطعه: تسمه تایم\nجنس اصلی", valid.input.notes)
        assertEquals("تعویض بعدی: تسمه تایم", valid.serviceReminder?.title)

        val (extractedPart, extractedNotes) = extractPartAndNotes(EntryCategory.Parts, valid.input.notes)
        assertEquals("تسمه تایم", extractedPart)
        assertEquals("جنس اصلی", extractedNotes)

        // Explicit serviceReminderPartName overrides partName in reminder title
        val repairWithSeparateReminderPart = partsDraft.copy(
            category = EntryCategory.Repair,
            partName = "جلوبندی",
            serviceReminderPartName = "لنت ترمز",
        ).validate() as DraftValidation.Valid
        assertEquals("تعمیر بعدی: لنت ترمز", repairWithSeparateReminderPart.serviceReminder?.title)
    }

    @Test
    fun editUsesGregorianCalendarAndEnglishDigitsAndPartPrefixRoundTripsAcrossLanguages() {
        val id = java.util.UUID.randomUUID()
        val entity = org.unishiasy.vehiclelog.data.local.EntryEntity(
            id = id.toString(),
            vehicleId = vehicleId,
            category = EntryCategory.Repair.key,
            occurredOn = "2026-03-21",
            createdAtEpochMillis = 1_700_000_000_000L,
            notes = "Part: Brake pads\nFront axle",
            amountRials = 2_500_000L,
            fuelVolumeMl = null,
            occurredAtMinute = 9 * 60 + 5,
        )
        val reading = org.unishiasy.vehiclelog.data.local.OdometerReadingEntity(
            id = java.util.UUID.randomUUID().toString(),
            vehicleId = vehicleId,
            occurredOn = "2026-03-21",
            kilometers = 42_000L,
            entryId = id.toString(),
        )
        val draft = EntryDraft.edit(
            org.unishiasy.vehiclelog.data.EntryWithReading(entity, reading),
            calendar = org.unishiasy.vehiclelog.ui.settings.CalendarSystem.GREGORIAN,
            language = org.unishiasy.vehiclelog.ui.settings.AppLanguage.ENGLISH,
        )!!
        assertEquals("2026-03-21", draft.date)
        assertEquals("09:05", draft.time)
        assertEquals("250,000", draft.amount)
        assertEquals("42000", draft.mileage)
        assertEquals("Brake pads", draft.partName)
        assertEquals("Front axle", draft.notes)

        val validEn = draft.validate(
            calendar = org.unishiasy.vehiclelog.ui.settings.CalendarSystem.GREGORIAN,
            language = org.unishiasy.vehiclelog.ui.settings.AppLanguage.ENGLISH,
        ) as DraftValidation.Valid
        assertEquals("Part: Brake pads\nFront axle", validEn.input.notes)

        // Legacy Persian prefix still extracts cleanly when editing in English.
        val (legacyPart, legacyNotes) = extractPartAndNotes(EntryCategory.Repair, "قطعه: لنت ترمز\nجلو")
        assertEquals("لنت ترمز", legacyPart)
        assertEquals("جلو", legacyNotes)
    }

    @Test
    fun otherCategorySupportsCustomTitleDisplayAndOptionalMileage() {
        val otherDraft = EntryDraft.create(vehicleId, clock).copy(
            category = EntryCategory.Other,
            customTitle = "عوارض آزادراه",
            amount = "120000",
            mileage = "64200",
            notes = "تهران - قم",
            createServiceReminder = true,
            serviceReminderThreshold = org.unishiasy.vehiclelog.ui.reminders.ReminderThreshold.Mileage,
            serviceReminderUseCustomKm = true,
            serviceReminderCustomKm = "7500",
        )
        val valid = otherDraft.validate() as DraftValidation.Valid
        assertEquals(64_200L, valid.kilometers)
        assertEquals("عنوان: عوارض آزادراه\nتهران - قم", valid.input.notes)
        assertEquals("عوارض آزادراه", formatEntryDisplayTitle(EntryCategory.Other.key, valid.input.notes, "سایر"))
        assertEquals("یادآور بعدی: عوارض آزادراه", valid.serviceReminder?.title)
        assertEquals(71_700L, valid.serviceReminder?.dueKilometers)

        // Round-trip through edit()
        val savedEntity = org.unishiasy.vehiclelog.data.local.EntryEntity(
            id = otherDraft.id.toString(),
            vehicleId = vehicleId,
            category = EntryCategory.Other.key,
            occurredOn = valid.input.occurredOn,
            createdAtEpochMillis = otherDraft.createdAt,
            notes = valid.input.notes,
            amountRials = valid.input.amountRials,
            fuelVolumeMl = null,
        )
        val edited = EntryDraft.edit(org.unishiasy.vehiclelog.data.EntryWithReading(savedEntity, null))!!
        assertEquals("عوارض آزادراه", edited.customTitle)
        assertEquals("تهران - قم", edited.notes)
    }

    @Test
    fun inlineServiceReminderSupportsCustomKmAndCustomDateAndRejectsInvalidValues() {
        val base = EntryDraft.create(vehicleId, clock).copy(
            category = EntryCategory.OilChange,
            amount = "950000",
            mileage = "80000",
            createServiceReminder = true,
        )

        val invalidCustomKm = base.copy(
            serviceReminderThreshold = org.unishiasy.vehiclelog.ui.reminders.ReminderThreshold.Mileage,
            serviceReminderUseCustomKm = true,
            serviceReminderCustomKm = "0",
        ).validate() as DraftValidation.Invalid
        assertEquals(
            org.unishiasy.vehiclelog.R.string.entry_service_reminder_custom_km_invalid,
            invalidCustomKm.errors[EntryField.ServiceReminder],
        )

        val validCustomDate = base.copy(
            serviceReminderThreshold = org.unishiasy.vehiclelog.ui.reminders.ReminderThreshold.Date,
            serviceReminderUseCustomDate = true,
            serviceReminderCustomDate = "۱۴۰۵/۰۵/۱۰",
        ).validate() as DraftValidation.Valid
        assertEquals("2026-08-01", validCustomDate.serviceReminder?.dueOn)

        val invalidPastDate = base.copy(
            serviceReminderThreshold = org.unishiasy.vehiclelog.ui.reminders.ReminderThreshold.Date,
            serviceReminderUseCustomDate = true,
            serviceReminderCustomDate = "۱۴۰۳/۰۱/۰۱",
        ).validate() as DraftValidation.Invalid
        assertEquals(
            org.unishiasy.vehiclelog.R.string.entry_service_reminder_custom_date_invalid,
            invalidPastDate.errors[EntryField.ServiceReminder],
        )
    }
}
