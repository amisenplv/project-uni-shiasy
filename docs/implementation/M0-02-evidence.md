# M0-02 · Android test failure triage

**5 December 2026 · Triage ready for independent review.** Android QA is accountable. G0 permits the isolated test work. The checkout was on `codex/farmoon-latest` at `e66b817a460354c6a7d469bc5928a203487bc0c3` with existing tracked and untracked changes. The source copy matched all 203 paths in the [M0-01A input manifest](M0-01A-inputs.sha256), SHA-256 `6e46be2647a19b1acc22921053d20056240dc487c69deb30bd2b18f948dc725a`. The manifest coordinated source identity with M0-01A. A fresh cache copy and isolated Android user/AVD directories avoided reusing application or emulator state. [Task card](prompts/M0-02.md) · [Original QA inventory](../pre-launch-audit/06-qa-reliability-audit.md) · [Historical rerun](../pre-launch-audit/deep-review/E-qa-performance.md)

## Reproduction

The isolated fixture used Temurin 25.0.3, Gradle 9.6.0, SDK 36 and Build Tools 36.0.0. The debug app and instrumentation APK built offline in 3m 24s, with default cloud-disabled configuration. The table lists SHA-256 values for the installed packages.

| APK | SHA-256 |
| --- | --- |
| `org.mewlog.vehiclelog.debug` 6 / 0.4.0 | `0dbea2a61e78727ce1946aa969e23b9a115916e1ace8029f1764c94d4b6bae71` |
| `org.mewlog.vehiclelog.debug.test` | `9fd24a691608ef1f5e2d59aa43fc740e70f40c81fb7d529d869e53ccb3e62b1e` |

AAPT2 reported both as debuggable. Both verified with public certificate SHA-256 `89ce986bc889af11a46797030dcf8bcbdbdb0b0df97bfedf36d9fe595ae44d0a` from the disposable debug keystore. [Retained baseline APKs](../../build/m002.UXehwC/baseline-apks/) · [Build log](../../build/m002.UXehwC/logs/build.log)

The fresh AVD was `emulator-5588`, Android 15/API 35, x86_64, build `AE3A.240806.019/12368160`, 720×1280 px at 320 dpi, font scale 1.0, LatinIME with the software keyboard shown with a hardware keyboard, and airplane mode with Wi-Fi and data disabled. The recorded device time started at 09:33:01 EST, with automatic time enabled. Tests that control civil dates or reminder progression used their existing synthetic clocks. Files, app records, test records and notification states were disposable.

The restricted execution environment denied Gradle's local lock listener and ADB's local listener. The approved host retry opened a dedicated ADB listener on port 5092. KVM 12 was usable on the host. Only the configuration of the previous AVD was copied to the new AVD. Debug APK signing used the isolated Android user directory.

```bash
# From the isolated, checksum-verified source with the documented toolchain
gradle_flags=(--offline --no-daemon --console=plain --max-workers=2
    -Pandroid.builder.sdkDownload=false -Porg.gradle.java.installations.auto-download=false
    -Pkotlin.compiler.execution.strategy=in-process)
./gradlew "${gradle_flags[@]}" :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew "${gradle_flags[@]}" :app:testDebugUnitTest --rerun \
    --tests '*historySearchCategoryFilterMonthGroupingAndDetailSheetFlowsWorkEndToEnd' \
    --tests '*displaysMonthlyGroupHeadersWithSummary' \
    --tests '*exportUpdatesLastBackupTimestampAndHomeBannerDismissesCleanly' \
    --tests '*handlesZeroRateAndUnpricedFuelGracefullyWithoutCrashing'
./gradlew "${gradle_flags[@]}" :app:testDebugUnitTest --rerun  # run twice in separate test executions

emulator -avd FarmoonM002 -port 5588 -no-window -no-snapshot -no-audio -no-metrics -gpu software
adb -P 5092 -s emulator-5588 install --no-streaming app/build/outputs/apk/debug/app-debug.apk
adb -P 5092 -s emulator-5588 install --no-streaming app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
# Reset both disposable packages before the focused run and each of two full passes
adb -P 5092 -s emulator-5588 shell pm clear org.mewlog.vehiclelog.debug
adb -P 5092 -s emulator-5588 shell pm clear org.mewlog.vehiclelog.debug.test
adb -P 5092 -s emulator-5588 shell am instrument -w -r \
    org.mewlog.vehiclelog.debug.test/androidx.test.runner.AndroidJUnitRunner
```

