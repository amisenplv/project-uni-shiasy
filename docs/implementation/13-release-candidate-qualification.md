# Release Candidate Qualification Checklist

Consolidated physical-device, signed-artifact, and hardware-in-the-loop qualification for Farmoon's integrated, frozen Release Candidate (`M0-03` → `G1` / `G2` / `G3`). Task-level **ENGINEERING PASS** unblocks dependent engineering work, while **RELEASE QUALIFIED** requires completing every applicable check below on the exact frozen candidate.

## 1. Frozen Release Candidate Identity

Record exact immutable identifiers when `M0-03` freezes the candidate. Any source, schema, manifest, or signing change invalidates prior RC physical evidence for affected paths and requires requalification against the new candidate identity.

| Field | Candidate Value (Fill at M0-03 Freeze) |
| --- | --- |
| Source revision (`HEAD`) & clean/isolated manifest SHA-256 | Base `e66b817a460354c6a7d469bc5928a203487bc0c3` + working tree (pending commit/freeze) |
| Signed APK path & SHA-256 | `build/releases/9/vehiclelog-9-0.5.2.apk` · `3bfd0ccbbbeea051c9ad1a666c9f12bf359f7cc9c3cadeee39629c271c1a3a6d` |
| `applicationId`, `versionCode`, `versionName` | `org.mewlog.vehiclelog`, `9`, `0.5.2` |
| Public signing certificate SHA-256 | `4da34964d2bd5de0bf98713e02b240fdb9438d18964d5d0c9efad248f1a8748a` (`CN=Vehicle Ledger M1 Test`, RSA 3072, v2+v3) |
| Room schema version & Backup format version | Room `v8` (`8.json`) & Backup `V2` (16 MiB) + `.farmoon.gz` rescue |
| `minSdk` / `targetSdk` / `compileSdk` | `26` / `36` / `36` |
| Device 1 (older/mid-API model, OS/API, locale, IME) | `Redmi Note 9S` (`curtana_global`, Android `12` / API `31`) — connected (`4c1ad625`) |
| Device 2 (recent notification-permission model, OS/API, locale, IME) | _Pending recent API 33+ physical device for `RC-08`_ |

## 2. Consolidated Physical & Signed Qualification Matrix

| ID | Qualification Check | Originating Tasks | Target Gates | Status |
| --- | --- | --- | --- | --- |
| RC-01 | Signed release APK build, `zipalign -c -P 16 4`, `apksigner verify --verbose --print-certs`, non-debuggable manifest, `INTERNET` absent, offline cold launch | `M0-01B`, `M0-03` | `G1`, `G2` | Pending |
| RC-02 | Certificate and package continuity across approved same-ID origins (populated in-place upgrade) | `M0-01B`, `M1-08`, `M0-03` | `G2` | Pending |
| RC-03 | Supported cross-package data transfer (legacy `org.amirariana.vehiclelog` retained-source SAF export → empty target import) | `M0-01B`, `M1-08`, `M0-03` | `G2` | Pending |
| RC-04 | Physical fuel consumption rendering, mixed-fill/reversal recovery, and Home performance on real device | `M1-01`, `M4-01`, `M0-03` | `G1`, `G3` | Pending |
| RC-05 | Physical exact monetary entry (`تومان` ↔ integer rials), vehicle setup, software IME, RTL, and compact layout (320 dp / 150% text) | `M2-01`, `M2-01B`, `M5-01`, `M0-03` | `G1`, `G3` | Pending |
| RC-06 | Spoken Persian TalkBack output, focus order, headings, live regions, errors, and touch targets across all core flows | `M2-01`, `M2-02`, `M5-01`, `M0-03` | `G1`, `G3` | Pending |
| RC-07 | Physical SAF backup/restore with real DocumentsUI (cancel, unsupported/truncated/oversized, V1/V2 compatibility, populated refusal + pre-picker check, full-storage/provider write & close failure, double action, mid-restore interruption, off-device retrieval, second-device restore, prior separate dated copy intact, recovery at validated O5-A envelope & O5-B rescue, O5-D photo exclusion disclosure, O5-F self-service guidance) | `M1-03`, `M1-04`, `M1-05`, `M2-01B`, `M0-03` | `G1`, `G2` | Pending |
| RC-08 | Device-specific notification delivery, denied/regranted permission, channel settings, Tehran midnight, reboot, Doze/idle, and battery restriction behavior | `M1-03`, `M1-07`, `M0-03` | `G1`, `G2` | Pending |
| RC-09 | Physical-device startup, save, scroll, memory, and idle budgets under signed release build | `M4-01`, `M4-02*` | `G3` | Pending |
| RC-10 | Private distribution route and forward-update verification on two intended mobile networks | `M0-03`, `M6-01` | `G3`, `G4` | Pending |
| RC-11 | Channel-specific eligibility, delivered artifact verification, and public-track checks (if applicable) | `M7-01`, `M7-02` | `G5`, `G6` | Pending |

## 3. Non-Deferrable Physical Exception Rule

Physical verification **cannot** be deferred to this consolidated RC pass when it is required to establish the correctness or safety of an implementation itself, including:
- Hardware-specific defects that cannot be reproduced or resolved on an emulator.
- Platform behavior that cannot be adequately established using automated or emulator evidence.
- Critical data-loss, migration, recovery, or notification failures requiring physical reproduction.
- Unresolved accessibility defects whose correctness cannot be established without actual assistive technology.

Any such exception must be documented on the task card and in [the progress ledger](09-progress-ledger.md) before the task can receive **ENGINEERING PASS**.

[Testing strategy](07-testing-strategy.md) · [Release gate tracker](08-release-gate-tracker.md) · [Independent review protocol](06-independent-review-protocol.md)
