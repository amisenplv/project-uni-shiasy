# Independent task review

Each completed task gets a separate reviewer agent using [the reusable prompt](prompts/review.md). The author supplies the card, source identity, actual diff or operational evidence, pre-change result, test output and limitations. Reviewer starts with the same baseline fingerprint and inspects actual code and evidence. Critical cards require a distinct reviewer and an independent **PASS** / **ENGINEERING PASS** before dependent acceptance or gate closure. The implementation agent may record a self-check without approving the task.

## Task status model

Track **Engineering Acceptance** and **Release Qualification** separately using these distinct statuses:

| Status | Meaning |
| --- | --- |
| `NOT STARTED` | Task has not been claimed or started. |
| `BLOCKED` | Blocked by an unmet predecessor `ENGINEERING PASS`, missing owner decision, or unresolved blocker. |
| `IN PROGRESS` | Active implementation or investigation is underway. |
| `READY FOR INDEPENDENT REVIEW` | Implementation, reproduction, tests, build/lint, and scoped diff are complete and submitted for separate review. |
| `ENGINEERING PASS` | Independent reviewer verified all task-level engineering criteria (source, reproduction, focused/broader tests, emulator/build/lint, data compatibility, scoped diff) with no unresolved implementation blocker. Unblocks dependent engineering tasks; does **not** authorize release. |
| `ENGINEERING FAIL` | Unresolved implementation defect, unmet engineering criterion, missing reproduction, out-of-scope diff, or unverified regression. Keeps task and dependent work blocked. |
| `RELEASE QUALIFICATION PENDING` | Task achieved `ENGINEERING PASS`, with physical/signed/TalkBack checks traced to the consolidated [Release Candidate qualification checklist](13-release-candidate-qualification.md) (`M0-03`). |
| `RELEASE QUALIFIED` | All deferred physical, signed-APK, and hardware-in-the-loop checks for the frozen candidate have passed and are traced to exact RC identity and gates. |

## Review decisions and gap classification

| Decision | Meaning | Progress |
| --- | --- | --- |
| PASS / ENGINEERING PASS | Task-level engineering criteria were independently verified and no implementation blocker remains (any deferred physical/signed/TalkBack checks are Category C only and traced to `13-release-candidate-qualification.md`). | Unblocks dependent engineering tasks. Gate owners still require `RELEASE QUALIFIED` before closing `G1`/`G2`/`G3`. |
| CONDITIONAL PASS | A bounded gap remains. Reviewer classifies each gap as **(A)** unresolved implementation defect, **(B)** unmet engineering acceptance criterion, or **(C)** deferred integrated release qualification requirement, and specifies owner, proof, and due condition. | If Category A or B exists, dependent work and gates remain open. If **only Category C** remains, a documented independent reassessment may grant `ENGINEERING PASS` + `RELEASE QUALIFICATION PENDING` while preserving the original `CONDITIONAL PASS` record. |
| FAIL / ENGINEERING FAIL | Evidence is missing for a mandatory engineering outcome, a regression is observed, the diff is out of scope, or sign-off inputs cannot be reconciled. | Keep task open and re-review changed work. |

Physical verification **cannot** be deferred as Category C when required to establish the correctness or safety of the implementation itself (hardware-specific defects, platform behavior not reproducible on emulator, critical data-loss/migration/recovery/notification failures requiring physical reproduction, or unresolved accessibility defects requiring real assistive technology).

If a critical card is sliced, review each slice before its dependent integration and issue a final card decision once all mandatory slices pass. A conditional task can close as reviewed untriggered when its documented trigger was independently checked. Preserve prior decisions and reopen review if covered code, inputs, test meaning or artifact changes. [Critical flags by task](04-task-registry.md)