The focused instrumentation command added `-e class` with device cases 3, 4, 8, 9 and 11 below. The raw listener output differentiates passes (status 0), failures (-2) and assumption skips (-4). Each full suite started with cleared app and test app state on the dedicated synthetic AVD. Device passes began at 09:33:39 and 09:38:18 EST. Each JVM run started fresh test workers and retained XML before the next execution. JVM and emulator runs overlapped, so timing comparisons are limited to observed pass/fail variations. Physical devices and the signed candidate have separate gates. [Settings](../../build/m002.UXehwC/logs/device.txt) · [Full pass 1 reset](../../build/m002.UXehwC/logs/device-full-1-fixture.txt) · [Full pass 2 reset](../../build/m002.UXehwC/logs/device-full-2-fixture.txt)

## Unchanged baseline results

| Execution | Passed | Failed | Skipped | Evidence |
| --- | ---: | ---: | ---: | --- |
| JVM focused, four historical methods | 2 | 2 | 0 | [Log](../../build/m002.UXehwC/logs/jvm-focused.log) · [XML](../../build/m002.UXehwC/logs/jvm-focused-xml/) |
| JVM full 1 | 181 | 2 | 0 | [Log](../../build/m002.UXehwC/logs/jvm-full-1.log) · [XML](../../build/m002.UXehwC/logs/jvm-full-1-xml/) |
| JVM full 2 | 180 | 3 | 0 | [Log](../../build/m002.UXehwC/logs/jvm-full-2.log) · [XML](../../build/m002.UXehwC/logs/jvm-full-2-xml/) |
| API 35 focused, five selected methods | 0 | 5 | 0 | [Raw runner](../../build/m002.UXehwC/logs/device-focused.log) |
| API 35 full 1 | 57 | 20 | 22 | [Raw runner](../../build/m002.UXehwC/logs/device-full-1.log) |
| API 35 full 2 | 57 | 20 | 22 | [Raw runner](../../build/m002.UXehwC/logs/device-full-2.log) |

## JVM history and navigation

| Historical method | Historical first failed action | Cause or separating check |
| --- | --- | --- |
| `HistoryFilterAndDetailRobolectricTest.historySearchCategoryFilterMonthGroupingAndDetailSheetFlowsWorkEndToEnd` | After applying search/category filters and clearing search, the visible fuel row is clicked and the detail sheet never appears. | Failed focused and both full runs at line 180. Compare touch and semantic click, inspected ID and both destination trees. Retain subsequent edit and delete assertions. |
| `BackupPreferencesRobolectricTest.exportUpdatesLastBackupTimestampAndHomeBannerDismissesCleanly` | Stale banner action clicked, Settings is absent. Export coverage is unreached. | Failed focused and both full runs at line 179. Compare touch and semantic click, Settings state and both destination trees. Retain export, Jalali rendering and banner assertions. |
| `LedgerScreenRobolectricTest.displaysMonthlyGroupHeadersWithSummary` | Aban group header is absent at the first display assertion. | Passed focused and full 1, failed full 2 at the header. Variable observation. The test mounts and then asserts the first lazy item without a loaded-entry checkpoint. Capture loaded IDs and visible range on failure. Retain literal sums for each group. |
| `LedgerScreenRobolectricTest.handlesZeroRateAndUnpricedFuelGracefullyWithoutCrashing` | Row absent at its first display assertion on the historical rerun. | Passed all three fresh runs. Historical failure remains timing/viewport-sensitive and did not test volume rendering. This fixture supplies 1 rial. Add a genuinely unpriced fixture to cover that separate state. |

