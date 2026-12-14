# M1-01 · Independent review of retained fuel consumption

**6 December 2026 · FAIL · Independent reviewer: Codex (Staff Android and numerical review).** The candidate fixes the mandatory mixed-fill case. A normally storable same-day odometer reversal still lets conflicted readings enter the Home rate. The Android domain lead owns remediation. M0-01A independent approval is pending and separately blocks formal M1-01 completion. G1 remains open.

## Authorization and identity

The human decision register records the product owner's 5 December O4 Option B approval to retain and correct fuel consumption for the offline pilot and withhold unreliable results. Its scope is analytics. Total-only capture, changes to stored amounts, schema and backup formats require separate authorization. [Human decisions](11-human-decisions.md) · [M1-01 task card](prompts/M1-01.md) · [Original finding DI-02](../pre-launch-audit/final/02-consolidated-findings.md)

| Input | Verified identity |
| --- | --- |
| Git HEAD | `e66b817a460354c6a7d469bc5928a203487bc0c3` |
| M0-01A working input manifest | `6e46be2647a19b1acc22921053d20056240dc487c69deb30bd2b18f948dc725a` |
| M1-01 working input manifest | `b40a713ea44d25c284496ef2af12919fa440dddd07105cfeee481e36622674e4` |
| M1-01 Android patch | `46509093d35bf814eb2c63a68b611adbdc1c5468b489ef35e082dd5fd713d23e` |

Validated all 203 paths in each manifest against the corresponding source tree. Applied the recorded patch to copies of the six differing M0-01A files and compared the outputs byte for byte with the working candidate. Reverse-application check passed. No extra main, JVM test or instrumentation source paths appeared relative to the baseline. Reviewed the calculator, Home, Persian resources and each of the three changed JVM test files. The Android delta leaves Room, DAO, persistence, monetary, backup, manifest, dependency and build inputs intact. Existing changes relative to Git HEAD belong to the dirty baseline. The implementation documentation records authorization and links its evidence. [Baseline manifest](M0-01A-inputs.sha256) · [Candidate manifest](../../build/m1-01/inputs.sha256) · [Patch](../../build/m1-01/analytics.patch)

## High severity · An odometer reversal leaves conflicted full-tank endpoints usable

A full tank restores the same reference fuel level at each endpoint. For an interval, count fuel purchased strictly after the opening through the closing purchase. Divide the sum of recorded milliliters by kilometers and by 10 to obtain L/100 km. An interior purchase needs known positive volume and defensible placement between the endpoints. Its own mileage may be absent. Over independent, valid intervals, sum the milliliters and kilometers before dividing.

Independent synthetic fixture for one vehicle, all full and all with the same creation timestamp:

| Civil date and recorded time | Odometer | Liters |
| --- | ---: | ---: |
| 1 March | 1,000 km | 55 |
| 3 March, 09:00 | 1,200 km | 20 |
| 3 March, 10:00 | 1,100 km | 10 |
| 4 March | 1,300 km | 30 |
| 5 March | 1,700 km | 16 |

**Expected.** The recorded minute order contradicts the mileage order. The data cannot establish which of the two March 3 readings is wrong. Withhold intervals that depend on those endpoints. The unaffected 1,300–1,700 km interval gives 16 L / 400 km = **4.0 L/100 km**. Without the 5 March fill, the result should be unavailable.

