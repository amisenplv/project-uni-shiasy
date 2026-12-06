# Farmoon · independent product strategy review
5 December 2026 · Decision for the product owner

## 1. Investment decision

Fund a small test of one promise: **while parked, record what you paid, then see where this vehicle’s money went this Persian month.** Hold public distribution and additional automotive tools. The best prospective customer is an owner-driver who personally pays the bills and already tries to reconstruct them. A driver whose main question is “what did I earn this shift?” needs income and work-distance data. A driver who only needs an oil-change alert can already set one with less setup.

The present product earns a pilot because it connects a payment to a retrievable history and Jalali total without an account. It has yet to earn a business. Its default fuel workflow asks for information beyond the payment, the benefit of aggregation arrives late, and even an accurate sum can mislead after missed entries. The first test is whether drivers can make a better spending or maintenance decision for less effort than their current method. Four weeks of dutiful data entry alone would be a weak reason to invest.

**Evidence boundary.** Reviewed the supplied audit series and prompts as leads, the working tree at base commit `e66b817` with pre-existing edits, retained screen captures, product records, and public competitor materials. This is a source and visual walkthrough. No new APK run, driver interview, competitor installation, price survey or Bazaar console inspection took place. Historical RC5 device evidence concerns an earlier artifact. Prior findings about calculation, restore and release failures are items to recheck on a named candidate. [Prior audit](../09-executive-summary.md) · [Project and artifact history](../../../README.md) · [Scope](../../product/MVP_SCOPE.md)

## 2. Audience, jobs and reasons to return

| Segment and priority | Trigger and job | Likely cadence to test | What would disqualify it |
|---|---|---|---|
| Primary: Iranian Android ride-hailing owner-drivers paying fuel and repairs | After paying, preserve the amount before forgetting. At month end decide how much to set aside or investigate a costly repair. | At purchases, potentially several times a week for frequent drivers. Review monthly or after a surprising bill. | Reimbursement, shared vehicle costs, or needing net earnings makes a personal expense total insufficient. |
| Comparison: independent delivery or taxi owner-drivers | Recall which vehicle expense occurred and whether maintenance is due before losing a working day. | Purchases and service intervals. Mileage alerts depend on fresh readings. | Employer manages maintenance, or mechanic already handles every reminder. |
| Secondary: household owner maintaining one car | Recall last service at the workshop and renew on time. | Episodic, possibly months apart. Week-four logging is a poor success measure here. | A sticker or calendar alert answers the entire question. |
| Exclude initially: fleets, shared accounts and employed drivers without cost responsibility | Coordinate several people, reconcile receipts or seek reimbursement. | Per shift or reimbursement cycle | Ownership, permissions and reconciliation require a different product and buyer. |

These are hypotheses about behavior, not Iranian usage estimates. Recruit by responsibility and recent behavior. A job title alone cannot distinguish the person who pays from the person who drives.

**Journey observations**

- **Start.** The empty state gives a clear add-vehicle button and an existing-user restore route. The next screen presents name, year, model, photo and tank capacity before any payoff. Even optional decisions consume attention. Observe whether a driver who only wants to enter a receipt hesitates or hunts for their exact model. [Empty state](../evidence/visual_audit/01_empty_vehicle_state.png) · [Setup](../evidence/visual_audit/02_vehicle_setup_form.png)
- **Capture.** Home gives the plus action visual prominence, but the symbol alone leaves its result to inference. Fuel opens with volume, per-liter price choices, calculated payment and a full-tank switch. The draft defaults the date and fuel category. A new fuel draft validates volume and rate, including a custom rate. Someone with only a card payment must guess, postpone, or misclassify it. This is a structural obstacle even if every button works. Test under large text with the keyboard open. [Home](../evidence/visual_audit/03_home_single_vehicle.png) · [Fuel form](../evidence/visual_audit/05_quick_add_form.png) · [Validation](../../../app/src/main/java/org/unishiasy/vehiclelog/ui/ledger/EntryDraft.kt) · [Large text](../evidence/visual_audit/12_font150_quick_add.png)
- **Retrieve and act.** The home card shows a monthly amount and a report link, alongside vehicle mileage and an insurance alert in the retained example. A recorded zero, a partial month and a fully captured month have different meanings. Ask a driver to explain the number, locate a mistaken repair and correct it unaided. Separately test whether they understand why mileage reminders need readings. A single high-stakes reminder can deliver value between long periods of inactivity. [Dashboard implementation](../../../app/src/main/java/org/unishiasy/vehiclelog/ui/ledger/MonthlyDashboardScreen.kt) · [Reminders](../../../app/src/main/java/org/unishiasy/vehiclelog/ui/reminders/RemindersScreen.kt)
- **Recover.** A driver must deliberately retain a file outside the lost phone. Restore into an empty ledger makes setup order consequential. A returning driver who adds a vehicle first needs clear support guidance that preserves both datasets. A successful export on the original phone does not establish recovery. [Backup screen](../../../app/src/main/java/org/unishiasy/vehiclelog/ui/settings/BackupSettingsScreen.kt) · [Recovery contract](../../../README.md)

