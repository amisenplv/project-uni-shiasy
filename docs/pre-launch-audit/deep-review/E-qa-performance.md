# Farmoon reliability and performance audit

**5 December 2026 · Hold the signed pilot.** The current Farmoon package has no verified populated physical upgrade. The most important functional questions are whether the candidate preserves a driver's ledger, delivers due reminders and recovers from interrupted writes. Several red UI tests stop before exercising the behavior their names describe. Counting them individually as driver-facing failures would misdirect the release work.

## Evidence and reproduction

Reviewed the [execution ledger](../13-agent-handover.md), [failed-method inventory](../06-qa-reliability-audit.md), [performance baseline](../04-performance-audit.md), [same-APK touch walkthrough](B-ux-ui/README.md), [data probes](D-data-integrity-security.md) and [release record](../../delivery/ANDROID_RELEASE.md). Source was the dirty working tree at e66b817. Recursive comparison of app/src against the retained first-pass copy found no differences. Version 0.4.0/code 6 alone is insufficient to identify these inputs. Default cloud-disabled debug APK SHA-256 was a0fbb32e9818a4b49cd960012f770ce726585023c30c5b16d76ed541045a9b83.

A separate temporary Gradle project contained the current sources, schemas, wrapper and build configuration. The API 35 x86_64 software-rendered emulator used a read-only instance of the prior synthetic audit AVD. It inherited that AVD's starting state. No phone was attached at inventory. The server used a disposable PostgreSQL cluster, Node 26.13.1 and the unchanged server test script. No production service or signing key participated.

| Execution | Result |
|---|---|
| Prior full Android JVM | 183 executed, 180 passed, 3 failed |
| New focused JVM run | 3 executed, 1 passed, 2 failed. Same two 5 s timeouts at HistoryFilterAndDetailRobolectricTest:180 and BackupPreferencesRobolectricTest:179 |
| New full Android JVM | 183 executed, 180 passed and 3 failed. The history-detail and backup failures repeated. The month header passed again. A different test, handlesZeroRateAndUnpricedFuelGracefullyWithoutCrashing, failed because its ledgerRecent row was not displayed. It did not reach the fuel presentation check. Unchanged totals conceal a changed failure set |
| New full instrumentation | 99 run, 18 failures, all methods also present in the prior 20. Home foreground-midnight and catalog-picker no longer reported failures. Manual vehicle form progressed beyond IME and verified stored label, year and calendar, then failed in assertVisible(vehicle_edit) at line 240 because the action has no scroll ancestor. The notification presence failure repeated. These variations support non-deterministic test outcomes; the responsible timing or state is still unresolved |
| Prior instrumentation | First emulator exited early (143). Completed rerun reported 99 run, 20 failures. Assumptions in the default build prevent interpreting the remainder as verified cloud journeys |
| Isolated server | Prior 26/26 and new 26/26, no skips. This covers the server's own fixture contracts. Current Android export compatibility has a separate failure |
| Release lint | Reviewed the retained release XML and text, zero errors and 42 warnings. One library issue registry could not load fully |

Repeat from a synthetic source copy with the installed SDK and cached JDK 25. Run the filtered command before the full suite. For a method-level device repeat, insert `-e class fully.qualified.Class#method` before the runner component. Use the same APK hashes, explicit disposable serial, font scale, density and keyboard configuration. Record the first failed action and preserve the database before resetting the fixture.

```sh
./gradlew --offline :app:testDebugUnitTest \
  --tests '*historySearchCategoryFilterMonthGroupingAndDetailSheetFlowsWorkEndToEnd' \
  --tests '*displaysMonthlyGroupHeadersWithSummary' \
  --tests '*exportUpdatesLastBackupTimestampAndHomeBannerDismissesCleanly'
./gradlew --offline :app:testDebugUnitTest
./gradlew --offline :app:lintRelease :app:assembleRelease
adb -s "$SERIAL" shell am instrument -w org.mewlog.vehiclelog.debug.test/androidx.test.runner.AndroidJUnitRunner
(cd server && bash test/local-postgres.sh test)
```

## Failure analysis

Numbers below are the original completed instrumentation runner's ordinal positions. Exact method names are in the [failure inventory](../06-qa-reliability-audit.md). These groups account for all 20. A stop at an assertion proves only the observed boundary.

