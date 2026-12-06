# Independent task review

Each completed task gets a separate reviewer agent using [the reusable prompt](prompts/review.md). The author supplies the card, source identity, actual diff or operational evidence, pre-change result, test output and limitations. Reviewer starts with the same baseline fingerprint and inspects actual code and evidence. Critical cards require a distinct reviewer and a **PASS** before dependent acceptance or gate closure. The implementation agent may record a self-check without approving the task.

| Decision | Meaning | Progress |
| --- | --- | --- |
| PASS | Criteria were independently verified, applicable required evidence is present, and no blocking regression remains. | Record identity and scope. Gate owners still sign the release conditions. |
| CONDITIONAL PASS | A bounded gap remains. Reviewer specifies exact remaining action, impact, accountable owner, required proof and due condition. | Critical tasks and applicable gates remain open. A standard task may hand off disjoint work with the gap explicitly recorded. |
| FAIL | Evidence is missing for a mandatory outcome, a regression is observed, the diff is out of scope, or sign-off inputs cannot be reconciled. | Keep task open and re-review changed work. |

If a critical card is sliced, review each slice before its dependent integration and issue a final card decision once all mandatory slices pass. A conditional task can close as reviewed untriggered when its documented trigger was independently checked. Preserve prior decisions and reopen review if covered code, inputs, test meaning or artifact changes. [Critical flags by task](04-task-registry.md)
