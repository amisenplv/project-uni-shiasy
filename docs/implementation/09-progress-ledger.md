# Implementation progress ledger

Baseline recorded on 5 December 2026. Dated entries record implementation and verification since the planning baseline. Historical results remain linked evidence with their original scope. [Handover and source fingerprint](12-agent-handover.md) · [Gate tracker](08-release-gate-tracker.md)

| Task | Status | Entry condition or next action | Evidence / independent review |
| --- | --- | --- | --- |
| [M0-01](prompts/M0-01.md) | A ready for review | Separate reviewer to verify evidence. O1 recorded, O2 pending, O3 open for B. | [M0-01A result](#m0-01a--5-december-2026) · Independent PASS pending |
| [M0-02](prompts/M0-02.md) | Triage ready for review | Android QA owns form, navigation and persistence test repairs. Full verification remains open. | [M0-02 result](#m0-02--5-december-2026) · Independent PASS pending |
| [M0-03](prompts/M0-03.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M1-01](prompts/M1-01.md) | Blocked after independent review | Android domain lead to fix reuse of conflicting full-tank endpoints and request re-review. O4 Option B is approved. M0-01A independent approval is pending. G1 remains open. | [Independent review](#m1-01--independent-review--6-december-2026) · [Implementation evidence](#m1-01--5-december-2026) |
| [M1-02](prompts/M1-02.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M1-03](prompts/M1-03.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M1-04](prompts/M1-04.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M1-05](prompts/M1-05.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M1-06](prompts/M1-06.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M1-07](prompts/M1-07.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M1-08](prompts/M1-08.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M2-01](prompts/M2-01.md) | Ready for independent review | Product and Android leads own separate acceptance review. M0-01A review remains open. The later O4 capture approval is recorded under M2-01B. | [M2-01 result](#m2-01--6-december-2026) · [Evidence](evidence/M2-01/README.md) |
| [M2-01B](prompts/M2-01.md#m2-01b--total-only-fuel-capture-and-progressive-entry) | Production blocked · preparation complete | Android domain lead owns M1-01 remediation and re-review. Data lead owns M1-03 and M1-05A contract review. Product and Android leads own parent M2-01 acceptance and M2-01B. | [Follow-up result](#m2-01b--6-december-2026) · [Evidence](evidence/M2-01B/README.md) |
| [M2-02](prompts/M2-02.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M3-01](prompts/M3-01.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M4-01](prompts/M4-01.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M4-02](prompts/M4-02.md) | Conditional | Wait for a measured signed-candidate miss | — |
| [M5-01](prompts/M5-01.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M6-01](prompts/M6-01.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M6-02](prompts/M6-02.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M7-01](prompts/M7-01.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M7-02](prompts/M7-02.md) | Ready when prerequisites and milestone approval are recorded | See task card | — |
| [M8-01](prompts/M8-01.md) | Optional | Closed-beta evidence and authorized research | — |
| [M8-02](prompts/M8-02.md) | Deferred | O9 and cloud predecessor evidence | — |
| [M8-03](prompts/M8-03.md) | Deferred | O9 and cloud predecessor evidence | — |
| [M8-04](prompts/M8-04.md) | Deferred | O9 and cloud predecessor evidence | — |

## Add a task or slice result

Use a dated entry under the task ID and update its row. Keep earlier failed attempts and decisions. Record claim/owner, evidence date, status (ready, in progress, blocked, ready for review, verified, deferred, or conditional untriggered), dependencies and exit decision. Link each material result in [PLANS.md](../../PLANS.md) under the board ID.

| Field | Record |
| --- | --- |
| Task and approvals | ID/slice, accountable owner, approvals with scope and date, predecessor evidence |
| Input identity | HEAD, diff and untracked source manifest, build flags/toolchain, package/version/schema, APK/delivery digest and public signer fingerprint |
| Pre-change baseline | Exact command or reproduction, fixture origin, environment, expected and observed results |
| Evidence after change | Scoped diff, targeted and broader commands or protocol, results/skips, failed attempts, fixture checks and sanitized evidence links |
| Device evidence | Hardware/emulator and build type, model/API/OS, serial alias, device settings, provider/network, prior and candidate artifact identity |
| Disposition | Independent reviewer, date, exact identity, decision/conditions, open limitations, affected gate and next owner |

Keep the original audit reports and metric counts intact. Update gate tracker status only against evidence signed by the applicable reviewer.

## M0-01A · 5 December 2026

- **Claim and status** — Codex claimed and prepared slice A. The product owner and release lead are accountable. No predecessors. The approved free offline alpha/beta scope is recorded under O1. The public decision is pending under O2. Ready for independent review.
- **Input identity and checks** — [Operational evidence and commands](M0-01A-evidence.md) identify HEAD, the tracked patch, APK hashes, package/version, Room schema, public certificates and toolchain. The [203-file checksum manifest](M0-01A-inputs.sha256) verified in an isolated copy and detected an omitted drawable. Release preflight passed and rejected malformed version inputs. The available historical APKs were inspected read-only.
- **Device and gates** — Historical signed legacy M4→RC5 and separate debug evidence remain linked to their original Redmi Note 9S/API 31 builds. Current device and signed-candidate checks remain open. G0 continues under its controls. No release gate was closed.
- **Review and next owner** — Review requested using the [separate reviewer prompt](prompts/review.md). Evidence SHA-256 `befd2f41db7061f818f01993c8d7f271d53295baa9b6448718cbdef2691247aa`. Independent disposition and reviewer identity pending. Product owner and release lead own O3 in M0-01B, including the disposition of the newly inventoried same-package signed origin and the outstanding legacy physical gate. [Execution record](../../PLANS.md#m0-01a--offline-pilot-and-candidate-lineage)

## M0-02 · 5 December 2026

- **Claim and input** — Codex completed synthetic triage under G0. Android QA is accountable. No predecessors. Isolated source verified against the [203-file manifest](M0-01A-inputs.sha256) from HEAD `e66b817a460354c6a7d469bc5928a203487bc0c3`. [Method matrix, source and APK identity](M0-02-evidence.md)
- **Results** — Focused JVM 2/4 passed. Full JVM passes had 181/183 and 180/183 passing. Focused device 0/5 passed. Each full API 35 debug run reported 57 passes, 20 failures and 22 assumption skips, with two varying methods. Separate controls isolated touch overlap, false-empty mileage, notification permission, stale selectors and the v4 fixture gap. The compact native History path still stops before row activation.
- **Disposition** — Triage ready for independent review. Test repairs, unresolved cause checks and integrated green verification remain open. G0 continues under its controls and G1 remains open. Android QA owns repairs, with confirmed UI and migration issues routed in the evidence. [Execution record](../../PLANS.md#m0-02--android-test-failure-triage)
- **Review requested** — Use the [separate review prompt](prompts/review.md) for evidence SHA-256 `f85d670fb9233a2a64a22be5768e0df5a811902c3b73978053262a102ef56d53` and the linked source and APK fingerprints. Independent reviewer identity and decision are pending.

## M1-01 · 5 December 2026

- **Authorization and predecessor** — The product owner approved [O4 Option B](11-human-decisions.md) for consumption analytics in the offline pilot. Total-only capture and changes to the fuel-entry contract require separate authorization. The M0-01A manifest matched all 203 Android inputs before editing and its recorded evidence hash matched. The predecessor's independent PASS is still pending and blocks dependent acceptance. The Android domain lead owns M1-01.
- **Root cause and reproduction** — Both APIs discarded partial purchases before pairing full tanks, then sorted by odometer, which hid chronological reversals. Both new assertions failed on the pre-change debug JVM run with 5.0 L/100 km against 10.0 expected. The opening and closing readings were 1,000 and 1,200 km, with 10 L at the intervening purchase and 10 L at closing. The separate audit fixture with the partial odometer absent reproduced 10 L over 200 km on the baseline and 20 L over 200 km on the candidate. [Before JUnit XML](../../build/m1-01/red.xml) · [Baseline audit fixture](../../build/m1-01/audit-baseline.log) · [Candidate audit fixture](../../build/m1-01/audit-candidate.log)
- **Behavior** — One interval builder groups by vehicle and orders by civil date and recorded minute. It excludes the opening volume and includes all recorded purchases through closing. A purchase without mileage contributes within two usable boundaries. Missing or tied minutes withhold intervals when they make a full-tank boundary ambiguous. Untimed interior purchases can contribute when their position between the endpoints is established. Invalid volumes and conflicting readings invalidate affected intervals. Exact milliliter and kilometer sums feed the distance-weighted rate. Home uses the complete history and shows a Persian unavailable state when no interval can be calculated. The Trip Calculator accepts manually entered consumption.
- **Focused acceptance** — 27 of 27 passed on the debug JVM with zero skips. The 14 calculator tests cover full-to-full accounting, missing measurements, equal and reversed readings, known and ambiguous minutes, bad volumes, vehicle isolation, weighted intervals, overflow and API consistency. The two RTL Home tests verify the localized 10.0 result and the unavailable state. One Room test verifies recalculation after historical edit and deletion, exact stored rials and the monthly total, and unchanged restored history and rate. Ten Trip Calculator tests passed. [Focused log](../../build/m1-01/green.log) · [JUnit results](../../build/m1-01/focused-xml/)
- **Full JVM suite** — 187 passed, two failed and zero skipped. Both failures repeated the documented M0-02 timeouts at the same lines. `HistoryFilterAndDetailRobolectricTest.historySearchCategoryFilterMonthGroupingAndDetailSheetFlowsWorkEndToEnd` timed out opening detail at line 180. `BackupPreferencesRobolectricTest.exportUpdatesLastBackupTimestampAndHomeBannerDismissesCleanly` timed out opening Settings at line 179. [Full JUnit results](../../build/m1-01/full-xml/) · [M0-02 baseline](M0-02-evidence.md#unchanged-baseline-results)
- **APK builds and release lint** — `:app:assembleDebug` and `:app:assembleDebugAndroidTest` passed. The debug app is `org.mewlog.vehiclelog.debug`, version 0.4.0 code 6, SHA-256 `e2e04572d166a857a10f188129c2e7a94d81b4d12d3a69ad96457b1be870251d`. The instrumentation APK is `org.mewlog.vehiclelog.debug.test`, SHA-256 `a6b77da93eb490b30c1d18df91524498e3567c43db77ebedc74df8b75702c0ed`. Release lint completed with zero errors and 42 warnings, including the known custom-detector loading issue. The combined Gradle invocation exited on the JVM failures. Neither APK was installed for these checks. [Build log](../../build/m1-01/broader.log) · [Lint report](../../app/build/reports/lint-results-release.html)
- **Source and diff** — Tested from HEAD `e66b817a460354c6a7d469bc5928a203487bc0c3` with the M0-01A working inputs plus six changes in the calculator, Home, Persian resources and three test files. The candidate input manifest SHA-256 is `b40a713ea44d25c284496ef2af12919fa440dddd07105cfeee481e36622674e4`. The Android patch relative to the dirty M0-01A baseline is `46509093d35bf814eb2c63a68b611adbdc1c5468b489ef35e082dd5fd713d23e`. Schema, backup, monetary, and build inputs match the pre-change manifest outside those six files. [Manifest](../../build/m1-01/inputs.sha256) · [Scoped patch](../../build/m1-01/analytics.patch)
- **Limitations** — Calculation depends on recorded purchases. Completely unrecorded fills cannot be recovered from this data. Historical untimed records may yield fewer usable intervals. An invalid civil date can affect any interval for that vehicle. Processing the full fuel history on Home adds work compared with filtering to full tanks first. Physical-device rendering and performance remain unmeasured for this change.
- **Review requested** — Ready for independent review. A separate reviewer should verify the baseline and scoped patch, reproduce both APIs on the mixed-fill fixture, rerun focused checks, and inspect chronology, ambiguity, overflow, localization, and exact expense evidence. Record reviewer identity, date, fingerprint and disposition here. M0-01A and this critical task need independent PASS decisions before dependent acceptance. G1 remains open. [Review prompt](prompts/review.md) · [Review protocol](06-independent-review-protocol.md)

Commands used Gradle 9.6.0, Temurin 25.0.3, SDK Platform 36 and Build Tools 36.0.0. The first sandboxed run failed opening the read-only Gradle wrapper lock. The approved offline host run reached the expected assertions. Home and Room focused checks used Robolectric API 36.

```bash
flags=(--offline --no-daemon --console=plain --max-workers=2
    -Pandroid.builder.sdkDownload=false -Porg.gradle.java.installations.auto-download=false
    -Pkotlin.compiler.execution.strategy=in-process)
./gradlew "${flags[@]}" :app:testDebugUnitTest --tests '*FuelConsumptionCalculatorTest' # baseline with two new assertions
./gradlew "${flags[@]}" :app:testDebugUnitTest \
    --tests '*FuelConsumptionCalculatorTest' \
    --tests '*HomeScreenRobolectricTest.fuelConsumptionMetricCard*' \
    --tests '*fuelAnalyticsRecalculateAfterEditAndDeleteAndPreserveExactExpensesThroughRestore' \
    --tests '*TripCalculatorScreenTest'
./gradlew "${flags[@]}" --continue :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintRelease
git diff --check
```

## M1-01 · Independent review · 6 December 2026

- **FAIL · Independent reviewer: Codex (Staff Android and numerical review).** Verified HEAD `e66b817a460354c6a7d469bc5928a203487bc0c3`, baseline manifest `6e46be2647a19b1acc22921053d20056240dc487c69deb30bd2b18f948dc725a`, candidate manifest `b40a713ea44d25c284496ef2af12919fa440dddd07105cfeee481e36622674e4` and scoped patch `46509093d35bf814eb2c63a68b611adbdc1c5468b489ef35e082dd5fd713d23e`. The O4 Option B authorization is recorded for analytics. [Independent report](M1-01-independent-review.md)
- **Verified.** Both APIs report 10.0 L/100 km for 20 L over 200 km. The focused rerun was 27/27. The full rerun was 187/189 with zero skips. Both timeouts match the established M0-02 baseline by method, exception, message and source frame. [Focused output](../../build/m1-01-independent/focused.log) · [Broader output](../../build/m1-01-independent/broader.log)
- **Blocking finding.** A same-day chronological reversal can produce two overlapping accepted mileage ranges. The independent fixture returned 8.25 L/100 km overall when the sole unaffected interval gives 4.0. Removing that unaffected interval still produced 12.5 where the result should be unavailable. The repository-backed Robolectric probe reproduced `۸٫۳ لیتر` on Home. The Android domain lead must withhold intervals relying on either conflicted endpoint and verify recovery at trustworthy later fills through both APIs and Home before re-review. [Finding and repro](M1-01-independent-review.md#high-severity--an-odometer-reversal-leaves-conflicted-full-tank-endpoints-usable)
- **Disposition.** M1-01 is ineligible for formal completion. Independent approval of M0-01A remains pending and separately blocks dependent acceptance. Physical-device and signed-candidate verification remain open. G1 remains open.

## M2-01 · 6 December 2026

- **Authorization.** The owner authorized starting M2-01 while M0-01A independent review was pending. This authorization covers the mandatory Android changes and a separate synthetic total-only fuel prototype. The O4 production decision remains open. [Human decisions](11-human-decisions.md) · [Prototype evaluation](evidence/M2-01/prototype-evaluation.md)
- **Scope and source.** Insurance amount labels name تومان, vehicle setup shows one required input and optional details, and the add selector exposes expense and service together. Done shares normal save validation, the vehicle footer stays above the keyboard, and the history detail opens with Edit reachable. HEAD was `e66b817a460354c6a7d469bc5928a203487bc0c3`. Final input SHA-256 `0877c79caca190e4cd06d76ac9ef6a54eadc85ac6c4631eb195a704d7e426142`. Scoped patch SHA-256 `d5bad5bef24cabec4a4df2adadf2677c1f168dc50c7f93c45b756107e1a1ef36`. [Source and APK evidence](evidence/M2-01/README.md)
- **Verification.** The exact insurance fixture stored 3,000,000 rials and displayed ۳۰۰٬۰۰۰ تومان in detail and monthly reporting. The same-ID edit stored 3,000,001 rials and the backup round trip preserved that value. Name-only setup, real software keyboard save, RTL, compact input and a cold restart with four synthetic records were verified on API 35. Both APKs assembled. The full JVM suite passed 188/190 with two baseline navigation timeouts. Four focused API 35 instrumentation tests passed. Release lint had zero errors and the baseline's 42 warnings. [Commands, screenshots and outcomes](evidence/M2-01/README.md#acceptance-and-automated-checks)
- **Acceptance.** Product and Android leads own the separate review. Physical Android and spoken Persian TalkBack checks remain pending. The prototype comparison uses five synthetic receipts and the staff protocol remains available for an authorized study. G1 is open and G3 is on hold. [Review requirements](evidence/M2-01/README.md#independent-acceptance) · [Execution record](../../PLANS.md#m2-01--payment-entry-and-unit-clarity)


## M2-01B · 6 December 2026

- **Authorization and disposition.** The product owner approved O4 Option B for actual paid amount with optional measurements in the free offline pilot. M2-01B is registered under the existing M2-01 card. Production remains blocked by M1-01's independent FAIL and missing reviewed M1-03 and M1-05A results. Parent M2-01 and M0-01A independent acceptance remain pending. [Decision](11-human-decisions.md) · [Card](prompts/M2-01.md#m2-01b--total-only-fuel-capture-and-progressive-entry)
- **Verification.** The candidate source matches the established Android manifest. The current draft rejects a total-only fuel attempt. A raw v7 SQLite fixture holds a null volume and exact amounts, but v1 backup validation rejects fuel with null volume and has no recorded rate field. Both existing calculator APIs matched the seven direct A–G fixtures while the separate M1-01 chronology finding remains open. The isolated RTL prototype passed the five synthetic receipt cases and exact decimal, mismatch, edit and compact browser checks. [Reproduction, evidence and screenshots](evidence/M2-01B/README.md)
- **Next eligible work.** Record prerequisite dispositions and review the additive Room and versioned backup proposal before editing Android contracts. Verify the integrated candidate and request a distinct independent review once acceptance criteria are met. G1 and G2 remain open. G3 remains on hold. [Release gates](08-release-gate-tracker.md) · [Execution record](../../PLANS.md#m2-01b--total-only-fuel-capture-and-progressive-entry)
