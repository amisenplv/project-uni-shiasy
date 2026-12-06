# M0-01A · Offline pilot approval and candidate lineage

**5 December 2026 · Ready for independent review.** The product owner and release lead are accountable. The implementation request authorizes M0-01A and the card has no predecessors. [Task card](prompts/M0-01.md) · [Progress ledger](09-progress-ledger.md)

## Scope and authority

O1 approves a free, invitation-only, offline Farmoon V1 for closed alpha and beta. It covers local vehicle, expense, fuel, service, insurance, reminder and Jalali reporting flows, with user-initiated file export and validated restore into an empty ledger. Account setup, sign-in, cloud recovery, automatic transfer and online app features are deferred. Private APK delivery, real-data handling and opening each cohort have separate gates.

O2 is pending. The historical public direction includes optional operated recovery, so G-C remains applicable to that direction pending the public scope decision. The offline pilot approval supersedes the earlier pilot cloud proposal. [Approved pilot scope](01-approved-pilot-scope.md) · [Human decisions](11-human-decisions.md) · [Gate tracker](08-release-gate-tracker.md)

## Observed origins

`legacy` means `org.amirariana.vehiclelog`, `current` means `org.mewlog.vehiclelog`, and `debug` means `org.mewlog.vehiclelog.debug`. The table uses the following public signer certificate SHA-256 values.

- Legacy test certificate **T** — `4da34964d2bd5de0bf98713e02b240fdb9438d18964d5d0c9efad248f1a8748a`
- Android debug certificate **D** — `2937210215654d1944357664cd8d2a45963855ebcbbf0e4e780fbf645055a58c`

| Artifact and provenance | Package | Code / name | Room | Signer | APK SHA-256 |
| --- | --- | --- | --- | --- | --- |
| M1 signed trial, `build/releases/1/vehiclelog-1-0.1.0.apk` | legacy | 1 / 0.1.0 | Pre-Room M1 | T | `edded9c9cc0f6142dda0029b07187e24522ef065c32ef5cf9b7e9bf9470935d5` |
| M1 signed trial, `build/releases/2/vehiclelog-2-0.1.1.apk` | legacy | 2 / 0.1.1 | Pre-Room M1 | T | `1761b660c8bfd33c7c688189e5e87d3c9f953da6c556ca10a4451b3330fc310c` |
| Signed M3 reconstruction from tree `189f4788853494afbad51d8a5c80f1d7e4dd7903`, `build/m46/inputs.vA8Ful/m3/build/releases/3/vehiclelog-3-0.2.0.apk` | legacy | 3 / 0.2.0 | 3 | T | `c07ff482a24df3dc72a17ee341e5247676a131396b7dcf05aa1f251c9d20db62` |
| Signed M4 test prototype, `build/m46/inputs.vA8Ful/m4/build/releases/4/vehiclelog-4-0.3.0.apk` | legacy | 4 / 0.3.0 | 4 | T | `c95be26d57ce0b0f3450944eed8ef22bdfbddbf737a7eb69557d1150c85c2f22` |
| Signed offline RC5, `build/releases/5/vehiclelog-5-0.3.1.apk` | legacy | 5 / 0.3.1 | 4 | T | `7c13b93e04826b49c3c75671e20949bfa30a6ec940c1f01825d0845ff94cc07f` |
| Separately located signed release, `~/Downloads/project-uni-shiasy-main/app/build/outputs/apk/release/VehicleLog-release.apk`. Build revision, distribution and install history unknown. | current | 1 / 0.1.0 | 4 | T | `f6a597c8160a8324c2380dea05b5f38cfc570c253c642e9a288c514805730164` |
| Retained unsigned 26 Nov release, `build/release-candidates/0.4.0-code6/farmoon-0.4.0-code6-unsigned.apk` | current | 6 / 0.4.0 | 6 | Unsigned | `0b26f722af693e8b25fae51f19c971bb1100a3cf861bc9adcda0ba8ed98fe72a` |
| Separately signed debug from 26 Nov inputs, `build/release-candidates/0.4.0-code6/farmoon-0.4.0-code6-debug.apk` | debug | 6 / 0.4.0 | 6 | D | `e0a2219d48f820c9e00203147a6ac8978ef55420448faf40c0be74af082ffe3f` |
| Retained audit unsigned release, `/tmp/farmoon-audit.pIbFK4/app/build/outputs/apk/release/app-release-unsigned.apk` | current | 6 / 0.4.0 | 7 | Unsigned | `68cc50bc624d90e734436ec093fc162646d4e08482674ef8f93033fa3a4e8272` |
| Retained audit debug, `/tmp/farmoon-audit.pIbFK4/app/build/outputs/apk/debug/app-debug.apk` | debug | 6 / 0.4.0 | 7 | D | `a0fbb32e9818a4b49cd960012f770ce726585023c30c5b16d76ed541045a9b83` |
| Working-tree release inputs on inspection date | current | Defaults 6 / 0.4.0 | 7 | O3 pending | Source manifest below |

