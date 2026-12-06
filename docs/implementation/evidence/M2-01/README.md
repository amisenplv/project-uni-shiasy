# M2-01 entry experience evidence

6 December 2026 · The owner authorized starting the mandatory Android changes while M0-01A independent review is pending. The change uses the existing Compose forms and repositories. The [total-only fuel prototype](fuel-prototype.html) runs separately as an offline web artifact. [Prototype evaluation and staff protocol](prototype-evaluation.md) · [Task card](../../prompts/M2-01.md)

## Baseline assessment

The starting working tree contained concurrent Android, test, schema and release work. The baseline was copied to an isolated build directory from HEAD `e66b817a460354c6a7d469bc5928a203487bc0c3` plus those working inputs. Its source manifest SHA-256 is `0c3415d6670fa6ec42ccb76fa18664a926c05dbe37d6caf053ed99048b0d65cd`. The APK was reproduced as debug 0.4.0, code 6, package `org.mewlog.vehiclelog.debug`, SHA-256 `e2e04572d166a857a10f188129c2e7a94d81b4d12d3a69ad96457b1be870251d`. The Android walkthrough uses a dedicated, offline Android 15/API 35 x86_64 emulator, normally 720 × 1280 at 320 dpi, with the English-language LatinIME. All receipts and vehicle names are synthetic. [Baseline source manifest](../../../../build/m2-01/baseline-inputs.sha256)

| Workflow | Baseline observation and likely interruption | Candidate behavior |
| --- | --- | --- |
| First launch and vehicle setup | Create and file restore were visible. The launch copy implies that vehicle details are needed, but a name alone saves. Production year, model, photo and capacity appeared before Save, and capacity alone was explicitly optional. The open IME pushed Save below the viewport. | First launch states that a name suffices. The required name leads the form and the remaining controls sit under an optional heading. Save stays in view above the IME and the name field can submit. |
| Fuel | The selector mentioned amount and volume. The current form takes volume and rate and calculates the payment. Empty save showed errors for both inputs. Volume ۲۰ at ۱٬۵۰۰ تومان/L saved as ۳۰٬۰۰۰ تومان. | The selector identifies the supplied values. Volume and rate have explicit units. The usual preset workflow can submit with the IME, and a typed rate has its own submit action. |
| Expense | Drivers seeking maintenance entered through «ثبت هزینه». Category was a second decision. Optional mileage preceded payment. Wash saved at ۲۰٬۰۰۰ تومان. | One «ثبت هزینه و سرویس» choice leads to the same categories. After category, payment appears before optional mileage. A priced category identifies the required payment. |
| Service | Oil change was inside expense. Blank payment saved as «مبلغ ثبت نشده». This distinction matters for a service recorded without its receipt. | The same category permits missing payment, labels it optional and preserves reporting of the unpriced record. |
| Insurance | The payment input used «هزینه بیمه» without a currency unit, even though other payments used تومان. Blank submission required a payment and a type. Expiry was lower in the form. | The insurance edit field carries the unit as part of its persistent Persian label. The app names the required type and optional expiry and exposes a Persian error on the field. |
| Save, edit and cancel | Ledger close prompts when a draft has changes. The partially expanded detail sheet put Edit under the Android navigation bar. A swipe exposed it. The entry editor labeled its action «ذخیره خودرو». The baseline vehicle keyboard action advanced to an optional field. | The detail sheet opens expanded and the editor uses the ledger's Save label. Amount IME Done submits through the same validation as Save. Invalid input stays in the form. The editor retains its draft-discard confirmation and optional fields. |

The Home history shortcut collision was visible in the baseline. The separate navigation triage identifies the affected actions and two JVM timeouts. PM-01 leaves repeat value, demand, and acquisition economics open. [Historical walkthrough](../../../pre-launch-audit/deep-review/B-ux-ui/README.md) · [M0-02 triage](../../M0-02-evidence.md) · [PM-01](../../../pre-launch-audit/final/02-consolidated-findings.md)

## Interaction comparison

The counts treat each tap, entire text entry, keyboard dismissal, and choice as one action. They exclude individual keystrokes, reading, and system wait time. Each route uses the default date and a known category. Optional changes, extra scrolls, accessibility navigation and failed saves can add actions.

