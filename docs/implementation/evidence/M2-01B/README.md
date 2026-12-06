# M2-01B · Total-only fuel capture and progressive entry

**6 December 2026 · Production blocked.** O4 Option B authorizes the exact amount paid with optional fuel measurements for the free offline pilot. Source analysis, compatibility design, synthetic baseline probes and the [offline progressive-entry prototype](fuel-progressive.html) are complete. Production implementation and its independent review depend on the prerequisites below. [Follow-up card](../../prompts/M2-01.md#m2-01b--total-only-fuel-capture-and-progressive-entry) · [O4](../../11-human-decisions.md)

## Prerequisite dispositions

| Prerequisite | Verified status | Accountable action |
| --- | --- | --- |
| M1-01 | **Independent FAIL.** The current candidate can reuse conflicting full-tank endpoints. The recorded example yields 8.25 L/100 km instead of the unaffected 4.0. | Android domain lead remediates under M1-01 and supplies both-API and Home re-review evidence. [Independent disposition](../../M1-01-independent-review.md) |
| M1-03 | No reviewed completion in the ledger. Room installs reminder triggers and the codec validates policy and reminder rows separately. A synthetic v1 payload with an enabled insurance expiry and an empty reminder list decoded successfully. M1-03 still needs a reviewed cross-row rule that accounts for supported deletion and historical imports. | Data lead completes the policy/reminder task and obtains independent PASS. [Card](../../prompts/M1-03.md) · [Ledger](../../09-progress-ledger.md) |
| M1-05A | No reviewed provider, limits and transaction contract. The current codec has a 4 MiB file cap and independent limits of 100 vehicles, 20,000 entries, 20,000 readings and 5,000 reminders. The reviewed support envelope and provider behavior are still pending. | Data and support leads complete the M1-05A contract review and resolve applicable recovery decisions. [Card](../../prompts/M1-05.md) · [O5](../../11-human-decisions.md) |
| Parent M2-01 | Ready for independent review. Android source matches the recorded M2-01 fingerprint. The ledger has no PASS, physical check or spoken TalkBack result. M0-01A's own independent PASS also remains pending. | Product and Android leads record parent acceptance and resolve the upstream review through its existing owner. [M2-01 evidence](../M2-01/README.md) · [M0-01A evidence](../../M0-01A-evidence.md) |

The ID **M2-01B** had no prior registration in the board plan, registry, prompts or progress records. The registry now points to the follow-up section of the existing M2-01 card. O4 resolves the product choice. A reviewed migration and backup contract remain implementation prerequisites.

## Existing contract and impact

Paths in the lifecycle map are relative to `app/src/main/java/org/unishiasy/vehiclelog/`.

| Stage | Current behavior | Follow-up impact |
| --- | --- | --- |
| Form, draft and validation | `ui/ledger/LedgerScreen.kt` shows required volume and tariff choices, a calculated payment and optional fuel fields. `EntryDraft.kt` requires volume and preset/custom tariff for new fuel, with a fallback for an existing amount-and-volume pair. `LedgerViewModel.kt` retains draft values and identity in its saved state. `data/EntryInput.kt` carries payment and a nullable liters string. | Add the authoritative paid field and optional disclosure state to the existing form/draft path. Keep category, vehicle/date, optional time, station, notes, full tank and linked mileage. Validate supplied optional values, reveal the section on errors and start detailed edits expanded. Keep current preset choices as explicit selections if retained. A blank rate stays absent until a user supplies one. |
| Money | `domain/Money.kt` normalizes Persian and Arabic digits, validates positive integer rials up to signed Long max, accepts one decimal toman digit and uses half-even rounding for products. `EntryInput.kt` accepts positive liters to three decimal places and stores integer milliliters. The existing displayed rate is a derived, whole-toman estimate. | Reuse the exact parser and scaled product. Keep paid rials authoritative and the recorded tariff separately nullable. A complete pair can suggest a payment. Persist the user-confirmed amount and the original measurements on a mismatch. |
| Repository, domain and Room | `data/LedgerRepository.kt` requires positive payment and successfully parsed volume for fuel. Create/update write `EntryEntity` through `LedgerDao`, with linked odometer edits and policy consistency managed at the repository/transaction boundary. `data/local/HistoryEntry.kt` projects amount, volume and linked mileage. `VehicleDatabase.kt` is v7. `Migrations.kt`, `ReminderConstraints.kt` and exports preserve the current tables and reminder guards. | Allow null for fuel volume, continue rejecting a supplied invalid volume or rate, and carry the rate from input through insert/update, entity and History projection. Keep create, same-ID edit, category transitions, linked mileage and delete atomic. Preserve populated IDs, timestamps and foreign keys. |
| Detail, history and reporting | `ui/ledger/EntryDetailSheet.kt` and history rows in `LedgerScreen.kt` show fuel breakdown when measurable and derive rate from recorded payment and volume. `HistoryFilterState.kt` filters by category, vehicle-scoped repository history and optional search fields. Its month subtotal currently uses a Long sum. `data/MonthlyReporting.kt` uses exact BigInteger category and vehicle/month totals, and `ui/home/HomeScreen.kt` uses them for the current month. | Keep `fuel` identity and include paid rials in every total, independent of measurement availability. Display recorded and effective rates distinctly if both exist, and omit or name unknown values. Use established exact totals on the affected History surface. The current Long overflow finding belongs to M1-02 and must be accounted for in integrated verification. |
| Consumption | `domain/FuelConsumptionCalculator.kt` groups by vehicle and date/minute. It sums recorded volumes strictly after opening through closing and returns no interval for a missing/nonpositive in-interval volume. It can recover at later full tanks. Home is the only history-derived metric. `ui/tools/TripCalculatorScreen.kt` is a separate manually entered estimate. | Keep payment and rate out of volume eligibility. Retest against the independently accepted M1-01 chronology behavior. Skip emitting an unsupported interval and resume from later trustworthy anchors without crossing the unsupported segment. |
| Backup validation and restore | `BackupCodec.kt` writes/reads v1 with a required nullable `fuelVolumeMl` key, other existing optional fields and a strict allowlist. `BackupValidation.kt` requires positive volume on fuel and rejects volume on non-fuel. No rate key exists. `BackupRepository.kt` decodes before verifying destination and inserts vehicles/entries/readings/reminders transactionally behind an empty-target guard. | Document the compatibility extension below. Revalidate imported and exported rows without coercion. Preserve same-package and supported cross-package SAF behavior, provider failure outcomes and the source file and ledger. |
| Deferred cloud | `server/src/snapshot-codec.ts` accepts only v1, uses a strict row field list and requires a positive fuel volume. Its allowed fields also differ from expanded Android manual backups. | Carry version, nullable volume, recorded rate and valid expanded payload compatibility into M8-02. Cross-version bytes, safe rejection, acknowledgment and restoration need an end-to-end check before any cloud scope. |

## Room and manual backup compatibility

**Room.** Export v1 has only vehicles. Exports v2–7 declare nullable `fuelVolumeMl` and have no independently recorded tariff field. The v7 exported DDL accepted and reopened two fuel rows with exact amounts 1,500,000 and 3,000,001 rials, with volume null and 10,000 mL respectively. The raw SQLite sum was 4,500,001 rials with clean foreign-key and integrity checks. This is evidence for the SQL shape. The current repository still rejects the null-volume purchase.

The recommended candidate for review is one additive migration, v7→v8, adding nullable `fuelUnitPriceRialsPerLiter INTEGER` to `entries` with historical rows left null. The rate holds explicitly recorded rials per liter, including positive integer rial precision. The existing volume column already covers unknown volume. Historical detailed rates remain unknown as recorded values even where an effective rate can be calculated. Keep linked readings and trigger tables intact. Update Room projections, export schemas, exercise populated v1–7 upgrade origins supported by the release matrix plus fresh v8, verify trigger parity, IDs, relation/nullness and failure atomicity. Disallow downgrade to a v7 reader, preserve the source database and document recovery with a compatible forward artifact or verified supported backup. Approval and implementation are pending.

**Manual backup.** Keep v1 semantics and add a v2 reader/writer contract for null fuel volume and explicit rate. The proposed v2 records use the existing required nullable volume field and an explicit nullable `fuelUnitPriceRialsPerLiter` field. Keep exact JSON integers, existing optional detail fields and the same envelope and transaction boundaries. Reject zero or negative volume/rate when present, a fuel field on non-fuel entries, missing exact payment for fuel and existing invalid relationships. Validate version before restore.

| Reader | Detailed positive-volume v1, historical or current supported origin | v2 with null volume and/or recorded tariff |
| --- | --- | --- |
| Existing Android v1 | Existing supported formats continue to read. | Safe unsupported-version rejection before ledger writes. |
| Proposed Android v1/v2 | Read v1 with absent recorded rate, keep all prior fields and amounts. | Preserve exact integer payment, optional measurements and all linked fields. |
| Existing deferred service | Only its strict v1 field set and positive fuel volume. | Unsupported and deferred to M8-02. |

Propose writing v1 when all fuel volumes are present and no rate is recorded, preserving existing manual transfer reach where the origin matrix supports it. Write v2 when any record requires the new semantics. Select the version from the complete snapshot and never drop fields to make an older reader accept it. Review limits including multibyte notes, the added field's encoded bytes and provider write/close behavior with M1-05A. Test bidirectional supported same-package and cross-package transfer using signed candidate artifacts where applicable. An older reader facing v2 must leave its destination unchanged and the source file reusable. This proposal has no production wiring. [Baseline probes](checks/baseline.txt)

## Unified form and amount ownership

The form opens with paid tomans and existing date/vehicle context. The optional section can reopen without changing its draft values. For detailed inputs, a calculated value appears beside the measurements. Applying a calculated value is an explicit action that fills the payment once. Later measurement edits leave payment alone. A differing valid product and entered payment show both totals before saving. If both valid measurements produce an unrepresentable total, the proposed validation asks the driver to check the pair before saving. The historical amount stays authoritative when adding, removing or correcting measurements unless the user edits that amount.

All seven required combinations use the same fuel category and positive paid amount. Volume, tariff and linked odometer can independently stay absent. A zero linked odometer is a real recorded reading. Zero volume, tariff and payment are invalid under the existing positive-value policy. Full-tank status is an explicit choice. An opening full tank with known mileage can begin a later interval even if its own volume is unknown. An unknown volume at an intermediate or closing purchase still invalidates the preceding interval because that purchase belongs to that interval.

| Combination | Room target | Consumption consequence |
| --- | --- | --- |
| Payment only | Volume, tariff and linked mileage absent | Blocks an interval that includes it. |
| Payment + volume | Volume present, tariff and linked mileage absent | Can contribute volume inside an interval. |
| Payment + tariff | Tariff present, volume and linked mileage absent | Blocks an interval that includes it. No derived volume. |
| Payment + odometer | Linked mileage present, volume and tariff absent | Blocks the preceding interval if it includes the purchase. Can open at a trustworthy full tank. |
| Payment + volume + odometer | Known volume and linked mileage, tariff absent | Can contribute or serve as a full endpoint when all chronology requirements hold. |
| Payment + volume + tariff | Known volume and recorded tariff, mileage absent | Can contribute volume inside an interval. |
| Complete detailed | Known amount, volume and tariff with linked mileage and supplied metadata | Eligibility depends on actual full status and chronology across the interval. |

## Synthetic numerical results

The latest compiled M2-01 debug classes returned the following through **both** calculator APIs. The null-volume cases injected history rows directly because the current Android save path rejects them. Fixture E replaced the synthetic row in memory. An independent review still needs the integrated edit and Home refresh on the new candidate.

| Fixture | Expected | Existing calculator output |
| --- | --- | --- |
| A · 10 L partial and 10 L closing over 200 km | 10.0 L/100 km | 10.0 |
| B · 150,000 toman, unknown-volume partial | Unavailable | Unavailable |
| C · Unknown-volume closing full tank | Unavailable | Unavailable |
| D · Unknown-volume opening, two known 10 L purchases over 200 km | 10.0 L/100 km | 10.0 |
| E · Complete the historical partial to 10 L | Unavailable → 10.0 L/100 km | Unavailable → 10.0 |
| F · Unsupported interval and a clean 8 L over 200 km | Only 4.0 L/100 km | 4.0 |
| G · Add an unknown-volume purchase on another vehicle to A | A remains 10.0 L/100 km | 10.0 |

The compiled money parser returned exactly **1,500,000 rials** for Persian 150,000 tomans and **3,000,001 rials** for Arabic input 300,000.1. Zero, negative, excess precision and overflow were rejected. The compiled Android draft rejected payment-only with Volume and UnitPrice errors. The compiled v1 codec decoded and encoded a supported older detailed record at 3,000,001 rials and 10,000 mL. It rejected null and zero fuel volumes, rejected the new tariff key under v1 and rejected v2 as unsupported. [Observed output](checks/baseline.txt) · [JVM probe](checks/Baseline.java) · [Raw SQLite probe](checks/sqlite-probe.py)

## Product comparison and screenshots

Counts start with the fuel form open and existing vehicle/date selected. Count focus, one action to enter the full input, preset selection, disclosure toggle and Save. Reading, individual key presses and scrolling are excluded. The progressive prototype route counts the actions needed to save all supplied data. The browser also tested collapse before Save as a separate preservation check. For all five, saving the payment alone takes three actions.

| Receipt | Expected and observed exact payment | Prior native form and M2-01 Form A | M2-01 Form B | Progressive prototype |
| --- | ---: | --- | --- | --- |
| 1 · Total + 20 L + 1,500 toman/L | 300,000 rials | Four actions with matching preset and two required receipt values | Three, with volume and rate absent | Eight including both optional inputs. Recorded volume can contribute to an otherwise valid interval. |
| 2 · Total + 17 L, rate absent | 850,000 rials | Cannot save supplied fields without a rate. Validation rejects missing rate. | Three, with volume absent | Six including volume. Rate remains absent. Volume can contribute. |
| 3 · Total only | 480,000 rials | Volume and rate required | Three | Three. Included interval is unsupported. |
| 4 · Total + 1,250 km | 450,000 rials | Volume and rate required even with mileage | Five | Six including mileage. No volume inferred. |
| 5 · Total only, odometer absent | 540,000 rials | Volume and rate required | Three | Three. Mileage and volume remain absent. |

The browser also verified typed Persian and Arabic numbers, 300,000.1 exact paid tomans, half-even calculation of 0.2 tomans from 0.001 L × 150 tomans/L, maximum positive value, edit and cancel, zero odometer, validation of zero/malformed/negative/overflow values, hidden error reveal, and mismatch confirmation. The reconciliation example shows an implied **300,000 tomans** and preserves the confirmed **300,000.1 tomans** plus both measurements. Prototype values live in memory, with one synthetic vehicle and a fixed date. The web prototype has no native soft keyboard, Android lifecycle, persistence, transfer, report or consumption integration. No staff participants were measured. Use the existing counterbalanced parked-task study protocol for authorized staff work. [Original five receipts and staff protocol](../M2-01/prototype-evaluation.md) · [Browser check](checks/browser.cjs)

| Evidence | Screenshot |
| --- | --- |
| Current native detailed-only form, Android 15 | [Prior Android form](../M2-01/screenshots/after-05-fuel.png) · [Required fields validation](../M2-01/screenshots/after-06-fuel-validation.png) |
| Original A/B browser prototype | [Detailed](../M2-01/screenshots/prototype-01-volume-and-rate.png) · [Payment only](../M2-01/screenshots/prototype-02-total-only.png) |
| M2-01B browser prototype | [Payment first](screenshots/prototype-01-payment.png) · [Optional details](screenshots/prototype-02-details.png) · [Amount-only record](screenshots/prototype-03-payment-only-record.png) · [Discrepancy confirmation](screenshots/prototype-04-reconciliation.png) · [320 px at 150%](screenshots/prototype-05-compact-large-type.png) |

## Verification and handoff

- **Source baseline.** HEAD `e66b817a460354c6a7d469bc5928a203487bc0c3`. The final M2-01 source SHA-256 manifest `0877c79caca190e4cd06d76ac9ef6a54eadc85ac6c4631eb195a704d7e426142` verified against the working Android source with `sha256sum --quiet -c build/m2-01/candidate-source.sha256`. Debug app SHA-256 `ddd45d94f068eb2379b34e7f49888774c73add8d91192c252ac60521a61545d0` and test APK SHA-256 `a585620f9f2cd4cc7ed9a6727ada715731f3c094f819f8df38c4fd918d941e21` matched M2-01's artifacts. Package `org.mewlog.vehiclelog.debug`, version 0.4.0 code 6. [Prior build logs, commands and test identities](../M2-01/README.md#acceptance-and-automated-checks)
- **Executed for preparation.** JDK 25 baseline probes against the existing M2-01 debug classes using [the runner](checks/run-baseline.sh). Python 3 raw SQLite exported-DDL probe. Local Chrome 158.0.8127.107 with Playwright at 360 px and a 320 px large-type pass. Prototype SHA-256 `aea0143dbb676bf8117c2a6601ea5f771bb1ba28d2ff27d951cb2bbbe47eb474`. Chrome required host execution after a sandbox crash-handler failure. A subsequent test caught a dialog close timing issue. The final check passed after handling confirmation in the submit event. [JVM and SQLite output](checks/baseline.txt) · [Browser output](checks/browser.txt)
- **Prior Android evidence.** Both M2-01 debug APKs assembled, focused API 35 instruments 4/4, broader JVM 188/190 and release lint 0 errors with 42 warnings. The two JVM navigation timeouts were reproduced on the M2-01 baseline. The existing evidence applies to the fingerprint above. [Full report](../M2-01/README.md)
- **Candidate checks outstanding.** No M2-01B Android candidate exists. Run focused financial, parsing, capture, Home/History/Reports/detail, both consumption APIs, Room and restore checks, applicable migrated origins and interrupted restore, then both debug APKs, broader JVM, device and release lint checks. Verify physical IME, RTL, font scaling and spoken Persian units, same-ID record edits and restart, supported transfer paths and candidate-matched artifacts. Continue tracking M1-01 chronology and M1-02 overflow coverage. Use the current candidate fingerprint and keep baseline navigation failures separate.
- **Independent review and gates.** The separate critical reviewer verifies exact amounts and nulls, compatibility, linked fields, rejecting invalid and older-incompatible files before writes, interval eligibility on both APIs and Home, editing, accessibility and regression evidence. G1 remains open. The proposed storage/recovery changes require G2 requalification against the supported origins and physical candidate. G3 remains on hold pending technical, physical, performance and operational evidence. [Gate tracker](../../08-release-gate-tracker.md) · [Review protocol](../../06-independent-review-protocol.md)

## Files changed

- Execution records and scope in [PLANS](../../../../PLANS.md), [start guide](../../00-start-here.md), [pilot scope](../../01-approved-pilot-scope.md), [execution order](../../02-execution-order.md), [dependency graph](../../03-dependency-graph.md), [registry](../../04-task-registry.md), [gate tracker](../../08-release-gate-tracker.md), [progress ledger](../../09-progress-ledger.md), [human decisions](../../11-human-decisions.md) and [M2-01 prompt](../../prompts/M2-01.md).
- This assessment, `fuel-progressive.html`, five prototype PNGs and reproducible checks `Baseline.java`, `run-baseline.sh`, `sqlite-probe.py`, `browser.cjs`, `baseline.txt` and `browser.txt` under this evidence directory. The prior M2-01 screenshots and audit evidence are referenced in place.
