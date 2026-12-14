# M1-05A — Backup Capacity, Provider Safety, and Recovery Contract Review

**Date:** 6 December 2026  
**Scope:** Contract analysis, capacity measurement, provider failure semantics, O5 owner decision reconciliation, M2-01B storage/backup compatibility RFC, and independent review handoff. No production code, Room schema, or Backup v1 format was modified.  
**Source HEAD:** `e66b817a460354c6a7d469bc5928a203487bc0c3` (plus working-tree M1-01/M1-03/M2-01 changes).

## 1. Prerequisite & Gate Disposition

- **M1-03 status:** **`ENGINEERING PASS` · `RELEASE QUALIFICATION PENDING`** (independent review PASS on 6 December 2026 in [09-progress-ledger.md](../../09-progress-ledger.md#m1-03--independent-review--6-december-2026)). Prerequisite for `M1-05A` is **satisfied**.
- **O5 & RFC owner decisions:** **APPROVED (6 December 2026)** — all eight decisions (`O5-A` through `O5-F`, `RFC-01`, `RFC-02`) are recorded in [O5-owner-decisions.md](O5-owner-decisions.md) and [11-human-decisions.md](../../11-human-decisions.md).
- **M1-05A disposition:** **`READY FOR INDEPENDENT REVIEW`.** Owner approval resolves the product-decision dependency, **not** the independent engineering review requirement.
- **Release gates:** `G1` and `G2` remain **Open**; `G3` remains on **Hold**; `G-C` remains **Deferred**. Physical-device SAF, second-phone restore, and signed-upgrade checks remain tracked in [13-release-candidate-qualification.md](../../13-release-candidate-qualification.md) (`RC-02`, `RC-03`, `RC-07`, `RC-09`).

## 2. Observed Current Behavior vs. Approved Target Requirements

### A. Observed Current Implementation (Verified in Source)
1. **Recording vs. Export Capacity Mismatch:** Room has no row-count or byte-size cap during daily entry, whereas [`BackupCodec`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupCodec.kt#L19-L26) enforces `MAX_BYTES = 4 MiB` (4,194,304 bytes), `MAX_VEHICLES = 100`, `MAX_ENTRIES = 20,000`, `MAX_READINGS = 20,000`, `MAX_REMINDERS = 5,000`, and [`StrictBackupJson`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/StrictBackupJson.kt#L95-L97) enforces `MAX_DEPTH = 3`, `MAX_VALUES = 350,000`, `MAX_OBJECT_FIELDS = 16`.
2. **SAF Overwrite & Truncation Risk:** [`BackupSettingsViewModel.kt`](../../../../app/src/main/java/org/unishiasy/vehiclelog/ui/settings/BackupSettingsViewModel.kt#L63) opens the SAF URI with `resolver.openOutputStream(uri, "wt")` (truncating write mode), and [`BackupSettingsScreen.kt`](../../../../app/src/main/java/org/unishiasy/vehiclelog/ui/settings/BackupSettingsScreen.kt#L95) launches `CreateDocument("application/json")` with static `"vehicle-ledger-backup.json"` (line 298).
3. **Future-Dated Clock Freshness Bug:** [`BackupPreferences.isBackupStale`](../../../../app/src/main/java/org/unishiasy/vehiclelog/ui/settings/BackupPreferences.kt#L20-L27) computes `nowMillis - last >= thresholdMillis`; if `last > nowMillis`, `nowMillis - last < 0` silently returns `false` ("fresh").
4. **Photo Exclusion:** `BackupCodec` already excludes `VehicleEntity.photoUri` from serialization and restores it as `null`, but explicit Persian disclosure before export and restore (`O5-D`) is not yet wired in UI.
5. **Populated-Target Restore:** [`BackupRepository.restore`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupRepository.kt#L66) checks `dao.isEmpty()` after picker selection and rechecks inside `database.withTransaction` (line 90), but does not preflight emptiness before launching the file picker (`O5-E`). Note also that `restoreBytes` invokes `ReminderNotifications.restoreAndReset(reconcileSchedule) { database.withTransaction { ... } }` (line 87) — post-commit side-effect boundary must be verified so external notification/schedule changes never run before DB commit.
6. **M2-01B Schema & Backup Baseline:** Room v7 already allows nullable `fuelVolumeMl`, but [`LedgerRepository.kt`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/LedgerRepository.kt) and [`BackupValidation.kt`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupValidation.kt#L44) reject null `fuelVolumeMl` on fuel entries, and `BackupCodec` v1 has no `fuelUnitPriceRialsPerLiter` field.

### B. Previously Measured Engineering Evidence (4 MiB Baseline)
- Empty snapshot: **139 B**; `100` vehicles: **20,230 B**; `5,000` reminders: **974,231 B**; `20,000` readings: **3,140,338 B**.
- Minimal `wash` entries hit 4 MiB at **~12,083 entries** (`12,000` = `4,165,232 B`, `15,000` = `SizeLimit`).
- Mixed Persian fuel + linked-reading pairs hit 4 MiB between **7,000 pairs** (`4,066,438 B`, `94.6 ms` encode / `142.3 ms` decode) and **7,500 pairs** (`SizeLimit`).
- `StrictBackupJson.MAX_VALUES` (`350,000`) independently caps combined `20,000` entries + `20,000` readings (~440,000 JSON values).
- Typical 5-year 1-vehicle driver: **187,428 B** (`0.179 MiB`); heavy 10-year 2-vehicle commercial driver: **2,657,212 B** (`2.534 MiB`).

### C. Newly Approved Requirements & Unimplemented Changes
- **O5-A (16 MiB Initial Engineering Target):** 4 MiB is **not** accepted as final pilot capacity. 16 MiB is the initial engineering target (not yet implemented or verified), requiring coherent joint limits across bytes, `MAX_VALUES`, `MAX_OBJECT_FIELDS`, row counts, heap (~3–4x = ~48–64 MiB), and low-RAM Android profiling, plus an ~80% multi-dimensional capacity warning.
- **O5-B (Progressive Recovery):** Requires a practical local, non-destructive, account-free rescue mechanism (e.g., bounded compression, per-vehicle partitioning, or multipart manifest) evaluated and recommended before implementation.
- **O5-C (Independent Dated Backups):** Deterministic filename with Farmoon ID + date/time + collision-resistant suffix, 6-step export success semantics, 4-state `BackupFreshness` (`NeverExported`, `Fresh`, `Stale`, `ClockInconsistent`), and Persian custody/privacy guidance.
- **O5-D / O5-E / O5-F:** Explicit Persian photo-exclusion disclosure, pre-picker + transactional empty-target restore, and self-service-only recovery guidance.
- **RFC-01 / RFC-02:** Additive Room `v7 -> v8` (`fuelUnitPriceRialsPerLiter INTEGER`) and **Always Write Backup V2; Continue Reading Backup V1** (superseding prior conditional V1/V2 writer recommendation).

### D. Remaining Engineering Blockers (Must Resolve Before Implementation Freeze)
1. **`StrictBackupJson.MAX_OBJECT_FIELDS = 16` Boundary:** An insurance entry already has **15** JSON fields in V1 (`BackupCodec.kt:67-77`). Adding `fuelUnitPriceRialsPerLiter` in V2 reaches **16** fields — zero headroom against `MAX_OBJECT_FIELDS = 16`. Must be raised or explicitly accounted for in V2 + `O5-A` limit alignment.
2. **16 MiB Joint Limit Alignment (`O5-A`):** At 16 MiB, ~28,000+ fuel+reading pairs require ~616,000+ JSON values (exceeding `MAX_VALUES = 350,000`) and >20,000 entries/readings (exceeding `MAX_ENTRIES`/`MAX_READINGS = 20,000`). Requires measured 16 MiB probing and low-RAM Android memory verification.
3. **`O5-B` Rescue Format Recommendation:** Must complete engineering trade-off evaluation (especially oversized single-vehicle datasets and `O5-E` compatibility for multipart) before implementing a new rescue format.
4. **Independent Review of `M1-05A`:** Required before unblocking `M1-04`, `M1-05B`, and `M2-01B` production implementation.

### E. Deferred Release Qualification Requirements
- Physical-device SAF / `DocumentsUI`, full-storage write/close failure, prior separate dated backup survival, off-device retrieval, second-device restore, advertised capacity verification, and low-RAM memory profiling remain deferred to consolidated Release Qualification (`M0-03` / `RC-07` / `RC-09`).

## 3. Deliverable Index

| Document | Contents |
| --- | --- |
| [O5-owner-decisions.md](O5-owner-decisions.md) | Authoritative Product Owner decision register (`O5-A`–`O5-F`, `RFC-01`, `RFC-02`) and superseded proposals |
| [backup-contract.md](backup-contract.md) | Observed 16-step lifecycle trace, approved target contract, 6-step export semantics, 4-state freshness |
| [capacity-results.md](capacity-results.md) | Measured 4 MiB baseline results + 16 MiB initial engineering target requirements & pipeline gaps |
| [provider-failure-analysis.md](provider-failure-analysis.md) | SAF `CreateDocument` / `"wt"` semantics, dated collision-resistant naming, failure modes, custody caveats |
| [recovery-and-rescue-plan.md](recovery-and-rescue-plan.md) | 15-scenario recovery matrix, `O5-B` candidate rescue evaluation, `O5-E`/`O5-F` self-service alignment |
| [M2-01B-storage-backup-rfc.md](M2-01B-storage-backup-rfc.md) | Owner-approved Room v8 (`RFC-01` Option B) & V2-only writer (`RFC-02` Option C) RFC; conditional V1/V2 marked superseded |
| [compatibility-matrix.md](compatibility-matrix.md) | Cross-version reader/writer (`V1`/`V2`) and Room `v1..v7 -> v8` origin compatibility matrix |
| [M1-05B-implementation-plan.md](M1-05B-implementation-plan.md) | Work-package implementation plan for `M1-05B` (and `M1-04`/`M1-07`/`M2-01B` serialization) |
| [verification-evidence.md](verification-evidence.md) | Executed commands, `CapacityProbe.java` harness, raw 4 MiB measurements, environmental limitations |