The checkout's `app/build/outputs/apk/release/app-release-unsigned.apk` is a stale legacy code 2 / 0.1.1 intermediate (SHA-256 `60b25a410d6b191fb673fc69308ad28bb7acbde83ada3720ac9d0cb5da1d080c`). The inventory checked APKs under the repository, Downloads and available temporary build directories. Additional APKs included test harnesses, duplicate pulls and UI debug builds. Code 6 alone identifies multiple distinct objects. [Release ledger](../delivery/ANDROID_RELEASE.md) · [26 November build](../../PLANS.md#farmoon-040-release-build--2026-11-26) · [Audit build ledger](../pre-launch-audit/13-agent-handover.md)

### Reproduction and results

- For each APK, run Build Tools 36.0.0 `aapt2 dump badging "$apk"`, `aapt2 dump permissions "$apk"`, `sha256sum "$apk"` and `apksigner verify --verbose --print-certs "$apk"`. The five signed legacy APKs match their retained `SHA256SUMS` and `release.txt`. The separate same-package signed APK also verified with one signer and v2/v3. All six passed `zipalign -c -P 16 4 "$apk"`. The retained Room 6 unsigned release passed the recorded checksum and alignment and failed signature verification as expected. The audit release and stale legacy intermediate also failed signature verification as expected. The debug APKs verified with D and carry `application-debuggable`.
- For Room-enabled rows, extract `classes*.dex` and compare the identity in the packaged `room_master_table` insert (`VALUES(42, '<identityHash>')`) against `.database.identityHash` in the [Room exports](../../app/schemas/org.unishiasy.vehiclelog.data.local.VehicleDatabase/). Confirmed the generated delegate's integer version with `dexdump -d` for the separate signed code 1, retained unsigned Room 6 and audit unsigned Room 7 releases. The historical M1 builds precede the M2 introduction of Room. This checks packaged schema identity and leaves populated database migration and integrity for later cards.
- The retained pulls `build/redmi-rc5-upgrade.ZOWcjD/{m4-installed,rc5-installed}.apk` matched the signed M4 and RC5 bytes using `cmp`. Historical Redmi Note 9S, Android 12/API 31 evidence covers a populated M4→RC5 update and offline cold launch for the legacy package. It checked visible fixture data. The historical Room 6 debug update on the same device covers the debug package. Populated signed M3→M4 physical acceptance remains open. This slice used file inspection only. [Signed Redmi evidence](../delivery/ANDROID_RELEASE.md#populated-redmi-rc5-upgrade-pass)
- Android continuity for the retained legacy series is consistent with one certificate and increasing codes. The original package must be retained during any file export/import to the current package. The same-package code 1 APK is a possible signed predecessor if the owner confirms support and signer continuity. Its signature establishes artifact identity. A supported origin or historical device claim also needs provenance and qualification.

## Source baseline and candidate input manifest

- Branch `codex/farmoon-latest`, HEAD `e66b817a460354c6a7d469bc5928a203487bc0c3`. Before the M0-01A edits, `git diff --binary HEAD -- | sha256sum` yielded `fe77c82aaf5622dfd5a3aa5260860687f21c1c88a3aed4e9490e0823fa346fae`. The same command limited to `app gradle scripts/release-apk.sh build.gradle.kts gradle.properties settings.gradle.kts gradlew gradlew.bat` yielded `e3c2bb4c75d3547cdc191579804f4516b704feeebf428df7b2a9f01367649ca3`.
- [Input manifest](M0-01A-inputs.sha256) covers 203 files, SHA-256 `6e46be2647a19b1acc22921053d20056240dc487c69deb30bd2b18f948dc725a`. It covers Gradle configuration and wrapper, release script, app source sets/tests/resources/manifests, ProGuard and Room exports. Five untracked Android inputs are present: `7.json`, `EntryTimePickerDialog.kt`, `ic_clock.xml`, `ic_expand_more.xml` and `ic_receipt.xml`. Working-tree executable modes are `0755` for `gradlew` and `0775` for `scripts/release-apk.sh`. Use machine-local SDK/cache configuration separately. Keep build outputs, credentials, signing material, local ledgers, backups and design references outside the snapshot.
- Intended variant is `:app:assembleRelease`, with R8 and resource shrinking, `org.mewlog.vehiclelog`, min API 26 and compile/target API 36. Source declares Room 7 and enables schema export. Release overrides `vehiclelogReleaseVersionCode` and `vehiclelogReleaseVersionName` must be supplied together when overriding defaults and apply only to release output. The script forwards the explicit pair and checks the packaged values. Allocate a new code after reconciling all supported same-ID origins and the distribution ledger. The defaults were inspected without allocating a code.
- The release variant sets `LOCAL_CLOUD_ENABLED=false` even if `vehiclelogLocalCloud=true`. That property is debug-only and defaults off. The main manifest disables platform backup and only the debug source manifest adds Internet permission. In the retained Room 6 and audit Room 7 builds, `android.permission.INTERNET` appears only in the debug APKs. M0-03 must inspect the exact merged and packaged candidate and verify the entry points.
- Pinned environment is Gradle 9.6.0, AGP 9.5.2, Kotlin 2.3.10, KSP 2.3.6, Room 2.8.4, JDK 25, SDK Platform 36 and Build Tools 36.0.0, with Java/Kotlin targeting JVM 17. Temurin 25.0.3 and the pinned SDK tools were present. PATH Java was Corretto 17.0.21.1. `bash scripts/release-apk.sh --check 6 0.4.0` passed with explicit JDK 25 and SDK paths. The same check rejected code `06`, code `2100000001` and version name `bad/name` with exit 1. This exercised preflight validation and left actual candidate packaging to M0-03.

Recreate the baseline in an isolated empty directory from the same content and file modes. Use the committed files plus the recorded dirty and untracked build inputs when assembling a handoff. A manifest is a checksum record, so the exact dirty source bytes must be retained separately if the worktree advances.

```bash
set -euo pipefail
export LC_ALL=C
scratch=$(mktemp -d)
git ls-files -z --cached --others --exclude-standard -- \
    app/src app/schemas app/build.gradle.kts app/proguard-rules.pro \
    gradle build.gradle.kts settings.gradle.kts gradle.properties gradlew gradlew.bat \
    scripts/release-apk.sh | sort -zu > "$scratch/paths"
xargs -0 sha256sum < "$scratch/paths" > "$scratch/inputs.sha256"
cmp docs/implementation/M0-01A-inputs.sha256 "$scratch/inputs.sha256"
mkdir "$scratch/source"
xargs -0 cp -p --parents --target-directory="$scratch/source" -- < "$scratch/paths"
(cd "$scratch/source" && sha256sum --strict --quiet -c ../inputs.sha256)
```

The clean copy verified all 203 entries. Inspection confirmed the Room 7 declaration and export, time picker and all three drawables in the copy. As the missing-input control, moving `ic_receipt.xml` out of the disposable copy made checksum verification fail. Restoring it passed. The observed audit copy's `app/src` and `app/schemas` also matched the current trees in `diff -qr`. That observation establishes those directory contents only. Historical Android suites had unresolved failures and were not rerun for this documentation slice. [QA rerun](../pre-launch-audit/deep-review/E-qa-performance.md)

## Acceptance and handoff

| Slice A criterion | Author check |
| --- | --- |
| Approved pilot and separately pending public decision | Met. O1 and O2 recorded with their authority boundaries. |
| Inventory observed origins, artifacts and lineage | Met. Includes the independently reproducible signature check for the found same-package APK, legacy reconstruction and historical checks, plus the distinct unsigned/debug and Room 7 inputs. |
| Reproducible source manifest and applicable version/variant checks | Met. Isolated snapshot hashes and missing-resource control passed. Release defaults and overrides were reconciled with available packaged history. Candidate build and device qualification remain later gates. |
| Assign unknowns and O3 fields | Met. Accountable owners and deadlines below. Independent PASS is pending. |

| Remaining decision or gap | Owner and deadline |
| --- | --- |
| Permanent package, supported legacy and same-package origins, private code-1 artifact provenance and whether it was distributed, any off-ledger codes, next code/name and approved signer | Product owner decides with release lead in M0-01B, before signing. If provenance remains incomplete, label the origin accordingly and agree on the supported fixture. |
| Signer custodian and deputy/recovery access, private custody recovery rehearsal, separate signing authorization | Product owner and release lead in M0-01B, before signing and G2. The public test certificate match leaves current key custody open. |
| Retained-source export/import plan for package change, populated same-package upgrade path, M3→M4 physical disposition | Product owner and release lead approve in M0-01B. Release lead and Android/QA verify the approved paths against exact APKs before G2. |
| New Room 7 signed artifact, release package and incident route | Release lead owns exact signed candidate evidence in M0-03 after prerequisites. Product owner names Persian support lead, deputy and stop authority under O7 before G3 and approves the private delivery route under O8. |
| Separate public scope | Product owner under O2 before public exposure planning decisions are finalized. |

**Review requested.** A separate reviewer should use the [review prompt](prompts/review.md), verify the 203-file source identity, recheck the artifact table and signer continuity, reproduce the omitted-resource failure, and confirm the O3 boundaries. Record reviewer/date, exact evidence fingerprint and disposition in the [ledger](09-progress-ledger.md). This critical slice requires an independent PASS for dependent acceptance. [Review protocol](06-independent-review-protocol.md)