| Task and route start | Required values the driver supplies | Baseline actions | Candidate actions |
| --- | ---: | ---: | ---: |
| Name-only vehicle from first launch, software keyboard shown | 1 name | 5, including dismissal to reach Save in the walkthrough | 4, with Save or keyboard Done |
| Fuel from Home, known volume and preset | 2, volume and rate | 5 | 5 |
| General expense from Home, wash and paid amount | 2, category and amount | 6 | 6 |
| Oil change from Home, unpriced | 1, category | 4 | 4 |
| Insurance from Home with current issue date | 2, payment and policy type | 6, plus keyboard dismissal or scroll if needed to reach type | 6, with type selected before amount IME submission |
| Correct a payment from a visible history row | 1 replacement payment | 6, including the detail-sheet expansion on the baseline emulator | 5 when Edit is visible in the expanded sheet |
| Discard a changed ledger draft with the keyboard closed | 0 | 2, close and confirm discard | 2, close and confirm discard |

## Screenshots

| State | Baseline Android | Candidate Android |
| --- | --- | --- |
| First launch | [Launch](screenshots/before-01-first-launch.png) | [Launch](screenshots/after-01-first-launch.png) |
| Vehicle setup | [Empty form](screenshots/before-02-vehicle.png) · [IME](screenshots/before-03-vehicle-ime.png) | [Empty form](screenshots/after-02-vehicle.png) · [IME](screenshots/after-03-vehicle-ime.png) |
| Add selector | [From History](screenshots/before-04-selector.png) | [From Home](screenshots/after-04-selector.png) |
| Insurance validation | [Empty](screenshots/before-11-insurance.png) · [Required errors](screenshots/before-12-insurance-validation.png) | [Empty](screenshots/after-11-insurance.png) · [Required errors](screenshots/after-12-insurance-validation.png) |
| Insurance keyboard entry | [Focused, ۳۰۰٬۰۰۰](screenshots/before-13-insurance-ime.png) | [Focused, ۳۰۰٬۰۰۰ and explicit unit](screenshots/after-13-insurance-ime.png) |
| Insurance detail and edit | [Partially expanded detail](screenshots/before-14-insurance-detail.png) · [Edit](screenshots/before-15-insurance-edit.png) | [Expanded detail with Edit visible](screenshots/after-14-insurance-detail.png) · [Edit](screenshots/after-15-insurance-edit.png) |
| Monthly report | [Multi-record baseline with insurance subtotal](screenshots/before-17-report.png) | [Exact single-record total](screenshots/after-17-report.png) · [Exact total after edit](screenshots/after-18-edited-report.png) |
| Fuel | [Form](screenshots/before-05-fuel.png) · [Validation](screenshots/before-06-fuel-validation.png) · [IME](screenshots/before-07-fuel-ime.png) | [Form](screenshots/after-05-fuel.png) · [Validation](screenshots/after-06-fuel-validation.png) · [IME](screenshots/after-07-fuel-ime.png) |
| Expense and service | [Expense form](screenshots/before-09-expense.png) · [Service categories](screenshots/before-10-service-category.png) | [Before category](screenshots/after-09-expense.png) · [Priced wash](screenshots/after-10-expense-required.png) · [Optional oil-change payment](screenshots/after-10-service.png) |
| Discard | [Changed insurance edit](screenshots/before-16-edit-discard.png) | [Changed expense draft](screenshots/after-16-edit-discard.png) |
| Compact insurance | — | [Focused field and footer at 320 dp and 150% text](screenshots/after-20-compact-insurance-ime.png) · [Type selection after validation](screenshots/after-21-compact-policy-type-error.png) |

## Source changes