| Cases | First failing operation and cause assessment | Discriminating check |
|---|---|---|
| 12, 13, 16, 17 (edit, retry, recreation, mileage) and 14 (fuel create) | Outdated form expectations. Four stop in LedgerEntryUiTest.replace:719. Three expect ledgerAmount on the fuel path, one expects ledgerNotes before exposing notes. Case 14 never finds ledgerDate. Current fuel flow takes volume and unit price, date opens a picker. The expected date text was never compared | Exercise the current controls; establish the pre-fault draft before injecting storage failure or recreating the activity. Compare exact row, reading and stable ID |
| 2, 10, 18 (picker, reminders, vehicle editing) | Test traversal defects. Picker and vehicle helpers require a scroll ancestor on controls without one. Reminder helper searches for a toolbar Back node inside list contents. These fail before file transfer, lifecycle completion or ID comparison | Locate fixed actions from the root, scroll only list items; verify persisted results through real activity and provider |
| 5, 6 (light/dark captures) | Shared outdated navigation expectation. Both call ViewModel.back after Home quick-add and wait for history. openQuickAdd records returnToHome when opened from Home | Use system Back from each origin and assert its destination before taking screenshots |
| 9 (quick-add/dashboard) | Missing jalaliPickerToday at injected tap; failure precedes save. Current picker walkthrough shows a wheel and confirmation. Likely stale selector or picker readiness | Inspect tree after picker opens and verify actual selected civil date on save |
| 1 (launch) | Expected legacy Persian introduction on screen. Runtime first launch presents vehicle setup and recovery. Outdated copy/landing expectation is probable; assertion does not diagnose RTL | On a clean install assert actual first-launch actions and layout direction independently |
| 19, 20 (vehicle catalog/manual) | Both stop at keyboardShown, after injecting text. Likely IME configuration or timing, unresolved on hardware | Capture focus, insets, enabled IME and hard-keyboard setting; assert search/save separately from keyboard visibility |
| 15 (M3.5 journey) | Wait for vehicle_saved after save, before querying persisted vehicle. Transient message or flow mismatch unresolved | Query the synthetic vehicle after the tap and capture current destination and validation state |
| 8 (Home fuel with IME) | Immediately after choosing fuel the ViewModel returns null category. The IME and save steps have not occurred. openQuickAdd has guards and assigns Fuel on successful transition. Possible stale navigation, fixture synchronization or product race | Record selected vehicle, draft and destination before/after both Back calls and selector click; verify one committed row |
| 7, 11 (Home midnight, direct history) | First waits for homeDue after background/resume; second expects a displayed history list immediately after navigation. Unresolved. Overlapping Home controls observed in the real UI warrant a separate touch check | Observe reminder clock/state and resumed activity; compare semantics click to touch hit target and wait for repository state |
| 4 (notification) | Reconcile returned success, but tagged due notification absent after 40 × 50 ms polls. Success can include disabled channel/permission. Failure precedes the duplicate-delivery and restart assertions | Inspect permission, channel importance, due rows, active tags and persisted delivery marker before/after post. Repeat after process restart and reboot |
| 3 (v4 migration) | Fixture defect with a conditional production risk. Exported schema omits callback-defined reminder guards. New host SQLite 3.54.1 run reproduced both branches: guarded origins retained two triggers; unguarded v4–v7 retained zero and accepted an active reminder without a threshold. v1–3 installed both at 3→4. Original columns, FK and integrity checks passed | Seed with the actual prior signed app. Verify triggers plus invalid INSERT and UPDATE after Room opens. A table comparison alone cannot close this |
| JVM history detail, stale backup | Reproduced timeouts after clicking a filtered history row and after tapping the stale banner. Both destination tags still exist. The real-activity walkthrough reached details from an unfiltered row and Settings from other entry points. Those controls narrow the fault but leave the exact two routes unresolved | Capture ViewModel inspectingEntryId, loaded entry and settings.open immediately after click; read merged and unmerged trees; repeat exact filtered/banner routes with native touch |
| JVM month header | Failed original full suite, passed focused execution. Timing, lazy viewport and observable data arrival are candidates. No evidence that this assertion detects a wrong month sum | Capture list state and first visible row before checking header. Track isolated/full-suite outcomes; keep overflow regression separate |

