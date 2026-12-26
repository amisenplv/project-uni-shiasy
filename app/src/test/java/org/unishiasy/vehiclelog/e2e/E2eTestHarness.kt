package org.unishiasy.vehiclelog.e2e

import android.app.Activity
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.shadows.ShadowContentResolver
import org.robolectric.shadows.ShadowLooper
import org.unishiasy.vehiclelog.AppContainer
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.VehicleLedgerApplication
import org.unishiasy.vehiclelog.data.EntryInput
import org.unishiasy.vehiclelog.data.EntrySaveResult
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.OdometerInput
import org.unishiasy.vehiclelog.data.ReminderInput
import org.unishiasy.vehiclelog.data.ReminderRepository
import org.unishiasy.vehiclelog.data.ReminderWriteResult
import org.unishiasy.vehiclelog.data.VehicleInput
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.VehicleSaveResult
import org.unishiasy.vehiclelog.data.backup.BackupOutcome
import org.unishiasy.vehiclelog.data.backup.BackupRepository
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.data.local.reminderConstraints
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.domain.toPersianGroupedDigits
import org.unishiasy.vehiclelog.domain.withPersianDigits
import org.unishiasy.vehiclelog.reminders.ReminderNotifications
import org.unishiasy.vehiclelog.ui.settings.ThemeMode

/**
 * Opaque-box E2E test harness driving the production [MainActivity] and [AppContainer]
 * through Compose UI semantics, Room persistence, and Robolectric SAF interception.
 */
abstract class E2eTestHarness {

    @get:Rule
    val compose: ComposeTestRule = createEmptyComposeRule()

    protected val context: Context
        get() = RuntimeEnvironment.getApplication()

    protected val app: VehicleLedgerApplication
        get() = RuntimeEnvironment.getApplication() as VehicleLedgerApplication

    protected val container: AppContainer
        get() = app.container

    private var scenario: ActivityScenario<MainActivity>? = null
    private val tempFiles = mutableListOf<File>()
    private val createdAtSeq = AtomicLong(1_700_000_000_000L)
    private var activeExportFile: File? = null

    @Before
    fun baseSetUp() {
        RuntimeEnvironment.setFontScale(1.0f)
        cleanAppState()
    }

    @After
    fun baseTearDown() {
        scenario?.close()
        scenario = null
        tempFiles.forEach { it.delete() }
        tempFiles.clear()
        RuntimeEnvironment.setFontScale(1.0f)
        cleanAppState()
    }

    private fun cleanAppState() {
        context.deleteDatabase("vehicle-ledger.db")
        val dbFile = context.getDatabasePath("vehicle-ledger.db")
        File(dbFile.absolutePath + "-wal").delete()
        File(dbFile.absolutePath + "-shm").delete()
        listOf(
            "vehicle_log_appearance",
            "vehicle_log_backup_meta",
            "vehicle_log_selection",
            "vehicle_log_reminder_prefs",
            "vehicle_log_reminder_delivery",
        ).forEach { prefsName ->
            context.deleteSharedPreferences(prefsName)
        }
    }

    // ---- Relative Tehran/Jalali Date Helpers (clock-agnostic) ----

    protected val todayTehran: LocalDate
        get() = JalaliDates.captureDefaultDate(Clock.systemUTC())

    internal val currentJalaliMonth: JalaliMonth
        get() = JalaliDates.monthOf(todayTehran)!!

    protected fun currentJalaliYear(): Int = currentJalaliMonth.year

    protected fun jalaliDate(year: Int, month: Int, day: Int): LocalDate =
        JalaliDates.toLocalDate(year, month, day)!!

    protected fun currentMonthStart(): LocalDate =
        jalaliDate(currentJalaliMonth.year, currentJalaliMonth.month, 1)