- [VehicleScreen.kt](../../../../app/src/main/java/org/unishiasy/vehiclelog/ui/vehicle/VehicleScreen.kt) uses the shared sticky footer and identifies the minimum setup input.
- [LedgerScreen.kt](../../../../app/src/main/java/org/unishiasy/vehiclelog/ui/ledger/LedgerScreen.kt), [CommonComponents.kt](../../../../app/src/main/java/org/unishiasy/vehiclelog/ui/components/CommonComponents.kt) and [strings.xml](../../../../app/src/main/res/values/strings.xml) update the entry choices, field labeling, action order, accessibility semantics and IME submission. [EntryDetailSheet.kt](../../../../app/src/main/java/org/unishiasy/vehiclelog/ui/ledger/EntryDetailSheet.kt) opens the sheet expanded for touch access to Edit.
- [AppJourneyRobolectricTest.kt](../../../../app/src/test/java/org/unishiasy/vehiclelog/ui/AppJourneyRobolectricTest.kt) exercises name-only setup and exact insurance create, validation, detail, edit, report and recovery. It also checks the new expense field order and an unpriced service label.
- [VehicleSetupTest.kt](../../../../app/src/androidTest/java/org/unishiasy/vehiclelog/ui/vehicle/VehicleSetupTest.kt) activates the fixed Save button directly and retains the existing setup, validation, edit and touch-target assertions.
- [EntryDraft.kt](../../../../app/src/main/java/org/unishiasy/vehiclelog/ui/ledger/EntryDraft.kt), [EntryInput.kt](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/EntryInput.kt), [Money.kt](../../../../app/src/main/java/org/unishiasy/vehiclelog/domain/Money.kt) and [BackupCodec.kt](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupCodec.kt) were inspected. Existing validation, exact conversion, legacy integer-rial storage, categories, Room schema and backup format are reused.

## Verification method

The isolated builds use JDK 25.0.3, Gradle 9.6.0, SDK Platform 36 and Build Tools 36.0.0. The source manifests enumerate 201 files each. A scoped patch applies to the baseline and reverses against the candidate. [Baseline inputs](../../../../build/m2-01/baseline-source.sha256) · [Candidate inputs](../../../../build/m2-01/candidate-source.sha256) · [Scoped patch](../../../../build/m2-01/m2-01.patch)

```bash
flags=(--offline --no-daemon --console=plain --max-workers=2 --continue
    -Pandroid.builder.sdkDownload=false
    -Porg.gradle.java.installations.auto-download=false
    -Pkotlin.compiler.execution.strategy=in-process)
./gradlew "${flags[@]}" :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintRelease
```

The baseline built both APKs. Its full JVM run passed 187 of 189 with the history-detail and stale-backup Settings navigation timeouts, also recorded in M0-02. Release lint reported 0 errors and 42 warnings. The report identifies two Lifecycle detectors skipped because the library references obsolete lint APIs. [Baseline build and JVM log](../../../../build/m2-01/gradle.log) · [Baseline lint report](../../../../build/m2-01/baseline/app/build/reports/lint-results-release.txt)

The native candidate walkthrough used debug APK SHA-256 `eca41e73f4fe0f8db4f3dc3c3451a24ab386d16109dda80f1d4472fe4c1850f0`, package `org.mewlog.vehiclelog.debug` 0.4.0 code 6, with the API 35 emulator build `AE3A.240806.019/12368160`. After an emulator restart, the first install ran before boot completed and the first launch after boot hit an Android System UI timeout. Install and cold launch succeeded on retry. The software keyboard saved a name-only vehicle and the policy, then corrected the same record ID. Room returned exactly 3,000,000 rials before edit and 3,000,001 after. The policy detail and both monthly totals matched. The fuel preset still saved ۲۰ liters at ۱٬۵۰۰ تومان/L for ۳۰٬۰۰۰ تومان through the IME. [Vehicle walkthrough](../../../../build/m2-01/vehicle-walkthrough.log) · [Exact insurance create](../../../../build/m2-01/insurance-final.log) · [Exact insurance edit](../../../../build/m2-01/insurance-edit.log) · [Fuel walkthrough](../../../../build/m2-01/fuel-final.log)

The candidate wash saved ۲۰٬۰۰۰ تومان through Done. The oil change retained an absent amount and counted as unpriced. Discarding a separate changed expense draft left four records and the exact monthly total of ۳۵۰٬۰۰۰٫۱ تومان. The compact run kept the focused insurance amount, unit, and Save above the keyboard. Pressing Save with the type unset brought the choices into view. The explanatory message below them remained outside the viewport with the keyboard open. [Expense/service run](../../../../build/m2-01/expense-service.log) · [Report after discard](screenshots/after-19-combined-report.png) · [Compact UI nodes](../../../../build/m2-01/compact.log)

The first candidate test reached the insurance detail, exact edit and updated report, then export rejected the test's pre-existing non-UUID vehicle fixture. The fixture now uses a valid vehicle identifier and retains the export, restore, exact record and total assertions. The earlier lint pass also identified an unused expense label. The final source reuses the existing label resource for the new wording. [First candidate build and test log](../../../../build/m2-01/candidate-final.log)