**Infrastructure and environment.** The earlier emulator exit was a runner interruption. This pass initially encountered a read-only Gradle cache lock, a denied PostgreSQL listener and a denied ADB listener. The authorized isolated runs proceeded after access to the local tools was available. Physical hardware and signer custody remain external dependencies. An unexplained timeout by itself is insufficient to classify a test as flaky.

## Reproducible product defect inventory

| ID and scope | Minimal synthetic reproduction | Expected and observed |
|---|---|---|
| E1 · offline fuel consumption | Full at 1,000 km, buy 10 L partial, then 10 L full at 1,200 km | 10 L/100 km expected, 5 returned. Partial fill filtered before interval pairing. High impact on ordinary multi-fill histories |
| E2 · history subtotal | Same month and vehicle, priced rows of Long.MAX_VALUE and 1 rial | Exact report total 9,223,372,036,854,775,808. History's signed sum wraps negative and the subtotal disappears. Low-frequency boundary with a deterministic result |
| E3 · conditional migration | Start unguarded v4, seed, migrate to 7, insert active reminder without date or mileage; repeat with guarded seed | Invalid insert succeeds only on unguarded branch. Installed prevalence unknown. Distinguish from a migration dropping a guard |
| E4 · cloud recovery | Submit a current one-vehicle export including nullable tankCapacityMl to local snapshot validation | Valid current export gets snapshot_invalid. Blocks enabling cloud for this format |
| E5 · inconsistent backup | Decode an otherwise valid insurance entry requesting a reminder without the corresponding reminder row | Validation accepts an undeliverable reminder promise. Compare restored policy and actual scheduled reminder |
| E6 · Home control overlap | At 360dp default scale inspect plus over recent-history shortcut; at 320dp/150% scroll past recent entries | Controls overlap readable/interactive content. Underlying action should remain visible and independently reachable. A link to failing case 11 is unproven |

Exact fixture values, implementation locations and prior measured outcomes for E1–E5 are in the [data-integrity review](D-data-integrity-security.md). The [device walkthrough](B-ux-ui/README.md) contains E6 screenshots and successful same-build fuel, detail and file-restore controls.

## Reliability risks and missing coverage

| Scenario and risk | Existing evidence | Missing release check and pass condition |
|---|---|---|
| Process death, restart, duplicate save · high | SavedStateRestorationTest reconstructs ViewModels via Bundle; stable identities support retry | Background task, kill process while draft or picker is pending, return through Recents; also kill immediately before/after save acknowledgement. Compare fields and IDs. Committed record survives exactly once |
| Rotation, font and IME · high | Recreation test blocked before recreation on baseline | Rotate while focused at 100% and 150%, including picker open. Correct vehicle, amount, validation, focus and accessible Save. Double-tap produces one entry and linked reading |
| Low storage/read failure · high | Repository error paths and storage-failure test exist; baseline test misses fault | Use disposable quota-limited storage, keep a separate baseline export. Fail DB open, save, migration and export separately. Recover space and retry. No empty-state masquerade, destructive reset or false success |
| Interrupted backup/restore · high | Real Downloads round trip with three entries; host WAL rollback and malformed JSON rejection | Cancel picker, revoke URI access, truncate or fail stream; kill mid-restore and after commit before cleanup. Compare complete previous file, all row IDs and reminder state; on retry accept only empty target |
| Invalid input and boundaries · high | Digit normalization, decimal/overflow probes, exact monthly sum and E2 | Exercise Persian/Arabic digits, grouping, zero, overflow, one fractional toman digit, leap date, invalid mileage and cross-vehicle link through actual UI and imports. Preserve draft on rejection; compare exact rials on reopen |
| Notifications and background · high | In-app reminders work with opt-out. Reconcile/post/mark sequence has a crash window | Allow, deny, revoke and block channel. Cross Tehran midnight in foreground, Doze, reboot, then finish/cancel. Check active tag and delivery marker; no duplicates or terminal reminders. Record actual delay under idle restrictions |
| Offline and optional recovery · high | Local ledger uses Room; default tests exclude cloud paths; server suite green | Airplane-mode cold boot, save, report, edit and manual transfer; reconnect during optional snapshot acknowledgement and check last acknowledged snapshot. Release cloud only after E4 closes |
| Populated upgrades · critical | Guarded/unguarded SQL controls, historical Redmi run only | Follow signed plan below. Preserve original DB on failed open; verify old and new fields, FK, triggers, relationships and amounts |
| Long-lived dataset · medium/high | Unbounded history and export size limits; measured host query below | Compare 100, 10k and 20k rows; test 4 MiB and row-cap boundaries separately. If export fails, previous file survives and recovery limitation is explicit |