**Actual.** The calculator emits 1,000–1,200 at 10.0, 1,100–1,300 at 15.0, and 1,300–1,700 at 4.0. The first two ranges overlap by 100 km. The average API returns **8.25 L/100 km**. Without the last fill it still returns **12.5 L/100 km**. The independent Room-to-Home probe saved all five entries through the normal repository, verified the same-day readings in minute order and observed `۸٫۳ لیتر` on Home. The contradiction invalidates only the currently active interval. The calculator can emit a closing interval before examining the later contradictory reading, then unconditionally adopts the backwards closing mileage as the next opening. Mileage checks are also skipped while the current interval is already unsupported. The normal save path bounds mileage against strictly earlier and later dates, so it allows the same-day fixture. Backup mileage validation likewise compares against previous dates. [Calculator, interval checks and reset](../../app/src/main/java/org/unishiasy/vehiclelog/domain/FuelConsumptionCalculator.kt#L80) · [Home rendering](../../app/src/main/java/org/unishiasy/vehiclelog/ui/home/HomeScreen.kt#L283) · [Repository mileage validation](../../app/src/main/java/org/unishiasy/vehiclelog/data/LedgerRepository.kt#L264) · [DAO date predicates](../../app/src/main/java/org/unishiasy/vehiclelog/data/local/OdometerDao.kt#L31) · [Backup mileage validation](../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupValidation.kt#L112) · [Independent domain output](../../build/m1-01-independent/probe-candidate.log)

**Required remediation.** Evaluate mileage chronology independently from volume validity. Withhold any interval whose boundary depends on conflicting evidence, including results that appear valid before the conflicting reading is considered. Resume at a trustworthy full and preserve disjoint valid intervals and vehicle isolation. Retain the ability to record purchases and preserve stored amounts. Before re-review, add both-API assertions for both versions of the fixture and a repository-backed Home assertion for the unavailable state and the 4.0 recovery. The existing two-anchor reversal cases can all pass even when the reversed anchor is reused. [Existing reversal tests](../../app/src/test/java/org/unishiasy/vehiclelog/domain/FuelConsumptionCalculatorTest.kt#L58)

## Acceptance coverage

| Requirement | Independent result |
| --- | --- |
| Shared APIs and mandatory arithmetic | Both APIs returned 5.0 on the M0-01A classes and 10.0 on the candidate for 20 L / 200 km. The candidate interval reports 20 L and 200 km. Opening purchase excluded, closing and interior partial included. |
| Missing mileage and ambiguous ordering | Missing partial mileage contributes. Same-minute or untimed purchases at a full boundary withhold affected intervals and later clean intervals survive. Duplicate creation timestamps and shuffled list order do not change measurement. Tied interior purchases contribute when they cannot cross a full boundary. |
| Chronological reversals and invalid-interval isolation | Reversed interior readings and unknown volume withhold their affected interval and allow a clean recovery fixture. **Blocking exception:** conflicted full endpoints are used in adjoining intervals as documented above. |
| Vehicle and weighting | Separate A and B rates were 7.0 and 15.0. A used 20 L over 200 km and 36 L over 600 km, giving 56 L over 800 km. Fleet result was 71 L / 900 km × 100 = 7.8889. An unknown date for A left B's result intact. |
| Overflow | Independent test crossed `Long.MAX_VALUE` in interval volume and aggregate distance. Rates were 0.2 and 0.1 with aggregate 0.15. Nonnegative ordered Long endpoints make subtraction safe. `BigInteger` handles sums before Double conversion. Even `Int.MAX_VALUE` Long-sized inputs stay well inside finite Double range. |
| Historical operations and exact expenses | Independent domain insert/edit/delete sequence gave 5.0 → 10.0 → 12.5 → 5.0. The rerun Room regression confirmed edit/delete and backup restore, per-entry rials, and exact monthly totals of 180,000,006 before deletion and 150,000,004 after. A separate live Room-to-Home probe observed all four rates and verified exact rials after the edit. |
| Display and Persian state | Home is the only production history-derived consumption display found. Trip Calculator takes manual input. The focused RTL tests verified `۱۰٫۰ لیتر` with its unit and `دادهٔ کافی برای محاسبه نیست` for an ambiguous boundary without a unit line. The low positive branch uses `کمتر از ۰٫۱ لیتر` with the unit by inspection. Loading and read failures share the no-data display path. Home read-failure treatment remains assigned to M1-06. The reversal finding affects the calculated display. |

The focused regression suite covers both individual APIs and useful failure modes. The replacement Home tests exercise complete versus recent data and ambiguous full-tank unavailability, while the added Room test rereads the repository after writes and compares exact values after restore. They give no coverage to the reversal recovery sequence. The Home fixtures supply state directly, so those two tests alone can also stay green if live observation fails to deliver a historical change. [Independent fixture](../../build/m1-01-independent/FuelReviewProbe.java) · [Baseline probe](../../build/m1-01-independent/probe-baseline.log) · [Candidate probe](../../build/m1-01-independent/probe-candidate.log)

## Home query and computation

The full selected-vehicle history was already loaded before M1-01. This patch removes the three-recent fallback in the metric. It changes neither the Room query nor its frequency. The Room flow runs on subscription and may requery on invalidations of entries and odometer readings, including changes whose rows do not affect the selected vehicle. Selection and vehicle-list emissions can restart the observer. Compose recomposition is independent of querying. The ViewModel cancels the previous selection job and checks selected ID before applying a history emission. The screen collects its StateFlow with lifecycle awareness. The activity-scoped ViewModel continues observing while retained, including when Home leaves composition. Its default scope is canceled when the ViewModel is cleared.

StateFlow conflates equal states. `remember(historyEntries, selectedVehicle.id)` keeps a stable rate through unrelated recompositions in the same composition. It recalculates on changed history, vehicle switches and re-entry into Home, including edits that only change a non-fuel field. The synchronous calculation runs in composition. For N total rows it filters once, retains fuel rows in temporary groups, validates dates, sorts distinct dates and per-day time groups, and allocates exact sum values. Retained Room history and calculator working memory scale linearly with row count. Worst-case sort work is O(N log N). The scoped patch adds calculator work to the existing unbounded history read. Limiting reads to recent rows would change accounting.

The earlier host SQLite benchmark measured median/p95 **87.63/147.98 ms at 10,000 rows** and **163.84/243.11 ms at 20,000** for the joined projection including host materialization. Those measurements predate this patch and cover the query, with no device, Room, Compose or current calculator timing. Startup, frame time, PSS and recomposition frequency remain unmeasured on a handset. No measured M1-01 performance blocker was identified. [Room query](../../app/src/main/java/org/unishiasy/vehiclelog/data/local/LedgerDao.kt#L11) · [Observer and cancellation](../../app/src/main/java/org/unishiasy/vehiclelog/ui/home/HomeViewModel.kt#L321) · [Lifecycle collection](../../app/src/main/java/org/unishiasy/vehiclelog/ui/ledger/LedgerScreen.kt#L178) · [Host benchmark and device measurement plan](../pre-launch-audit/deep-review/E-qa-performance.md#performance-measurements)

## Commands and verification

Gradle 9.6.0, Temurin 25.0.3, Android SDK 36 with Build Tools 36.0.0, default debug variant, Robolectric API 36 for the focused Home and Room checks. The first sandbox attempt stopped at the read-only Gradle wrapper lock. The offline host retry executed the tests. Temporary independent probes use only synthetic inputs and reside under the ignored build directory.

```bash
sha256sum build/m1-01/{inputs.sha256,analytics.patch} docs/implementation/M0-01A-inputs.sha256
sha256sum --quiet -c build/m1-01/inputs.sha256
# In the M0-02 isolated baseline tree
sha256sum --quiet -c ../../../docs/implementation/M0-01A-inputs.sha256
# In the working repository and then in a disposable copy of the six baseline files
git apply --reverse --check build/m1-01/analytics.patch
patch --batch -p1 -i "$patch_file"
# javac/java with Kotlin stdlib 2.3.10 and the respective debug Kotlin class directories
javac -cp "$candidate_classes:$kotlin_stdlib" -d "$review_dir" "$review_dir/FuelReviewProbe.java"
java -cp "$review_dir:$baseline_classes:$kotlin_stdlib" FuelReviewProbe baseline
java -cp "$review_dir:$candidate_classes:$kotlin_stdlib" FuelReviewProbe

flags=(--offline --no-daemon --console=plain --max-workers=2
    -Pandroid.builder.sdkDownload=false -Porg.gradle.java.installations.auto-download=false
    -Pkotlin.compiler.execution.strategy=in-process)
./gradlew "${flags[@]}" :app:testDebugUnitTest --rerun \
    --tests '*FuelConsumptionCalculatorTest' \
    --tests '*HomeScreenRobolectricTest.fuelConsumptionMetricCard*' \
    --tests '*fuelAnalyticsRecalculateAfterEditAndDeleteAndPreserveExactExpensesThroughRestore' \
    --tests '*TripCalculatorScreenTest'
./gradlew "${flags[@]}" --continue :app:testDebugUnitTest --rerun \
    :app:assembleDebug :app:assembleDebugAndroidTest :app:lintRelease
# In the disposable source copy with the two independent Home probe methods
./gradlew "${flags[@]}" :app:testDebugUnitTest \
    --tests '*HomeScreenRobolectricTest.fuelIndependentHome*'
# In the working repository
sha256sum app/build/outputs/apk/debug/app-debug.apk app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
git diff --check
```

- Focused JVM **27 passed, zero failed or skipped**. The independent calculator probe ran 14 scenarios through both APIs. Twelve met their expectations and the two versions of the same reversed-anchor defect diverged. [Focused XML](../../build/m1-01-independent/focused-xml/) · [Independent output](../../build/m1-01-independent/probe-candidate.log)
- Full JVM **187 passed, two failed, zero skipped**. Parsed both historical M0-02 full XML sets and the implementation and independent full outputs with Python `xml.etree.ElementTree`. History detail at `HistoryFilterAndDetailRobolectricTest.kt:180` and stale-backup Settings at `BackupPreferencesRobolectricTest.kt:179` matched class, method, exception type, 5,000 ms message and method frame in both baseline runs. Their test sources match the baseline manifest. The second M0-02 run also had a month-header failure that did not recur here. These two JVM failures are established baseline failures. The independent reversed-anchor defect is separate. [Full XML](../../build/m1-01-independent/full-xml/) · [M0-02 failure matrix](M0-02-evidence.md#jvm-history-and-navigation)
- Both assemble targets were up to date. SHA-256 matched the recorded app APK `e2e04572d166a857a10f188129c2e7a94d81b4d12d3a69ad96457b1be870251d` and instrumentation APK `a6b77da93eb490b30c1d18df91524498e3567c43db77ebedc74df8b75702c0ed`. AAPT2 confirmed app package `org.mewlog.vehiclelog.debug`, version 0.4.0 code 6, target SDK 36. Both APKs verified with `apksigner verify --print-certs` and share debug certificate SHA-256 `2937210215654d1944357664cd8d2a45963855ebcbbf0e4e780fbf645055a58c`. Release lint completed with zero errors and 42 warnings, including skipped lifecycle dependency detectors. The combined command exited on the two JVM failures. [Broader log](../../build/m1-01-independent/broader.log) · [Lint report](../../app/build/reports/lint-results-release.txt)
- Independent Room-to-Home probes **2 passed, zero failed or skipped** in a disposable checksum-verified source copy with two diagnostic methods added. One reproduced the displayed defect through normal persistence. The other verified live recalculation after historical insertion, edit and deletion. [Probe source](../../build/m1-01-independent/independent-home-methods.kt.txt) · [Log](../../build/m1-01-independent/home-probe.log) · [XML](../../build/m1-01-independent/home-probe-xml/)
- No APK installation, physical-device run, signed candidate verification or device performance measurement was performed for this review. The release lint detector coverage gap remains at integration. M0-01A predecessor approval and G1 remain open under their own evidence requirements. [Gate tracker](08-release-gate-tracker.md) · [Review protocol](06-independent-review-protocol.md)
