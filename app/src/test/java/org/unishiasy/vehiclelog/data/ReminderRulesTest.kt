package org.unishiasy.vehiclelog.data

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.domain.JalaliDates

class ReminderRulesTest {
    private val day = LocalDate.parse("2026-03-21")
    private val date = ReminderEntity("id", "vehicle", "Service", day.toString(), null, "active")
    private val mileage = date.copy(dueOn = null, dueKilometers = 100)

    @Test
    fun dateThresholdIsInclusive() {
        assertFalse(date.isDue(day.minusDays(1), null))
        assertTrue(date.isDue(day, null))
        assertTrue(date.isDue(day.plusDays(1), null))
    }

    @Test
    fun malformedDueOnReturnsFalseWithoutThrowing() {
        assertFalse(date.copy(dueOn = "not-a-date").isDue(day, null))
        assertFalse(date.copy(dueOn = "2026-02-29").isDue(day, null))
    }

    @Test
    fun dateThresholdUsesTehranMidnight() {
        fun tehranDate(instant: String) =
            JalaliDates.captureDefaultDate(Clock.fixed(Instant.parse(instant), ZoneOffset.UTC))

        assertFalse(date.isDue(tehranDate("2026-03-20T20:29:59Z"), null))
        assertTrue(date.isDue(tehranDate("2026-03-20T20:30:00Z"), null))
    }

    @Test
    fun mileageThresholdIsInclusiveAndRequiresKnownMileage() {
        assertFalse(mileage.isDue(day, 99))
        assertTrue(mileage.isDue(day, 100))
        assertTrue(mileage.isDue(day, 101))
        assertFalse(mileage.isDue(day, null))
        assertTrue(mileage.copy(dueKilometers = 0).isDue(day, 0))
    }

    @Test
    fun terminalStatesAreNeverDue() {
        for (state in listOf(ReminderState.Completed, ReminderState.Canceled)) {
            assertFalse(date.copy(state = state.key).isDue(day, 100))
            assertFalse(mileage.copy(state = state.key).isDue(day, 100))
        }
    }

    @Test
    fun validatesReminderInputs() {
        for (input in listOf(
            ReminderInput(" "),
            ReminderInput(" ", dueKilometers = 0),
            ReminderInput("Service"),
            ReminderInput("Service", "2026-02-29"),
            ReminderInput("Service", "2026-3-21"),
            ReminderInput("Service", "0000-01-01"),
            ReminderInput("Service", dueKilometers = -1),
        )) {
            assertFalse(input.toString(), input.isValid())
        }
        assertTrue(ReminderInput("Service", "2026-03-21", 0).isValid())
        assertTrue(ReminderInput("Service", "2028-02-29").isValid())
        assertTrue(ReminderInput("Service", dueKilometers = Long.MAX_VALUE).isValid())
    }

    @Test
    fun progressReturnsNullForTerminalStates() {
        for (state in listOf(ReminderState.Completed, ReminderState.Canceled)) {
            assertNull(date.copy(state = state.key).progress(day, 100))
            assertNull(date.copy(state = state.key).progress(day.plusDays(5), 100))
            assertNull(mileage.copy(state = state.key).progress(day, 100))
            assertNull(mileage.copy(state = state.key).progress(day, 200))
        }
    }

    @Test
    fun progressDateUrgencyAndFractionTransitions() {
        val thresholds = ReminderThresholds(earlyWarningDays = 14, earlyWarningKm = 500L)

        val far = date.progress(day.minusDays(60), null, thresholds)!!
        assertEquals(ReminderUrgency.NORMAL, far.urgency)
        assertEquals(0f, far.fraction, 0.0001f)
        assertEquals(0, far.percent)

        val mid = date.progress(day.minusDays(28), null, thresholds)!!
        assertEquals(ReminderUrgency.NORMAL, mid.urgency)
        assertEquals(0.5f, mid.fraction, 0.0001f)
        assertEquals(50, mid.percent)

        val justBeforeThreshold = date.progress(day.minusDays(15), null, thresholds)!!
        assertEquals(ReminderUrgency.NORMAL, justBeforeThreshold.urgency)
        assertEquals(41f / 56f, justBeforeThreshold.fraction, 0.001f)
        assertEquals(73, justBeforeThreshold.percent)

        val atThreshold = date.progress(day.minusDays(14), null, thresholds)!!
        assertEquals(ReminderUrgency.APPROACHING, atThreshold.urgency)
        assertEquals(0.75f, atThreshold.fraction, 0.0001f)
        assertEquals(75, atThreshold.percent)

        val halfwayWarning = date.progress(day.minusDays(7), null, thresholds)!!
        assertEquals(ReminderUrgency.APPROACHING, halfwayWarning.urgency)
        assertEquals(0.875f, halfwayWarning.fraction, 0.0001f)
        assertEquals(88, halfwayWarning.percent)

        val oneDayLeft = date.progress(day.minusDays(1), null, thresholds)!!
        assertEquals(ReminderUrgency.APPROACHING, oneDayLeft.urgency)
        assertTrue(oneDayLeft.fraction < 1f)
        assertEquals(98, oneDayLeft.percent)

        for (dueDay in listOf(day, day.plusDays(10))) {
            val due = date.progress(dueDay, null, thresholds)!!
            assertEquals(ReminderUrgency.DUE, due.urgency)
            assertEquals(1f, due.fraction, 0.0001f)
            assertEquals(100, due.percent)
        }
    }