The final source manifest SHA-256 is `0877c79caca190e4cd06d76ac9ef6a54eadc85ac6c4631eb195a704d7e426142`. The final debug APK SHA-256 is `ddd45d94f068eb2379b34e7f49888774c73add8d91192c252ac60521a61545d0`. After an in-place debug update and cold restart, the same API 35 emulator displayed all four synthetic records with the exact earlier monthly total. TalkBack was unavailable on this emulator. [Final restart report](screenshots/after-22-final-restart-report.png) · [Final Android build log](../../../../build/m2-01/final-run.log)

## Acceptance and automated checks

Both candidate APKs assembled. The full JVM suite passed **188 of 190**, with zero skips. The same history-detail and stale-backup Settings timeouts reproduced on the unchanged baseline. All 13 app journey tests, 7 money tests, 14 fuel calculation tests, 6 Room integration tests, and 15 backup codec tests passed. [Final JUnit results](../../../../build/m2-01/candidate/app/build/test-results/testDebugUnitTest/)

Final release lint completed with **0 errors and 42 warnings**. The set of findings matches the baseline, including the skipped Lifecycle detectors. The combined Gradle command exited with status 1 for the two JVM timeouts. [Final release lint report](../../../../build/m2-01/candidate/app/build/reports/lint-results-release.txt) · [Combined Gradle log](../../../../build/m2-01/final-run.log)

Four focused API 35 instrumentation tests passed with zero skips. The checks were enlarged-vehicle-form validation and draft retention, vehicle edit with a missing catalog entry, exact wide report totals and unassigned groups, and full export/restore with an exact row comparison. The test package `org.mewlog.vehiclelog.debug.test` had SHA-256 `a585620f9f2cd4cc7ed9a6727ada715731f3c094f819f8df38c4fd918d941e21`. The runner used `adb -P 5096 -s emulator-5592 shell am instrument -w -r -e class … org.mewlog.vehiclelog.debug.test/androidx.test.runner.AndroidJUnitRunner`. Restored the 720 × 1280, 320 dpi, 100% text settings after the compact check and stopped the isolated device after testing. [Instrumentation results with selected methods](../../../../build/m2-01/device-regressions.log)

| Acceptance check | Result |
| --- | --- |
| ۳۰۰٬۰۰۰ تومان through input, persistence, detail and monthly total | Passed on API 35 and in the JVM app journey. Room returned 3,000,000 rials. |
| Persian and Arabic digits, decimal, zero, missing, malformed and overflow | Passed in money and app journey tests. A zero insurance entry stayed in the editor on API 35. The Arabic-digit edit stored 3,000,001 rials and updated the monthly report. |
| Visible and accessible currency | Passed visual Android checks for empty, focus, filled, error and edit. Compose semantics assert the label and the Persian error. Spoken TalkBack output remains pending. |
| Vehicle setup and keyboard | Passed first-launch name-only save and persisted optional nulls, actual IME Done, and the visible sticky action. |
| Expense/service, fuel, edit and cancel | Passed the priced wash, unpriced oil change, known-rate fuel, same-ID edit and reconciliation after discard. RTL and a mixed-script vehicle title were visible on Android. |
| Exact backup/restore and fuel calculations | Passed the updated policy export/restore test with exact ID, row and report total. Existing Room, codec and fuel calculation tests passed. |
| Total-only feasibility study | Passed the five synthetic receipt cases in the prototype. Staff timing and confusion, the production data contract and the O4 decision remain open. |

## Independent acceptance

A separate Android reviewer should verify the manifest, scoped patch and exact fixture from both screenshots and the persisted row. A separate product or accessibility reviewer should replay setup, fuel, expense/service and insurance at default size and at 320 dp/150% text. Include the software keyboard, both layout and focus direction, Edit and draft discard, and spoken Persian field labels and errors in TalkBack. Check amount changes against detail, Jalali reporting and an empty-ledger backup restore. Record the reviewer, source or APK identity and disposition in the progress ledger. Physical handset and signed-candidate evidence are separate. M0-01A approval, independent M2-01 acceptance, G1 and G3 remain pending under their respective rules. [Review prompt](../../prompts/review.md) · [Release gates](../../08-release-gate-tracker.md)
