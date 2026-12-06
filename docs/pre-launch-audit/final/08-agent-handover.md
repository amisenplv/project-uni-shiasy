# Agent handover

Start at the repository root. Read AGENTS.md, README.md, PLANS.md, the [launch decision](00-executive-decision.md), [decision register](03-owner-decisions.md) and [roadmap](05-implementation-roadmap.md). Use [the task index](04-prioritized-backlog.md) to open one card. Each prompt is written to run independently with repository access. Historical milestone numbers describe the original Android MVP; use the full board ID for this roadmap.

1. Confirm the selected board task and its dependencies, milestone authorization and recorded owner decisions. If starting fresh, inventory the tree and prepare M0-01 and synthetic M0-02 triage. Treat public scope as cloud-enabled until the owner changes it. Keep external staging and real-data use paused. Ask the owner for decisions only at actual boundaries.
2. Inspect source, applicable tests and previous results. Preserve unrelated dirty work and untracked sources, especially Room schema 7, the time picker and resources. Record HEAD, tracked diff fingerprint, source/schema hashes, relevant flags and build tool versions. Confirm exact-file equality before inheriting old probe evidence. Never include local credentials or signing materials in a source manifest.
3. Before editing, name files, expected behavior and checks. Keep each change narrow and dependencies approved. Follow the single-module Room/Compose design, manual wiring, Tehran civil dates, Persian digits and integer-rial persistence. Split multi-device, format or service work at the testable boundaries in the card. No commits, provisioning, publication or signing without applicable separate authority.
4. Reproduce at the failing boundary on disposable data. Select a named emulator/phone and synthetic prior database. Execute the task's focused checks first. Preserve original failure evidence, then run integrated candidate checks. Report assumptions/skips by variant, not merely remaining test counts. Record any exact missing physical, signer, account, participant or network prerequisite as open.
5. Update PLANS.md and applicable delivery record during authorized implementation. Attach task ID, owner/date, source and artifact hashes, fixture, command/protocol, device/OS, expected/actual, failed attempts and disposition. Mark a gate complete only against the chosen track on its final artifact. A changed APK needs affected verification and sign-off again.

## Starting commands for a synthetic checkout

Use the setup guide for JDK 25 and SDK 36. Select a disposable device explicitly. The two ADB install commands below assume a dedicated clean emulator. Populated signed upgrades have a separate protocol in G2. Avoid clearing or uninstalling a real user's app.

```sh
git status --short --branch
git rev-parse HEAD
git diff --binary | sha256sum
sha256sum app/schemas/*/7.json
./gradlew --offline :app:testDebugUnitTest
./gradlew --offline :app:lintRelease :app:assembleRelease
./gradlew --offline :app:assembleDebug :app:assembleDebugAndroidTest
adb -s "$SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$SERIAL" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s "$SERIAL" shell am instrument -w org.mewlog.vehiclelog.debug.test/androidx.test.runner.AndroidJUnitRunner
```

For a cloud-authorized **synthetic** compatibility task, run the local PostgreSQL harness from the repository root with `bash server/test/local-postgres.sh test` per server/README.md and add the actual Android fixture exchange. Server-only fixture success cannot close G-C. For release verification use the named APK with `apksigner verify --verbose --print-certs`, record certificate and SHA-256 only, and follow the [release procedure](../../delivery/ANDROID_RELEASE.md). Approved signing material stays outside the tree.

## Evidence packet template

| Field | Enter |
|---|---|
| Decision and scope | Board task/gate, offline or cloud, audience, date, reviewer, authorization reference |
| Inputs | HEAD and dirty/untracked input manifest, schema, build flags, application ID, version, APK/split hash, public signer fingerprint |
| Environment | Synthetic fixture and origin, device/OS, density/font/IME, network/provider, tool versions |
| Reproduction | Command or exact action, fault injection point, expected/actual values, row IDs/counts/links/totals |
| Disposition | Pass/fail/skipped/blocked, impact, sanitized evidence path, next accountable owner and recheck trigger |

[Source adjudications](02-consolidated-findings.md) · [Acceptance and stage gates](06-release-gates.md) · [Field protocol](07-beta-validation-plan.md) · [Original execution ledger](../13-agent-handover.md)
