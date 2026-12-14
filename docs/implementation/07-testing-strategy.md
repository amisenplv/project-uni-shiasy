# Testing and evidence strategy

Start with the [Android setup](../delivery/ANDROID_SETUP.md), [project test strategy](../delivery/TEST_STRATEGY.md), [failure method inventory](../pre-launch-audit/06-qa-reliability-audit.md), and [E rerun disposition](../pre-launch-audit/deep-review/E-qa-performance.md). Use JDK 25 for Gradle, SDK Platform 36 and Build Tools 36.0.0. Resolve cache and SDK availability before classifying failures. Select a private test device by serial and use an authorized disposable profile and synthetic fixture. Add `--offline` only when required artifacts are cached.

## Verification by boundary

| Layer | Checks |
| --- | --- |
| Domain JVM | Both fuel APIs and display suppression where selected, exact history/report arithmetic, positive total past Long.MAX_VALUE, rounding and numeric localization, Tehran/Jalali month boundaries, unpriced and mixed categories. |
| JVM with Android resources | Home load/error/retry and selection identity, stale drafts, Settings process state, picker routing and freshness, forms, RTL and spoken units, filtered detail, banner and Home hit areas. |
| Room migration/restore | Populated supported v1–6→v7 paths and fresh v7. Historical callbacks/triggers, unguarded control, IDs/links/nulls, invalid insert/update, FK and integrity, rollback and intact source after failure. Backup includes four tables, legacy payloads, bounds and multibyte text, photo exclusion, prior distinct export, atomic empty-target guard and failed cleanup after commit. |
| Instrumentation | Actual DocumentsUI, permissions, process/reboot behavior, stable row IDs after forms, edit/dismiss notification, alternate keyboards and dates. Run intended full suites twice for M0-02/M0-03 where required by the audit, identify each skipped method and distinguish cloud/debug-only assumptions. Keep any supported workflow with unresolved failure open. |
| Release and hardware | Full candidate JVM/device coverage, lint release and detector coverage, signed minified artifact identity and permissions, offline cold launch, populated paths and second-device SAF, accessibility, signed performance and real delivery. |
| Future cloud | Only when authorized, run the isolated PostgreSQL suite and authenticated exact Android fixture exchange; check acknowledged bytes/revision, ownership, expiration, retry, deletion reconciliation and operated restore. Server-only fixture counts are insufficient for G-C. |

Starter commands from repository root after configuring the documented toolchain:

```sh
./gradlew :app:testDebugUnitTest --tests '*FuelConsumptionCalculatorTest'
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew :app:lintRelease :app:assembleRelease
adb -s "$SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$SERIAL" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s "$SERIAL" shell am instrument -w org.mewlog.vehiclelog.debug.test/androidx.test.runner.AndroidJUnitRunner
apksigner verify --verbose --print-certs "$SIGNED_APK"
sha256sum "$SIGNED_APK"
```

Use the APK/path and runner identity reported by the build. The installation commands apply only to an explicitly designated synthetic device/profile. Automation on a debug APK does not supply signed production behavior evidence. Plan a safe forward update for failures and preserve affected records. Use the [release guide](../delivery/ANDROID_RELEASE.md) for authorized signing, packaging and populated updates.

## Physical acceptance checklist (consolidated at Release Qualification)

Per [O10](11-human-decisions.md), task-level **Engineering Acceptance** verifies Domain JVM, JVM with Android resources, Room migration/restore, emulator/instrumentation, APK build, and release lint. Unless a non-deferrable physical exception applies, the physical-device and signed-candidate checks below are consolidated at `M0-03` and tracked in [the RC qualification checklist](13-release-candidate-qualification.md) before closing `G1`, `G2`, and `G3`:

1. Use at least two physical phones, an older low-memory supported configuration and a recent notification-permission OS. Record model, OS/API, pseudonymous serial, density, font scale, permissions, IME, provider and network. Verify the exact signed artifact identity, certificate, package, monotonic code and expected schema.
2. Seed two vehicles, across two Jalali months, with linked and standalone readings, partial/full fuel, priced/unpriced services and insurance, exact money including fractional toman, notes/time and active, canceled/completed reminders. Record a canonical synthetic inventory and keep a separate export before any upgrade.
3. For each approved same-ID origin install over the populated prior signed app and record in-place continuity. For legacy cross-ID transfer, keep source installed and use explicit SAF import into the separate empty target. Check existing fields, row counts, IDs/links, exact totals, chronology and reminder behavior after offline reboot, repeated reopen, and new/edit save. Use companion diagnostics on a disposable fixture for internal checks that release sandboxing prevents. Tag each diagnostic with its own artifact and evidence limits.
4. Restore with the second phone through the actual file provider. Try cancellation, unsupported/truncated/oversized inputs, populated refusal, low space, double actions and interruption before/after commit. Confirm rows and prior readable file survive failures, success reconciles snapshot-time records and the copy is accessible without the source phone.
5. Exercise physical TalkBack, 150% text, both themes, rotation, IME and touch hit targets through setup, add/edit, History, reporting, reminders and recovery. Check denied/regranted notification permission, channel settings, idle/restart and Tehran midnight. Review lock-screen disclosure.
6. Measure signed startup, save, Home/History/report scrolling, memory and idle behavior under agreed budgets. Run valid frame samples and classify cold/warm runs. Verify download and forward update through the actual private route on two intended Iranian mobile networks. Record path, delivery checksum or split/certificate identity and outcomes.

Record expected/actual values, commands or actions, fixtures, prior artifact, signers, exact source/target hashes, failures/skips and reviewer in the [ledger](09-progress-ledger.md), [RC qualification checklist](13-release-candidate-qualification.md), and [release record](../delivery/ANDROID_RELEASE.md). [Board G2 protocol](../pre-launch-audit/final/06-release-gates.md)
