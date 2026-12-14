# Capacity & Supported Data Envelope Results

All measurements below were produced by running [`CapacityProbe.java`](verification-evidence.md) directly against the compiled debug `BackupCodec`, `BackupValidation`, and `BackupInput` classes on commit `e66b817a460354c6a7d469bc5928a203487bc0c3` + working tree.

## 1. Structural Overhead (UTF-8 Bytes)

| Synthetic Fixture | Measured Size (Bytes) | Notes |
| --- | ---: | --- |
| Empty `BackupSnapshot` | **139** | `formatVersion`, `exportedAt`, `currencyUnit`, 4 empty arrays |
| 1 `VehicleEntity` (Persian label, `catalogKey`, `1400`, `50000`) | **339** | ~200 bytes per vehicle |
| 1 vehicle + 1 detailed `fuel` entry (Persian notes & station) | **734** | ~395 bytes per detailed fuel entry |
| 1 vehicle + 1 `oil_change` entry (Persian notes) | **735** | ~396 bytes per expense/service entry |
| 1 vehicle + 1 `insurance` entry + linked `ReminderEntity` | **964** | ~625 bytes for policy + derived reminder |
| 1 vehicle + 1 `OdometerReadingEntity` | **495** | ~156 bytes per reading |
| 1 vehicle + 1 standalone `ReminderEntity` | **531** | ~192 bytes per reminder |

## 2. Independent Row-Count Boundaries vs. 4 MiB Limit

| Dimension | Hard Limit in Code | Measured Size at Limit | Over-Limit Behavior | Bottleneck |
| --- | ---: | ---: | --- | --- |
| **Vehicles** | `100` | **20,230 bytes** (0.019 MiB) | `101` -> `CollectionLimit` | Row cap (`100`) |
| **Reminders** | `5,000` | **974,231 bytes** (0.929 MiB) | `5,001` -> `CollectionLimit` | Row cap (`5,000`) |
| **Odometer readings** | `20,000` | **3,140,338 bytes** (2.995 MiB) | `20,001` -> `CollectionLimit` | Row cap (`20,000`) |
| **Entries (minimal `wash`)** | `20,000` | `12,000` = **4,165,232 bytes** (3.972 MiB)<br>`15,000` = **`SizeLimit`** | Hits `SizeLimit` at **~12,083** minimal entries | **4 MiB byte cap** |
| **Mixed fuel + reading pairs** | `20,000` each | `7,000` pairs = **4,066,438 bytes** (3.878 MiB)<br>`7,500` pairs = **`SizeLimit`** | Hits `SizeLimit` at **~7,220** pairs | **4 MiB byte cap** |
| **JSON scalar/container values** | `350,000` (`StrictBackupJson`) | `7,000` pairs ≈ `154,000` values | `20,000` entries + `20,000` readings ≈ `440,000` values -> `CollectionLimit` | **Value cap** (`350,000`) |

## 3. UTF-8 Multibyte Persian Text & String Limits

