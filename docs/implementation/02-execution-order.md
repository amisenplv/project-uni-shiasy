# Recommended execution order

| Order | Deliverable | Execution and parallel work |
| --- | --- | --- |
| 1 | M0-01A and M0-02 start | First record scope and inventory the candidate, origins and build inputs. In parallel, build the synthetic Android failure matrix. Start owner decisions and hardware reservation early. |
| 2 | M1 arithmetic/data foundations | Start M1-01 consumption, M1-02 exact History and subtotal audit, M1-03 policy import, M1-06 Home reads, M1-08 migration fixtures, and M2-01 unit clarification. Parallelize disjoint changes or analysis. Sequence changes to the same files per the graph. |
| 3 | M1 recovery/reminders and M3 diagnosis | After M1-03 `ENGINEERING PASS`, run M1-05A envelope and provider contract and M1-07 reminder consistency. M1-04 picker lifecycle follows M1-05A `ENGINEERING PASS`. Integrate M1-05B and M1-04 serially for shared files. M3-01 follows M1-06. Fix reachable integrity failures before freeze. Start M2-01B production implementation after its `ENGINEERING PASS` prerequisites (`M1-01`, `M2-01`, `M1-03`, `M1-05A`) and schema/backup contract review, and coordinate storage and recovery changes before M0-03. |
| 4 | Integrated core access | Complete M2-02 honest reporting/backup copy and M5-01 Home reachability, forms and accessibility. Finish M0-02 test repairs and route every product defect to closure. Complete M0-01B signing and origin decisions. |
| 5 | M0-03 then M4-01 | Freeze the input set. Verify integrated Android suites and release lint for G1, then execute the consolidated physical/signed [RC qualification checklist](13-release-candidate-qualification.md) on both physical device bands for G1/G2 (`RELEASE QUALIFIED`). Time the same candidate afterward (`M4-01`). A core performance miss triggers M4-02, then a fresh M0-03/M4-01 pass. |
| 6 | M6-01 → G4 → M6-02 | Prepare support, approvals and delivery while candidate checks run. G3 opens alpha only after audited technical and operational evidence. Run the 5–10 person alpha, qualify the forward update and obtain G4 for beta. Expand toward 40–60 and collect per-driver 28-day evidence. |
| 7 | M7-01 → G5 → M7-02 → G6 | Read-only channel research can start early. Close account-specific verification, decide public scope and apply G-C if cloud remains in scope. Run only the separately authorized public beta, then obtain production decision and channel acceptance. |
| 8 | M8 branches | M8-01 optional paid-demand research after M6-02 and separate permission. M8-02 → M8-03 → M8-04 only with applicable approvals. Pull the cloud chain forward before the first external stage whose promise includes cloud. |

## Planning estimates

Ranges are provisional focused engineer-days across tasks in each board milestone. Parallel work may reduce elapsed time. Hardware, signing access, participants, soak time, channel review and other waits add calendar time.

| Board milestone | Complexity | Baseline effort |
| --- | --- | --- |
| M0 identity, test triage, freeze and qualification | Expert | 8–16 days including separate failure groups and physical paths |
| M1 data integrity, recovery and reminders | Expert | 12–25 days with independent slices and representative origins. Format expansion adds separate effort. |
| M2 units and clear report/recovery copy | Medium | 2–4 days. An approved total-only capture follow-up adds 2–5. |
| M3 stale-selection diagnosis | High | 0.5–1 day, plus 1–2 if a fix is needed |
| M5 core access | High | 2–4 days across Home and forms/recovery |
| M4 measurement and conditional tuning | High | 2–4 days baseline, plus 1–2 per bottleneck and requalification |
| M6 alpha and closed beta operation | Medium | 4–8 focused days for setup/readouts, plus alpha and at least 28 days per beta participant |
| M7 public channel and staged exposure | High | 4–8 focused days plus store and exposure time |
| M8 optional research and deferred service | Expert for service | 0.5–1 day optional research. Roughly 9–18 days for scoped cloud slices, plus approval, operations and drills. |

Aim for 0.5–2 days per implementation slice. Check integration after each shared boundary lands. Keep independent review and externally timed drills on the schedule. [Task-level effort and review](04-task-registry.md)