## Performance measurements

| Workload | Result and interpretation |
|---|---|
| Cold startup | API 35 debug, software GPU, five force-stop launches with am start -S -W. TotalTime 5,403 / 7,174 / 6,416 / 4,597 / 4,404 ms, median 5,403. Host compilation and shared CPU confound timing. Prior single emulator observation 9,801 ms; historical Redmi debug sample 1,441 ms. Neither comparison establishes a regression |
| Task foregrounding | Home then am start -W returned UNKNOWN, often explicitly brought existing task to front. WaitTime 94 / 831 / 698 / 293 / 519 ms. Exclude these from warm launch statistics |
| Warm launch and rendering probe | On a second read-only AVD, requested activity destruction on leaving via Home and repeated launch five times. PID stayed 1699; Android classified three launches UNKNOWN and two HOT. No confirmed WARM sample. After resetting gfxinfo and injecting eight swipe pairs, the renderer reported zero frames. Percentiles and jank percentage have no valid denominator. These probes establish neither a warm-start time nor a smoothness result. Automatic approval review could not authorize the follow-up forced recreation and frame capture because its usage limit was reached |
| Memory | After repeated launches, emulator dumpsys meminfo PSS 71,818 KB, RSS 191,408 KB, swap 0. Prior emulator PSS 77,176 KB. Single snapshots cannot establish growth or leaks |
| Database latency | In-memory host SQLite 3.54.1, exported v7 tables/indexes, FK enabled, one vehicle, dates cycling over 730 days, every fourth entry linked, monotonic creation order. Actual first LedgerDao projection, fetchall including Python materialization. Discard one warmup, 31 timed samples with perf_counter, nearest-rank p95. Median/p95 ms: 100 rows 1.00/1.26; 10,000 rows 87.63/147.98; 20,000 rows 163.84/243.11. Concurrent emulator/build load. Both join indexes used; temporary B-tree for last three sort terms. No Room, flash I/O, Compose or Android Looper in this benchmark |
| APK size | Audited minified unsigned APK 2,179,045 bytes, SHA-256 68cc50bc624d90e734436ec093fc162646d4e08482674ef8f93033fa3a4e8272. Historical local unsigned output 8,005,629 bytes has different provenance. Measure signed artifact and installed data separately |

**Static hypotheses and measurement gaps.** Home retains the vehicle's joined history, takes three recent entries and computes consumption on list changes. Database invalidation can therefore increase allocation and UI work with history size. A three-row limit on the shared query would change consumption. Measure Room query/materialization, recomposition counts and time from tap to persisted confirmation separately. No production recomposition count or end-to-end save latency is established. Unique hourly periodic reconciliation plus immediate work is a battery risk to measure. Registration frequency cannot establish wakeups or mAh. Inspect actual jobs, executions and wake duration across 24 h with notifications enabled and disabled on the same handset and dataset.

## Release lint triage

| Release XML issue | Count | Disposition |
|---|---:|---|
| ObsoleteLintCustomCheck | 1 | Actionable tooling gap. lifecycle-runtime lint registry references an incompatible Kotlin API and skips checks. Align lint/dependency versions in an approved change and verify detector loading before accepting a clean report |
| OldTargetApi / GradleDependency | 1 + 1 | Evaluate target/compile SDK 37 in a separate compatibility run. Prioritize permission, notification, edge-to-edge and storage regressions. Current closed APK distribution alone creates no demonstrated emergency |
| ModifierParameter | 5 | Three optional-parameter ordering and two naming findings in CommonComponents and EntryDetailSheet. API hygiene; address when changing these composables |
| UnusedResources | 28 | 26 strings, ic_book and vehicle_ledger_logo. Verify dynamic references and build variants before cleanup. Shrinking already enabled; no measured release benefit |
| MonochromeLauncherIcon | 2 | Launcher and round variants; verify themed icons on a supported launcher. Cosmetic |
| ObsoleteSdkInt / IconLocation | 1 + 1 | Redundant v26 mipmap qualifier at minimum API 26; densityless logo also flagged unused. Consolidate only if maintenance warrants it |
| UseKtx | 2 | MainActivity and VehiclePhoto syntax suggestions. No functional action |
| **Total** | **42** | Compiler safe-call advisory is outside this count |