## Instrumentation failure matrix

Numbers map to the original 20 failures. All listed cases failed in both fresh full passes except case 19, which passed in full 1 and failed in full 2. Full 1 also failed the vehicle-switch check listed below as case 21. Cases 3, 4, 8, 9 and 11 failed in the focused run. Identical full-run failure counts therefore cover 19 shared methods and two variable methods.

| # | Group and method | First failure and attribution |
| --- | --- | --- |
| 1 | Navigation · `AppLaunchTest.homeDisplaysPersianTextInRightToLeftLayout` | Legacy subtitle is absent on zero-vehicle launch. Stale content expectation before the RTL assertion. Verify first-launch setup/recovery and direction independently. |
| 2 | Persistence · `BackupDocumentPickerTest.savesAndOpensRealDocumentInIsolatedLedgers` | The `settings()` helper at lines 164–166 tries to scroll the fixed Home Settings toolbar action before the provider opens. Preserve actual provider launch, exact restored rows, populated refusal and cancel assertions. |
| 3 | Persistence · `LedgerMigrationTest.migratesPopulatedV4ToV5AndPreservesEntriesWithDefaults` | Exact entry comparison succeeds before two reminder triggers are missing from the upgraded `sqlite_master`. The exported-DDL fixture never installed the callbacks. An actual unguarded origin would remain unguarded. See the separate control below. |
| 4 | Persistence · `ReminderWorkerTest.delayedReconciliationAndRestartSkipPreviouslyDeliveredAndTerminalReminders` | Reconcile returns success and waits unsuccessfully for the first active tagged notification. The identical method failed with explicit OS permission denied and passed after granting it. Test setup needs a permission precondition. |
| 5 | Navigation · `VisualAuditCaptureTest.captureAllScreens` | Back from Home quick-add returns to Home. The test waits for History based on outdated routing. Use an explicit History action and retain screen coverage. |
| 6 | Navigation · `VisualAuditCaptureTest.captureDarkScreens` | Same obsolete Home-to-History assumption as case 5. |
| 7 | Persistence · `HomeScreenTest.homeRefreshesDateReminderOnResumeAndAcrossForegroundMidnight` | Both fresh baseline runs passed the resume checkpoint and timed out at the foreground assertion for the second reminder (line 523). The clock probe verified both due IDs. Home renders only the first due reminder and the row query orders by ID. Random UUID order can determine which reminder the test sees after midnight. |
| 8 | Form/IME · `HomeScreenTest.homeFabAndSaveWorkWithSoftwareKeyboard` | Category is null after choosing Fuel a second time following two ViewModel Back calls. The assertion precedes IME visibility and save. With state snapshots and idle boundaries, both native touch and semantic probes reopened the fuel form with the right category. The difference narrows the blocker to re-entry timing/dispatch. The original timing mechanism is unresolved. |
| 9 | Form/IME · `HomeScreenTest.quickAddAndDashboardRegressionsPassFromHome` | `jalaliPickerToday` is intentionally absent on entry dates because `showTodayShortcut=false`. Select a visible day from the wheel, confirm exact date and query committed row and linked mileage. |
| 10 | Navigation · `HomeScreenTest.remindersCreateValidateAndChangeLifecycleForSelectedVehicle` | `performScrollToNode` looks for `remindersBack` under the list. It is a fixed toolbar action. Use root lookup for Back and preserve durable state checks. |
| 11 | Navigation · `HomeScreenTest.directNavigationOpensQuickAddHistoryAndDashboard` | Confirmed product hit-target overlap. The center touch on Home History opens Quick Add. Direct semantic activation opens History with the same fixture. Route to M5-01 and retain touch coverage. |
| 12 | Form/IME · `LedgerEntryUiTest.editsFromRecentAndKeepsSetsAndExplicitlyRemovesLinkedReading` | Notes input is collapsed before `replace("Notes", …)`. The later date step also assumes a disabled Today shortcut. Preserve edited entry and linked reading IDs. |
| 13 | Persistence · `LedgerEntryUiTest.storageFailureKeepsDraftAndRetryUsesSameIdentity` | Legacy `ledgerAmount` selector in Fuel blocks fixture setup before the injected write failure occurs. Use volume and unit price and keep failed-write row count, draft and retry identity checks. |
| 14 | Form/IME · `LedgerEntryUiTest.createsFuelForSelectedVehicleWithExactValuesAndOneCommit` | Legacy `ledgerDate` field does not exist. Use `ledgerDatePickerOpen` and volume/unit price with an exactly representable fixture. Keep expected epoch, date, exact rials, volume, mileage, vehicle and one-row assertion. |
| 15 | Persistence · `LedgerEntryUiTest.m35CompleteEndToEndAcceptanceJourney` | Wait for vehicle saved message stops before the first vehicle query. The exact fixture reached a set label and year, no selected calendar, and zero-sized Save bounds. The touch left the ViewModel editing with no result or stored row. Scroll inside the form before tapping, confirm calendar selection and verify the committed row before continuing. |
| 16 | Form/IME · `LedgerEntryUiTest.retainsDraftAndErrorsAcrossActivityRecreationWithEnlargedText` | Legacy `ledgerAmount` on Fuel fails before error injection and recreation. Input invalid data through supported controls and preserve the draft/error and no-write assertions. |
| 17 | Persistence · `LedgerEntryUiTest.mileageConflictAllowsExplicitSaveWithoutReading` | Same stale Fuel amount selector, before mileage conflict or recovery action. Keep asserted draft ID and absence of linked reading when explicitly requested. |
| 18 | Navigation · `VehicleSetupTest.addsAndEditsVehicleWithoutChangingId` | Edit title helper invokes scroll on non-scrollable toolbar. Check the actual heading from the root and retain the durable same-ID and field comparisons. |
| 19 | Form/IME · `VehicleSetupTest.reviewsCatalogPickerOnDevice` | Original wait for `keyboardShown` after search input, followed by a historical pass. Fresh full 2 stopped earlier at the initial edited-vehicle success message (line 263) in the common scroll helper, before the durable readback. Preserve the draft and validation assertions and track IME, save outcome and scroll readiness separately. |
| 20 | Form/IME · `VehicleSetupTest.reviewsManualFormOnDevice` | Original wait for keyboard visibility. The historical rerun and both fresh passes reached the fixed edit heading helper after verifying stored label, year and calendar. Both failure boundaries matter. |
| 21 | Navigation · `HomeScreenTest.multipleVehiclesSwitchesSelectionAndCurrentMileage` | Fresh full 1 selected the correct second vehicle, then rendered an empty-reading message while the test expected its seeded 2,500 km. Full 2 passed. The selection state clears mileage and sets `mileageLoaded=false`. The screen's display maps null directly to empty text. Track the false-empty presentation in M1-06 and make the eventual-value assertion wait on loaded mileage for the selected ID. |

