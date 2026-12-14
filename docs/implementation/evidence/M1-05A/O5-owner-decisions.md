# O5 & M2-01B Storage/Backup RFC — Authoritative Product Owner Decisions

**Status:** **APPROVED — 6 December 2026.** All six `O5` decisions (`O5-A` through `O5-F`) and both storage/backup RFC decisions (`RFC-01` and `RFC-02`) are finalized by the Product Owner.
**Scope boundary:** Free, offline-first closed pilot (`O1`). No accounts, cloud sync, Farmoon-hosted backups, remote recovery, or telemetry are authorized.
**Note on historical recommendations:** Prior `M1-05A` staff recommendations (e.g., 4 MiB V1 pilot cap, conditional V1/V2 writer, or support-assisted raw rescue) are preserved in the historical trail and explicitly marked **Superseded** where overridden below. Owner approval does not waive independent engineering review (`M1-05A` / `M1-05B` / `M2-01B`) or physical Release Qualification (`RC-07` / `G1` / `G2` / `G3`).

---

## Summary Register

| ID | Topic | Selected Option | Authoritative Policy Summary | Supersedes |
| --- | --- | --- | --- | --- |
| **O5-A** | Backup Capacity Envelope | **Option B** — Increase capacity based on measured engineering evidence | Reject automatic acceptance of 4 MiB. Investigate and validate a larger envelope with **16 MiB as initial engineering target** (not an unconditional guarantee); align parser, value, row-count, and memory limits jointly; add ~80% multi-dimensional warning. | Prior recommendation to keep 4 MiB as final V1 pilot cap. |
| **O5-B** | Progressive Non-Destructive Recovery | **Option D** — Progressive Recovery Strategy | Combine validated capacity increase, proactive ~80% warnings, and a practical local, non-destructive, account-free rescue mechanism (compatible with `O5-E`); defer complex recovery tooling. Engineering recommendation required before implementing a new rescue format. | — |
| **O5-C** | Backup Destination & Custody | **Option B** — Independent, dated manual backups | Use SAF for destination selection with deterministic, filesystem-safe dated filenames + collision-resistant suffix; never auto-overwrite/delete prior backups; enforce 6-step export success semantics; 4-state freshness (`NeverExported`, `Fresh`, `Stale`, `ClockInconsistent`); clear Persian custody/privacy disclosures. | Static `"vehicle-ledger-backup.json"` default filename. |
| **O5-D** | Vehicle Photo Backup Policy | **Option A** — Exclude vehicle photos with explicit disclosure | Never serialize image bytes, local paths, or photo URIs; restore photo reference to `null`; show default vehicle image; allow re-selection; disclose explicitly in Persian before export and restore. | — |
| **O5-E** | Populated-Target Restore Policy | **Option A** — Empty-target restore only | Refuse restore into any DB with user-domain data; check emptiness before launching file picker, validate completely before DB mutation, recheck inside atomic restore transaction, prevent concurrent writes, and trigger post-commit side effects only after commit. Defer replace/merge/selective restore. | — |
| **O5-F** | Recovery Support Policy | **Option A** — Self-Service Recovery Only | Provide clear Persian self-service explanations and actionable guidance for all failure classes and direct users to local rescue where applicable. No developer-operated backup repair service, no backup file collection, no support SLA, no guaranteed recovery claims. | Prior `O5-F` / rescue note mentioning raw rescue via support. |
| **RFC-01** | M2-01B Room Storage Contract | **Option B** — Additive Room Migration v7 to v8 | `ALTER TABLE entries ADD COLUMN fuelUnitPriceRialsPerLiter INTEGER;` nullable, integer legacy rials/L, historical rows left `NULL` (never backfilled), paid amount remains authoritative. Verify `v1..v7 -> v8` and fresh `v8`. | — |
| **RFC-02** | Backup Versioning Strategy | **Option C** — Always write Backup V2; continue reading Backup V1 | Every new standard export writes Backup V2; new reader accepts valid V1 and V2 and safely rejects unknown/unsupported versions. No conditional V1/V2 export fallback. | **Superseded:** Prior `M1-05A` / `M2-01B` Alternative 1 (Conditional V1/V2 Export). |

---

## Detailed Approved Policies & Constraints

### O5-A — Backup Capacity Envelope (Option B)
- **Target:** Investigate and validate a larger envelope with **16 MiB as the initial engineering target**. Never claim 16 MiB support until measured evidence exists across the entire pipeline (UTF-8 bytes, decoded size, parser depth, `MAX_VALUES`, `MAX_OBJECT_FIELDS`, string length, per-entity row counts, aggregate record counts, encode/decode heap, snapshot construction, validation, restore transaction performance, low-RAM Android behavior, Unicode, and malformed/adversarial inputs).
- **Coherence:** Do not raise `MAX_BYTES` alone while leaving incompatible parser (`StrictBackupJson`) or row-count limits unchanged.
- **Warning:** Surface a capacity warning at ~80% of the applicable supported envelope across all relevant limiting dimensions, distinguishing estimated warning from verified export failure.
- **Non-negotiable:** Never delete historical records, silently truncate data, omit records without an approved contract, or block ordinary record creation when the backup envelope is exceeded.

