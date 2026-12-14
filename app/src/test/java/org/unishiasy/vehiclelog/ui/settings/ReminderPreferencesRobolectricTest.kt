package org.unishiasy.vehiclelog.ui.settings

import android.content.Context
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.AppContainer
import org.unishiasy.vehiclelog.data.ReminderThresholds

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReminderPreferencesRobolectricTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Before
    @After
    fun cleanPrefs() {
        context.deleteSharedPreferences(ReminderPreferences.PREFS_NAME)
    }

    @Test
    fun defaultsTo14DaysAnd500KmWhenUnset() {
        val prefs = ReminderPreferences(context)
        assertEquals(ReminderThresholds(14, 500L), prefs.thresholds.value)
    }

    @Test
    fun persistsUpdatedThresholdsAcrossInstances() {
        val prefs = ReminderPreferences(context)
        prefs.setEarlyWarningDays(7)
        prefs.setEarlyWarningKm(1_200L)
        assertEquals(ReminderThresholds(7, 1_200L), prefs.thresholds.value)

        val reloaded = ReminderPreferences(context)
        assertEquals(ReminderThresholds(7, 1_200L), reloaded.thresholds.value)
    }

    @Test
    fun clampsNegativeValuesToZeroOnWriteAndRead() {
        val prefs = ReminderPreferences(context)
        prefs.setEarlyWarningDays(-5)
        prefs.setEarlyWarningKm(-100L)
        assertEquals(ReminderThresholds(0, 0L), prefs.thresholds.value)

        context.getSharedPreferences(ReminderPreferences.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt("early_warning_days", -3)
            .putLong("early_warning_km", -50L)
            .commit()

        val reloaded = ReminderPreferences(context)
        assertEquals(ReminderThresholds(0, 0L), reloaded.thresholds.value)
    }

    @Test
    fun appContainerExposesReminderPreferences() {
        val container = AppContainer(context)
        assertNotNull(container.reminderPreferences)
        container.reminderPreferences.setEarlyWarningDays(21)
        container.reminderPreferences.setEarlyWarningKm(750L)

        val reloaded = ReminderPreferences(context)
        assertEquals(ReminderThresholds(21, 750L), reloaded.thresholds.value)
    }

    @Test
    fun persistsZeroAndMaxBoundaryValuesAcrossInstances() {
        val prefs = ReminderPreferences(context)
        prefs.setEarlyWarningDays(0)
        prefs.setEarlyWarningKm(0L)
        assertEquals(ReminderThresholds(0, 0L), prefs.thresholds.value)
        assertEquals(ReminderThresholds(0, 0L), ReminderPreferences(context).thresholds.value)

        prefs.setEarlyWarningDays(Int.MAX_VALUE)
        prefs.setEarlyWarningKm(Long.MAX_VALUE)
        assertEquals(ReminderThresholds(Int.MAX_VALUE, Long.MAX_VALUE), prefs.thresholds.value)
        assertEquals(
            ReminderThresholds(Int.MAX_VALUE, Long.MAX_VALUE),
            ReminderPreferences(context).thresholds.value,
        )
    }

    @Test
    fun concurrentUpdatesKeepStateFlowAndSharedPreferencesSynchronized() {
        val prefs = ReminderPreferences(context)
        val threadCount = 4
        val updatesPerThread = 20
        val rounds = 25
        val executor = Executors.newFixedThreadPool(threadCount)
        try {
            for (round in 0 until rounds) {
                val startGate = CountDownLatch(1)
                val doneGate = CountDownLatch(threadCount)
                val failures = CopyOnWriteArrayList<Throwable>()
                for (t in 0 until threadCount) {
                    executor.execute {
                        try {
                            startGate.await()
                            for (i in 0 until updatesPerThread) {
                                val base = round * 100 + i * 10 + t
                                if ((t + i) % 2 == 0) {
                                    prefs.setEarlyWarningDays(base)
                                    prefs.setEarlyWarningKm(base.toLong() * 10L)
                                } else {
                                    prefs.setEarlyWarningKm(base.toLong() * 10L)
                                    prefs.setEarlyWarningDays(base)
                                }
                            }
                        } catch (e: Throwable) {
                            failures.add(e)
                        } finally {
                            doneGate.countDown()
                        }
                    }
                }
                startGate.countDown()
                assertTrue("Round $round timed out", doneGate.await(10, TimeUnit.SECONDS))
                failures.firstOrNull()?.let { throw AssertionError("Worker failed in round $round", it) }

                val reloaded = ReminderPreferences(context)
                assertEquals(
                    "In-memory StateFlow diverged from SharedPreferences in round $round",
                    reloaded.thresholds.value,
                    prefs.thresholds.value,
                )
            }
        } finally {
            executor.shutdownNow()
            executor.awaitTermination(5, TimeUnit.SECONDS)
        }
    }

    @Test
    fun parseEarlyWarningDaysInputNormalizesDigitsAndEnforcesBounds() {
        assertEquals(0, parseEarlyWarningDaysInput("0"))
        assertEquals(0, parseEarlyWarningDaysInput("۰"))
        assertEquals(20, parseEarlyWarningDaysInput("20"))
        assertEquals(20, parseEarlyWarningDaysInput("۲۰"))
        assertEquals(20, parseEarlyWarningDaysInput("٢٠"))
        assertEquals(1_000, parseEarlyWarningDaysInput("۱٬۰۰۰"))
        assertEquals(3_650, parseEarlyWarningDaysInput("3650"))
        assertNull(parseEarlyWarningDaysInput("-10"))
        assertNull(parseEarlyWarningDaysInput(""))
        assertNull(parseEarlyWarningDaysInput("   "))
        assertNull(parseEarlyWarningDaysInput("abc"))
        assertNull(parseEarlyWarningDaysInput("14.5"))
        assertNull(parseEarlyWarningDaysInput("3651"))
    }

    @Test
    fun parseEarlyWarningKmInputNormalizesDigitsAndEnforcesBounds() {
        assertEquals(0L, parseEarlyWarningKmInput("0"))
        assertEquals(0L, parseEarlyWarningKmInput("۰"))
        assertEquals(1_000L, parseEarlyWarningKmInput("1,000"))
        assertEquals(1_000L, parseEarlyWarningKmInput("۱٬۰۰۰"))
        assertEquals(750L, parseEarlyWarningKmInput("٧٥٠"))
        assertEquals(1_000_000L, parseEarlyWarningKmInput("1000000"))
        assertNull(parseEarlyWarningKmInput("-500"))
        assertNull(parseEarlyWarningKmInput(""))
        assertNull(parseEarlyWarningKmInput("abc"))
        assertNull(parseEarlyWarningKmInput("500.5"))
        assertNull(parseEarlyWarningKmInput("1000001"))
    }
}
