# Task registry

Each executable prompt retains its audit finding IDs, acceptance criteria, checks and source links. Classification names the first stage this plan needs the task for. Conditional work triggers only as specified in the graph. Effort is planning judgment, excluding waits and observation windows. Board task IDs are distinct from historical milestone labels in [PLANS.md](../../PLANS.md).

| Task | Classification | Reasoning | Review | Focused days | Direct prerequisites | Gates | Audit findings |
| --- | --- | --- | --- | --- | --- | --- | --- |
| [M0-01 · Record offline pilot approval and candidate lineage](prompts/M0-01.md) | Required for internal testing | High | Critical | 0.5–1 | — | G0 G1 G2 G3 | BR-01, BR-02, QA-01, D4, A/P0.1 |
| [M0-02 · Restore meaningful Android release tests](prompts/M0-02.md) | Required for internal testing | High | Critical | 1–2 per group | — | G0 G1 | QA-02, C7, E failure analysis |
| [M1-01 · Make displayed consumption trustworthy](prompts/M1-01.md) | Required for closed alpha | High | Critical | 0.5–1 / 1–2 per analytics slice | M0-01A | G1 | DI-02, C3, D1, E1 |
| [M1-02 · Reconcile exact history totals](prompts/M1-02.md) | Required for closed alpha | High | Critical | 0.5–1 | M0-01A | G1 | D2, E2 |
| [M1-03 · Validate policy and reminder together](prompts/M1-03.md) | Required for closed alpha | High | Critical | 1–2 | M0-01A | G1 G2 | D6, E5 |
| [M1-04 · Recover interrupted picker and restore journeys](prompts/M1-04.md) | Required for closed alpha | Expert | Critical | 1–2 per slice | M1-05A | G1 G2 | C1, B/recovery, E interruption |
| [M1-05 · Prove file capacity and retain a recoverable copy](prompts/M1-05.md) | Required for closed alpha | Expert | Critical | 1–2 per slice | M1-03 | G1 G2 G3 | DI-01, C9, D/manual backup, B19–24, board N1/N3 |
| [M1-06 · Distinguish Home read failure from an empty ledger](prompts/M1-06.md) | Required for closed alpha | High | Critical | 1–2 | M0-01A | G1 | AR-01, C2, E low storage |
| [M1-07 · Verify reminder redelivery across edits and restarts](prompts/M1-07.md) | Required for closed alpha | Expert | Critical | 1–2 per slice | M1-03 | G1 G2 | C4, E notification, D/reminder recurrence |
| [M1-08 · Qualify historical database creation paths](prompts/M1-08.md) | Required for closed alpha | Expert | Critical | 1–2 per origin family | M0-01A | G1 G2 | QA-01, C7, D3, E3 |
| [M2-01 · Make payment entry and units understandable](prompts/M2-01.md) | Required for closed alpha | Medium | Critical | 1–2 / 1–2 per capture slice | M0-01A | G1 G3 | A/P1.1, A/P1.2, B/fuel, B/insurance, PM-01 |
| [M2-01B · Capture total-only fuel with optional details](prompts/M2-01.md#m2-01b--total-only-fuel-capture-and-progressive-entry) | Approved follow-up for closed alpha | Expert | Critical | 2–5 across slices | M2-01 M1-01 M1-03 M1-05A contract review | G1 G2 G3 | A/P1.1, B/fuel, DI-02, PM-01 |
| [M2-02 · Describe recorded spending and recovery honestly](prompts/M2-02.md) | Required for closed alpha | Low | Standard | 0.5–1 | M1-02 M1-05 M2-01 | G1 G3 | BR-02, B/report, B/settings, A/P0.1, board N1 |
| [M3-01 · Test stale selection and editor completions](prompts/M3-01.md) | Required for closed alpha | High | Critical | 0.5–1 diagnosis / 1–2 fix | M1-06 | G1 if reproduced | C6, D/concurrent edits, C10 |
| [M5-01 · Restore independent access to Home and core forms](prompts/M5-01.md) | Required for closed alpha | High | Critical | 1–2 per slice | M1-01 M1-04 M1-06 M2-01 M2-02 | G1 G3 | UX-01, E6, B/Home, B/accessibility |
| [M0-03 · Freeze, sign and qualify the release candidate](prompts/M0-03.md) | Required for closed alpha | Expert | Critical | 1–2 per verification path | M0-01B M0-02 M1-01 M1-02 M1-03 M1-04 M1-05 M1-06 M1-07 M1-08 M2-01 M2-01B M2-02 M3-01 M5-01 | G1 G2 | QA-01, QA-02, BR-01, D4, C7, A/P0.2 |
| [M4-01 · Baseline signed-device performance](prompts/M4-01.md) | Required for closed alpha | High | Critical | 1–2 per device | M0-03 | G3 | PF-01, C8, E performance |
| [M4-02 · Optimize only an attributed bottleneck](prompts/M4-02.md) | Required for closed alpha | High | Critical | 1–2 per bottleneck | M4-01 M1-01 | G3 if budget missed | PF-01, C8, C10 |
| [M6-01 · Open a supported closed alpha](prompts/M6-01.md) | Required for closed alpha | Medium | Critical | 1–2 prep and 1–2 readout | M4-01 M0-03 M4-02* | G3 G4 | PM-01, BR-01, A/P1.3, board N2 |
| [M6-02 · Measure repeated use and decisions](prompts/M6-02.md) | Required for closed beta | Medium | Standard | 1–2 setup and 1–2 readout | M6-01 | G4 G5 | PM-01, A/P1.3, BR-01 |
| [M7-01 · Qualify Bazaar identity, support and delivery](prompts/M7-01.md) | Required for public release | High | Critical | 1–2 per channel slice | M0-03 (qualification) M6-02 (exposure) | G5 G6 | BR-01, BR-02, A/P2.1, E release lint |
| [M7-02 · Run public beta and decide production exposure](prompts/M7-02.md) | Required for public release | High | Critical | 1–2 per rollout/readout slice | M7-01 M6-02 M8-04* | G5 G6 | PM-01, BR-01, QA-01, board N2 |
| [M8-01 · Test paid demand after retained value](prompts/M8-01.md) | Optional post-launch improvement | Low | Standard | 0.5–1 | M6-02 | — | A/P2.2, PM-01 |
| [M8-02 · Reconcile snapshot formats end to end](prompts/M8-02.md) | Deferred cloud functionality | Expert | Critical | 1–2 per contract slice | M0-01A M1-03 M1-05 | G-C | DI-03, C5, D5, E4 |
| [M8-03 · Implement account deletion and durable reconciliation](prompts/M8-03.md) | Deferred cloud functionality | Expert | Critical | 1–2 per service/client slice | M8-02 | G-C | BR-02, D/cloud lifecycle, DI-03 |
| [M8-04 · Qualify operated cloud recovery](prompts/M8-04.md) | Deferred cloud functionality | Expert | Critical | 1–2 per drill | M8-03 | G-C | BR-02, D/cloud gates, A/P0.1 |

Low is routine and bounded. Medium needs cross-screen or operational judgment. High spans asynchronous, correctness or release constraints. Expert covers transactions, historical compatibility, interruptions, signing or operated recovery. Critical tasks require an independent **ENGINEERING PASS** per [review protocol](06-independent-review-protocol.md) to unblock dependent engineering work, while physical/signed **RELEASE QUALIFIED** checks are consolidated at `M0-03` ([RC qualification checklist](13-release-candidate-qualification.md)) before closing `G1`/`G2`/`G3`.

M4-02 is conditional on a measured miss. M3-01 requires diagnosis before alpha, with a fix conditional on reachability and impact. M2-01 requires unit clarity for alpha. O4 selects total-only capture for the pilot, with prerequisites (`M1-01`, `M2-01`, `M1-03`, `M1-05A` `ENGINEERING PASS` and schema/backup contract review) under M2-01B. M7-01 may research channel requirements early. G-C and the cloud tasks apply to a later track only if that scope requires cloud.
