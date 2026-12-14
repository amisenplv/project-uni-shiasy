package org.unishiasy.vehiclelog.ui.reminders

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.room.Room
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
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
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.OdometerInput
import org.unishiasy.vehiclelog.data.ReminderInput
import org.unishiasy.vehiclelog.data.ReminderRepository
import org.unishiasy.vehiclelog.data.ReminderThresholds
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.data.local.reminderConstraints
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RemindersScreenRobolectricTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val fixedInstant = Instant.parse("2026-04-10T08:00:00Z")
    private val clock = Clock.fixed(fixedInstant, ZoneOffset.UTC)
    private val todayTehran = JalaliDates.captureDefaultDate(clock)
    private val vehicle = VehicleEntity("rem-ui-v1", "car", "دنا پلاس")

    private lateinit var database: VehicleDatabase
    private lateinit var ledgerRepo: LedgerRepository
    private lateinit var reminderRepo: ReminderRepository
    private lateinit var reminderVm: RemindersViewModel

    @Before
    fun resetFontScaleBefore() {
        RuntimeEnvironment.setFontScale(1.0f)
    }

    @After
    fun tearDown() {
        if (::database.isInitialized) database.close()
        RuntimeEnvironment.setFontScale(1.0f)
    }

    private fun mountReminders(
        darkTheme: Boolean = false,
        widthDp: Dp? = null,
        heightDp: Dp? = null,
        fontScale: Float = 1.0f,
        thresholdsFlow: MutableStateFlow<ReminderThresholds> = MutableStateFlow(ReminderThresholds()),
        seed: suspend (LedgerRepository, ReminderRepository) -> Unit,
    ) {
        database = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(reminderConstraints)
            .build()
        ledgerRepo = LedgerRepository(database)
        reminderRepo = ReminderRepository(database, ledgerRepo, clock)
        runBlocking {
            database.vehicleDao().insert(vehicle)
            seed(ledgerRepo, reminderRepo)
        }
        reminderVm = RemindersViewModel(
            repository = reminderRepo,
            ledger = ledgerRepo,
            clock = clock,
            reminderThresholds = thresholdsFlow,
        )
        reminderVm.open(vehicle)

        val act = compose.activity
        act.runOnUiThread {
            act.setContent {
                val baseDensity = LocalDensity.current
                val state by reminderVm.state.collectAsState()
                androidx.compose.runtime.LaunchedEffect(vehicle.id) {
                    reminderVm.observe(vehicle.id)
                }
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(baseDensity.density, fontScale),
                ) {
                    VehicleLogTheme(darkTheme = darkTheme) {
                        val content: @androidx.compose.runtime.Composable () -> Unit = {
                            RemindersScreen(
                                vehicle = vehicle,
                                state = state,
                                viewModel = reminderVm,
                                notificationOptions = {},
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
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            reminderVm.state.value.list != null
        }
    }

    private fun assertProgressFraction(reminderId: UUID, expectedRange: ClosedFloatingPointRange<Float>) {
        val barTag = "reminderProgressBar:$reminderId"
        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag(barTag))
        val matcher = (hasTestTag(barTag) or hasAnyAncestor(hasTestTag(barTag))) and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
        val info = compose.onAllNodes(matcher, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .first()
            .config[SemanticsProperties.ProgressBarRangeInfo]
        assertTrue(
            "Expected progress for $reminderId in $expectedRange, got ${info.current}",
            info.current in expectedRange,
        )
    }

    @Test
    fun rendersDueAndUpcomingSectionsScopedRemainingKmAndProgressAcrossUrgencies() {
        val dueId = UUID.randomUUID()
        val approachingId = UUID.randomUUID()
        val normalId = UUID.randomUUID()

        mountReminders { ledger, reminders ->
            ledger.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicle.id, todayTehran.toString(), 50_000L))
            reminders.create(vehicle.id, dueId, ReminderInput("بیمه سررسیدشده", dueOn = todayTehran.minusDays(1).toString()))
            reminders.create(vehicle.id, approachingId, ReminderInput("روغن نزدیک", dueKilometers = 50_250L))
            reminders.create(vehicle.id, normalId, ReminderInput("تسمه تایم آینده", dueKilometers = 65_000L))
        }

        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag("reminderDueSection"))
        compose.onNodeWithTag("reminderDueSection").assertIsDisplayed()
        assertProgressFraction(dueId, 0.99f..1.01f)

        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag("reminders_upcoming_section"))
        compose.onNodeWithTag("reminders_upcoming_section").assertIsDisplayed()

        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag("reminder:$approachingId"))
        compose.onNode(
            hasTestTag("reminders_remaining_km") and
                hasAnyAncestor(hasTestTag("reminder:$approachingId")) and
                hasText(context.getString(R.string.reminders_remaining_km, "۲۵۰")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        assertProgressFraction(approachingId, 0.75f..0.99f)

        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag("reminder:$normalId"))
        compose.onNode(
            hasTestTag("reminders_remaining_km") and
                hasAnyAncestor(hasTestTag("reminder:$normalId")) and
                hasText(context.getString(R.string.reminders_remaining_km, "۱۵٬۰۰۰")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        assertProgressFraction(normalId, 0.0f..0.25f)
    }

    @Test
    fun missingMileageShowsWarningAndOmitsProgressBar() {
        val remId = UUID.randomUUID()
        mountReminders(darkTheme = true) { _, reminders ->
            reminders.create(vehicle.id, remId, ReminderInput("شمع موتور", dueKilometers = 30_000L))
        }

        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag("reminders_upcoming_section"))
        compose.onNodeWithText(context.getString(R.string.reminder_missing_mileage)).assertIsDisplayed()
        assertTrue(
            compose.onAllNodesWithTag("reminderProgressBar:$remId", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isEmpty(),
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp")
    fun compactDarkRtl150PercentFontMeets48dpTargetsAndCompletingOneOfTwoDueDoesNotStealScroll() {
        RuntimeEnvironment.setFontScale(1.5f)
        val dueDateId = UUID.fromString("00000000-0000-0000-0000-000000000001")
        val dueKmId = UUID.fromString("00000000-0000-0000-0000-000000000002")
        val upcomingId = UUID.fromString("00000000-0000-0000-0000-000000000003")

        mountReminders(darkTheme = true, widthDp = 320.dp, heightDp = 640.dp, fontScale = 1.5f) { ledger, reminders ->
            ledger.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicle.id, todayTehran.toString(), 50_000L))
            reminders.create(vehicle.id, dueDateId, ReminderInput("تمدید بیمه شخص ثالث", dueOn = todayTehran.toString()))
            reminders.create(vehicle.id, dueKmId, ReminderInput("تعویض روغن موتور", dueKilometers = 49_500L))
            reminders.create(vehicle.id, upcomingId, ReminderInput("بازدید تسمه تایم", dueKilometers = 70_000L))
        }

        // Complete 1st due reminder -> 2nd due reminder's complete button must stay reachable and >= 48dp without scroll contention
        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag("reminderComplete:$dueDateId"))
        val btnBounds = compose.onNodeWithTag("reminderComplete:$dueDateId").getUnclippedBoundsInRoot()
        assertTrue("Complete button height >= 48dp", btnBounds.bottom - btnBounds.top >= 48.dp)
        compose.onNodeWithTag("reminderComplete:$dueDateId").performClick()

        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            compose.onAllNodesWithTag("reminderComplete:$dueDateId").fetchSemanticsNodes().isEmpty()
        }

        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag("reminderComplete:$dueKmId"))
        compose.onNodeWithTag("reminderComplete:$dueKmId").assertIsDisplayed().performClick()

        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            compose.onAllNodesWithTag("reminderRecurringBanner").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("reminderRecurringBanner").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h470dp")
    fun completingSoleUpcomingReminderWhileScrolledDownScrollsRecurringBannerCleanlyIntoView() {
        RuntimeEnvironment.setFontScale(1.5f)
        val remId = UUID.randomUUID()
        mountReminders(widthDp = 320.dp, heightDp = 470.dp, fontScale = 1.5f) { ledger, reminders ->
            ledger.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicle.id, todayTehran.toString(), 25_200L))
            reminders.create(vehicle.id, remId, ReminderInput("تعویض روغن و فیلتر موتور برای سرویس دوره ای", dueKilometers = 30_200L))
        }

        // Scroll past the top heading so index 0 is scrolled off-screen and complete button is at bottom of viewport
        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag("reminderComplete:$remId"))
        compose.waitForIdle()
        compose.onNodeWithTag("reminderComplete:$remId").assertIsDisplayed().performClick()

        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            reminderVm.state.value.lastCompletedForRecurring?.id == remId.toString() &&
                compose.onAllNodesWithTag("reminderRecurringBanner").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()

        compose.onNodeWithTag("reminderRecurringBanner").assertIsDisplayed()
        val bannerBounds = compose.onNodeWithTag("reminderRecurringBanner").getUnclippedBoundsInRoot()
        val listBounds = compose.onNodeWithTag("remindersScreen").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected banner top (${bannerBounds.top}) >= list top (${listBounds.top}) without top clipping",
            bannerBounds.top >= listBounds.top,
        )
        assertTrue(
            "Expected banner bottom (${bannerBounds.bottom}) <= list bottom (${listBounds.bottom})",
            bannerBounds.bottom <= listBounds.bottom,
        )
    }

    @Test
    fun recurringNextPrefillSavesCleanlyWhenClickingReminderSave() {
        val remId = UUID.randomUUID()
        mountReminders { ledger, reminders ->
            ledger.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicle.id, todayTehran.toString(), 25_200L))
            reminders.create(vehicle.id, remId, ReminderInput("تعویض روغن بعدی", dueKilometers = 30_200L))
        }

        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag("reminderComplete:$remId"))
        compose.waitForIdle()
        compose.onNodeWithTag("reminderComplete:$remId").assertIsDisplayed().performClick()

        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            reminderVm.state.value.lastCompletedForRecurring?.id == remId.toString() &&
                compose.onAllNodesWithTag("reminderRecurringBanner").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onNodeWithTag("reminderRecurringBanner").assertIsDisplayed()

        compose.onNodeWithTag("reminderRecurringNext").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithTag("reminderRecurringNext").assertIsDisplayed().performClick()

        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            reminderVm.state.value.lastCompletedForRecurring == null &&
                reminderVm.state.value.draft.title == "تعویض روغن بعدی" &&
                reminderVm.state.value.draft.mileage == "۳۰۲۰۰"
        }
        compose.waitForIdle()

        compose.onNodeWithTag("reminderSave").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithTag("reminderSave").assertIsDisplayed().performClick()
        compose.waitForIdle()

        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            val current = reminderVm.state.value
            !current.writing &&
                current.message == ReminderMessage.Created &&
                current.list?.rows?.count { it.state == "active" } == 1
        }
        assertTrue(
            reminderVm.state.value.list?.rows?.any {
                it.state == "active" && it.title == "تعویض روغن بعدی" && it.dueKilometers == 30_200L
            } == true,
        )
    }
}
