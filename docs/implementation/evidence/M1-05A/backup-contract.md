# Backup & Recovery Contract (Current vs. Proposed)

## 1. Current 16-Step Lifecycle Trace

| Step | Current Implementation | Verified Behavior & Failure Boundary |
| --- | --- | --- |
| 1. DB snapshot generation | [`BackupRepository.captureSnapshot`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupRepository.kt#L44-L55) runs `database.withTransaction` and queries `dao.*(MAX_* + 1)` via [`BackupDao`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/local/BackupDao.kt#L7-L27). | Single-transaction consistent read. Queries `MAX + 1` to detect overflow without loading unbounded tables into RAM. Excludes `VehicleEntity.photoUri` from serialization. |
| 2. Snapshot validation | [`BackupCodec.encode`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupCodec.kt#L52-L53) calls [`validateSnapshot`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupValidation.kt#L15-L89) **before** opening any SAF stream. | Checks collection caps, UUID format/uniqueness, FK references, fuel positive volume/amount, policy/reminder cross-row ownership (`M1-03`), mileage chronology, and UTF-16 string length/surrogates. Failure returns `InvalidData` or `TooLarge` with no file touched. |
| 3. JSON serialization | [`BackupCodec.encode`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupCodec.kt#L54-L94) builds deterministic sorted JSON in a `StringBuilder`, checks `length <= MAX_BYTES` per row, then `toByteArray(UTF_8)` <= `MAX_BYTES`. | Holds full `StringBuilder` + `String` + `ByteArray` in heap (~3x payload, ~12 MiB peak for 4 MiB export). |
| 4. Destination selection | [`BackupSettingsScreen.kt`](../../../../app/src/main/java/org/unishiasy/vehiclelog/ui/settings/BackupSettingsScreen.kt#L95-L97) launches `ActivityResultContracts.CreateDocument("application/json")` with static `"vehicle-ledger-backup.json"`. | Static name encourages users to overwrite a prior local file in Downloads. `BackupSettingsViewModel` persists `action` in `SavedStateHandle`, not IO phase. |
| 5. File creation / overwrite | SAF `DocumentsUI` creates or selects a `content://` URI. | Provider-dependent: `CreateDocument` may auto-rename (`(1)`) or overwrite if user picks an existing file. |
| 6. Stream opening | [`BackupSettingsViewModel.selected`](../../../../app/src/main/java/org/unishiasy/vehiclelog/ui/settings/BackupSettingsViewModel.kt#L63) calls `resolver.openOutputStream(uri, "wt")`. | Null stream -> `FileUnavailable`. `"wt"` truncates existing destination immediately on open. |
| 7. Writing | [`BackupRepository.export`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupRepository.kt#L39) calls `stream.use { it.write(bytes) }`. | Single `write(bytes)` call; `IOException`/`SecurityException`/`IllegalArgumentException` -> `FileUnavailable`. Partial write leaves truncated destination. |
| 8. Stream closing | Kotlin `stream.use { ... }` calls `close()` (no explicit `flush()` or `FileDescriptor.sync()`). | `close()` `IOException` is caught and mapped to `FileUnavailable`. Does **not** prove off-device cloud sync or physical media durability. |
| 9. Timestamp persistence | [`BackupSettingsViewModel.kt`](../../../../app/src/main/java/org/unishiasy/vehiclelog/ui/settings/BackupSettingsViewModel.kt#L66-L68) calls `onExportRecorded()` only if `outcome == BackupOutcome.Exported`. | Writes `System.currentTimeMillis()` to `vehicle_log_backup_meta` SharedPreferences. Never advances on `Canceled`, `TooLarge`, `InvalidData`, `FileUnavailable`, or `StorageFailure`. |
| 10. Off-device retrieval | Manual user action outside the app (share/copy/cloud drive). | App has no `INTERNET` permission and cannot verify off-device custody. |
| 11. Backup parsing | [`BackupInputKt.readBackupBytes`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupInput.kt#L7-L22) reads at most `MAX_BYTES + 1` bytes; [`BackupCodec.decode`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupCodec.kt#L28-L50) decodes strict UTF-8, runs [`StrictBackupJson`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/StrictBackupJson.kt#L7-L100), then `Json.parseToJsonElement`. | Rejects `> 4 MiB` before parsing (`TooLarge`), invalid UTF-8, duplicate keys, depth `> 3`, `> 350,000` JSON values, leading-zero numbers, or trailing garbage. |
| 12. Backup validation | `BackupCodec.decode` validates envelope (`formatVersion == 1`, `currencyUnit == "legacy_irr"`, canonical `Instant`), allowlisted fields, and calls `validateSnapshot`. | Rejects unknown fields, missing required fields, bad UUIDs, broken FKs, invalid dates/amounts/policies, or reversed mileage before any DB write. |
| 13. Restore eligibility | [`BackupRepository.restore`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupRepository.kt#L66) checks `dao.isEmpty()` **after** picker selection, and rechecks inside the DB transaction (line 90). | Safe against concurrent writes, but UX invites the user to pick a file before telling them the ledger must be empty (`B19`). |
| 14. Transactional restore | [`BackupRepository.restoreBytes`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupRepository.kt#L87-L97) runs `database.withTransaction` inserting `vehicles` -> `entries` -> `readings` -> `reminders`. | Atomic Room transaction: any `SQLiteException` rolls back all 4 tables; empty ledger remains empty. |
| 15. Notification reconciliation | [`ReminderNotifications.restoreAndReset`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupRepository.kt#L87) clears delivery markers and invokes `reconcileSchedule()`. | If cleanup fails after DB commit, returns `RestoredWithNotificationWarning` (data is committed and preserved). |
| 16. Post-restore verification | No automatic post-commit read-back check; UI displays `BackupOutcome` message. | Relies on Room transaction commit integrity; `VehicleEntity.photoUri` is `null` on all restored vehicles. |

---

## 2. Freshness & Clock Correctness Contract (Phase 4)

### Current Defect
[`BackupPreferences.isBackupStale`](../../../../app/src/main/java/org/unishiasy/vehiclelog/ui/settings/BackupPreferences.kt#L20-L27):
```kotlin
return nowMillis - last >= thresholdMillis
```
If `last > nowMillis` (e.g., clock was set ahead during export and later corrected backward, or NTP corrected a skewed clock), `nowMillis - last` is negative, so `isBackupStale` returns `false`. A future-dated export is falsely treated as fresh.

### Proposed Freshness Contract (for `M1-05B`)
Define an explicit 4-state freshness model:
1. **`NeverExported`** (`lastExportEpochMillis == null`): Show prompt/banner to take first backup.
2. **`Fresh`** (`0 <= nowMillis - last < thresholdMillis`): Within 14-day window; no stale banner.
3. **`Stale`** (`nowMillis - last >= thresholdMillis`): Beyond 14-day window; show stale backup banner.
4. **`ClockInconsistent`** (`last > nowMillis`, or `last` is implausibly ahead of `nowMillis` by > 60 seconds tolerance):
   - **Must not** report `Fresh`.
   - Treat as **due / unknown freshness** in UI (`آخرین پشتیبان‌گیری نامشخص است — یک نسخهٔ جدید ذخیره کنید`) and allow the stale/reminder banner to surface.
   - **Never** mutate or delete the source ledger or the previously exported file.
   - **Timezone changes:** `lastExportEpochMillis` is UTC epoch milliseconds; display formats it in `Asia/Tehran` Jalali civil date. Timezone changes do not affect elapsed-time comparison (`nowMillis - last`).
   - **Restoring an older backup:** Restore does **not** import `exportedAt` into `lastExportEpochMillis` (which tracks local export actions). On a fresh/empty install after restore, `lastExportEpochMillis` remains `null` (`NeverExported`), prompting the user to take a new backup on the new device once ready.

---

## 3. Approved Target Contract (`O5-A`–`O5-F` & `RFC-02`, Pending Implementation)

| Policy | Approved Target Requirement (Unimplemented) |
| --- | --- |
| **O5-A Capacity & Warning** | Investigate/validate 16 MiB initial engineering target with coherent joint limits (`MAX_BYTES`, `MAX_VALUES`, `MAX_OBJECT_FIELDS`, row caps, heap). Surface ~80% multi-dimensional capacity warning, distinct from verified export failure. Never delete/truncate/block ordinary writes. |
| **O5-B Progressive Rescue** | Provide a local, account-free, non-destructive rescue path for ledgers exceeding the validated standard envelope, compatible with `O5-E` empty-target restore. |
| **O5-C Dated Independent Exports & 6-Step Success** | Deterministic, filesystem-safe dated filename with Farmoon ID + date/time + collision-resistant suffix + format extension. Report success and update `lastExportEpochMillis` **only** after: (1) snapshot creation, (2) validation, (3) encoding, (4) destination access, (5) all bytes written, and (6) stream completion & closure succeed. Never claim atomic SAF overwrites or off-device durability. |
| **O5-D Photo Exclusion Disclosure** | Exclude `photoUri` / bytes / paths; restore as `null`. Display explicit Persian disclosure before export and restore: «تصاویر خودروها در فایل پشتیبان ذخیره نمیشوند. پس از بازیابی اطلاعات میتوانید تصاویر را دوباره انتخاب کنید.» |
| **O5-E Empty-Target Restore** | Check DB emptiness across all user-domain tables (`vehicles`, `entries`, `odometer_readings`, `reminders`) **before** launching restore picker; validate full backup before DB mutation; recheck emptiness inside atomic restore transaction; prevent concurrent writes; run post-commit side effects (`ReminderNotifications.restoreAndReset`) only after DB commit. |
| **O5-F Self-Service Recovery** | Clear Persian self-service error explanations & actionable guidance for all 10 failure classes (invalid, incomplete, unsupported version, capacity, provider, permission, populated target, transaction failure, interrupted operation, unexpected failure). No developer repair service or backup collection. |
| **RFC-02 Backup V2** | Always write `formatVersion = 2` once V2 writer lands; continue reading valid V1 and V2; safely reject unsupported versions. |