### Assumption skips

Both full device runs skipped the same 22 methods. The 18 cloud-specific skips are expected for the offline variant. The four offline methods below require explicit harness inputs or permission. They remain distinct from pass totals. [Skip and failure comparison](../../build/m002.UXehwC/logs/compare.py)

| Class | Skipped methods | Condition |
| --- | --- | --- |
| `CloudDeviceTest` | `confirmedMetadataSurvivesAnotherProcessRestart`, `disconnectAfterServerCommitsUploadIsUnconfirmed`, `disconnectBeforeServerReceivesUploadIsUnconfirmed`, `explicitRetryAfterProcessDeathConfirmsOriginalDespiteLaterEdits`, `localRoundTripUsesRoomAndKeystoreAndRevokedSessionKeepsLedger`, `readPendingAfterActualProcessDeathWithoutSending`, `stageUploadUntilHarnessKillsProcess` | Local cloud disabled, cloud fixture absent. |
| `CloudRecoveryDeviceTest` | `afterRestartRestoredLedgerIsExactAndNoRetryRuns`, `committedRowsSurviveWithoutCloudReceiptAndBlockRepeatRestore`, `downloadFaultLeavesRoomAndNotificationMarkersUntouched`, `finalAuthorizationAndSqliteFailuresDoNotChangeExistingDataOrMarkers`, `holdAfterCommitBeforeRecordingCloudReceipt`, `logAnEntryOfflineInRecoveredLedger`, `recoveryCodeRedemptionRotatesTheCodeAndRevokesAnEarlierSession`, `startDownloadOnEmptyBAndWaitForHarnessTermination`, `uploadOnInstallationAThenAddLaterRecord` | Local cloud disabled, cloud fixture absent. |
| `CloudRecoverySettingsDeviceTest`, `CloudSettingsDeviceTest` | `confirmAcknowledgedRevisionThenShowRecoveredVehicleAndRejectSecondRestore`, `settingsShowsPersianAccountOptInAndOneTimeRecoveryCode` | Local cloud disabled, cloud fixture absent. |
| `BackupRestoreTest` | `successfulRestoreRemovesStaleActiveNotificationBeforeScheduling` | OS notification channel unavailable under default permission state. |
| `LedgerEntryUiTest` | `savesAndReopensFileBackedEntryAcrossForceStop` | Requires explicit write/read phase and fixture name. |
| `ReminderWorkerTest` | `deliveryMarkerSurvivesProcessRestart`, `systemNotificationSettingControlsDelivery` | Requires phased restart fixture or explicit denied/granted argument. |

