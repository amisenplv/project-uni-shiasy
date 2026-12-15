# Implementation Plan: English Language & Dual-Calendar Support

## Overview

Add full English (`en`) localization alongside the existing Persian (`fa`) experience in the Farmoon Android app, with an in-app language picker (defaulting to Persian) and an independent calendar setting (Jalali or Gregorian) in Settings. Switching to English switches UI copy, LTR layout direction, Latin digits with `,`/`.` separators (retaining Toman currency backed by integer rials), typography/bidi handling, notifications, and CSV/PDF exports, while preserving 100% backward compatibility with existing Room databases, backups, and Persian-default tests.

## Architecture Decisions

1. **Zero Room or Backup Schema Changes:** Room already stores dates as ISO-8601 Gregorian strings (`YYYY-MM-DD`), money as integer legacy rials (`Long`), and categories/statuses as English enum/string keys. Language and calendar preferences live in `SharedPreferences` alongside `AppearancePreferences` and require no DB migration or backup format change.
2. **No New Production Dependencies (`appcompat` not required):** `MainActivity` extends `ComponentActivity` (`minSdk = 26`, `targetSdk = 36`). Per-app language switching will use a lightweight `LocaleContextWrapper` in `MainActivity.attachBaseContext()` and `VehicleLedgerApplication` (plus `recreate()` on language change), avoiding adding `androidx.appcompat` and keeping APK size and dependencies unchanged.
3. **Resource Layout (`values/` = Persian default, `values-en/` = English):** Keeping `res/values/` as Persian and adding `res/values-en/` for English ensures default `fa` installs and Persian-first fallback never regress. `VehicleLedgerApplication` and `MainActivity` enforce the persisted `AppLanguage` (default `PERSIAN`, tag `"fa"`) so devices and Robolectric hosts running with `en-US` system locale still boot in Persian unless the user selects English.
4. **Independent `AppLanguage` and `CalendarSystem` Preferences:**
   - `AppLanguage`: `PERSIAN` (default, `"fa"`, RTL, Persian digits `۰-۹`, separators `٬`/`٫`) and `ENGLISH` (`"en"`, LTR, Latin digits `0-9`, separators `,`/`.`).
   - `CalendarSystem`: `JALALI` (default) and `GREGORIAN`, selectable independently in Settings. Both calendars work in both languages (e.g., Jalali in English uses Latin digits and English month names like `Farvardin 1405`; Gregorian in Persian uses Persian digits and Persian Gregorian month names like `ژانویه ۲۰۲۶`).
5. **Centralized Formatting & Calendar Facades:** Replace scattered direct calls to `withPersianDigits()`, `toPersianGroupedDigits()`, `Money.formatTomanTotal()`, and `JalaliDates` display helpers with locale/calendar-aware facades (`AppFormatters` and `AppCalendar`) provided via `CompositionLocal` in Compose UI and passed explicitly to non-UI services (notifications, exports, repositories).
6. **Bidi & Typography:** `VehicleLogTheme` resolves `LocalLayoutDirection` (`Rtl` for `fa`, `Ltr` for `en`) and `Typography` (`localeList` and `textDirection = TextDirection.ContentOrRtl` vs `ContentOrLtr`) dynamically. Hardcoded `LayoutDirection.Rtl` overrides in `MainActivity`, `ToolsHubScreen`, `TripCalculatorScreen`, and `ReportsExportScreen` will be removed. `VazirmatnFontFamily` (which contains Latin glyphs) remains usable for both locales, with `OxaniumBrandFontFamily` preserved for the brand lockup.
7. **User-Entered & Stored Text:** Existing user-entered notes, vehicle names, and previously generated reminder titles remain untouched in Room. Newly generated insurance policy reminder titles in `LedgerRepository` will use the active app language at creation time.

## Dependency Graph

```
Task 1: Preferences & Locale Context (AppLanguage, CalendarSystem)
    ├── Task 2: Locale-Aware Number, Digit & Toman Formatters
    ├── Task 3: Dual-Calendar Date & Period Engine (Jalali + Gregorian)
    │       ├── Task 11: Dual-Calendar Date Picker Dialog
    │       └── Task 12: Calendar-Aware Monthly Reporting, Stats & Charts
    ├── Task 4: Settings UI (Language & Calendar Pickers)
    ├── Task 5: Dynamic RTL/LTR Layout Direction & Typography
    ├── Task 6 & 7: English Resource Strings (values-en/*.xml)
    │       ├── Task 8: Externalize Hardcoded Strings (Home & Vehicle)
    │       ├── Task 9: Externalize Hardcoded Strings (Ledger & Entry)
    │       ├── Task 10: Externalize Hardcoded Strings (Reminders, Tools & Settings)
    │       ├── Task 13: Localized Notifications & Policy Reminder Titles
    │       └── Task 14: Localized & Calendar-Aware CSV/PDF Exports
    └── Task 15 & 16: Bilingual/Dual-Calendar Tests, Lint & Verification
```

## Task List

Tasks and checkpoints are tracked in detail in [todo.md](todo.md):

### Phase 1: Core Locale, Formatting & Calendar Foundation
- [ ] Task 1: Add `AppLanguage` & `CalendarSystem` preferences and locale context wiring
- [ ] Task 2: Create locale-aware number, digit, and Toman formatting utilities
- [ ] Task 3: Build dual-calendar date and reporting-period engine (`Jalali` + `Gregorian`)

