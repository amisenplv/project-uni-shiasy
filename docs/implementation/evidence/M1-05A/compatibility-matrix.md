# Backup & Schema Compatibility Matrix

**Updated:** 6 December 2026 (Reconciled with `RFC-01` Option B, `RFC-02` Option C, `O5-D`, and `O5-E`).

## 1. Manual Backup Reader/Writer Matrix

Under **RFC-02 Option C**, the new Android app **always writes Backup V2** and **continues reading valid Backup V1 and V2**.

| Scenario / Payload | Legacy Android V1 Reader | Proposed Android V1/V2 Reader | Existing Deferred Server (`server/src/snapshot-codec.ts`) |
| --- | --- | --- | --- |
| **V1 detailed fuel (`fuelVolumeMl > 0`, no tariff field)** | **Accepted** within legacy limits. Preserves exact `amountRials` and `fuelVolumeMl`. | **Accepted.** Sets `fuelUnitPriceRialsPerLiter = null` (unknown). | **Accepted** only for legacy M4 field set (`D5`: current Android V1 emits `tankCapacityMl`, `stationName`, `isFullTank`, `occurredAtMinute`, `policy*` which server V1 rejects). |
| **V2 detailed fuel (`fuelVolumeMl > 0`, `fuelUnitPriceRialsPerLiter = null` or `> 0`)** | **Rejected safely** (`UnsupportedVersion` before DB writes; verified in baseline probe, must be re-verified in candidate tests). Target DB untouched. | **Accepted.** Preserves exact `amountRials`, `fuelVolumeMl`, and `fuelUnitPriceRialsPerLiter` (or `null`). | **Rejected** (`UnsupportedVersion`; deferred to `M8-02`). |
| **V2 amount-only fuel (`fuelVolumeMl = null`, `fuelUnitPriceRialsPerLiter = null` or `> 0`)** | **Rejected safely** (`UnsupportedVersion` before DB writes). Target DB untouched. | **Accepted.** Preserves `amountRials > 0`, `null` volume, and `null`/positive tariff without inventing `0`. | **Rejected** (`UnsupportedVersion` + requires `fuelVolumeMl > 0`; deferred to `M8-02`). |
| **V2 non-fuel entry with fuel fields (`fuelVolumeMl != null` or `fuelUnitPriceRialsPerLiter != null`)** | **Rejected safely** (`UnsupportedVersion`). | **Rejected safely** (`InvalidEntry` before DB writes). Target DB untouched. | **Rejected**. |
| **V2 fuel with `0` or negative `fuelVolumeMl` / `fuelUnitPriceRialsPerLiter`** | **Rejected safely** (`UnsupportedVersion`). | **Rejected safely** (`InvalidEntry` before DB writes). Unknown must be `null`, never `0`. | **Rejected**. |
| **V3+ or `< 1` `formatVersion`** | **Rejected safely** (`UnsupportedVersion`). | **Rejected safely** (`UnsupportedVersion` before DB writes). | **Rejected**. |
| **Vehicle photos (`photoUri`)** | Excluded (`null` on restore). | Excluded (`null` on restore per `O5-D`; explicit Persian disclosure). | Excluded. |
| **Populated target DB (any valid V1 or V2 file)** | **Rejected safely** (`LedgerPopulated`). | **Rejected safely** (`LedgerPopulated`, checked before picker in `M1-05B` and inside transaction per `O5-E`). | N/A (`M8-02` deferred). |

## 2. Room Schema Origin Matrix (`v1..v7 -> v8`)

| Origin Version | Upgrade Path to Approved v8 (`RFC-01` Option B) | Historical Row Preservation | Trigger & FK Parity |
| --- | --- | --- | --- |
| **Room v1–v3** | `1->2->3->4->5->6->7->8` | All vehicles, entries, readings preserved; `fuelUnitPriceRialsPerLiter = NULL`. | `3->4` installs `ReminderConstraints` triggers; `7->8` preserves them. |
| **Room v4–v6 (guarded)** | `4/5/6->7->8` | All rows and exact `Long` amounts preserved; `fuelUnitPriceRialsPerLiter = NULL`. | Existing triggers preserved across `ALTER TABLE`. |
| **Room v7 (current)** | `7->8` | Detailed fuel rows keep `fuelVolumeMl > 0` and `fuelUnitPriceRialsPerLiter = NULL` (unknown recorded rate). | Existing triggers, indices, and FKs preserved. |
| **Fresh Room v8** | Direct create | `fuelVolumeMl` nullable, `fuelUnitPriceRialsPerLiter` nullable. | Triggers installed on create (`onCreate` callback). |
| **Downgrade v8 -> v7** | **Disallowed** | No fallback destructive migration in `AppContainer`; user keeps data or uses forward-fix APK. | Protected by Room version check. |

## 3. Versioning Strategy Disposition (Historical Trail Preserved)

| Dimension | Alternative 1: Conditional V1/V2 Export (**SUPERSEDED**) | Alternative 2 (`RFC-02` Option C): Always Export V2 (**APPROVED**) |
| --- | --- | --- |
| **Decision status** | **Superseded on 6 Dec 2026** by `RFC-02` Option C. Do not implement. | **Authoritative Product Owner Decision.** |
| **Testing complexity** | Required testing both V1 and V2 export paths + snapshot version selector. | Single V2 export path; V1 import + V1->V2 migration tests. |
| **Long-term maintenance** | Medium (two encoder branches). | Low (one encoder branch). |
| **Backward reach** | Legacy V1 readers could read V1-only subsets. | Legacy V1 readers safely reject V2 (`UnsupportedVersion`); no V1 export fallback required. |
| **Deferred cloud (`M8-02`)** | Server `M8-02` would need V1/V2 + `D5` parity. | Server `M8-02` must support V2 (and V1 for legacy imports) when authorized. |
