# Prioritized implementation backlog

Each linked card is the complete implementation prompt, including source IDs, rationale, scope, exclusions, files, predecessors, acceptance criteria, checks and definition of done. Read the cards in dependency order. P0 can block the specified branch; P1 is required for its named gate; P2/P3 require reproduction, measurement or subsequent investment. S is a focused half-day to day, M typically one to two focused days per slice, L multiple separately approved slices. Waiting for hardware, a cohort or a store review adds calendar time.

| Task and prompt | Finding IDs | Required before starting | Launch class · priority · complexity | Accountable |
|---|---|---|---|---|
| [M0-01 · Ratify scope and candidate lineage](implementation-prompts/M0-01.md) | BR-01, BR-02, QA-01, D4, A/P0.1 | None | Mandatory · P0 · S | Product owner and release lead |
| [M0-02 · Restore meaningful Android release tests](implementation-prompts/M0-02.md) | QA-02, C7, E failure analysis | None for synthetic triage | Mandatory · P0 · M | Android QA |
| [M1-01 · Make displayed consumption trustworthy](implementation-prompts/M1-01.md) | DI-02, C3, D1, E1 | M0-01 | Mandatory outcome · P0 · M | Android domain lead |
| [M1-02 · Reconcile exact history totals](implementation-prompts/M1-02.md) | D2, E2 | M0-01 | Mandatory · P0 · S | Android domain lead |
| [M1-03 · Validate policy and reminder together](implementation-prompts/M1-03.md) | D6, E5 | M0-01 | Mandatory · P0 · M | Data lead |
| [M1-04 · Recover interrupted picker and restore journeys](implementation-prompts/M1-04.md) | C1, B/recovery, E interruption | M0-01 | Mandatory · P0 · M | Android reliability lead |
| [M1-05 · Prove file capacity and retain a recoverable copy](implementation-prompts/M1-05.md) | DI-01, C9, D/manual backup, B19–24, board N1/N3 | M0-01 | Mandatory · P0 · M | Data and support leads |
| [M1-06 · Distinguish Home read failure from an empty ledger](implementation-prompts/M1-06.md) | AR-01, C2, E low storage | M0-01 | Mandatory · P0 · M | Android reliability lead |
| [M1-07 · Verify reminder redelivery across edits and restarts](implementation-prompts/M1-07.md) | C4, E notification, D/reminder recurrence | M0-01 | Mandatory for enabled notifications · P0 · M | Android reliability lead |
| [M1-08 · Qualify historical database creation paths](implementation-prompts/M1-08.md) | QA-01, C7, D3, E3 | M0-01 | Mandatory · P0 · M | Database lead |
| [M2-01 · Make payment entry and units understandable](implementation-prompts/M2-01.md) | A/P1.1, A/P1.2, B/fuel, B/insurance, PM-01 | M0-01 | Mandatory unit clarity; conditional capture change · P1 · M | Product and Android leads |
| [M2-02 · Describe recorded spending and recovery honestly](implementation-prompts/M2-02.md) | BR-02, B/report, B/settings, A/P0.1, board N1 | M0-01 | Mandatory · P1 · S | Product and support leads |
| [M3-01 · Test stale selection and editor completions](implementation-prompts/M3-01.md) | C6, D/concurrent edits, C10 | M1-06 | Conditional · P2 · S | Android lead |
| [M4-01 · Baseline signed-device performance](implementation-prompts/M4-01.md) | PF-01, C8, E performance | M0-03 | Mandatory baseline · P1 · M | Performance QA |
| [M4-02 · Optimize only an attributed bottleneck](implementation-prompts/M4-02.md) | PF-01, C8, C10 | M4-01, M1-01 | Conditional on missed budget · P1 · M | Android performance lead |
| [M5-01 · Restore independent access to Home and core forms](implementation-prompts/M5-01.md) | UX-01, E6, B/Home, B/accessibility | M2-01, M2-02 | Mandatory · P1 · M | Android UI and accessibility QA |
| [M0-03 · Freeze, sign and qualify the release candidate](implementation-prompts/M0-03.md) | QA-01, QA-02, BR-01, D4, C7, A/P0.2 | M0-01, M0-02, M1-01 through M1-08, M2-01, M2-02, M5-01 | Mandatory · P0 · M per device/path | Release lead |
| [M6-01 · Open a supported closed alpha](implementation-prompts/M6-01.md) | PM-01, BR-01, A/P1.3, board N2 | M4-01, M0-03 | Mandatory · P1 · M | Pilot and support leads |
| [M6-02 · Measure repeated use and decisions](implementation-prompts/M6-02.md) | PM-01, A/P1.3, BR-01 | M6-01 | Mandatory · P1 · M analysis plus four weeks observation | Product lead |
| [M7-01 · Qualify Bazaar identity, support and delivery](implementation-prompts/M7-01.md) | BR-01, BR-02, A/P2.1, E release lint | M0-03; M6-02 before public exposure | Mandatory for public · P0 · M | Channel owner |
| [M7-02 · Run public beta and decide production exposure](implementation-prompts/M7-02.md) | PM-01, BR-01, QA-01, board N2 | M7-01, M6-02 | Mandatory for production · P0 · M | Product owner and incident lead |
| [M8-01 · Test paid demand after retained value](implementation-prompts/M8-01.md) | A/P2.2, PM-01 | M6-02 | Optional · P3 · S | Product lead |
| [M8-02 · Reconcile snapshot formats end to end](implementation-prompts/M8-02.md) | DI-03, C5, D5, E4 | M0-01, M1-03; explicit cloud development approval | Cloud mandatory · P0 on cloud path · M | Android and backend leads |
| [M8-03 · Implement account deletion and durable reconciliation](implementation-prompts/M8-03.md) | BR-02, D/cloud lifecycle, DI-03 | M8-02; owner approves deletion contract | Cloud mandatory · P0 on cloud path · M per slice | Backend and privacy leads |
| [M8-04 · Qualify operated cloud recovery](implementation-prompts/M8-04.md) | BR-02, D/cloud gates, A/P0.1 | M8-03; separately approved staging, budget and custody | Cloud mandatory · P0 on cloud path · L staged drills | Service operator and release lead |


**Funding order.** Fund correctness, recovery and a verifiable update ahead of convenience features. Protect the measurement and support budget. A reachable stale edit or failed performance budget moves its conditional card onto the critical path. Suppressing fuel analytics can release that time for restore testing. Staff and escalate each gate according to the [roadmap](05-implementation-roadmap.md). A public decision to retain cloud accelerates the cloud branch; it does not accelerate the optional paid-statement experiment.