## Migration fixture control

The standalone host SQLite 3.54.1 probe loaded v4 export DDL, seeded a synthetic vehicle and an entry of 150,001 rials, then replayed the production v4→v7 ALTER statements. The control installed the exact SQL from the reminder create callback on one origin. Both origins preserved entry ID, vehicle ID, amount and defaults, with integrity and foreign-key checks passing. The guarded origin retained both triggers and rejected invalid inserts and updates. The unguarded origin retained zero triggers and accepted both invalid writes. This proves the conditional constraint gap and the cause of the schema comparison. It leaves actual installed origins and device migrations to M1-08. [Fixture replay script](../../build/m002.UXehwC/logs/probe-migration.py) · [Output](../../build/m002.UXehwC/logs/migration-control.log) · [M1-08](prompts/M1-08.md)

## Focused controls and confirmed behavior

- **Home History touch overlap, confirmed on API 35 at 360 dp.** The History action's center at about (130, 934) px was inside the Quick Add floating button bounds (32, 896)–(144, 1008) px. The physical touch showed the entry selector and left the history vehicle unset. Calling the History node's semantic click action opened the selected vehicle's history and left the selector closed. This is a production hit-target defect and supplies a direct reproduction for M5-01. [Device state and bounds](../../build/m002.UXehwC/logs/route-state.log) · [M5-01](prompts/M5-01.md)
- **Post-filter detail and stale-backup Settings overlap in the compact Robolectric fixture.** The original tests perform a touch click. Separate touch and semantic probes replayed the same route before the first failed action. The filtered-history row center (160, 393) lay inside the dock, leaving the inspected ID unset after touch. The stale-backup action center (193, 430.5) lay inside the dock, leaving Settings closed after touch. Direct semantic actions set the expected model state and produced one destination node in each of the merged and unmerged trees. This isolates hit testing from sheet rendering and export. The API 35 stale-banner probe passed both actions at 360 dp, where the center was below the dock. [JVM probe XML](../../build/m002.UXehwC/logs/jvm-route-probes-xml/) · [Android route output](../../build/m002.UXehwC/logs/device-route-probes.log)
- **Home falsely renders a missing mileage reading during selection.** Full 1 displayed the empty-reading string for the selected vehicle with a seeded 2,500 km reading. The focused probe checked committed mileage through the repository, observed null just after the selected ID changed, then found the exact displayed value once the mileage flow loaded. Route the false-empty presentation to M1-06. The test also needs an explicit loaded-state checkpoint when asserting the eventual value. [Home state trace](../../build/m002.UXehwC/logs/route-state.log) · [M1-06](prompts/M1-06.md)
- **Notification permission setup, separated on API 35.** Ran the existing delayed/restart test alongside `systemNotificationSettingControlsDelivery` with `-e notificationPermissionExpectation denied` after `pm revoke`, then with `granted` after `pm grant`. The explicit permission check passed in both runs. The delayed/restart test failed only with denied permission and passed after granting it, exercising tagged delivery and its deduplication assertions. Real process restart and reboot still use separate fixtures. [Denied](../../build/m002.UXehwC/logs/device-notification-denied.log) · [Granted](../../build/m002.UXehwC/logs/device-notification-granted.log) · [Permission state](../../build/m002.UXehwC/logs/notification-permission.txt)
- **Current date wheel, fixed toolbar and durable save.** The API 35 probe located day 2 inside the actual `jalaliPickerDayWheel`, selected it by touch and confirmed the picker. The Fuel save wrote exactly one row for the selected vehicle, matching the draft ID, ISO date 2026-03-22, 150,000 rials, 30,000 mL and a linked 1,250 km reading. A separate probe reproduced the reminder-list traversal failure, then activated the toolbar Back from the screen root and verified Home and cleared reminder navigation state. These controls localize stale test selectors without changing the business criteria. [Probe build and source generator](../../build/m002.UXehwC/logs/make-probes.py) · [Device outcomes](../../build/m002.UXehwC/logs/device-route-probes.log)
- **Foreground midnight, durable vehicle and notification cleanup controls.** After the synthetic Tehran midnight transition, the due list contained both exact reminder IDs and Home showed the first row as designed. The old assertion depended on UUID order. The M3.5 vehicle setup fixture failed earlier, with an unselected calendar and an out-of-viewport Save target. The actual model stayed in editing with no save outcome and Room contained zero rows, ruling out a success-message-only failure in that replay. Granted permission let the initially skipped stale-notification restore cleanup test pass. [Durable state trace](../../build/m002.UXehwC/logs/durable-follow-up-state.log) · [Durable controls](../../build/m002.UXehwC/logs/device-durable-follow-up.log) · [Restore control](../../build/m002.UXehwC/logs/device-focus-extra.log)