    internal fun previousJalaliMonth(): JalaliMonth {
        val prevYear = if (currentJalaliMonth.month == 1) currentJalaliMonth.year - 1 else currentJalaliMonth.year
        val prevMonth = if (currentJalaliMonth.month == 1) 12 else currentJalaliMonth.month - 1
        return JalaliMonth(prevYear, prevMonth)
    }

    protected fun previousMonthDate(day: Int = 15): LocalDate {
        val prev = previousJalaliMonth()
        val safeDay = day.coerceAtMost(JalaliDates.monthLength(prev.year, prev.month))
        return jalaliDate(prev.year, prev.month, safeDay)
    }

    protected fun previousYearDate(month: Int = 6, day: Int = 15): LocalDate {
        val prevYear = currentJalaliYear() - 1
        val safeDay = day.coerceAtMost(JalaliDates.monthLength(prevYear, month))
        return jalaliDate(prevYear, month, safeDay)
    }

    protected fun monthsAgoDate(months: Int): LocalDate =
        LocalDate.parse(JalaliDates.addMonths(todayTehran.toString(), -months)!!)

    protected fun pNum(value: Long): String = value.toPersianGroupedDigits()
    protected fun pNum(value: Int): String = value.toString().withPersianDigits()

    // ---- Seeding Helpers via AppContainer ----

    protected fun seedVehicle(
        displayLabel: String = "سمند LX",
        productionYear: String? = "1400",
        productionYearCalendar: String? = "solar_hijri",
        tankCapacityLiters: String = "60",
    ): VehicleEntity = runBlocking {
        val result = container.vehicleRepository.create(
            VehicleInput(
                displayLabel = displayLabel,
                productionYear = productionYear,
                productionYearCalendar = productionYearCalendar,
                tankCapacityLiters = tankCapacityLiters,
            ),
        )
        assertTrue("Expected vehicle creation to succeed, got $result", result is VehicleSaveResult.Created)
        val created = result as VehicleSaveResult.Created
        checkNotNull(container.vehicleRepository.findById(created.id))
    }

    protected fun seedFuelEntry(
        vehicleId: String,
        occurredOn: LocalDate,
        amountRials: Long?,
        volumeLiters: String?,
        kilometers: Long? = null,
        isFullTank: Boolean = true,
        unitPriceRialsPerLiter: Long? = null,
        occurredAtMinute: Int? = null,
        stationName: String? = null,
        notes: String? = null,
    ): UUID = runBlocking {
        val id = UUID.randomUUID()
        val res = container.ledgerRepository.create(
            id = id,
            createdAtEpochMillis = createdAtSeq.incrementAndGet(),
            input = EntryInput(
                vehicleId = vehicleId,
                category = "fuel",
                occurredOn = occurredOn.toString(),
                amountRials = amountRials,
                fuelVolumeLiters = volumeLiters,
                notes = notes,
                stationName = stationName,
                isFullTank = isFullTank,
                occurredAtMinute = occurredAtMinute,
                fuelUnitPriceRialsPerLiter = unitPriceRialsPerLiter,
            ),
            kilometers = kilometers,
        )
        assertEquals("Fuel seed failed", EntrySaveResult.Saved, res)
        id
    }

    protected fun seedEntry(
        vehicleId: String,
        category: String,
        occurredOn: LocalDate,
        amountRials: Long? = null,
        kilometers: Long? = null,
        notes: String? = null,
        policyType: String? = null,
        policyExpiresOn: String? = null,
        policyReminder: Boolean = false,
        policyInsurer: String? = null,
        occurredAtMinute: Int? = null,
    ): UUID = runBlocking {
        val id = UUID.randomUUID()
        val res = container.ledgerRepository.create(
            id = id,
            createdAtEpochMillis = createdAtSeq.incrementAndGet(),
            input = EntryInput(
                vehicleId = vehicleId,
                category = category,
                occurredOn = occurredOn.toString(),
                amountRials = amountRials,
                notes = notes,
                occurredAtMinute = occurredAtMinute,
                policyType = policyType,
                policyExpiresOn = policyExpiresOn,
                policyReminder = policyReminder,
                policyInsurer = policyInsurer,
            ),
            kilometers = kilometers,
        )
        assertEquals("Entry seed failed for category=$category", EntrySaveResult.Saved, res)
        id
    }

