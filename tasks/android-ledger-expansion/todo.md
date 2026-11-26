# Android ledger expansion tasks

1. [x] Migrate Room v5 and extend the backup reader and writer for optional entry time. Verify populated migration and old and new backups.
2. [x] Update Ledger forms, history and detail after task 1. Verify Persian dates and time, optional odometer clearing, parts label and derived unit cost.
3. [x] Add insurance fields and dedicated form after tasks 1–2. Verify historical rows, totals and atomic reminder lifecycle including rescheduling and cancellation.
4. [ ] Update vehicle storage and forms. Verify Photo Picker grants after restart, year-only selection, tank capacity and backup behavior.
5. [ ] Update Home and navigation. Verify the reminders action appears at RTL top-left and selected vehicle changes update the timeline. Run timeline ordering and Back checks after task 2.
6. [ ] Run JVM, lint, APK and device checks. Record results and outstanding evidence in PLANS.md.

Vehicle form and timeline changes are implemented. Their checkboxes include device verification and remain open. See the [execution record](../../PLANS.md#android-ledger-expansion--2026-11-24) for build and test evidence.
