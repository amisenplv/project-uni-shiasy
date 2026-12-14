# Approved pilot scope

The product owner approved a **free, offline-only Farmoon V1 pilot** for closed alpha and closed beta in the implementation-readiness request on 5 December 2026. This resolves O1 and updates the earlier M6 pilot promise. The closed pilot remains invitation-only and gated. Public production scope requires a separate explicit owner decision. [Product scope](../product/MVP_SCOPE.md) · [Historical pilot design](../delivery/M6_PILOT_DECISION.md)

| Deliverable | Pilot behavior |
| --- | --- |
| Vehicles | Name-only setup and existing vehicle switching, with correct vehicle identity for reads, writes and drafts. |
| Recorded expenses and fuel | Create, retrieve and correct actual payments. Preserve legacy integer rials, show explicit Persian toman units and exact subtotals. Retain fuel records. O4 approves recording the exact amount paid with optional fuel measurements under M2-01B, subject to reviewed prerequisites and release qualification. Display consumption only if the approved and verified M1-01 outcome permits it. |
| Maintenance and insurance | Keep service history, mileage, policy costs, expiry and valid reminder associations. Preserve existing fields and lifecycle states. |
| Reminders | Date and mileage tracking in-app. Date notification delivery remains best effort and subject to device settings. Verify edits, denial/regrant and offline reboot. |
| Reports | Exact recorded spending by vehicle and Jalali period using Tehran civil dates, with unpriced records identified. |
| Manual recovery | User-initiated SAF export and validated atomic restore into an empty ledger. Explain readable files, provider custody, off-device retention, photo exclusion, limits and the support route. Preserve source ledger and earlier separate copy. |
| Delivery and support | Signed APK via authorized private route, validated install and safe update, Persian instructions and staffed support. Offline operation applies to the app. The download route still needs verification on intended networks. |

Account setup, sign-in, cloud recovery, remote processing, automatic transfer and online features are deferred. The release artifact must demonstrate network isolation and absence of account and cloud entry points. Preserve the server, existing backend tests and local synthetic debug integration. Treat historical public direction as containing optional operated recovery until O2 changes it. [Deferred work](10-deferred-cloud-backlog.md)

Scope approval supplies no evidence for individual gates. Signed physical verification, a usable recovery envelope, consent, funded support and explicit cohort approval are required before inviting drivers. [Gate tracker](08-release-gate-tracker.md)
