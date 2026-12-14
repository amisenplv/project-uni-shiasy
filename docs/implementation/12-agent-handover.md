# Agent handover

## Current baseline

Planning inspected the dirty branch `codex/farmoon-latest` on 5 December 2026 at `e66b817a460354c6a7d469bc5928a203487bc0c3`. The original tracked binary diff SHA-256 before planning edits was `a9162380942224ed1e01d823dd10041834a6781d816333b0736ccabe40a0d3b4`. The untracked Room 7 export SHA-256 was `bbd4f05f3194dea9a1a76dd003fc0c136136ae61691245c919a0a3feb4b3b4f5`. Both digests match the board record for those inputs. A separate scoped manifest captures the other untracked build inputs.

- The current Gradle defaults specify `org.mewlog.vehiclelog`, code 6, `0.4.0`, min API 26 and target API 36. Room source declares v7. The board reports an older code-6 artifact using v6, so use immutable fingerprints for identity. Release version overrides belong to the approved candidate plan.
- The pilot's release path uses the existing debug-only cloud flag boundary. Main source disables platform backup and the debug manifest declares INTERNET. Inspect the merged and packaged release manifest and entry points during M0-03.
- Historical Redmi Note 9S/API 31 signed M4→RC5 used `org.amirariana.vehiclelog`. M3→M4 remains open. An Android package change requires retained-source file transfer; same-ID update and data transfer each need their own evidence.
- Historical audit Android suites were red. Current planning ran no Android, server, instrumentation, signing, physical, participant or store checks. The default java observed was 17, and a JDK 25 candidate is installed under the local Gradle JDK cache. Android platform-tools were present. Hardware, signer access, harness/cache readiness and real network routes remain to be verified for the candidate.

[Source evidence](../pre-launch-audit/final/02-consolidated-findings.md) · [Historical release identities](../delivery/ANDROID_RELEASE.md) · [Toolchain setup](../delivery/ANDROID_SETUP.md)

## Restart procedure

1. Read [start here](00-start-here.md), AGENTS.md, README.md and PLANS.md. Check Git status and nested instructions. Recompute tracked and scoped untracked input hashes. Include actual source/schema/Gradle/wrapper/build flags and applicable resources, especially the pre-existing untracked time picker, drawables and Room 7 schema. Exclude credentials, real ledgers and keys.
2. Pick the first eligible task and claim a narrow slice in the [ledger](09-progress-ledger.md). Confirm dependency evidence and authorization. Read the original prompt and reconciled finding; use the [refined prompt](04-task-registry.md) for current scope and dependencies.
3. Document affected files, run baseline and regression checks, and follow the [agent protocol](05-agent-implementation-protocol.md). Preserve local work and original fixtures. Use a reproducible isolated snapshot when preparing a release.
4. Link the actual diff, source fingerprint and sanitized results for [independent review](06-independent-review-protocol.md) (`ENGINEERING PASS` unblocks dependent engineering tasks; physical/signed checks are consolidated in [the RC qualification checklist](13-release-candidate-qualification.md) at `M0-03` unless a non-deferrable exception applies). A new candidate or qualified delivery path gets a new identity and matching gate evidence. Leave expired or missing observations open.
