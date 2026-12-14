# QA and reliability

**QA-01 · Populated signed upgrade evidence stops before current schema · High / P0 / High confidence / M.** README and PLANS record a focused signed M4→RC5 Redmi run. The working tree adds MIGRATION_6_7 and an untracked 7.json. Code 6 debug install and an unsigned candidate are retained. The test app ID and signer path differ from production. A user could encounter an install refusal or inaccessible ledger on upgrade. Neither occurred in an audit device test. The separate historical M3→M4 physical gate remains open.

**Release criterion.** With approved signing custody, on disposable older and newer phones install each supported prior release, seed fuel, odometer, notes, reminders, multiple vehicles and fractional toman amounts, export and retain the file, upgrade through the intended distribution path, then reboot offline. Compare every record, ID, relationship and monthly total, including null defaults for policyInsurer. Verify candidate-only fields after another reopen. Record APK hashes, signer, OS, install result and counts. Signing mismatch requires an explicitly rehearsed transfer path. Close before handing the pilot APK to drivers.

| Additional reproducible scenario | Expected behavior |
|---|---|
| Kill process during draft, rotate with Persian IME open and reopen | No duplicate save. Document restored fields and any intended loss of unsaved input |
| Enter grouped Persian digits, zero, overflow and one fractional toman digit | Reject invalid values with field guidance and preserve exact valid rials |
| Cancel file picker, interrupt write, restore invalid file and retry on populated target | No partial inserts, original ledger and prior valid backup survive |
| Deny notifications, reboot offline, cross Tehran midnight | Ledger remains usable, reminders visible in-app, month totals move at intended boundary |
| Simulate read error, low space during save and repeated taps | Distinct recoverable error, no false success, exactly one committed row on successful retry |

Inventory counted 35 JVM test source files and 17 instrumentation files. Counts do not measure branch coverage. See the run ledger in 13-agent-handover.md for fresh results. No test was altered.

**QA-02 · Three unchanged Android JVM checks failed · High / P0 / High confidence in failures / M.** On the isolated baseline, 180/183 passed. HistoryFilterAndDetailRobolectricTest.kt:180 timed out waiting for entryDetailSheet after selecting a history row. LedgerScreenRobolectricTest.kt:113 did not display historyMonthHeader:1405-8. BackupPreferencesRobolectricTest.kt:179 timed out waiting for backupSettings after the stale-backup action. These compromise release evidence for finding a record and reaching backup guidance. A selector, fixture/layout or app behavior could explain each failure. No customer data loss was reproduced. Re-run the three named methods in isolation with the original fixture, inspect screen semantics at failure, then exercise the same action on the candidate. Require a reviewed cause for each, passing unchanged intended behavior checks and a green full suite before pilot. Risk: a timeout increase could conceal a broken journey.

**Migration failure detail.** The instrumented v4 fixture retained its entry before the fresh-versus-migrated schema comparison failed. The difference in the printed sqlite_master maps was the missing reminder_validate_insert and reminder_validate_update triggers on the fixture upgrade. LedgerMigrationTest.kt:283 onward constructs the prior DB from exported entities, indexes and setup SQL. That may omit application-installed triggers present in an actual v4 DB. Recheck a populated database produced by the real historical APK and compare triggers plus invalid-write behavior before concluding that customer upgrades lose constraints.

## Completed emulator run

QA-02 also applies to the API 35 instrumentation suite. The first run lost the emulator before completion. A full rerun on the same disposable AVD reported 99 tests run and 20 failures. Cloud-specific assumptions applied to this default build. The runner summary does not distinguish all assumption skips from passes. Several failures reference missing labels, nodes or scroll actions. Validate those journeys manually before assigning a customer-visible defect. Investigate notification delivery, fuel save and migration separately from selector drift.

| Suite | Failed method | Observed assertion or exception |
|---|---|---|
| AppLaunchTest | homeDisplaysPersianTextInRightToLeftLayout | java.lang.AssertionError: Assert failed: The component with Text + InputText + EditableText contains 'مدیریت هزینه‌ها و سرویس‌های خودرو' (ignoreCase: false) is  |
| BackupDocumentPickerTest | savesAndOpensRealDocumentInIsolatedLedgers | java.lang.AssertionError: Semantic Node has no parent layout with a Scroll SemanticsAction |
| LedgerMigrationTest | migratesPopulatedV4ToV5AndPreservesEntriesWithDefaults | Schema comparison differed by two reminder validation triggers (see above). |
| ReminderWorkerTest | delayedReconciliationAndRestartSkipPreviouslyDeliveredAndTerminalReminders | java.lang.AssertionError: Notification presence expected:<true> but was:<false> |
| VisualAuditCaptureTest | captureAllScreens | androidx.compose.ui.test.ComposeTimeoutException: Condition still not satisfied after 5000 ms |
| VisualAuditCaptureTest | captureDarkScreens | androidx.compose.ui.test.ComposeTimeoutException: Condition still not satisfied after 5000 ms |
| HomeScreenTest | homeRefreshesDateReminderOnResumeAndAcrossForegroundMidnight | androidx.compose.ui.test.ComposeTimeoutException: Condition still not satisfied after 5000 ms |
| HomeScreenTest | homeFabAndSaveWorkWithSoftwareKeyboard | java.lang.AssertionError: expected:<fuel> but was:<null> |
| HomeScreenTest | quickAddAndDashboardRegressionsPassFromHome | java.lang.AssertionError: Failed to inject touch input. |
| HomeScreenTest | remindersCreateValidateAndChangeLifecycleForSelectedVehicle | java.lang.AssertionError: No node found that matches TestTag = 'remindersBack' in scrollable container |
| HomeScreenTest | directNavigationOpensQuickAddHistoryAndDashboard | java.lang.AssertionError: Assert failed: The component with TestTag = 'ledgerHistoryList' is not displayed! |
| LedgerEntryUiTest | editsFromRecentAndKeepsSetsAndExplicitlyRemovesLinkedReading | java.lang.AssertionError: Action performScrollTo() failed. |
| LedgerEntryUiTest | storageFailureKeepsDraftAndRetryUsesSameIdentity | java.lang.AssertionError: Action performScrollTo() failed. |
| LedgerEntryUiTest | createsFuelForSelectedVehicleWithExactValuesAndOneCommit | java.lang.AssertionError: Failed to assert the following: (Text + InputText + EditableText contains '۱۴۰۵/۰۱/۰۱' (ignoreCase: false)) |
| LedgerEntryUiTest | m35CompleteEndToEndAcceptanceJourney | androidx.compose.ui.test.ComposeTimeoutException: Condition still not satisfied after 5000 ms |
| LedgerEntryUiTest | retainsDraftAndErrorsAcrossActivityRecreationWithEnlargedText | java.lang.AssertionError: Action performScrollTo() failed. |
| LedgerEntryUiTest | mileageConflictAllowsExplicitSaveWithoutReading | java.lang.AssertionError: Action performScrollTo() failed. |
| VehicleSetupTest | addsAndEditsVehicleWithoutChangingId | java.lang.AssertionError: Semantic Node has no parent layout with a Scroll SemanticsAction |
| VehicleSetupTest | reviewsCatalogPickerOnDevice | androidx.compose.ui.test.ComposeTimeoutException: Condition still not satisfied after 5000 ms |
| VehicleSetupTest | reviewsManualFormOnDevice | androidx.compose.ui.test.ComposeTimeoutException: Condition still not satisfied after 5000 ms |