## 3. Competitive differentiation

Public pages checked 5 December 2026. Vendor descriptions establish advertised capability. Iranian installability, market share, transaction prices, task speed and preference remain unmeasured.

| Alternative | Job it already covers | Implication for Farmoon |
|---|---|---|
| Khodroyar / خودرویار, direct local competitor | Persian offline service logging, mileage updates, reminders and phone transfer. [Service guide](https://khodroyar.applander.io/docs/logging-a-service) · [Support](https://khodroyar.applander.io/support) | “Persian + offline + reminders” is already available. Compare the time to reconstruct spending from several fuel and repair records. |
| Fuelio, direct | Fuel tracking, vehicle costs and consumption. [Product](https://www.fuel.io/en-US/) | A fuel enthusiast has a specialized alternative. Farmoon needs an advantage for people who know the payment but do not measure every liter. |
| Drivvo, direct | Expenses, fuel, income and reminders for working drivers. [Product](https://www.drivvo.com/en-GB/personal-use/) · [FAQ](https://www.drivvo.com/en-US/faq/) | Drivvo can address earnings alongside costs. Test comprehension of Farmoon’s narrower local-month report before expanding it. |
| Other «فرمون» automotive apps, competing for discovery | Existing Persian listings promise traffic-fine lookup. [Listing A](https://play.google.com/store/apps/details?hl=fa&id=com.idea.farmoonx) · [Listing B](https://play.google.com/store/apps/details?hl=fa&id=com.vada.newfarmoon) | A driver searching the name can reasonably expect a different service. Test unaided identification using title and icon. This establishes possible confusion, not a legal conclusion or Bazaar rank. |
| Paper, saved messages, bank transactions, spreadsheet | Capture with familiar tools or reconstruct a payment without installing anything. A spreadsheet can already sum rows. | Ask each participant to use their actual method. Measure retrieval accuracy and elapsed effort including setup. |
| Mechanic sticker, phone calendar, platform earnings statement | Each can answer one narrower question with little additional entry. | Ask to see the last reminder or earnings decision with consent. If this fully serves the job, another app adds work. |

## 4. Feature decisions and V1 boundary

Cost is comparative incremental delivery and verification effort for one Android developer: S = local UI/copy change or focused check, M = cross-screen/data change with regression work, L = new operating capability. Estimates are planning judgments. Each row specifies what loses time or attention.

| Decision | User problem → expected value | Cost and opportunity cost |
|---|---|---|
| Keep vehicle identity, simplify first setup to a name with details later | Driver needs a ledger immediately → faster first real save | S–M. Later metadata entry may reduce completeness for consumption analysis. |
| Add amount-only fuel entry alongside liters × rate | Card slip or memory contains only the total → capture real spend without fictitious liters. Preserve unknown volume and exclude it from calculations needing volume. | M. Validate edit, history, reports, backup and old records. Takes time from reminder polish. |
| Keep expense categories, history and correction | A wrong amount or forgotten service destroys confidence → recover the original record and correct the total | M verification. Fewer resources for new category-specific forms. |
| Simplify home and add an explicit expense action label | New user must infer the plus → easier first save. Mark the monthly figure as recorded spending and show entry count. | S–M. Uses compact-screen space otherwise available for secondary metrics. |
| Keep Jalali monthly report with category breakdown | Driver needs to identify what drove the bill → link spending to a repair or fuel decision | S–M verification including month boundaries and missing amounts. Rich comparisons wait. |
| Keep date/mileage reminders and manual odometer | Missed service costs working time → one actionable due event even with infrequent opens | M verification across permissions and stale readings. Competes with expense workflow QA. |
| Keep manual export and empty-ledger restore, simplify instructions | Replacement phone threatens months of records → driver can rehearse recovery and recognize a retained file | M device/file testing and support. Takes time from acquisition work. |
| Remove consumption from prominent placement pending verified mixed-fill accuracy | Sparse or partial fills can produce false confidence → protect trust in recorded spend | S to suppress, M to validate and reinstate. Fuel enthusiasts lose immediate feedback. |
| Defer prominent trip fuel calculator, photo/catalog and multi-vehicle promotion | Occasional trip estimates and identification can help some owners → limited relevance to first repeat expense | S to demote existing surfaces, M+ for catalog sourcing/QA. Existing records and switching must stay accessible. A richer first impression is forgone. [Calculator](../../../app/src/main/java/org/unishiasy/vehiclelog/ui/tools/TripCalculatorScreen.kt) |
| Defer shift income and cost/km | “Was work worthwhile?” needs income and comparable distance → potential stronger professional decision | L including semantics for private travel and incomplete shifts. Doubles the logging burden before expense capture is proven. |
| Defer paid shareable monthly statement | Driver may need to show costs to another person → portable category totals | M plus billing/support if sold. Competes with recovery work. Test a sample statement before engineering. |
| Defer hosted recovery and shared/fleet workflows | Phone loss or collaboration → recover acknowledged records or coordinate operators | L. Hosting, account lifecycle and ongoing support displace field validation. Shared editing requires a separate data model. |

**Recommended V1** is a free, single-driver, offline ledger with one obvious active vehicle, truthful payment capture, corrections, recorded monthly spending, reminders and tested manual recovery. Keep existing data readable through upgrades. Do not spend a release removing buried utilities just to shorten a feature list. Pilot the amount-only path in a prototype first. Withhold consumer claims about speed, savings, fuel economy or profit until the matching benefit is demonstrated.

## 5. Offline versus cloud

| Launch path | Benefit and failure mode | Decision |
|---|---|---|
| Local ledger + manual file | No sign-in or signal needed at a purchase. Lost device plus no retained off-device file means lost history. User-selected file destination may expose readable data. | Preferred pilot. Explain custody in Persian and observe a restore on another phone using synthetic records. |
| Offline ledger + optional hosted snapshot | Recovery after phone loss without keeping a file, limited to last acknowledged upload. Stale snapshots, access loss, deletion and support become operating obligations. | Revisit if repeat users demonstrably fail file recovery or decline adoption because of it. Require separately approved operations, access controls, retention/deletion, end-to-end restore and a support owner. |
| Required account/cloud | Could centralize recovery but adds sign-in and connectivity friction before first value. No demonstrated collaboration job. | Reject for this audience. No evidence offsets the activation and operating costs. |

The approved production scope and M6 include cloud recovery. An offline-only pilot or public launch needs an explicit owner scope decision. Without it, keep the existing gates and restrict discovery to synthetic demonstrations. Code for local synthetic cloud tests does not establish deployment readiness. [Scope and gate](../../product/MVP_SCOPE.md) · [Recovery service](../../../server/README.md) · [Milestones](../../../PLANS.md)

## 6. Bazaar distribution and monetization

First test a descriptive title such as «فرمون | دفتر هزینه و سرویس خودرو» against a distinct-name concept. Show a mock search result among fine-lookup apps and ask participants to find the expense ledger, then say what it does. Verify the actual Persian queries «ثبت هزینه خودرو», «یادآور سرویس خودرو» and «فرمون» on target devices before selecting metadata. Record dated results, titles, pricing shown and observed confusion. The competing Play listings establish name overlap. Bazaar placement and eligibility still need direct verification.

Sequence distribution from a consented, supported closed cohort to a store-delivered pilot where available and authorized. Use Persian screenshots of the payment, its history and the resulting monthly total with synthetic values. Confirm current console requirements, identity, signer continuity, privacy/help disclosures, reachable support and store-delivered upgrade over populated data. Test downloads on two target Iranian mobile networks. Attribute listing views, installs, first saves and week-four repeat separately, keeping recruitment source and failed installs visible. Buy acquisition only after organic recruits retain and observed contribution per payer supports the acquisition cost. [Bazaar developer notices](https://t.me/s/CafeBazaarDevelopers) · [Project release checklist](../../delivery/BAZAAR_RELEASE_READINESS.md)

Keep the pilot free. Test payment only with repeat users who can identify a recipient for a monthly statement. Show one realistic sample, elicit their current workaround and budget in toman, then test explicit one-time purchase choices at locally elicited price points. Record refusals and reasons. A hypothetical “yes” is weaker than an authorized purchase at the displayed price. Compare net collected proceeds after verified channel charges/refunds with support minutes, release maintenance and acquisition cost. There is no verified viable price, conversion rate or revenue forecast. A recurring subscription requires recurring incremental value. Ads in a short, intermittent entry session compete for attention. Keep ledger access and recovery available regardless of payment.

## 7. Validation plan and decision rules

1. **Discovery before distribution.** Recruit 5–10 drivers through more than one source with group permission, including existing note-takers, app abandoners and people who currently keep nothing. Record who pays costs, vehicle sharing, device, digital familiarity and latest relevant purchase. Ask “When did you last look up a car expense, and what did you do differently?” Count concrete examples separately from stated interest. Compare a few household owners separately to detect a maintenance-only job.
2. **Parked task comparison.** Counterbalance current method and Farmoon. Give equivalent fuel purchases, one with liters and one with only a total, plus a repair and a correction. Time first vehicle to first save separately from familiar quick add. Count help requests, wrong units, abandoned attempts, total mismatches and time to find the report. Ask for the last oil-change date and the recorded monthly total without naming the destination screen. Observe a synthetic file transfer to a second phone. No collection of real receipts or backup files.
3. **Four-week invited pilot after scope and safety gates.** Start with 5–10, then expand toward 40–60 if install, signed update and restore are safe. Use voluntary counts and brief end-of-week interviews. Compare reported purchase opportunities with captures and distinguish missed events from weeks with no purchase. At week four ask for one decision made from the records. Report withdrawals, unknown outcomes and recruitment channel. Convenience sampling cannot estimate Iranian market penetration.
4. **Preregister the thresholds.** Project rules are ≥60% first vehicle plus real expense within 48 hours among enrolled drivers with observable outcomes, and ≥35% of activated users saving on days 22–28, interpreted only with ≥25 activated. Report unknowns and a conservative all-enrolled activation rate. Familiar fuel quick add targets median under 15 seconds and ≥80% first-attempt completion across ≥10 attempts and ≥5 drivers. Summarize incomplete attempts alongside successful times. These are decision thresholds, not results. [Metric definitions](../../product/SUCCESS_METRICS.md)
5. **Decide.** Continue only if safety gates pass, thresholds are met and independent repeat users describe concrete decisions. If entry loses to notes but reports change decisions, fix capture and repeat one cohort. If users log only after researcher prompts or cannot name a use for the totals, pause ledger expansion. If service recall consistently wins, test a maintenance-first cohort over an actual service interval. Stop invitations on credible record loss, duplication or failed recovery until resolved.

## 8. Prioritized improvement backlog

| Order | Accountable role and dependency | Deliverable and exit evidence |
|---|---|---|
| P0.1 | Owner, before real-data invitations | Ratify pilot scope, supported recovery promise and named support owner. Preserve existing public gate unless explicitly amended. |
| P0.2 | Android + QA, named signed candidate | Verify seeded totals, partial/full fills, wrong-vehicle edits, upgrade and off-device restore. Record artifact, device and OS. Close applicable failing checks or withhold affected capability. |
| P1.1 | Product, synthetic tasks can start independently | Baseline current method versus present form and amount-only prototype. Choose capture design by accuracy, abandonment and time. |
| P1.2 | Android + design, after P1.1 | Ship only confirmed capture/setup changes from the matrix. Retest compact screen, large font, keyboard, historical records and reporting. |
| P1.3 | Product + support, after P0 and candidate checks | Run cohort, issue denominator-based readout, actual decisions and support time. Continue, narrow or pause. |
| P2.1 | Product + release owner, before listing investment | Resolve name comprehension and live Bazaar discovery, verify store-delivered update and distribution costs. |
| P2.2 | Product, only after repeat value | Test statement demand and price. Reopen hosted recovery separately if observed loss risk blocks adoption. |

## 9. Assumptions that could invalidate the strategy

| Assumption | Missing evidence / reversal signal |
|---|---|
| A recorded total changes a decision often enough to justify upkeep | Ask for the last decision and observe month-end retrieval. Accurate answers followed by no action weaken the spending proposition. |
| Drivers know enough at purchase time | Compare payment-only and liters-known tasks. Frequent invented data invalidates calculations even if save rates are high. |
| Frequent drivers persist without coaching | Compare purchase opportunities, spontaneous saves and week-four repeat. Interview dropouts, including install failures. |
| A localized workflow beats an existing method | Measure paired tasks against each driver’s actual method. Equal retrieval and slower entry favor the incumbent. |
| Drivers can protect their own data | Test retained-file recovery after simulated phone loss. Failure despite clear instructions changes the offline trade-off. |
| Bazaar can reach the intended audience under this identity | Observe real query results, title comprehension, device installs and activation by source. Store traffic alone cannot establish demand. |
| A buyer exists and support is affordable | Identify a repeat user with a recipient and budget, then measure paid behavior and net margin if authorized. No purchaser or negative contribution favors a free utility or stopping investment. |

The critical decision is whether people return on their own when they have a real expense and later use what they recorded. Screen polish, a successful build and competitor feature lists cannot answer it.