    @Test
    fun progressMileageUrgencyAndFractionTransitions() {
        val thresholds = ReminderThresholds(earlyWarningDays = 14, earlyWarningKm = 500L)
        val oil = date.copy(dueOn = null, dueKilometers = 10_000L)

        assertNull(oil.progress(day, null, thresholds))
        assertNull(oil.progress(day, -1L, thresholds))

        val far = oil.progress(day, 5_000L, thresholds)!!
        assertEquals(ReminderUrgency.NORMAL, far.urgency)
        assertEquals(0f, far.fraction, 0.0001f)
        assertEquals(0, far.percent)

        val mid = oil.progress(day, 9_000L, thresholds)!!
        assertEquals(ReminderUrgency.NORMAL, mid.urgency)
        assertEquals(0.5f, mid.fraction, 0.0001f)
        assertEquals(50, mid.percent)

        val justBeforeThreshold = oil.progress(day, 9_499L, thresholds)!!
        assertEquals(ReminderUrgency.NORMAL, justBeforeThreshold.urgency)
        assertTrue(justBeforeThreshold.fraction < 0.75f)
        assertEquals(75, justBeforeThreshold.percent)

        val atThreshold = oil.progress(day, 9_500L, thresholds)!!
        assertEquals(ReminderUrgency.APPROACHING, atThreshold.urgency)
        assertEquals(0.75f, atThreshold.fraction, 0.0001f)
        assertEquals(75, atThreshold.percent)

        val halfway = oil.progress(day, 9_750L, thresholds)!!
        assertEquals(ReminderUrgency.APPROACHING, halfway.urgency)
        assertEquals(0.875f, halfway.fraction, 0.0001f)
        assertEquals(88, halfway.percent)

        val oneKmLeft = oil.progress(day, 9_999L, thresholds)!!
        assertEquals(ReminderUrgency.APPROACHING, oneKmLeft.urgency)
        assertTrue(oneKmLeft.fraction <= 0.99f)
        assertEquals(99, oneKmLeft.percent)

        for (km in listOf(10_000L, 12_345L)) {
            val due = oil.progress(day, km, thresholds)!!
            assertEquals(ReminderUrgency.DUE, due.urgency)
            assertEquals(1f, due.fraction, 0.0001f)
            assertEquals(100, due.percent)
        }

        val zeroDue = oil.copy(dueKilometers = 0L).progress(day, 0L, thresholds)!!
        assertEquals(ReminderUrgency.DUE, zeroDue.urgency)
        assertEquals(1f, zeroDue.fraction, 0.0001f)
        assertEquals(100, zeroDue.percent)
    }

    @Test
    fun progressWithZeroThresholdsDisablesApproachingState() {
        val zeroThresholds = ReminderThresholds(earlyWarningDays = 0, earlyWarningKm = 0L)
        val oil = date.copy(dueOn = null, dueKilometers = 10_000L)

        val datePending = date.progress(day.minusDays(1), null, zeroThresholds)!!
        assertEquals(ReminderUrgency.NORMAL, datePending.urgency)
        assertEquals(0f, datePending.fraction, 0.0001f)
        assertEquals(0, datePending.percent)

        val dateDue = date.progress(day, null, zeroThresholds)!!
        assertEquals(ReminderUrgency.DUE, dateDue.urgency)
        assertEquals(1f, dateDue.fraction, 0.0001f)
        assertEquals(100, dateDue.percent)

        val kmPending = oil.progress(day, 9_999L, zeroThresholds)!!
        assertEquals(ReminderUrgency.NORMAL, kmPending.urgency)
        assertEquals(0f, kmPending.fraction, 0.0001f)
        assertEquals(0, kmPending.percent)

        val kmDue = oil.progress(day, 10_000L, zeroThresholds)!!
        assertEquals(ReminderUrgency.DUE, kmDue.urgency)
        assertEquals(1f, kmDue.fraction, 0.0001f)
        assertEquals(100, kmDue.percent)
    }

    @Test
    fun progressHandlesMalformedInputsAndMatchesIsDueInvariant() {
        assertNull(date.copy(dueOn = "invalid").progress(day, null))
        assertNull(date.copy(dueOn = "0000-01-01").progress(day, null))
        assertNull(date.copy(dueOn = null, dueKilometers = null).progress(day, 100L))
        assertNull(mileage.copy(dueKilometers = -5L).progress(day, 100L))

        val validDateChecks = listOf(day.minusDays(30), day.minusDays(14), day.minusDays(1), day, day.plusDays(1))
        for (checkDay in validDateChecks) {
            val progress = date.progress(checkDay, null)!!
            assertEquals(date.isDue(checkDay, null), progress.urgency == ReminderUrgency.DUE)
        }
        val oil = date.copy(dueOn = null, dueKilometers = 10_000L)
        for (km in listOf(0L, 9_500L, 9_999L, 10_000L, 10_500L)) {
            val progress = oil.progress(day, km)!!
            assertEquals(oil.isDue(day, km), progress.urgency == ReminderUrgency.DUE)
        }
    }

    @Test
    fun progressHandlesExtremeThresholdsWithoutOverflow() {
        val extreme = ReminderThresholds(earlyWarningDays = Int.MAX_VALUE, earlyWarningKm = Long.MAX_VALUE / 2)
        val dateProgress = date.progress(day.minusDays(1), null, extreme)!!
        assertEquals(ReminderUrgency.APPROACHING, dateProgress.urgency)
        assertTrue(dateProgress.fraction in 0f..0.99f)
        assertTrue(dateProgress.percent in 0..99)

        val oil = date.copy(dueOn = null, dueKilometers = 10_000L)
        val kmProgress = oil.progress(day, 9_999L, extreme)!!
        assertEquals(ReminderUrgency.APPROACHING, kmProgress.urgency)
        assertTrue(kmProgress.fraction in 0f..0.99f)
        assertTrue(kmProgress.percent in 0..99)
    }
}
