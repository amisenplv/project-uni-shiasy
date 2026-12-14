# Farmoon implementation readiness

**First task** — [M0-01A, record the offline pilot approval and inventory candidate lineage](prompts/M0-01.md). Use the current working tree and release records to produce the origin/artifact table and candidate input manifest. Record unknowns with an owner. This slice is document and inspection work. [M0-02](prompts/M0-02.md) synthetic test diagnosis can start in parallel.

**Release status** — G0 permits internal synthetic testing under its controls. Closed alpha, closed beta and public release remain on hold. The owner approved the free offline pilot scope. Each milestone, signing, distribution and exposure retains its applicable approval and verification requirements. [Approved scope](01-approved-pilot-scope.md) · [Gate tracker](08-release-gate-tracker.md)

## How to pick up work

1. Read [AGENTS.md](../../AGENTS.md), [README.md](../../README.md), [PLANS.md](../../PLANS.md) and the [handover](12-agent-handover.md). Board task IDs and the historical development milestones use different numbering.
2. Select a card from the [execution order](02-execution-order.md), check its [dependencies](03-dependency-graph.md) and [human decisions](11-human-decisions.md), and claim it in the [ledger](09-progress-ledger.md).
3. Read the card's original audit evidence and inspect actual source. Follow the [implementation protocol](05-agent-implementation-protocol.md) and [testing strategy](07-testing-strategy.md).
4. Submit the diff and evidence to a separate agent using the [review prompt](prompts/review.md). Record the decision and update PLANS.md as required. Close the relevant gate with its accountable reviewer.

The [task registry](04-task-registry.md) indexes the 25 parent cards and the approved M2-01B follow-up. The [deferred cloud backlog](10-deferred-cloud-backlog.md) carries the work forward if the owner authorizes it.
