# File Provider (SAF) & Failure Semantics Analysis

## 1. Current Android SAF Behavior

- **Export picker:** [`BackupSettingsScreen.kt`](../../../../app/src/main/java/org/unishiasy/vehiclelog/ui/settings/BackupSettingsScreen.kt#L298) calls `ActivityResultContracts.CreateDocument("application/json")` with the static filename `"vehicle-ledger-backup.json"`.
- **Stream open mode:** [`BackupSettingsViewModel.kt`](../../../../app/src/main/java/org/unishiasy/vehiclelog/ui/settings/BackupSettingsViewModel.kt#L63) opens the returned URI with `resolver.openOutputStream(uri, "wt")`.
- **Write & close:** [`BackupRepository.export`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupRepository.kt#L38-L40) captures and validates the snapshot in memory *before* calling `open()`, then executes `stream.use { it.write(bytes) }`.

## 2. Failure Mode Matrix

| Failure Mode | Verified App Behavior | Provider / OS Behavior | Risk to Previous Backup |
| --- | --- | --- | --- |
| **Snapshot validation / size failure** | Fails in `captureSnapshot()` *before* `open()` is called. | No stream is opened. | **Safe** (previous file untouched). Note: `CreateDocument` may still leave a 0-byte placeholder if the provider pre-created the file before returning the URI! |
| **Picker canceled (`uri == null`)** | Returns `BackupOutcome.Canceled`; timestamp unchanged. | No file opened. | **Safe**. |
| **Unavailable provider (`ActivityNotFoundException` / `SecurityException`)** | `launchPicker` calls `pickerUnavailable`, returning `FileUnavailable`. | Picker never opens or permission denied. | **Safe**. |
| **Open stream returns `null`** | `BackupRepository.export` returns `FileUnavailable`. | Provider could not open URI. | **Safe**. |
| **Partial write / full storage (`IOException` during `write`)** | `stream.use` closes stream; `backupOperation` catches `IOException` -> `FileUnavailable`; timestamp does **not** advance. | `"wt"` already truncated the target URI on open. Partial bytes may remain at the selected URI. | **HIGH RISK** if user selected an existing backup file to overwrite! |
| **`close()` failure (`IOException` on `close`)** | Caught by `backupOperation` -> `FileUnavailable`; timestamp does **not** advance. | Buffered provider writes may fail on flush/close. | **HIGH RISK** if overwriting an existing backup. |
| **Process death during IO** | `SavedStateHandle` restores `open=true, action=Export`, leaving no running job and stale `action` state (`D` audit). | OS kills process; stream is closed/abandoned mid-write. | **HIGH RISK** if overwriting an existing backup. |
| **Local-only vs. off-device destinations** | App has no `INTERNET` permission and cannot distinguish local `Downloads` from a synced cloud provider. | Local `Downloads` remains on the same phone; loss/uninstall/wipe of phone destroys it. | **Custody risk** if user never copies the file off-device. |

## 3. Guarantees the Application Can vs. Cannot Provide

- **Can guarantee:**
  1. Source Room database is read-only during export and never modified by export.
  2. Snapshot validation and encoding complete in memory before opening the SAF output stream.
  3. `lastExportEpochMillis` advances **only** after all 6 steps succeed: (1) snapshot creation, (2) validation, (3) encoding, (4) destination access, (5) all bytes written, and (6) stream completion & closure (`stream.use { it.write(bytes) }` returns normally without exception).
  4. Suggesting a **deterministic, filesystem-safe dated filename with a collision-resistant suffix** (e.g., `farmoon-backup-<YYYYMMDD-HHmmss>-<4-char-suffix>.json`) steers `CreateDocument` toward creating a new independent file rather than overwriting the user's only prior backup, even under clock rollback or repeated same-minute exports (`O5-C`).
- **Cannot guarantee:**
  1. **Atomic overwrite** across arbitrary Android SAF `DocumentsProvider` implementations (Android's `ContentResolver` does not provide cross-provider atomic rename/replace).
  2. **Zero-byte placeholder avoidance** if `CreateDocument` creates the file before `captureSnapshot()` fails (mitigated by checking snapshot readiness *before* launching `CreateDocument` in `M1-05B`).
  3. **Durable off-device storage** upon `stream.close()`—`close()` only means the local provider accepted the bytes. Users must be explicitly guided in Persian (`O5-C`) that same-phone storage does not protect against device loss/destruction, external/personal cloud providers can be chosen via SAF where supported, no Farmoon account is required, and unencrypted backups contain private financial/vehicle data.

## 4. Engineering vs. Integrated Physical-Device Verification

- **Engineering-level (JVM / Robolectric):**
  - `captureSnapshot()` failure before `open()` invocation.
  - Mocked `OutputStream` throwing `IOException` on `write()` and on `close()`, verifying `FileUnavailable` and unchanged `lastExportEpochMillis`.
  - Mocked `InputStream` throwing `IOException`, truncated-by-1-byte, `4 MiB + 1` rejection.
  - `BackupSettingsViewModel` process-death state recovery (`SavedStateHandle`).
- **Integrated Physical-Device Qualification (`RC-07` in `M0-03`):**
  - Real `DocumentsUI` + vendor file managers (MIUI/Android 12+ and API 35).
  - Real low-storage / full-disk write failure.
  - Verifying a previously saved separate dated backup remains intact and restorable after a failed export.
  - Off-device retrieval (copying to a second physical phone and restoring).
