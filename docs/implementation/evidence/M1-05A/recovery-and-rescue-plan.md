# Recovery & Rescue Plan

**Updated:** 6 December 2026 (Reconciled with `O5-B` Option D, `O5-D` Option A, `O5-E` Option A, `O5-F` Option A, `RFC-02` Option C).

## 1. Recovery Scenario Matrix (15 Required Scenarios)

| # | Scenario | Current Observed Behavior | Approved Target Contract (`M1-05B` / `M2-01B`) |
| --- | --- | --- | --- |
| 1 | **Valid backup within envelope** | Decodes, validates, inserts atomically into empty Room DB, reconciles notifications -> `Restored`. | Retain; add pre-picker emptiness check (`O5-E` / `B19`). |
| 2 | **Valid backup at exact limit** | `BackupCodec` accepts exact `4 MiB` and exact collection caps. | Re-benchmark and verify at final validated `O5-A` envelope (16 MiB target); verify on physical RC (`RC-07`). |
| 3 | **Local ledger exceeds export envelope** | `captureSnapshot()` fails with `BackupOutcome.TooLarge`; `backup_too_large` shown. | **Never delete/truncate records.** Surface ~80% proactive warning before limit; provide local non-destructive rescue (`O5-B`) + self-service Persian guidance (`O5-F`). |
| 4 | **Backup file exceeds import envelope** | `readBackupBytes()` returns `null` after reading `MAX_BYTES + 1` -> `TooLarge`. | Retain at validated envelope; target DB remains untouched. |
| 5 | **Truncated backup** | `StrictBackupJson` / `Json` throws -> `MalformedJson` -> `InvalidData`. | Retain; target DB untouched; self-service Persian guidance (`O5-F`). |
| 6 | **Malformed JSON / bad UTF-8** | UTF-8 decoder or `StrictBackupJson` rejects -> `InvalidData`. | Retain; target DB untouched; self-service Persian guidance (`O5-F`). |
| 7 | **Broken FK references** | `validateSnapshot()` rejects (`BrokenReference`) -> `InvalidData`. | Retain; target DB untouched. |
| 8 | **Invalid insurance/reminder link** | `M1-03` in `BackupValidation.kt` rejects missing/orphaned/wrong-vehicle policy reminder (`BrokenReference`). | Verified (`M1-03` `ENGINEERING PASS`); retain in V1 & V2. |
| 9 | **Unsupported format version** | `formatVersion != 1` -> `UnsupportedVersion` -> `UnsupportedFormat`. | In `M2-01B` (`RFC-02` Option C), V1/V2 reader accepts `1..2` and safely rejects `< 1` or `> 2` before DB writes. |
| 10 | **Restore transaction failure** | `SQLiteException` inside `withTransaction` rolls back all 4 tables -> `StorageFailure`. | Retain; empty DB remains empty; self-service Persian guidance (`O5-F`). |
| 11 | **Existing populated target DB** | Picker opens first, then `restore()` returns `LedgerPopulated`. | Check `isEmpty()` across all user-domain tables *before* opening picker (`O5-E`), retain transactional recheck, explain refusal in Persian + suggest separate backup of current data. No forced-wipe shortcut. |
| 12 | **Interrupted restoration (process kill / cancel)** | Room transaction rolls back uncommitted inserts; `SavedStateHandle` can leave stale `action`. | Fix `SavedStateHandle` phase recovery in `M1-04`/`M1-05B`; DB stays empty or fully restored. |
| 13 | **Device replacement** | User must copy exported file off-device and import on empty new install. | Disclose in Persian UI (`O5-C`) that local export stays on-device until copied off-device. |
| 14 | **Supported cross-package transfer** | Legacy `org.amirariana.vehiclelog` -> export `.json` -> import into empty `org.mewlog.vehiclelog`. | Keep source package installed during transfer; verify in `RC-03`. |
| 15 | **Missing vehicle photos** | `photoUri` is omitted from `BackupCodec` (`null` on restore). | Disclose explicitly in Persian before export & restore (`O5-D`); never fail restore for missing photos. |

---

## 2. `O5-B` Progressive Non-Destructive Rescue Evaluation

**Approved Policy (`O5-B` Option D):** Farmoon combines (1) a validated increase in standard capacity (`O5-A`: 16 MiB target), (2) proactive ~80% multi-dimensional warnings, (3) a practical local, non-destructive, account-free rescue mechanism, and (4) deferral of complex recovery tooling. **Prior note mentioning "raw rescue via support" is superseded by `O5-F` Option A (Self-Service Recovery Only).**

### Candidate Rescue Mechanisms (Trade-Off Evaluation)