## Signed release and physical validation

1. **Identify the supported update paths before signing.** Historical Redmi Note 9S, Android 12/API 31 evidence covers org.amirariana.vehiclelog M4→RC5. Current org.mewlog.vehiclelog uses separate private storage. A matching signer cannot bridge that package change. Keep the historical M3→M4 physical gate visible. If there is no prior signed Farmoon package, explicitly record first release and distinguish same-ID rehearsal from a field upgrade.
2. **Freeze the candidate.** Record revision plus working-tree/source fingerprint, schema export, build flags, version, application ID, SDK levels, cloud configuration, mapping and unsigned hash. After separate owner authorization for signing, verify final bytes with apksigner verify --verbose --print-certs, record certificate SHA-256, APK hash and size. Check increasing versionCode and expected signer/lineage against each same-ID predecessor.
3. **Prepare two dedicated phones.** Include an older supported low-memory model and a recent Android model with runtime notification permissions. Record model, OS/API, storage free, font scale, locale, refresh rate, thermal/power state and install path. On each historical APK seed two vehicles, multiple months, partial/full fuel, fractional toman, notes, linked/standalone readings, active and completed reminders. Keep a distinct verified external export. Record per-table counts, stable IDs, links and exact report totals.
4. **Exercise the actual distribution path.** For same-ID releases update the populated app in place without uninstall/clear or downgrade flags. For cross-package transfer keep the original installed, export there, restore to empty Farmoon and compare. Test cancel and wrong-file inputs before success. On interrupted install or migration reopen and reconcile against baseline. Preserve both copies if reconciliation fails.
5. **Verify after offline reboot and second reopen.** Compare all old fields, null defaults including policyInsurer, selected vehicle, totals, reading ownership, triggers and invalid-write rejection. Save a candidate-only field, repeat comparison, restore a copy into another empty ledger and verify reminder behavior with explicit consent. Record install outcome, screenshots, synthetic export comparison and deviations per phone. Use a diagnostic fixture for SQL checks where release storage is inaccessible.
6. **Measure on the signed candidate.** Take at least 20 cold and 20 confirmed warm launches per phone/dataset, record compilation state and report median/p95. Trace 10 repeated history scrolls, filter, vehicle switch and save at 100/10k rows. Record frame deadlines against actual refresh rate, missed frames, tap-to-confirm latency, PSS after idle and after repeated loops, GC and Room spans. Use a separate profileable twin for recomposition tracing if necessary and document its build difference. Agree pass budgets before running. Stop release on lost records, changed identity/totals, unrecoverable open failure or unexplained duplicate writes.
7. **Retain acceptance evidence.** Link device/build/hash, commands, observed values, tester and disposition in the release ledger. Rehearse recovery to a separate clean installation from the retained export; reinstalling an older APK over a newer database is not a validated rollback.

## Prioritized backlog

| Order | Owner | Closure evidence |
|---|---|---|
| P0 · establish signer/package path and migration provenance | Release + data | Both physical paths above reconciled; guarded and deliberately unguarded origin tests; retain failed-upgrade rescue evidence |
| P0 · recover trustworthy release tests | Android QA | Fix helpers and stale contracts in a separate reviewed change. Restore exact business assertions after each formerly blocked step. Repeat both full suites with explicit skips, repeat variable tests independently and record fixture state |
| P0 · data and recovery correctness | Data + Android | Fix E1/E2/E5 and verify across edit/delete/export/restore. Gate optional cloud independently on E4 and a current Android–server round trip |
| P1 · notification, storage and interruption drills | Reliability | Complete fault matrix and real-phone notification reconciliation; retain exact IDs, per-run failure points and prior valid backups |
| P1 · compact Home and contested navigation | UI + QA | Close E6 and repeat filtered-detail/banner/history flows with touch, keyboard and accessibility focus |
| P1 · performance baseline on hardware | Performance | Capture startup, frame, memory, query and save traces with two history sizes. Optimize only attributed costs and recheck totals and ordering |
| P2 · lint tooling and background energy | Build + performance | Restore skipped lint checks; compare 24 h idle work on physical hardware. Cosmetic warnings can follow normal maintenance |