The four JVM route controls ran with `./gradlew … :app:testDebugUnitTest --rerun --tests '*M002HistoryRouteProbeJvm' --tests '*M002BackupRouteProbeJvm'`. Android controls were assembled with `:app:assembleDebugAndroidTest` and selected by `am instrument -w -r -e class …`. The first diagnostic runner APK SHA-256 was `9ced9ef2d34abfa4f71b1c0fb99472fa3d2f2bcbe3c66438be15194d3e4513fa`. The first Android history probe stopped at the Home shortcut overlap. The follow-up runner entered History through the same shortcut's semantic action, then exercised both exact post-filter paths. Both passed at 360 dp with the target row center clear of the dock. The follow-up runner SHA-256 was `8ec77e50ff030938be0b019dbdfd67878fc52dae3bb05487eec1c3c5a6b2f2fd`. Both diagnostic APKs contained added probe classes only in the isolated snapshot. The app APK checksum was reverified before using each diagnostic runner. [Android history replay](../../build/m002.UXehwC/logs/device-history-replay.log) · [Bounds](../../build/m002.UXehwC/logs/history-state.log)

On API 35 with `adb … shell wm size 640x940` (320 dp wide), stale-backup touch and semantics still reached Settings. Both History probes stopped earlier at the lazy-list search for the oil row with the IME open. This is a reproducible compact native prerequisite failure and leaves the later row action unqualified at that viewport. The compact JVM and 360 dp API 35 controls reached the actual destinations under the conditions reported above. Restored the emulator's display override and stopped the dedicated AVD and ADB listener. [Compact run](../../build/m002.UXehwC/logs/device-compact-routes.log) · [Compact state](../../build/m002.UXehwC/logs/compact-routes-state.log)