- **UTF-8 expansion:** Persian characters require **2 bytes/char** in UTF-8 (e.g., a 505-char Persian note measured **915 UTF-8 bytes** with spaces/punctuation). Emoji require 4 bytes; JSON escapes (`\n`, `\"`, `\\`) add 1 byte per escaped character.
- **Per-string check discrepancy:** [`validateText`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupValidation.kt#L108) checks `value.length <= MAX_BYTES` (4,194,304 UTF-16 `Char`s), whereas [`BackupCodec.encode`](../../../../app/src/main/java/org/unishiasy/vehiclelog/data/backup/BackupCodec.kt#L91-L92) checks UTF-8 `ByteArray.size <= 4,194,304`.
- **Measured single-note maximum:** Binary search on a single Persian `"س"` note yielded **2,096,800 Persian characters** (**4,193,600 UTF-8 bytes** of string content + 704 bytes structural overhead = 4,194,304 bytes).
- **App-side note:** No UI input cap prevents a user from pasting large notes into Room; one ~2.1M-char Persian note or ~100 long notes of ~20k Persian chars can exhaust the 4 MiB export budget.

## 4. Practical Recording Horizon (Production-Like Fixtures)

Assumptions are explicitly stated per scenario:

| Scenario | Usage Assumptions | Row Counts | Measured Size | % of 4 MiB | Estimated Horizon to 4 MiB |
| --- | --- | --- | ---: | ---: | --- |
| **Personal 1-vehicle driver (5 yrs)** | 52 fuels/yr + 12 expenses/yr + 1 insurance/yr + 52 linked readings/yr + 2 reminders/yr, short Persian notes | 1 veh, 325 entries, 260 readings, 10 reminders | **187,428 bytes** (0.179 MiB) | **4.5%** | **> 100 years** |
| **Heavy commercial 2-vehicle driver (10 yrs)** | 200 fuels/yr/veh + 24 expenses/yr/veh + 2 insurances/yr/veh + 200 readings/yr/veh, Persian notes | 2 veh, 4,520 entries, 4,000 readings, 40 reminders | **2,657,212 bytes** (2.534 MiB) | **63.4%** | **~15.5 years** |
| **High-frequency fleet / verbose notes** | ~7,000 fuel+reading pairs with Persian notes & station names | 1 veh, 7,000 entries, 7,000 readings | **4,066,438 bytes** (3.878 MiB) | **97.0%** | **~7,220 pairs** |

## 5. Recording-vs-Export Capacity Mismatch

**Confirmed:** The current application **can** create a valid local Room database that exceeds its own export capacity (`MAX_BYTES = 4 MiB`, `MAX_ENTRIES = 20,000`, `MAX_READINGS = 20,000`, `MAX_REMINDERS = 5,000`, `MAX_VEHICLES = 100`, or `StrictBackupJson.MAX_VALUES = 350,000`). Room does not block inserts at these thresholds. Therefore, an explicit over-limit UX and non-destructive rescue path are required (see [recovery-and-rescue-plan.md](recovery-and-rescue-plan.md) and [O5-owner-decisions.md](O5-owner-decisions.md)).

## 6. Performance & Memory Observations (Host JVM)

- Encoding `7,000` fuel+reading pairs (`4,066,438` bytes): **94.6 ms**; decoding + full validation: **142.3 ms** on host JVM.
- Peak heap allocation during encode/decode is ~3–4x encoded size (~12–16 MiB for a 4 MiB file) due to `StringBuilder` + `String` + `ByteArray` + `kotlinx.serialization` `JsonObject` AST (~154,000 `JsonElement` nodes). Physical low-memory Android device profiling remains tracked under `RC-07` / `RC-09`.

---

## 7. Approved Target Envelope (`O5-A` Option B: 16 MiB Initial Engineering Target)

**Status:** **Contract & Joint Limits Specified (6 December 2026) — Pending Production Implementation & Low-RAM Android Profiling (`M1-05B` / `RC-07` / `RC-09`).** All measurements in Sections 1–6 reflect the current **4 MiB** implementation.

- **Policy:** The 4 MiB envelope is **not** accepted as the final pilot capacity. The initial engineering target is **16 MiB (`16,777,216` UTF-8 bytes)**. Production support remains conditional on low-RAM Android profiling during `M1-05B` / `RC-09`.
- **16 MiB Host JVM Probe Measurements (`Probe16MiB.java`, Backup V2 JSON shape):**
  - `25,000` mixed V2 fuel+reading pairs: **`15,272,662` bytes** (`14.57 MiB`), **`550,016` JSON values** (`436.7 ms` encode, `232.9 ms` `Json.parseToJsonElement`).
  - `28,000` mixed V2 fuel+reading pairs: **`17,108,662` bytes** (`16.32 MiB`, exceeds 16 MiB), **`616,016` JSON values** (exact 16 MiB boundary ≈ **`27,450` pairs** / **`~603,900` values**).
  - `40,000` minimal V2 `wash` entries: **`15,680,319` bytes** (`14.95 MiB`), **`640,016` JSON values**.
  - `45,000` minimal V2 `wash` entries: **`17,640,319` bytes** (`16.82 MiB`, exceeds 16 MiB; exact 16 MiB boundary ≈ **`42,790` entries** / **`~684,656` values**).
- **Aligned Joint Target Limits (to be implemented together in `M1-05B` Slice 2 + `M2-01B`):**
  - `MAX_BYTES = 16 * 1024 * 1024` (`16,777,216` UTF-8 bytes)
  - `MAX_VEHICLES = 100`
  - `MAX_ENTRIES = 50,000` (accommodates ~42,790 minimal V2 entries at 16 MiB)
  - `MAX_READINGS = 50,000` (accommodates 1:1 linked readings for up to 50,000 entries)
  - `MAX_REMINDERS = 10,000`
  - `StrictBackupJson.MAX_VALUES = 1,000,000` (accommodates ~685k values at 16 MiB minimal entries + vehicles + reminders with headroom)
  - `StrictBackupJson.MAX_OBJECT_FIELDS = 24` (8-field headroom above 16-field V2 insurance entries)
  - `BackupValidation.validateText`: check UTF-8 byte length (`toByteArray(Charsets.UTF_8).size <= MAX_BYTES`) or document UTF-16 alignment so multibyte Persian/emoji strings cannot diverge between `validateText` and `encode`.
- **Lightweight 80% Multi-Dimensional Capacity Warning Heuristic (`O5-A`):**
  - Computed via inexpensive SQLite aggregate queries in `BackupDao` (never building a `BackupSnapshot` or running `BackupCodec.encode()` on Home/Settings renders).
  - Triggers an **estimated capacity warning** ("هشدار ظرفیت تخمینی") when **any** dimension reaches **80%** of the target envelope:
    - `vehicles >= 80` (80% of 100)
    - `entries >= 40,000` (80% of 50,000)
    - `readings >= 40,000` (80% of 50,000)
    - `reminders >= 8,000` (80% of 10,000)
    - `estimatedJsonValues >= 800,000` (`8 + vehicles*8 + entries*16 + readings*6 + reminders*7`)
    - `estimatedUtf8Bytes >= 13,421,773` (80% of 16 MiB, summed in SQLite from per-row fixed JSON overhead + conservative `2 * LENGTH(text)` or `LENGTH(CAST(text AS BLOB))` for variable text columns).
  - **Contract:** Distinguish the estimated warning clearly from a verified export failure (`TooLarge`), never block ordinary record creation, and never imply export is guaranteed to succeed below 80%.
- **Memory & Low-RAM Android Profiling:** Current in-memory `StringBuilder` + `String` + `ByteArray` + `JsonObject` AST allocates ~3–4x payload (~48–64 MiB peak heap for 16 MiB JSON). Must be profiled on low-RAM Android devices (`RC-07` / `RC-09`), switching standard decode/encode to streaming if heap pressure is unsafe.
- **Fallback if 16 MiB is unsafe:** If measured low-RAM Android evidence shows 16 MiB cannot be supported safely, report the measured maximum, limiting factors, and proposed alternatives for owner review rather than claiming 16 MiB.