    protected fun seedStandaloneOdometer(
        vehicleId: String,
        occurredOn: LocalDate,
        kilometers: Long,
    ): UUID = runBlocking {
        val id = UUID.randomUUID()
        val res = container.ledgerRepository.createStandaloneReading(
            id = id,
            input = OdometerInput(
                vehicleId = vehicleId,
                occurredOn = occurredOn.toString(),
                kilometers = kilometers,
            ),
        )
        assertEquals("Odometer seed failed", EntrySaveResult.Saved, res)
        id
    }

    protected fun seedReminder(
        vehicleId: String,
        title: String,
        dueOn: LocalDate? = null,
        dueKilometers: Long? = null,
    ): UUID = runBlocking {
        val id = UUID.randomUUID()
        val res = container.reminderRepository.create(
            vehicleId = vehicleId,
            id = id,
            input = ReminderInput(
                title = title,
                dueOn = dueOn?.toString(),
                dueKilometers = dueKilometers,
            ),
        )
        assertEquals("Reminder seed failed", ReminderWriteResult.Saved, res)
        id
    }

    /**
     * Exports a JSON backup from an isolated in-memory Room database so [AppContainer]'s
     * production `vehicle-ledger.db` singleton remains untouched and empty before restore.
     */
    internal fun exportBackupFromIsolatedSource(
        seedBlock: suspend (VehicleRepository, LedgerRepository, ReminderRepository) -> Unit,
    ): ByteArray {
        val sourceDb = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .addCallback(reminderConstraints)
            .allowMainThreadQueries()
            .build()
        return try {
            val vehicleRepo = VehicleRepository(sourceDb.vehicleDao())
            val ledgerRepo = LedgerRepository(sourceDb)
            val reminderRepo = ReminderRepository(sourceDb, ledgerRepo)
            val backupRepo = BackupRepository(
                sourceDb,
                ReminderNotifications(context, reminderRepo::activeDateReminders),
                reconcileSchedule = {},
            )
            val out = ByteArrayOutputStream()
            runBlocking {
                seedBlock(vehicleRepo, ledgerRepo, reminderRepo)
                assertEquals(BackupOutcome.Exported, backupRepo.export { out })
            }
            out.toByteArray()
        } finally {
            sourceDb.close()
        }
    }

    // ---- Activity Lifecycle Helpers ----

    protected fun launchMainActivity(
        themeMode: ThemeMode = ThemeMode.LIGHT,
        recordFreshBackup: Boolean = true,
        selectedVehicleId: String? = null,
    ): MainActivity {
        container.appearancePreferences.setThemeMode(themeMode)
        if (recordFreshBackup) {
            container.backupPreferences.recordExport(System.currentTimeMillis())
        }
        if (selectedVehicleId != null) {
            container.selectedVehiclePreferences.setSelectedVehicleId(selectedVehicleId)
        }
        scenario?.close()
        val launched = ActivityScenario.launch(MainActivity::class.java)
        scenario = launched
        lateinit var act: MainActivity
        launched.onActivity { act = it }
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
        return act
    }

    protected fun restartMainActivity(
        themeMode: ThemeMode? = null,
    ): MainActivity {
        if (themeMode != null) {
            container.appearancePreferences.setThemeMode(themeMode)
        }
        scenario?.close()
        val launched = ActivityScenario.launch(MainActivity::class.java)
        scenario = launched
        lateinit var act: MainActivity
        launched.onActivity { act = it }
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
        return act
    }

    protected fun currentActivity(): MainActivity {
        lateinit var act: MainActivity
        checkNotNull(scenario).onActivity { act = it }
        return act
    }

