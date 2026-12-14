# M1-05B Implementation Plan (Reconciled with O5-A–F & RFC-01/02)

**Prerequisites before starting `M1-05B`:**
1. `M1-03` independent `ENGINEERING PASS` — **Satisfied (6 December 2026)**.
2. Product Owner approvals for `O5-A`–`O5-F`, `RFC-01` Option B, `RFC-02` Option C — **Satisfied (6 December 2026)**.
3. `M1-05A` independent `ENGINEERING PASS` — **Pending** (blocks implementation start).
4. Engineering resolution of `O5-B` rescue format recommendation and `O5-A` 16 MiB joint capacity limits — **Pending**.

*Shared-code serialization:* Serialize edits to `BackupRepository.kt`, `BackupCodec.kt`, `BackupValidation.kt`, `StrictBackupJson.kt`, `BackupSettingsViewModel.kt`, `BackupSettingsScreen.kt`, and `strings.xml` across `M1-05B`, `M1-04`, `M1-07`, and `M2-01B` per [02-execution-order.md](../../02-execution-order.md) and [03-dependency-graph.md](../../03-dependency-graph.md).

---

## 1. Codec-Independent vs. V2-Coordinated Split

To avoid temporary implementations that violate the final approved backup contract:

### Slice 1 — Independent of Backup V2 (Can land in `M1-05B` UI/Preferences/ViewModel + `M1-04` coordination)
- **Dated independent filename (`O5-C`, `WP-04`):** `BackupSettingsScreen.kt` generates a deterministic, filesystem-safe dated filename with Farmoon ID + date/time + collision-resistant suffix (e.g., `farmoon-backup-<YYYYMMDD-HHmmss>-<suffix>.json`) instead of static `"vehicle-ledger-backup.json"`.
- **4-state freshness (`O5-C`, `WP-04`):** `BackupPreferences.kt` + `LedgerScreen.kt` replace boolean `isBackupStale` with `BackupFreshness` (`NeverExported`, `Fresh`, `Stale`, `ClockInconsistent`), ensuring future-dated `lastExportEpochMillis` never reports `Fresh`.
- **6-step export timestamp semantics (`O5-C`, `WP-04`):** `BackupSettingsViewModel.kt` + `BackupRepository.kt` advance `lastExportEpochMillis` only after snapshot, validation, encoding, destination open, full write, and stream close all succeed.
- **Pre-picker empty-target check & refusal UX (`O5-E`, `WP-05`):** `BackupSettingsScreen.kt` / `BackupSettingsViewModel.kt` check `dao.isEmpty()` across all user-domain tables before launching `OpenDocument()`, while preserving the transactional `isEmpty()` recheck inside `BackupRepository.restoreBytes`.
- **Disclosures & self-service guidance (`O5-C`, `O5-D`, `O5-F`, `WP-05`):** `strings.xml` + `BackupSettingsScreen.kt` add explicit Persian photo-exclusion disclosure before export and restore («تصاویر خودروها در فایل پشتیبان ذخیره نمیشوند. پس از بازیابی اطلاعات میتوانید تصاویر را دوباره انتخاب کنید.»), local-custody/plaintext guidance, and self-service error guidance for all 10 failure classes.
- **Process recreation (`M1-04` serialized with `M1-05B`, `WP-04`):** Fix `SavedStateHandle` in `BackupSettingsViewModel.kt` so process death during IO does not leave a stuck `action` without an active coroutine.

### Slice 2 — Coordinated with Backup V2 / `M2-01B` (`WP-02`, `WP-03`, `WP-06`, `WP-07`)
- **Validated capacity envelope (`O5-A`, `WP-02`):** Jointly benchmark and update `BackupCodec` (`MAX_BYTES` targeting 16 MiB, `MAX_ENTRIES`, `MAX_READINGS`, `MAX_REMINDERS`, `MAX_VEHICLES`), `StrictBackupJson` (`MAX_VALUES`, `MAX_OBJECT_FIELDS > 16`), and `BackupValidation.validateText` (UTF-8 vs UTF-16 alignment).
- **80% multi-dimensional capacity warning (`O5-A`, `WP-02`):** Surface proactive warning at ~80% across encoded bytes, row counts, and JSON value count, distinct from verified export failure.
- **Local non-destructive rescue (`O5-B`, `WP-03`):** Implement the approved `O5-B` rescue mechanism (coordinated with V2 container/manifest contract and `O5-E` empty-target restore).
- **Always-write V2 / read V1+V2 (`RFC-02`, `WP-07`):** Land together with `M2-01B` Room `v7 -> v8` (`RFC-01`) so no temporary V1-only capacity bump diverges from the V2 schema.

---

## 2. Required Verification for `M1-05B` Acceptance

- **Unit & Robolectric tests:**
  - `BackupPreferences`: `NeverExported`, `Fresh`, `Stale` (14-day boundary), `ClockInconsistent` (future-dated timestamp, backward clock correction, timezone change, older backup restore).
  - `BackupRepository`: `OutputStream.write` `IOException`, `OutputStream.close` `IOException`, `InputStream` `IOException`, exact validated envelope vs `+1` byte rejection, `captureSnapshot` failure before `open()`, `lastExportEpochMillis` unchanged on every failure path, pre-picker & transactional `isEmpty()` guard, post-commit notification reconciliation.
  - `BackupCodec` / `StrictBackupJson`: jointly validated `O5-A` limits (`MAX_BYTES`, `MAX_VALUES`, `MAX_OBJECT_FIELDS`, per-entity caps, Persian UTF-8 boundaries), 80% warning thresholds, and `O5-B` rescue round-trip.
  - `BackupSettingsViewModel` / `BackupSettingsScreen`: pre-picker populated-ledger check, collision-resistant dated filename generation, `SavedStateHandle` process-death recovery, `O5-C`/`O5-D`/`O5-F` Persian disclosures and error guidance.
- **Physical RC checks (`RC-07` & `RC-09` in `M0-03`):** Real `DocumentsUI` export/restore, full-storage write/close failure, prior separate dated file survival, off-device retrieval, second-phone restore, advertised capacity & low-RAM memory profiling.
