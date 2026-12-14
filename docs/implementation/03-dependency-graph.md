# Dependencies and integration points

Arrows mean **Engineering Acceptance** (`ENGINEERING PASS`) flows forward to unblock dependent engineering tasks. **Release Qualification** (`RELEASE QUALIFIED`) for physical-device, signed-APK, and TalkBack checks is consolidated at `M0-03` ([RC qualification checklist](13-release-candidate-qualification.md)) unless a non-deferrable physical exception applies. The registry lists direct predecessors. Conditional branches in the graph represent evidence decisions.

```mermaid
flowchart TD
    A["M0-01A Scope and input inventory"] --> F["M1-01/02/03/06/08 and M2-01"]
    A --> B["M0-01B Signer and supported origins"]
    T["M0-02 Android triage"] --> Z["M0-03 Candidate G1/G2"]
    F --> R["M1-03 then M1-05A envelope"]
    F --> Q["M1-01 and parent M2-01 review"]
    Q --> V["M2-01B total-only fuel"]
    R --> V
    V --> Z
    R --> P["M1-04 and M1-05B, serialize shared changes"]
    F --> D["M1-03 then M1-07 reminders"]
    F --> S["M1-06 then M3-01 diagnosis and fix if reached"]
    F --> U["M2-02 copy then M5-01 core access"]
    P --> U
    B --> Z
    F --> Z
    U --> Z
    D --> Z
    S --> Z
    Z --> M["M4-01 signed performance"]
    M -->|Core miss| O["M4-02 attributed fix"]
    O -->|New candidate| Z
    M -->|Core budgets pass| H["G3 then M6-01 alpha"]
    H --> I["G4 then M6-02 closed beta"]
    I --> J["M7-01 final channel eligibility"]
    J --> K["G5 then M7-02 public beta"]
    K --> L["G6 production"]
    I --> N["M8-01 optional research"]
    R --> C["M8-02 cloud contract, O9 and M1-05 required"]
    C --> E["M8-03 deletion and restore reconciliation"]
    E --> G["M8-04 operations and G-C"]
    G -->|If public scope retains cloud| J
```

## Rules for parallel work

- **M0-01A** records scope, source and known test origins and can close with O3 fields explicitly open. **M0-01B** closes signing decisions and must precede signing. Synthetic M0-02 diagnosis can start under G0. Milestone implementation still follows PLANS.md approvals.
- **M1-05A** is the backup provider, limits and transaction contract. **M1-05B** ships the approved safety/freshness implementation. M1-04 can start after M1-05A `ENGINEERING PASS`. Serialize M1-04, M1-05B and any M1-07 changes sharing BackupRepository or BackupSettings files. Review the integrated restore flow after all three.
- **M2-01B** is approved under O4. Synthetic fixtures and the standalone prototype can run under G0. Production changes follow `ENGINEERING PASS` on M1-01, parent M2-01, M1-03, and M1-05A contract review. Review schema and backup changes before implementation. Serialize shared restore writes with M1-04/M1-05B/M1-07. M0-03 qualifies the integrated candidate (`RELEASE QUALIFIED`) with G1/G2 physical/signed evidence before M4-01 and G3.
- Money tests, guarded migration-fixture discovery, independent Android test inventory, profile plans and copy drafting can run alongside disjoint code. Sequence writes touching HomeScreen, LedgerScreen, shared strings, repository or DAO files. Coordinate conflicting test edits with M0-02. Baseline test fixes against the pre-change behavior before adjusting the assertions for authorized behavior changes.
- M1-08 can start with provisional origins. Reconcile the approved same-ID, cross-ID and historical matrix with M0-01B before candidate qualification. Keep the independent physical protocols for these paths in [the RC qualification checklist](13-release-candidate-qualification.md).
- **M3-01** is an alpha diagnosis prerequisite. A reachable safety regression requires a reviewed fix. A reviewed negative reproduction closes the prerequisite with recorded limits and moves residual speculative cleanup off the alpha path.
- **M4-02*** triggers only after a budget miss. Its repeat goes through M0-03 on a new artifact, then M4-01. Treat each release candidate as a separate run through the graph.
- **M8-04*** and G-C apply before public exposure only if the approved public scope includes cloud. Rerun affected Android gates and M4 for the cloud-enabled artifact. If O2 approves an offline public scope, leave the cloud chain deferred.
- M6-01 readiness prep can run before G3 using staff and synthetic data. Recruiting/opening alpha follows G3. M6-02 enrollment follows a completed alpha readout and G4. Channel research can overlap the cohort. Public exposure requires the closed-beta readout and G5.

[Full prerequisites and gate IDs](04-task-registry.md) · [Original audit roadmap](../pre-launch-audit/final/05-implementation-roadmap.md)