    // ---- Compose Wait & Interaction Helpers ----

    protected fun waitForTag(
        tag: String,
        timeoutMillis: Long = 5_000,
        useUnmergedTree: Boolean = false,
    ): SemanticsNodeInteraction {
        compose.waitUntil(timeoutMillis) {
            ShadowLooper.idleMainLooper()
            compose.onAllNodesWithTag(tag, useUnmergedTree = useUnmergedTree).fetchSemanticsNodes().isNotEmpty()
        }
        return compose.onNodeWithTag(tag, useUnmergedTree = useUnmergedTree)
    }

    protected fun waitForText(
        text: String,
        substring: Boolean = true,
        timeoutMillis: Long = 5_000,
    ): SemanticsNodeInteraction {
        compose.waitUntil(timeoutMillis) {
            ShadowLooper.idleMainLooper()
            compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
        return compose.onNodeWithText(text, substring = substring)
    }

    protected fun waitForContentDescription(
        description: String,
        timeoutMillis: Long = 5_000,
    ): SemanticsNodeInteraction {
        compose.waitUntil(timeoutMillis) {
            ShadowLooper.idleMainLooper()
            compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
        }
        return compose.onNodeWithContentDescription(description)
    }

    protected fun waitUntilCondition(
        timeoutMillis: Long = 5_000,
        condition: () -> Boolean,
    ) {
        compose.waitUntil(timeoutMillis) {
            ShadowLooper.idleMainLooper()
            condition()
        }
    }

    /**
     * Waits until [tag] (or any unmerged descendant under [tag]) exposes text containing [expectedText].
     * Prevents Loading-state races and works for both merged and unmerged containers.
     */
    protected fun waitForTagText(
        tag: String,
        expectedText: String,
        substring: Boolean = true,
        timeoutMillis: Long = 5_000,
        scrollTo: Boolean = false,
    ) {
        if (scrollTo) {
            runCatching { waitForTag(tag, timeoutMillis).performScrollTo() }
        }
        val matcher = (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))) and
            hasText(expectedText, substring = substring)
        compose.waitUntil(timeoutMillis) {
            ShadowLooper.idleMainLooper()
            compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /**
     * Waits until [tag] (or any unmerged descendant under [tag]) exposes text matching any of [candidates].
     */
    protected fun assertNodeTextMatchesAny(
        tag: String,
        vararg candidates: String,
        substring: Boolean = true,
        timeoutMillis: Long = 5_000,
        scrollTo: Boolean = false,
    ) {
        require(candidates.isNotEmpty())
        if (scrollTo) {
            runCatching { waitForTag(tag, timeoutMillis).performScrollTo() }
        }
        val textMatcher = candidates
            .map { hasText(it, substring = substring) }
            .reduce { acc, next -> acc or next }
        val fullMatcher = (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))) and textMatcher
        compose.waitUntil(timeoutMillis) {
            ShadowLooper.idleMainLooper()
            compose.onAllNodes(fullMatcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /**
     * Waits until a non-lazy parent container [parentTag] scrolls into view and contains a descendant
     * (or self) node matching [expectedText].
     */
    protected fun assertParentContainsText(
        parentTag: String,
        expectedText: String,
        substring: Boolean = true,
        timeoutMillis: Long = 5_000,
    ) {
        waitForTag(parentTag, timeoutMillis).performScrollTo()
        waitForTagText(parentTag, expectedText, substring = substring, timeoutMillis = timeoutMillis)
    }

    protected fun assertParentContainsAnyText(
        parentTag: String,
        vararg candidates: String,
        substring: Boolean = true,
        timeoutMillis: Long = 5_000,
    ) {
        waitForTag(parentTag, timeoutMillis).performScrollTo()
        assertNodeTextMatchesAny(parentTag, *candidates, substring = substring, timeoutMillis = timeoutMillis)
    }

    /**
     * Waits for async data inside a LazyColumn [listTag], scrolls the matching descendant item into view,
     * and verifies at least one descendant/self matches any of [candidates].
     */
    protected fun assertLazyListContainsAnyText(
        listTag: String,
        vararg candidates: String,
        substring: Boolean = true,
        timeoutMillis: Long = 5_000,
    ) {
        require(candidates.isNotEmpty())
        val textMatcher = candidates
            .map { hasText(it, substring = substring) }
            .reduce { acc, next -> acc or next }
        val scopedMatcher = (hasTestTag(listTag) or hasAnyAncestor(hasTestTag(listTag))) and textMatcher
        compose.waitUntil(timeoutMillis) {
            ShadowLooper.idleMainLooper()
            val listNodes = compose.onAllNodesWithTag(listTag).fetchSemanticsNodes()
            if (listNodes.isEmpty()) return@waitUntil false
            val found = runCatching {
                compose.onNodeWithTag(listTag).performScrollToNode(textMatcher)
            }.isSuccess
            if (!found) {
                resetListScrollToTop(listTag)
            }
            compose.onAllNodes(scopedMatcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    protected fun assertLazyListContainsText(
        listTag: String,
        expectedText: String,
        substring: Boolean = true,
        timeoutMillis: Long = 5_000,
    ) {
        assertLazyListContainsAnyText(listTag, expectedText, substring = substring, timeoutMillis = timeoutMillis)
    }

    protected fun assertReminderProgressFraction(
        reminderId: UUID,
        expectedRange: ClosedFloatingPointRange<Float>,
        timeoutMillis: Long = 5_000,
    ) {
        val barTag = "reminderProgressBar:$reminderId"
        scrollListToTag("remindersScreen", barTag)
        val matcher = (hasTestTag(barTag) or hasAnyAncestor(hasTestTag(barTag))) and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
        compose.waitUntil(timeoutMillis) {
            ShadowLooper.idleMainLooper()
            compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        val info = compose.onAllNodes(matcher, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .first()
            .config[SemanticsProperties.ProgressBarRangeInfo]
        assertTrue(
            "Expected progress for $reminderId in $expectedRange but was ${info.current}",
            info.current in expectedRange,
        )
    }

    protected fun clickTag(tag: String, useUnmergedTree: Boolean = false) {
        waitForTag(tag, useUnmergedTree = useUnmergedTree).performClick()
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    protected fun scrollAndClickTag(tag: String, useUnmergedTree: Boolean = false) {
        val node = waitForTag(tag, useUnmergedTree = useUnmergedTree)
        val semanticsNode = node.fetchSemanticsNode()
        var parent = semanticsNode.parent
        var hasScrollableAncestor = false
        while (parent != null) {
            if (SemanticsActions.ScrollBy in parent.config) {
                hasScrollableAncestor = true
                break
            }
            parent = parent.parent
        }
        if (hasScrollableAncestor) {
            node.performScrollTo()
            compose.waitForIdle()
            ensureClearsBottomOverlays(tag, useUnmergedTree = useUnmergedTree)
        }
        waitForTag(tag, useUnmergedTree = useUnmergedTree).performClick()
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    protected fun replaceTextTag(tag: String, value: String, scrollTo: Boolean = false) {
        val node = waitForTag(tag)
        if (scrollTo) node.performScrollTo()
        node.performTextReplacement(value)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    protected fun scrollHomeToEnd() {
        waitForTag("homeScreen").performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 10_000f) }
        compose.waitForIdle()
    }

    protected fun scrollListToTag(listTag: String, itemTag: String, timeoutMillis: Long = 5_000) {
        compose.waitUntil(timeoutMillis) {
            ShadowLooper.idleMainLooper()
            if (compose.onAllNodesWithTag(listTag).fetchSemanticsNodes().isEmpty()) return@waitUntil false
            if (compose.onAllNodesWithTag(itemTag).fetchSemanticsNodes().isNotEmpty()) {
                runCatching { compose.onNodeWithTag(itemTag).performScrollTo() }
                true
            } else {
                val foundDownward = runCatching {
                    compose.onNodeWithTag(listTag).performScrollToNode(hasTestTag(itemTag))
                }.isSuccess
                if (foundDownward) {
                    true
                } else {
                    resetListScrollToTop(listTag)
                    false
                }
            }
        }
        compose.waitForIdle()
        ensureClearsBottomOverlays(itemTag, scrollableTag = listTag)
    }

    private fun resetListScrollToTop(listTag: String) {
        val listNode = compose.onAllNodesWithTag(listTag).fetchSemanticsNodes().firstOrNull() ?: return
        if (SemanticsActions.ScrollToIndex in listNode.config) {
            runCatching {
                compose.onNodeWithTag(listTag).performSemanticsAction(SemanticsActions.ScrollToIndex) { it(0) }
            }
        } else if (SemanticsActions.ScrollBy in listNode.config) {
            runCatching {
                compose.onNodeWithTag(listTag).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -50_000f) }
            }
        }
    }

    private fun rootNodeId(node: SemanticsNode): Int {
        var current = node
        while (current.parent != null) {
            current = current.parent!!
        }
        return current.id
    }

    private fun findScrollableAncestor(node: SemanticsNode): SemanticsNode? {
        var current = node.parent
        while (current != null) {
            if (SemanticsActions.ScrollBy in current.config) return current
            current = current.parent
        }
        return null
    }

    private fun ensureClearsBottomOverlays(
        targetTag: String,
        scrollableTag: String? = null,
        useUnmergedTree: Boolean = false,
    ) {
        val targetNode = compose.onAllNodesWithTag(targetTag, useUnmergedTree = useUnmergedTree)
            .fetchSemanticsNodes()
            .firstOrNull()
            ?: return
        val targetRootId = rootNodeId(targetNode)
        val targetBounds = targetNode.boundsInRoot
        val blockingTop = listOf("appBottomDock", "reminderFab", "entryFab")
            .flatMap { overlayTag ->
                compose.onAllNodesWithTag(overlayTag).fetchSemanticsNodes()
            }
            .filter { overlay ->
                rootNodeId(overlay) == targetRootId &&
                    overlay.boundsInRoot.height > 0f &&
                    targetBounds.left < overlay.boundsInRoot.right &&
                    targetBounds.right > overlay.boundsInRoot.left
            }
            .minOfOrNull { it.boundsInRoot.top }
            ?: return

        val scrollDeltaPx = (targetBounds.bottom - blockingTop) + 24f
        if (scrollDeltaPx <= 0f) return

        val scrollable = if (scrollableTag != null) {
            compose.onNodeWithTag(scrollableTag)
        } else {
            val ancestor = findScrollableAncestor(targetNode) ?: return
            compose.onNode(SemanticsMatcher("ScrollableAncestor(${ancestor.id})") { it.id == ancestor.id })
        }
        runCatching {
            scrollable.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, scrollDeltaPx) }
        }
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    protected fun assertMinimumTouchTarget(
        tag: String,
        minDp: Dp = 48.dp,
        useUnmergedTree: Boolean = false,
        scrollTo: Boolean = false,
        listTag: String? = null,
    ) {
        if (listTag != null) {
            scrollListToTag(listTag, tag)
        } else if (scrollTo) {
            waitForTag(tag, useUnmergedTree = useUnmergedTree).performScrollTo()
        }
        val bounds = waitForTag(tag, useUnmergedTree = useUnmergedTree).getUnclippedBoundsInRoot()
        val width = bounds.right - bounds.left
        val height = bounds.bottom - bounds.top
        assertTrue("Expected $tag width ($width) >= $minDp", width >= minDp)
        assertTrue("Expected $tag height ($height) >= $minDp", height >= minDp)
    }

    protected fun assertNodeHasError(tag: String, expectedErrorText: String? = null) {
        val node = waitForTag(tag)
        if (expectedErrorText != null) {
            node.assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, expectedErrorText))
        } else {
            node.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        }
    }

    // ---- Navigation Helpers ----

    protected fun openHomeTab() {
        clickTag("dockTab:home")
        waitForTag("homeScreen")
    }

    protected fun openHistoryTab() {
        clickTag("dockTab:history")
        waitForTag("ledgerHistoryList")
    }

    protected fun openToolsTab() {
        clickTag("dockTab:tools")
        waitForTag("toolsHubScreen")
    }

    protected fun openDashboardFromHome() {
        scrollAndClickTag("homeOpenDashboard")
        waitForTag("monthlyDashboard")
    }

    protected fun openTripCalculatorFromTools() {
        openToolsTab()
        scrollAndClickTag("toolsCard:tripCalculator")
        waitForTag("tripCalculatorScreen")
    }

    protected fun openReportsExportFromTools() {
        openToolsTab()
        scrollAndClickTag("toolsCard:reportsExport")
        waitForTag("reportsExportScreen")
    }

    protected fun openSettingsFromTools() {
        openToolsTab()
        scrollAndClickTag("toolsCard:settingsBackup")
        waitForTag("backupSettings")
    }

    protected fun openSettingsFromHome() {
        clickTag("homeOpenSettings")
        waitForTag("backupSettings")
    }

    protected fun openRemindersFromHome() {
        clickTag("homeRemindersAction")
        waitForTag("remindersScreen")
    }

    protected fun openEntryFormFromFab(selectorTag: String) {
        clickTag("entryFab")
        waitForTag("entrySelectorSheet")
        clickTag(selectorTag)
    }

    protected fun navigateBackViaTopBar(backDescription: String = context.getString(R.string.ledger_back)) {
        waitForContentDescription(backDescription).performClick()
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    protected fun navigateBackViaAnyTopBar() {
        val candidates = listOf(
            context.getString(R.string.dashboard_back),
            context.getString(R.string.ledger_back),
            context.getString(R.string.date_picker_close),
        )
        val matcher = candidates
            .map { androidx.compose.ui.test.hasContentDescription(it) }
            .reduce { acc, next -> acc or next }
        val nodes = compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes()
        if (nodes.isNotEmpty()) {
            compose.onAllNodes(matcher, useUnmergedTree = true)[0].performClick()
        } else {
            currentActivity().onBackPressedDispatcher.onBackPressed()
        }
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    // ---- SAF CreateDocument Interception Helper ----

    protected fun performSafCreateDocument(
        triggerButtonTag: String,
        expectedMimeType: String,
        fileName: String,
        cancel: Boolean = false,
        scrollTrigger: Boolean = true,
    ): File {
        val authority = "org.unishiasy.vehiclelog.e2e.export"
        val outFile = File(context.cacheDir, "e2e-${UUID.randomUUID()}-$fileName")
        tempFiles.add(outFile)
        activeExportFile = outFile

        val openedStream = AtomicBoolean(false)

        val provider = object : ContentProvider() {
            override fun onCreate() = true
            override fun query(u: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
            override fun getType(u: Uri) = expectedMimeType
            override fun insert(u: Uri, v: ContentValues?): Uri? = null
            override fun delete(u: Uri, s: String?, a: Array<out String>?) = 0
            override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
            override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
                openedStream.set(true)
                return ParcelFileDescriptor.open(
                    checkNotNull(activeExportFile),
                    ParcelFileDescriptor.MODE_CREATE or
                        ParcelFileDescriptor.MODE_TRUNCATE or
                        ParcelFileDescriptor.MODE_READ_WRITE,
                )
            }
        }
        provider.attachInfo(context, ProviderInfo().apply { this.authority = authority })
        ShadowContentResolver.registerProviderInternal(authority, provider)

        val act = currentActivity()
        val shadowActivity = Shadows.shadowOf(act)
        waitUntilCondition {
            compose.onAllNodesWithTag(triggerButtonTag)
                .fetchSemanticsNodes()
                .firstOrNull()
                ?.let { SemanticsProperties.Disabled !in it.config } == true
        }
        if (scrollTrigger) {
            scrollAndClickTag(triggerButtonTag)
        } else {
            clickTag(triggerButtonTag)
        }

        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            shadowActivity.peekNextStartedActivityForResult() != null
        }
        val started = shadowActivity.nextStartedActivityForResult
        assertNotNull("Expected SAF CreateDocument activity launch", started)
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, started.intent.action)
        assertEquals(expectedMimeType, started.intent.type)

        val resultCode = if (cancel) Activity.RESULT_CANCELED else Activity.RESULT_OK
        val resultIntent = if (cancel) null else Intent().setData(Uri.parse("content://$authority/$fileName"))
        act.runOnUiThread {
            shadowActivity.receiveResult(started.intent, resultCode, resultIntent)
        }
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()

        val exportInProgressText = context.getString(R.string.export_status_in_progress)
        val backupInProgressText = context.getString(R.string.backup_exporting)
        if (!cancel) {
            compose.waitUntil(10_000) {
                ShadowLooper.idleMainLooper()
                val triggerEnabled = compose.onAllNodesWithTag(triggerButtonTag)
                    .fetchSemanticsNodes()
                    .firstOrNull()
                    ?.let { SemanticsProperties.Disabled !in it.config } == true
                val inProgressVisible = compose.onAllNodesWithText(exportInProgressText, substring = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                    compose.onAllNodesWithText(backupInProgressText, substring = true)
                        .fetchSemanticsNodes().isNotEmpty()
                openedStream.get() &&
                    outFile.exists() &&
                    outFile.length() > 0L &&
                    triggerEnabled &&
                    !inProgressVisible
            }
        } else {
            compose.waitUntil(5_000) {
                ShadowLooper.idleMainLooper()
                compose.onAllNodesWithTag(triggerButtonTag)
                    .fetchSemanticsNodes()
                    .firstOrNull()
                    ?.let { SemanticsProperties.Disabled !in it.config } == true
            }
        }
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
        return outFile
    }

    protected fun assertValidPdfFile(file: File) {
        assertTrue("Exported PDF must exist and be non-empty", file.exists() && file.length() > 100L)
        val bytes = file.readBytes()
        val header = String(bytes.copyOfRange(0, minOf(5, bytes.size)), Charsets.US_ASCII)
        assertEquals("PDF must begin with %PDF-", "%PDF-", header)
        val tail = String(bytes.copyOfRange(maxOf(0, bytes.size - 64), bytes.size), Charsets.US_ASCII)
        assertTrue("PDF must contain %%EOF trailer", tail.contains("%%EOF"))
    }

    protected fun readUtf8BomCsv(file: File): String {
        assertTrue("Exported CSV must exist and be non-empty", file.exists() && file.length() >= 3L)
        val bytes = file.readBytes()
        assertEquals("CSV byte[0] must be UTF-8 BOM 0xEF", 0xEF.toByte(), bytes[0])
        assertEquals("CSV byte[1] must be UTF-8 BOM 0xBB", 0xBB.toByte(), bytes[1])
        assertEquals("CSV byte[2] must be UTF-8 BOM 0xBF", 0xBF.toByte(), bytes[2])
        return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    }

    /**
     * Parses RFC 4180 CSV content into rows of unescaped cell values.
     */
    protected fun parseCsvRows(csv: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < csv.length) {
            val ch = csv[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < csv.length && csv[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < csv.length && csv[i + 1] == '\n') i++
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> cell.append(ch)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            rows.add(currentRow.toList())
        }
        return rows
    }
}