## Open causes and remediation

| Owner or task | Next work and required proof |
| --- | --- |
| Android QA · M0-02 form/IME | Repair the stale fuel, Notes and date selectors to use actual controls. For the M3.5 setup fixture, scroll calendar and Save into view and prove the persisted vehicle ID before continuing. The original second Quick Add action still loses the category without the diagnostic synchronization. Instrument the sheet transition and then exercise real keyboard validation. Track the catalog suite's missing save message and historical IME timeout separately, with committed label and ID, focus and inset state. |
| Android QA · M0-02 navigation | Fix fixed-toolbar traversal, screenshot routing and the first-launch expectation. At the compact viewport, separate filtered row visibility with the IME open from click dispatch. Await the loaded fixture and measure lazy-list state when the JVM month and tiny-price row assertions fail. Carry the actual code, ID, sum and recovery assertions through the corrected test paths. |
| Android QA · M0-02 persistence/reminders | Make permission state explicit in notification fixtures. Assert the complete due ID set at midnight and the separate Home display contract. Repair prerequisite UI navigation in the real DocumentsUI test and keep exact round-trip, populated refusal and cancellation checks. Use explicit process-restart and force-stop harness phases for the offline checks skipped by default runs. |
| M5-01 and M1-06 | Verify independent Home History touch access at the observed bounds and rerun the compact History and stale Settings cases. Present Home mileage loading separately from empty or failed reads, and verify the selected vehicle's exact reading appears when loaded. |
| M1-08, M1-07 and M1-05 | Qualify triggers on actual supported prior DB creation paths. Preserve linked IDs and constraints when migrating. Exercise notification restart/reboot/denial and real provider restore under each task's own acceptance conditions. |
| M0-03 · Android QA integration | Rerun both full suites against integrated inputs with all skips individually accounted for. Resolve every offline acceptance blocker before G1 closure. |

## Acceptance and independent review

| Criterion | Author disposition |
| --- | --- |
| Four historical JVM and 20 original device failures tracked by first action | Met. The matrix also covers the one newly failing device method, the historical E variations and the two fresh pass/fail sets. |
| Separate causes, fixes or reproducible dependent blockers | Triage evidence recorded for every failure. Exact causes remain open for the timing/viewport and save-message variants listed above. Related flows stop at reproducible checkpoints. |
| Focused runs, two full JVM and API 35 runs, environment, artifact and skip capture | Met for the debug baseline. Full stock suites remain red. |
| Touch/semantics, actual wheel and toolbar, durable ID/value probes | Met at the documented JVM/360 dp boundaries. Compact native History remains blocked at the filtered-row checkpoint. Actual provider recovery and signed/device acceptance remain later checks. |
| Test repair and integrated green rerun | Open. This slice delivered diagnosis, separate probes and remediation assignments. The repo edits are documentation. Full M0-02 acceptance and G1 await repairs and independent verification. |

**Review requested.** A separate reviewer should use the [review prompt](prompts/review.md), check the 203-path fingerprint, reproduce the baseline and the controlled overlap/permission/migration checks, verify raw method and skip counts, and review each dependent blocker and owner. Record the reviewer, reviewed evidence hash, date and disposition in the [progress ledger](09-progress-ledger.md). This critical task requires an independent PASS for dependent acceptance. [Review protocol](06-independent-review-protocol.md) · [Method-level result comparison](../../build/m002.UXehwC/logs/method-comparison.tsv) · [Parsed results](../../build/m002.UXehwC/logs/test-summary.txt)
