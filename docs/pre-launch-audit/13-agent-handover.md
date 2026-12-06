# Agent handover and execution ledger

Run one assignment from [prompts](prompts/) in a separate chat rooted at this repository. Read discovery first. Compare the source fingerprint before reusing a result. The public release decision, ranked findings and gates are in documents 09–12. Only the owner can authorize signing, distribution or real driver recruitment.

## Reproduction baseline

Tracked dirty patch SHA-256 from git diff --binary was 97b23e24f074d63b1b6c3fb5f72dd0d732aefa19496a40f215ed5b5da85482b9. All files under app/src (including untracked), sorted by path with each relative path, NUL and contents hashed consecutively, yielded 17b19b83e1183ba8c306d3b1728529a4a564658a65e5a3ad0d9474c19b59083c. 36 tracked files were already modified. Generated outputs, signing keys and user backups were excluded from the disposable source copy.

| Command or operation | Result and scope |
|---|---|
| pwd, git status --short --branch, git log -6 --oneline, git rev-parse HEAD, git diff --stat, git diff --binary piped to sha256sum | Recorded branch, HEAD, pending changes and patch identity. rg was unavailable. Used find, grep, sed, cat, wc, ls, tail and stat for inventory, code, docs and historical outputs. |
| uname -sm, java -version, command -v, SDK/system-image and JDK inventory, df -h | Linux x86_64, Java 17 on PATH, daemon JDK 25 cached, API 35 and 37 x86_64 images installed. |
| adb devices -l | Sandbox listener denied. Approved host repeat found zero devices before creating disposable AVD. |
| mktemp -d /tmp/farmoon-audit.XXXXXX; copy gradle/, wrapper, manifests, build scripts, local SDK path config, app/src, app/schemas and ProGuard files | Build root /tmp/farmoon-audit.pIbFK4. Existing app, test and database files in the workspace untouched. |
| ./gradlew --offline :app:assembleDebug :app:testDebugUnitTest :app:lintRelease | First attempt blocked on read-only Gradle cache lock. Host retry built debug; JVM 183 run, 3 failed, 0 skipped. Combined task exited unsuccessfully. Debug APK SHA-256 a0fbb32e9818a4b49cd960012f770ce726585023c30c5b16d76ed541045a9b83. See QA-02. |
| ./gradlew --offline :app:lintRelease :app:assembleRelease | Separate lint completed with 0 errors and 42 warnings including 28 unused resources, five modifier parameters and two monochrome launcher icon warnings. Compiler also flagged an unnecessary safe call at LedgerRepository.kt:210. |
| bash server/test/local-postgres.sh test | Copied server including installed dependencies into temporary root. Set PATH to installed Node 26.13.1 and VEHICLE_PG_TOOLS to build/m51-sid.NWSfg7/root. First private cluster start failed in sandbox. Approved host repeat reported 26 passed, zero failed/skipped. Private cluster stopped. |
| Node --input-type=module with snapshotProblem on server/test/fixtures/m4-signed-export.json, then the parsed fixture with vehicles[0].tankCapacityMl=null | Original accepted (undefined), modified vehicle rejected (snapshot_invalid). See DI-03. |
| java -cp compiled-debug-classes:kotlin-stdlib-2.3.10.jar /tmp/farmoon-audit.pIbFK4/ConsumptionProbe.java | Three synthetic HistoryEntry rows, same vehicle and date, ascending timestamps and kilometer readings. Returned 5.0. DI-02 contains all fixture values needed to repeat. |
| Python sqlite3 in memory with schema 7 createSql and index SQL, EXPLAIN QUERY PLAN then 11 fetchall runs | First setup assumed every entity had indices and raised KeyError. Retried using an empty list for absent indices. PF-01 gives fixture, median and query plan. |
| sha256sum and stat on retained APK outputs; inspection of candidate metadata, signature and Redmi timing files | Two different unsigned artifacts. Retained unsigned hashes in document 08. Historical debug timings only. |
| Web searches for Fuelio and Drivvo official expense trackers and Bazaar developer notices | Primary vendor links and limits in workstreams 01 and 07. No private console, pricing survey or competitor device trial. |
| Screenshot inspection of build/farmoon-dashboard-review/home-light-320dp-150.png | Historical label overlap described in UX-01. |
| emulator -accel-check, temporary AVD creation, emulator -avd Audit -port 5584 -no-window -no-snapshot -no-audio -gpu software | Sandbox could not see KVM. Approved host check found usable KVM. First launch failed free-space check on /tmp. Retried with a fresh AVD under /var/tmp. |

Local raw Gradle, PostgreSQL and emulator logs live in the temporary build root and may expire. The records above retain aggregate outcomes without including driver data. No production service, release signer or store account was accessed.

## Android execution

The approved emulator reached boot completion on API 35. Commands used the explicit serial emulator-5584. Installed app-debug.apk with adb install, unlocked with input keyevent 82, ran am start -W on org.mewlog.vehiclelog.debug/org.unishiasy.vehiclelog.MainActivity, captured exec-out screencap -p, and read shell dumpsys meminfo. The screenshot is in evidence/. Separate :app:lintRelease :app:assembleRelease and :app:assembleDebugAndroidTest builds succeeded. See workstream 04 for the fresh release artifact identity and debug timing. Installed app-debug-androidTest.apk and ran shell am instrument -w org.mewlog.vehiclelog.debug.test/androidx.test.runner.AndroidJUnitRunner against the disposable device. Local cloud was disabled.

The initial device run ended early when the emulator exited with status 143. Restarted the same disposable AVD and reran the full instrumentation command. Final runner result: 99 run, 20 failures. Each failing method is recorded in 06. Used adb pull on the synthetic visual_audit folder and adb emu kill after the final run. Eleven PNGs are retained including first launch. diff -qr between disposable and workspace app/src and app/schemas found no differences. Verified 14 numbered reports, seven prompts and local Markdown link targets.