| Candidate | How It Works | Handles Oversized Single-Vehicle? | Compatible with `O5-E` (Empty-Target Only)? | Key Failure Modes & Trade-Offs |
| --- | --- | --- | --- | --- |
| **A. Bounded Gzip Container (`.farmoon.gz` / gzip-wrapped V2)** | Compresses validated V2 JSON (~8–10x ratio: 16 MiB gzip ≈ 128–160 MiB JSON, or keeps file small while enforcing decoded byte/row/heap caps). | **Yes** (within decoded memory/row bounds). | **Yes** (single atomic restore into empty DB). | **Trap:** Compression alone does **not** solve decoded JSON size, parser `MAX_VALUES`, or ART heap OOM during `JsonObject` AST parsing. Must enforce strict decoded-byte and row-count limits + streaming or bounded decompression (zip-bomb protection). |
| **B. Per-Vehicle Partitioning** | Exports one vehicle + its entries/readings/reminders per file. | **No** — fails if a single commercial vehicle exceeds the envelope. | **Partial / Poor** — cannot restore multiple vehicles back onto one empty device without merge-restore (violates `O5-E`). | Does not solve single-vehicle growth; creates multi-vehicle restore dead-end under `O5-E`. |
| **C. Multipart Backup with Versioned Manifest** | Splits snapshot into deterministic parts + manifest; user selects all parts / folder to restore atomically. | **Yes** (if chunked by row count). | **Yes, if** all parts are validated together and inserted in **one** atomic transaction into an empty DB. | High UX complexity on Android SAF (`OpenMultipleDocuments` or `OpenDocumentTree` provider quirks, missing/mismatched part errors, partial-selection confusion). |

### Selected `O5-B` Rescue Format Specification (Streaming Gzipped Backup V2)

To eliminate the `JsonObject` AST OOM trap while remaining 100% compatible with `O5-E` (single atomic empty-target restore) and standard SAF single-file pickers:

1. **Container & Naming:** Single gzip-compressed Backup V2 JSON file (`farmoon-rescue-<YYYYMMDD-HHmmss>-<4char>.farmoon.gz`, SAF `CreateDocument("application/gzip")`).
2. **Payload Schema:** Identical to **Backup V2 JSON** (`formatVersion = 2`, `currencyUnit = "legacy_irr"`, `O5-D` photo exclusion, `M1-03` policy/reminder ownership, `MileageOrder`, required-nullable `fuelUnitPriceRialsPerLiter`).
3. **Streaming Export (AST-free):**
   - Queries Room in deterministic batches (ordered by `id`) and streams UTF-8 JSON directly through `BufferedWriter` → `GZIPOutputStream` → SAF `OutputStream`, avoiding `StringBuilder` + `ByteArray` full-payload heap allocation.
   - Advances `lastExportEpochMillis` only after the 6-step completion contract (`GZIPOutputStream.finish()` + `close()` succeed).
4. **Bounded Streaming Restore & Zip-Bomb Protection (`O5-E` Compatible):**
   - **Magic-byte dispatch:** `BackupRepository.restore` inspects the first 2 bytes (`0x1F 0x8B` → rescue gzip stream; `{` / JSON whitespace → standard V1/V2 JSON stream).
   - **Decompression & resource guards:**
     - `MAX_RESCUE_COMPRESSED_BYTES = 16 MiB` (`16,777,216` bytes) enforced on the raw `InputStream`.
     - `MAX_RESCUE_DECOMPRESSED_BYTES = 128 MiB` (`134,217,728` bytes) enforced by a `CountingInputStream` wrapping `GZIPInputStream` (aborts immediately at `+1` byte with `BackupError.SizeLimit` → `BackupOutcome.TooLarge`).
     - Streaming token/object reader (`JsonReader` / streaming validator; **never** `Json.parseToJsonElement` AST) enforcing `MAX_DEPTH = 3`, `MAX_OBJECT_FIELDS = 24`, duplicate-key rejection, and rescue row caps (`MAX_RESCUE_VEHICLES = 500`, `MAX_RESCUE_ENTRIES = 250,000`, `MAX_RESCUE_READINGS = 250,000`, `MAX_RESCUE_REMINDERS = 50,000`).
     - Truncated or corrupted gzip streams (`EOFException` / `ZipException`) map deterministically to `BackupOutcome.InvalidData`.
   - **Atomic `O5-E` Restore:** Pre-picker `dao.isEmpty()` check + full streaming validation before DB mutation (or inside a single `database.withTransaction` that rechecks `dao.isEmpty()` and rolls back completely on any validation or `SQLiteException` failure), with `ReminderNotifications.restoreAndReset` executing strictly post-commit.
5. **Acceptance Criteria for `M1-05B` Slice 2:** Demonstrate on a synthetic dataset exceeding the standard 16 MiB envelope (e.g., `35,000` mixed fuel+reading pairs) that export succeeds to `.farmoon.gz`, all records/exact rials/FKs/policy-reminders restore atomically into an empty DB, a `>128 MiB` zip-bomb fixture is rejected with `TooLarge` before DB writes, and the source DB and prior backups remain untouched.
