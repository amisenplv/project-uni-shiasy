# Agent implementation protocol

Use one board task and a named slice as the unit of work. Confirm project milestone authorization, predecessor evidence and decisions for that slice before implementation.

1. Read the task card, original finding and cited evidence. Record which observation is a source risk, deterministic reproduction, historical result or device gate.
2. Inspect the current implementation, tests, manifests and Git state. Report likely files, expected behavior and checks before editing. Keep unrelated work and untracked inputs intact.
3. Reproduce the exact failure boundary using synthetic data where possible. Record fixture, steps, expected/actual outcomes and reachability. When blocked, document the missing input and closest valid check.
4. Establish a pre-change baseline, including already red tests and environmental errors. Record revision, input fingerprint, tools, variant, fixture and commands.
5. Add a targeted regression with durable domain or persistence assertions and confirm it observes the issue before the fix where feasible. For a planning or operations card, create a reproducible evidence checklist and exercise its failure case with an approved staff fixture.
6. Implement the smallest correct change. Keep writes and transactions outside Compose. Check failure midway, retry, concurrency, historical data and offline operation.
7. Run targeted tests and retain actual output. Record failure or skip reasons with affected scope.
8. Run the relevant broader checks in [the test strategy](07-testing-strategy.md). Keep debug, emulator, physical and signed evidence distinct. Defer physical-device, signed-APK, and spoken TalkBack checks to [the RC qualification checklist](13-release-candidate-qualification.md) (`M0-03`) unless a non-deferrable physical exception applies.
9. Review the final diff and account for generated schema changes, files, manifests, approved dependencies and any unrelated modifications.
10. Report outcomes with repro, tests, unresolved limits, risk and the next accountable owner. Request independent review for **Engineering Acceptance** using the [review prompt](prompts/review.md).
11. Update the [progress ledger](09-progress-ledger.md), relevant gate evidence and [PLANS.md](../../PLANS.md). Record independent disposition (`ENGINEERING PASS` / `RELEASE QUALIFICATION PENDING` / `RELEASE QUALIFIED`) and the exact revision or diff it covers.
12. Request approval before committing or pushing. Signing, dependency additions, provisioning, external messages or publication, participant contact, real-data handling and destructive changes also require applicable authority.

Preserve rows, links, legacy fields and exact stored integer rials. Verify amount parsing and rounding at existing boundaries, use exact intermediate arithmetic for aggregates, and preserve “unpriced” and “unknown” states. Exercise supported historical Room origins and backup bytes, compare rows, IDs, nullable fields and foreign-key integrity, and retain the original data on unavailable storage or failed open/migration/restore. Keep credentials and real backup contents out of tests, logs and evidence packets.
