# M2-01B Storage & Backup Compatibility RFC

**Status:** **Owner-Approved Direction (`RFC-01` Option B & `RFC-02` Option C, 6 December 2026) — Pending Independent Engineering Review & Implementation.** No production Room v8 or Backup v2 code has been implemented.

---

## 1. Verified Baseline Findings (Observed in Current Source)

1. **Room v7 ([`EntryEntity.kt`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/local/EntryEntity.kt#L28-L37)):** `fuelVolumeMl: Long?` is already nullable in Room v2–v7. No dedicated column exists for an explicitly recorded fuel unit price.
2. **Save Validation ([`LedgerRepository.kt`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/LedgerRepository.kt)):** Currently rejects fuel entries when `fuelVolumeMl` is `null` or `<= 0`.
3. **Backup v1 ([`BackupValidation.kt`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupValidation.kt#L44-L45), [`BackupCodec.kt`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupCodec.kt#L108-L123)):** Requires `fuelVolumeMl > 0` for `category == "fuel"`, has no `fuelUnitPriceRialsPerLiter` key, and rejects any unknown JSON key with `BackupError.UnknownField`.
4. **Parser Field Limit ([`StrictBackupJson.kt`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/StrictBackupJson.kt#L97)):** `MAX_OBJECT_FIELDS = 16`. In V1, an `insurance` entry emits **15** JSON fields (`BackupCodec.kt:67-77`). Adding `fuelUnitPriceRialsPerLiter` in V2 reaches **16** fields (zero headroom).

---

## 2. RFC-01 — Room Storage Contract (Option B Approved)

**Selected Option:** **Option B — Additive Room Migration v7 to v8.**

- **Additive migration `MIGRATION_7_8`:**
  ```sql
  ALTER TABLE entries
  ADD COLUMN fuelUnitPriceRialsPerLiter INTEGER;
  ```
- **Data semantics:**
  - Preserve `amountRials: Long?` in integer legacy rials (authoritative for expense reporting).
  - Preserve `fuelVolumeMl: Long?` (`null` = unknown volume; `> 0` when present).
  - Store explicitly entered `fuelUnitPriceRialsPerLiter: Long?` independently (`null` = unknown/unrecorded tariff; `> 0` when present).
  - **Repository & input invariant (`LedgerRepository` / `EntryInput`):** Enforce parity with Backup V2 on all live creates/updates: for `category == "fuel"`, `fuelUnitPriceRialsPerLiter` must be `null` or `> 0` (reject `0` or negative); for `category != "fuel"`, `fuelUnitPriceRialsPerLiter` must be `null` (reject non-null tariff on non-fuel entries).
  - Support all five semantic cases: (1) paid amount only, (2) paid amount + fuel volume, (3) paid amount + explicit unit price, (4) paid amount + both volume and unit price, (5) historical records without explicit unit price.
- **Historical data:** All existing rows receive `NULL` for `fuelUnitPriceRialsPerLiter`. Never backfill from `amountRials / fuelVolumeMl` and never manufacture fuel volumes or unit prices.
- **Financial & overflow correctness:**
  - Preserve `null` vs `0` distinction; never silently replace `amountRials` with a calculated product.
  - Use exact integer / `BigDecimal` arithmetic (`Money.kt` uses `Long` rials and half-even rounding) and guard against overflow in multiplication, division, and unit conversion.
  - **Precision verification:** Fuel tariffs in Iran are denominated in whole tomans/rials per liter (e.g., 1,500 tomans/L = 15,000 rials/L). Integer `fuelUnitPriceRialsPerLiter` (`Long?`) is exact for whole-rial and whole-toman tariffs. If fractional rials per liter were ever required by the UI contract, escalate before freezing v8.
- **Migration & constraint requirements:**
  - Non-destructive; preserve PKs, FKs (`vehicles` `RESTRICT`, `odometer_readings.entryId` `CASCADE`), indexes, `ReminderConstraints` triggers, chronology constraints, and unrelated entry types.
  - Verify every supported migration origin (`v1..v7 -> v8`) plus fresh `v8` using populated historical fixtures, export `8.json`, and validate against Room's expected schema.
  - **Fuel consumption verification:** Ensure `FuelConsumptionCalculator` never treats `fuelVolumeMl == null` as `0`, never manufactures consumption data, and withholds unsupported/incomplete intervals while recovering at later clean full-tank anchors.

*(Historical note: Option A — reusing v7 without a unit-price column — was rejected because it discards explicitly entered tariffs when volume is absent or when paid amount differs from `volume * unitPrice`.)*

---

## 3. RFC-02 — Backup Versioning Strategy (Option C Approved)

**Selected Option:** **Option C — Always write Backup V2; continue reading Backup V1.**

> [!IMPORTANT]
> **Authoritative Override:** RFC-02 Option C **supersedes** the prior `M1-05A` / `M2-01B` staff recommendation (Alternative 1 — Conditional V1/V2 Export). Do **not** implement conditional version selection for standard backup export.

### Approved Compatibility Contract
- **Writer:** Once the V2 backup writer is introduced, **every** newly generated standard backup uses `formatVersion = 2`. No V1 export fallback is required.
- **Reader:** The new reader accepts valid Backup V1 (`formatVersion == 1`) and valid Backup V2 (`formatVersion == 2`) and safely rejects unsupported/unknown versions (`formatVersion !in 1L..2L`) before any DB mutation.
- **Legacy V1 readers:** Not expected to read V2 files; must safely reject V2 (`UnsupportedVersion`).
- **Downgrade:** No application or database downgrade path is approved. Room schema version and backup format version remain independent concepts.

### Backup V1 Import Compatibility
- Retain V1 contract (`currencyUnit == "legacy_irr"`, required/optional fields, `fuelVolumeMl > 0` for V1 fuel, cross-row policy/reminder validation, mileage order).
- Map V1 records into the current domain model with `fuelUnitPriceRialsPerLiter = null` (unknown explicit unit price). Never invent missing data or reinterpret V1 currency.

### Backup V2 Schema & Validation Contract
- **Envelope:** `formatVersion = 2`, canonical UTC ISO `exportedAt`, `currencyUnit = "legacy_irr"`, `vehicles`, `entries`, `readings`, `reminders`.
- **Vehicle:** Same as V1 (`photoUri` **excluded** per `O5-D`; restored as `null`).
- **Entry (V2):** Retains all V1 fields plus `fuelUnitPriceRialsPerLiter` as a **required** JSON key on every V2 entry object (matching `fuelVolumeMl` in V1: serialized as an integer `Long` when present and `null` when absent, including on non-fuel categories and V1-migrated historical fuel rows). Missing `fuelUnitPriceRialsPerLiter` key in a V2 entry rejects with `BackupError.MissingField`.
  - `category == "fuel"`: `amountRials > 0`; `fuelVolumeMl` is `null` or `> 0`; `fuelUnitPriceRialsPerLiter` is `null` or `> 0` (reject `0` or negative).
  - `category != "fuel"`: `fuelVolumeMl == null` AND `fuelUnitPriceRialsPerLiter == null` (reject non-null fuel fields with `InvalidEntry`).
- **Strict validation & limits:**
  - Reject unknown fields (`UnknownField`), duplicate keys (`DuplicateField`), duplicate IDs (`DuplicateId`), broken FKs / policy-reminder links (`BrokenReference`), invalid mileage order (`MileageOrder`), and unsupported versions (`UnsupportedVersion`) before any DB write.
  - **Parser & capacity alignment (`O5-A`):** Raise `StrictBackupJson.MAX_OBJECT_FIELDS` from `16` to **`24`** (providing 8-field headroom above 16-field V2 insurance entries), and align `MAX_BYTES` (`16 MiB` target = `16,777,216`), `MAX_VALUES` (`1,000,000`), and per-collection caps (`MAX_VEHICLES = 100`, `MAX_ENTRIES = 50,000`, `MAX_READINGS = 50,000`, `MAX_REMINDERS = 10,000`) per [capacity-results.md](capacity-results.md).
- **Cloud scope:** `M8-02` remains deferred (`O9` / `G-C`). Do not activate cloud sync as part of this RFC.

### Required Compatibility Matrix & Tests
- Verify full compatibility matrix (see [compatibility-matrix.md](compatibility-matrix.md)).
- Required tests: V1 historical fixture decode, V1 restore into v8 schema, V1 restore -> V2 export, V2 encode/decode round-trip, V2 restore -> V2 export, total-only fuel, fuel with explicit unit price, mixed historical + new fuel, `null` vs `0` preservation, exact financial values, Persian Unicode round-trip, invalid/unsupported version rejection, malformed JSON rejection, resource limit enforcement, cross-row integrity, atomic restore failure rollback, populated-target rejection (`O5-E`), and photo exclusion (`O5-D`).

---

## 4. Historical Comparison (Preserved for Audit Trail)

| Strategy | Status | Notes |
| --- | --- | --- |
| **Alternative 1 — Conditional V1/V2 Export** | **SUPERSEDED by RFC-02 Option C** | Previously recommended in `M1-05A` draft; invalidated by owner decision to always emit V2. |
| **Alternative 2 (RFC-02 Option C) — Always Emit V2, Read V1/V2** | **APPROVED (6 Dec 2026)** | Single writer path; V1 import preserved. |
| **Alternative 3 — Additive Field in V1** | **Rejected** | Breaks V1 strict allowlist (`UnknownField`) and V1 `fuelVolumeMl > 0` invariant. |

---

## 5. Approval & Blocker Checklist for `M2-01B`

1. `M1-03` independent `ENGINEERING PASS` — **Satisfied (6 Dec 2026)**.
2. Owner approvals for `O5-A`–`O5-F`, `RFC-01` Option B, `RFC-02` Option C — **Satisfied (6 Dec 2026)**.
3. `M1-05A` independent `ENGINEERING PASS` — **Pending**.
4. Engineering resolution of `StrictBackupJson.MAX_OBJECT_FIELDS` (`16` -> e.g. `24`/`32`) and `O5-A` 16 MiB joint limit measurements — **Pending**.
5. Serialized coordination with `M1-05B` on shared `BackupCodec.kt`, `BackupValidation.kt`, `StrictBackupJson.kt`, and `BackupRepository.kt` — **Pending**.