### Checkpoint 1: Foundation
- [ ] JVM unit tests for preferences, formatters, and dual-calendar math pass; debug APK builds clean

### Phase 2: Settings UI, Layout Direction & Typography
- [ ] Task 4: Add Language and Calendar selectors to Settings UI
- [ ] Task 5: Make RTL/LTR layout direction and typography dynamic by language

### Checkpoint 2: Live Switching & Layout
- [ ] Toggling language in Settings switches layout direction and persists across restarts without breaking existing Persian tests

### Phase 3: English String Resources & Hardcoded String Externalization
- [ ] Task 6: Translate core app strings to `res/values-en/strings.xml`
- [ ] Task 7: Translate feature string files (`strings_stats.xml`, `strings_reminders.xml`, `strings_export.xml`, `cloud_strings.xml`)
- [ ] Task 8: Externalize hardcoded Persian strings and digits in Home & Vehicle screens
- [ ] Task 9: Externalize hardcoded Persian strings and digits in Ledger & Entry screens
- [ ] Task 10: Externalize hardcoded Persian strings and digits in Reminders, Tools & Settings screens

### Checkpoint 3: Complete UI Copy in English & Persian
- [ ] Zero untranslated Persian UI strings remain when English is active; all existing Robolectric UI tests pass

### Phase 4: Dual-Calendar UI Picker, Reporting & Charts
- [ ] Task 11: Support Gregorian and Jalali modes in the date picker dialog
- [ ] Task 12: Wire `CalendarSystem` into Monthly Reporting, Vehicle Statistics, Dashboard, and Charts

### Checkpoint 4: End-to-End Calendar & Reporting
- [ ] Selecting Gregorian vs Jalali updates date pickers, history dates, monthly tabs, and chart axes accurately in both languages

### Phase 5: Notifications & Exports (CSV/PDF)
- [ ] Task 13: Localize reminder notifications, notification channels, and new policy reminder titles
- [ ] Task 14: Localize and calendar-enable CSV and PDF report exports

### Checkpoint 5: Full Feature Parity
- [ ] Notifications, CSV exports, and PDF reports render cleanly in both `fa` (RTL) and `en` (LTR) with either calendar

### Phase 6: Verification, Regression & Release Readiness
- [ ] Task 15: Add automated bilingual and dual-calendar JVM/Robolectric test suite
- [ ] Task 16: Run full build, lint, emulator/device checks, and record evidence in `PLANS.md`

### Checkpoint 6: Complete
- [ ] All acceptance criteria met, zero lint errors, and ready for review

## Risks and Mitigations

| Risk | Impact | Mitigation |
|------|--------|------------|
| Robolectric tests run on `en-US` JVM locale and suddenly load `values-en/` instead of Persian | High | Enforce default `AppLanguage.PERSIAN` (`fa`) in `VehicleLedgerApplication` / `LocaleContextWrapper` and verify existing JVM/Robolectric suite at Checkpoint 1 and Checkpoint 3. |
| Hardcoded `LayoutDirection.Rtl` or `TextDirection.ContentOrRtl` leaves English screens mirrored or misaligned | High | Audit and replace all 4 hardcoded RTL providers (`MainActivity`, `ToolsHubScreen`, `TripCalculatorScreen`, `ReportsExportScreen`) and `Type.kt` in Task 5; verify LTR in Robolectric and visual captures. |
| PDF renderer (`VehiclePdfReportRenderer`) uses RTL `BidiFormatter("fa")` and right-aligned coordinates | Medium | Parameterize alignment, `BidiFormatter` locale, and column headers in Task 14 so English PDFs render LTR cleanly without overlapping text. |
| Text expansion in English causes clipping/overflow on narrow 320 dp / 150% font layouts | Medium | Keep English copy concise, preserve `maxLines`/ellipsize/wrapping rules, and include 320 dp / 150% font checks in Task 15–16. |
| Mixed-direction values (e.g., Persian vehicle names in English UI or Latin license plates in Persian UI) render garbled | Medium | Isolate mixed-direction runs with `BidiFormatter` / `TextDirection.Content` and preserve LTR isolation on time pickers and brand marks. |
| Uncommitted working-tree edits in `strings.xml`, `HomeScreen.kt`, `LedgerScreen.kt`, `TripCalculatorScreen.kt`, `Type.kt` | Medium | Check `git status` before each task and preserve unrelated branding/UI changes per `AGENTS.md`. |

## Open Questions

- **Launcher app name on `en-US` devices:** Because Android resolves `android:label="@string/launcher_app_name"` from the system locale (not in-app `SharedPreferences`), devices set to English will show the `values-en` launcher label (`Farmoon`) while the app opens in Persian by default until changed. Confirm if `launcher_app_name` should be `Farmoon` in `values-en/strings.xml` (recommended) or stay `فرمون` everywhere.
- **WorkManager background notifications locale:** When `ReminderWorker` runs in the background, it receives `applicationContext`. Confirm that wrapping `applicationContext` with `LocaleContextWrapper` in `ReminderNotifications` is sufficient (no separate Android 13 `LocaleManager` system-settings integration required in this phase, though optional to add later).