### O5-B — Progressive Non-Destructive Recovery Strategy (Option D)
- **Strategy:** (1) Validated capacity increase, (2) proactive ~80% warnings, (3) practical local rescue mechanism, (4) deferral of unnecessarily complex recovery features.
- **Rescue requirements (before closed pilot approval):** Demonstrate that a valid dataset exceeding the standard envelope can be preserved and recovered locally without a Farmoon account/backend, without modifying/deleting the source DB or overwriting the only good backup, while preserving all records, exact financial values, and referential integrity, and remaining compatible with `O5-E` (empty-target restore).
- **Candidate evaluation required:** Evaluate per-vehicle partitioning, bounded compression, and multipart backup with a versioned manifest (trade-offs, failure modes, oversized single-vehicle edge case, O5-E compatibility, and acceptance criteria) before implementing a new rescue format.

### O5-C — Backup Destination and Custody (Option B)
- **Naming:** Deterministic, filesystem-safe filename with Farmoon identification, date/time component, collision-resistant suffix when needed, and format-appropriate extension. Never rely on timestamps alone under clock rollback or repeated exports.
- **Export success semantics (6-step):** Report success and advance `lastExportEpochMillis` **only** after (1) snapshot creation, (2) validation, (3) encoding, (4) destination access, (5) all bytes written, and (6) stream completion and closure succeed.
- **Freshness:** Reconcile into `NeverExported`, `Fresh` (recent successful export), `Stale` (stale successful export), and `ClockInconsistent` (future-dated export must never appear fresh).
- **Custody & privacy (Persian guidance):** Explain that same-phone storage does not protect against device loss/destruction, users should keep an off-device copy, SAF supports external/personal cloud providers where available, no Farmoon account is required, and standard unencrypted backups contain private financial/vehicle data. Never claim atomic SAF overwrites or guaranteed off-device durability from a local SAF write.

### O5-D — Vehicle Photo Backup Policy (Option A)
- **Exclusion:** Exclude vehicle photo bytes, local paths, and device-specific URIs from standard backup and rescue contracts. Restore photo reference to `null` (default vehicle image displayed; user can re-select). Never modify/delete existing photos during export.
- **Required Persian disclosure (before export and restore):**
  «تصاویر خودروها در فایل پشتیبان ذخیره نمیشوند. پس از بازیابی اطلاعات میتوانید تصاویر را دوباره انتخاب کنید.»
- **Scope:** No Base64 images, ZIP media backups, or optional photo modes in current scope.

### O5-E — Populated-Target Restore Policy (Option A)
- **Safeguards:** (1) Check emptiness across all user-domain tables before launching the restore picker, (2) validate the selected backup completely before mutating the DB, (3) recheck emptiness inside the atomic restore transaction, (4) prevent concurrent writes from invalidating the check, (5) restore atomically, (6) roll back completely on any failure, (7) execute external side effects (e.g., notification cleanup/rescheduling) only post-commit.
- **UX:** Explain refusal in clear Persian and offer safe guidance (e.g., creating a separate backup of current data). Never provide a forced-wipe shortcut, destructive replace, merge, or selective import.

### O5-F — Recovery Support Policy (Option A)
- **Self-service guidance:** Clear Persian explanations and actionable guidance for invalid files, incomplete files, unsupported versions, capacity limit violations, storage provider failures, permission failures, populated-target rejection, restore transaction failures, interrupted operations, and unexpected failures; direct users to the local rescue mechanism where applicable; state that corrupted/deleted/unavailable data cannot always be recovered.
- **Constraints:** No automatic transmission of backup files, no developer-operated backup collection, no manual repair service, no remote recovery infrastructure, no mandatory support account, no support SLA, and no guaranteed recovery promises.

### RFC-01 — M2-01B Room Storage Contract (Option B)
- **Schema:** Additive migration `v7 -> v8` adding `fuelUnitPriceRialsPerLiter INTEGER` (nullable) to `entries`. Historical rows receive `NULL`; never backfill or invent volumes/prices.
- **Financial & consumption:** Paid `amountRials` remains authoritative; preserve `null` vs `0`; prevent overflow; verify integer rials/L precision; preserve all FKs, indexes, and `ReminderConstraints` triggers; verify `v1..v7 -> v8` and fresh `v8` on populated fixtures; ensure fuel consumption never treats missing volume as zero or produces misleading full-tank intervals.

### RFC-02 — Backup Versioning Strategy (Option C)
- **Authoritative override:** Always write Backup V2 once the V2 writer is introduced; continue reading valid Backup V1 and V2; safely reject unsupported/unknown versions. **Supersedes** the prior conditional V1/V2 export proposal.
- **Contract:** Preserve V1 semantics on import (V1 fuel restores with `fuelUnitPriceRialsPerLiter = null`). Define explicit V2 schema, nullability, bounds, currency, unknown/duplicate field and ID rules, cross-entity/cross-row validation, resource limits (aligned with `O5-A`), error classification, and photo exclusion (`O5-D`). Do not activate `M8-02` cloud sync.
