# Cross-audit validation

| Question | Independent check | Decision |
|---|---|---|
| Can a passing calculation suite certify the dashboard? | Direct compiled-code probe returned 5.0 for a 10.0 interval. Source tests cover consecutive full tanks and insufficient boundaries. | DI-02 overrides suite-level assurance. Include mixed fills in QA and benchmarks. |
| Is the empty home state evidence of an empty DB? | DAO read errors become empty lists and the screen uses the empty message. Restore checks emptiness independently in Room. | AR-01 is presentation/data trust, with no demonstrated deletion. |
| Will a history LIMIT fix dashboard performance? | Home uses the same rows for recent activity and weighted consumption. Host EXPLAIN shows indexing plus a partial sort. | Benchmark on hardware after establishing correct consumption. |
| Does M5 recovery qualify the offline product? | Local transactions and file limits differ from server strict-field validation. A synthetic contract probe rejected the additional vehicle field. | DI-01 gates recovery claims. DI-03 gates cloud separately. |
| Does code 6 identify the APK tested on Redmi? | Retained unsigned candidate SHA-256 starts 0b26f722, local unsigned output 60b25a41. Redmi cold launch was debug. | Bind all future acceptance evidence to path, hash, package and signer. |
| Does the historical visual finding still reproduce? | Inspected retained 320dp screenshot and a fresh 360dp emulator render with a test font override. No physical device attached. | Carry UX-01 as a candidate recheck, with no assertion of a current overlap. |
| Does competitor overlap validate demand? | Vendors document competing features. Project metrics contain hypotheses and thresholds. | PM-01 stays open pending local drivers and repeat behavior. |

One reviewer performed these checks from several disciplines. Independent prompts enable replication. No human panel, customer interview or external certification was conducted.

**Scope reconciliation.** The offline Android path can be technically assessed on its own. The approved public scope currently requires operational cloud recovery. BR-02 prevents using an offline pass to authorize a public release or real-data recruitment. DI-03 affects that public gate while the current scope stands.
