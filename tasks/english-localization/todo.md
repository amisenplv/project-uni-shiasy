# Task List: English Language & Dual-Calendar Support

Plan document: [plan.md](plan.md)

---

## Phase 1: Core Locale, Formatting & Calendar Foundation

## Task 1: Add `AppLanguage` & `CalendarSystem` preferences and locale context wiring

**Description:** Introduce `AppLanguage` (`PERSIAN`, `ENGLISH`; default `PERSIAN`) and `CalendarSystem` (`JALALI`, `GREGORIAN`; default `JALALI`) enums and persist them in `AppearancePreferences` via `StateFlow`. Add a `LocaleContextWrapper` helper and wire it into `VehicleLedgerApplication` and `MainActivity.attachBaseContext()` so Android resource loading resolves `values/` for Persian and `values-en/` for English regardless of the host device's system locale.

**Acceptance criteria:**
- [x] `AppearancePreferences` exposes `appLanguage: StateFlow<AppLanguage>` (default `PERSIAN`) and `calendarSystem: StateFlow<CalendarSystem>` (default `JALALI`) with thread-safe setters persisted in `SharedPreferences`.
- [x] `LocaleContextWrapper.wrap(context, language)` returns a configuration context with `Locale.forLanguageTag("fa")` or `Locale.forLanguageTag("en")` and matching layout direction.
- [x] `MainActivity.attachBaseContext()` and `VehicleLedgerApplication` apply the persisted `AppLanguage`, ensuring default installs and `en-US` Robolectric hosts load Persian by default.

**Verification:**
- [x] Tests pass: `./gradlew :app:testDebugUnitTest --tests '*AppearancePreferences*'`
- [x] Build succeeds: `./gradlew :app:assembleDebug`
- [ ] Manual check: Cold-launching on an `en-US` emulator still renders Persian by default.

**Dependencies:** None

**Files likely touched:**
- `app/src/main/java/org/unishiasy/vehiclelog/ui/settings/AppearancePreferences.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/settings/LocaleContextWrapper.kt` (new)
- `app/src/main/java/org/unishiasy/vehiclelog/MainActivity.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/VehicleLedgerApplication.kt`
- `app/src/test/java/org/unishiasy/vehiclelog/ui/settings/AppearancePreferencesTest.kt` (new)

**Estimated scope:** Medium (4–5 files)

---

## Task 2: Create locale-aware number, digit, and Toman formatting utilities

**Description:** Add locale-aware formatting functions so digits, grouping separators, decimal points, percentages, and Toman currency values adapt to `AppLanguage` (`fa`: `۰-۹`, `٬`, `٫`; `en`: `0-9`, `,`, `.`) while input parsing continues to accept both Persian and Latin digits. Update `TomanVisualTransformation` and `PersianNumericTransformation` to support both locales via a `LocalAppLanguage` composition local.

**Acceptance criteria:**
- [x] `Money.formatTomanTotal(..., language)` and `Money.formatTomanInput(..., language)` format `3_000_000L` rials as `۳۰۰٬۰۰۰` in Persian and `300,000` in English (and `3_000_001L` as `۳۰۰٬۰۰۰٫۱` / `300,000.1`).
- [x] `AppFormatters` provides locale-aware `formatDigits`, `formatGrouped`, `formatDecimal`, and `formatPercent` helpers without breaking existing `PersianDigits` call sites during migration.
- [x] `TomanVisualTransformation(language)` and numeric visual transformations preserve cursor/offset mapping for both Persian (`٬`/`٫`) and English (`,`/`.`) live typing.

**Verification:**
- [x] Tests pass: `./gradlew :app:testDebugUnitTest --tests '*MoneyTest' --tests '*TomanVisualTransformation*'`
- [x] Build succeeds: `./gradlew :app:assembleDebug`
- [ ] Manual check: Verify decimal and middle-of-string cursor editing in both Persian and English modes.

**Dependencies:** Task 1

**Files likely touched:**
- `app/src/main/java/org/unishiasy/vehiclelog/domain/PersianDigits.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/domain/Money.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/components/TomanVisualTransformation.kt`
- `app/src/test/java/org/unishiasy/vehiclelog/domain/MoneyTest.kt`
- `app/src/test/java/org/unishiasy/vehiclelog/ui/components/TomanVisualTransformationTest.kt`

**Estimated scope:** Medium (4–5 files)

---

## Task 3: Build dual-calendar date and reporting-period engine (`Jalali` + `Gregorian`)

**Description:** Create an `AppCalendar` facade (or extend `JalaliDates` + add `GregorianDates`) supporting both `CalendarSystem.JALALI` and `CalendarSystem.GREGORIAN` across both `AppLanguage.PERSIAN` and `AppLanguage.ENGLISH`. Cover date formatting, input parsing (`YYYY/MM/DD` or `YYYY-MM-DD`), month/year labels, relative dates ("Today" / "Yesterday" / "N days ago"), month/year/6-month date ranges, and leap-year month lengths.

**Acceptance criteria:**
- [x] All 4 combinations (`fa`/`en` × `Jalali`/`Gregorian`) format full dates, short input dates, month-year labels, and relative dates accurately with locale-appropriate digits and month names.
- [x] `parseDateInput(input, calendarSystem)` parses valid Jalali or Gregorian dates into ISO-8601 `YYYY-MM-DD` strings and rejects invalid dates (including non-leap Feb 29 and Esfand 30).
- [x] Reporting period helpers (`monthOf`, `monthRange`, `yearRange`, `previousMonth`, `lastSixMonthsRange`) return exact inclusive `LocalDate` ranges for both calendars.

**Verification:**
- [x] Tests pass: `./gradlew :app:testDebugUnitTest --tests '*AppCalendarTest' --tests '*JalaliDatesTest'`
- [x] Build succeeds: `./gradlew :app:assembleDebug`
- [ ] Manual check: Spot-check leap year boundaries (e.g., 1403 Esfand 30 and 2024 Feb 29).

**Dependencies:** Task 1, Task 2

**Files likely touched:**
- `app/src/main/java/org/unishiasy/vehiclelog/domain/AppCalendar.kt` (new)
- `app/src/main/java/org/unishiasy/vehiclelog/domain/JalaliDates.kt`
- `app/src/test/java/org/unishiasy/vehiclelog/domain/AppCalendarTest.kt` (new)

**Estimated scope:** Medium (3 files)

---

## Checkpoint 1: Foundation
- [ ] Run `./gradlew :app:testDebugUnitTest` — all foundation tests and existing tests pass
- [ ] Run `./gradlew :app:assembleDebug` — builds without errors
- [ ] Review architecture and APIs with human before proceeding to UI tasks

---

## Phase 2: Settings UI, Layout Direction & Typography

## Task 4: Add Language and Calendar selectors to Settings UI

**Description:** Add a Language selector (فارسی / English) and an independent Calendar selector (شمسی / میلادی — Jalali / Gregorian) to the Appearance section in `BackupSettingsScreen.kt`. Selecting a new language persists the preference and triggers `activity.recreate()` so resources and window direction reload cleanly; selecting a new calendar updates `StateFlow` reactively without restart.

**Acceptance criteria:**
- [x] Settings displays Language (`فارسی` / `English`) and Calendar (`شمسی` / `میلادی` in fa; `Jalali` / `Gregorian` in en) controls with 48 dp touch targets and accessible selection semantics.
- [x] Changing language persists to `AppearancePreferences` and recreates `MainActivity` to apply the new locale immediately.
- [x] Changing calendar persists to `AppearancePreferences` and emits immediately via `StateFlow`.

**Verification:**
- [ ] Tests pass: `./gradlew :app:testDebugUnitTest --tests '*BackupSettings*'`
- [ ] Build succeeds: `./gradlew :app:assembleDebug`
- [ ] Manual check: Switch language and calendar in Settings, force-close and reopen app, confirm both persist.

**Dependencies:** Task 1

**Files likely touched:**
- `app/src/main/java/org/unishiasy/vehiclelog/ui/settings/BackupSettingsScreen.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/res/values/strings.xml`
- `app/src/main/java/org/unishiasy/vehiclelog/MainActivity.kt`

**Estimated scope:** Medium (3 files)

---

## Task 5: Make RTL/LTR layout direction and typography dynamic by language

**Description:** Remove hardcoded `LayoutDirection.Rtl` and `LocaleList("fa")` assumptions so the entire app flips cleanly between RTL (`fa`) and LTR (`en`). Provide `LocalAppLanguage` and `LocalCalendarSystem` at the root in `MainActivity` / `VehicleLogTheme`, update `window.decorView.layoutDirection`, and parameterize `VehicleLogTypography` for `fa` vs `en`.

**Acceptance criteria:**
- [x] `MainActivity` sets `window.decorView.layoutDirection` and `LocalLayoutDirection` dynamically (`Rtl` for `PERSIAN`, `Ltr` for `ENGLISH`).
- [x] Hardcoded `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl)` blocks in `ToolsHubScreen.kt`, `TripCalculatorScreen.kt`, and `ReportsExportScreen.kt` are removed (preserving intentional `Ltr` isolation in `FarmoonBrand.kt` and `EntryTimePickerDialog.kt`).
- [x] `Type.kt` provides `vehicleLogTypography(language)` with `LocaleList("fa")` + `TextDirection.ContentOrRtl` for Persian and `LocaleList("en")` + `TextDirection.ContentOrLtr` for English.

**Verification:**
- [ ] Tests pass: `./gradlew :app:testDebugUnitTest --tests '*HomeScreenRobolectricTest' --tests '*TripCalculatorScreenTest'`
- [ ] Build succeeds: `./gradlew :app:assembleDebug`
- [ ] Manual check: Switch to English and confirm top bars, back arrows, list rows, and bottom navigation mirror cleanly to LTR.

**Dependencies:** Task 1, Task 4

**Files likely touched:**
- `app/src/main/java/org/unishiasy/vehiclelog/MainActivity.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/theme/Theme.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/theme/Type.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/tools/ToolsHubScreen.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/tools/TripCalculatorScreen.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/tools/ReportsExportScreen.kt`

**Estimated scope:** Medium (5–6 files; small mechanical edits in the 3 tool screens)

---

## Checkpoint 2: Live Switching & Layout
- [ ] All JVM/Robolectric tests pass
- [ ] Application builds cleanly
- [ ] Switching Persian ↔ English in Settings flips RTL ↔ LTR across all tabs without crashes

---

## Phase 3: English String Resources & Hardcoded String Externalization

## Task 6: Translate core app strings to `res/values-en/strings.xml`

**Description:** Create `app/src/main/res/values-en/strings.xml` containing concise, natural English translations for every translatable string in `app/src/main/res/values/strings.xml` (~507 lines), preserving all format specifiers (`%1$s`, `%1$d`, etc.) and using "Toman" for currency units.

**Acceptance criteria:**
- [ ] Every translatable `<string>` key in `values/strings.xml` has a corresponding entry in `values-en/strings.xml` with matching format placeholders.
- [ ] English copy is concise enough for mobile chips, buttons, and tabs (avoiding avoidable truncation at 320 dp).
- [ ] Android Lint reports zero `MissingTranslation`, `ExtraTranslation`, or `StringFormatInvalid` errors.

**Verification:**
- [ ] Build & lint succeed: `./gradlew :app:lintDebug :app:assembleDebug`
- [ ] Manual check: Inspect Home, Ledger, Vehicles, and Settings in English on an emulator.

**Dependencies:** Task 1

**Files likely touched:**
- `app/src/main/res/values-en/strings.xml` (new)

**Estimated scope:** Small (1 file, high translation care)

---

## Task 7: Translate feature string files to `res/values-en/`

**Description:** Create English resource files matching the remaining four string XML files: `strings_stats.xml`, `strings_reminders.xml`, `strings_export.xml`, and `cloud_strings.xml`.

**Acceptance criteria:**
- [ ] `values-en/strings_stats.xml`, `values-en/strings_reminders.xml`, `values-en/strings_export.xml`, and `values-en/cloud_strings.xml` cover 100% of translatable keys from their `values/` counterparts.
- [ ] All format specifiers match positional types and counts identically.
- [ ] Android Lint reports zero translation or string-format errors.

**Verification:**
- [ ] Build & lint succeed: `./gradlew :app:lintDebug :app:assembleDebug`
- [ ] Manual check: Inspect Reports/Stats, Reminders, Export, and Cloud screens in English.

**Dependencies:** Task 1

**Files likely touched:**
- `app/src/main/res/values-en/strings_stats.xml` (new)
- `app/src/main/res/values-en/strings_reminders.xml` (new)
- `app/src/main/res/values-en/strings_export.xml` (new)
- `app/src/main/res/values-en/cloud_strings.xml` (new)

**Estimated scope:** Medium (4 files)

---

## Task 8: Externalize hardcoded Persian strings and digits in Home & Vehicle screens

**Description:** Replace hardcoded Persian strings, punctuation (`،`, `٪`), and direct `withPersianDigits()`/`toPersianGroupedDigits()` calls in `HomeScreen.kt`, `HomeViewModel.kt`, `VehicleScreen.kt`, and `VehicleViewModel.kt` with string resources, `AppFormatters`, and `AppCalendar`.

**Acceptance criteria:**
- [ ] Zero hardcoded Persian display strings remain in `HomeScreen.kt`, `HomeViewModel.kt`, `VehicleScreen.kt`, and `VehicleViewModel.kt`.
- [ ] Odometer values, fuel consumption (`L/100 km`), percentage deltas, and dates render with Latin digits and English units in English mode, and Persian digits/units in Persian mode.
- [ ] Existing Home and Vehicle Robolectric tests pass without regression.

**Verification:**
- [ ] Tests pass: `./gradlew :app:testDebugUnitTest --tests '*Home*' --tests '*Vehicle*'`
- [ ] Build succeeds: `./gradlew :app:assembleDebug`
- [ ] Manual check: Verify Home dashboard and Vehicle add/edit sheets in both languages.

**Dependencies:** Task 2, Task 3, Task 6

**Files likely touched:**
- `app/src/main/java/org/unishiasy/vehiclelog/ui/home/HomeScreen.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/home/HomeViewModel.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/vehicle/VehicleScreen.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/vehicle/VehicleViewModel.kt`
- `app/src/main/res/values/strings.xml` & `app/src/main/res/values-en/strings.xml` (any newly extracted keys)

**Estimated scope:** Medium (4–5 files)

---

## Task 9: Externalize hardcoded Persian strings and digits in Ledger & Entry screens

**Description:** Replace hardcoded Persian strings, Toman labels (`Money.formatTomanLabel`), date formatting, and direct Persian digit calls across `LedgerScreen.kt`, `EntryDraft.kt`, `EntryDetailSheet.kt`, `HistoryFilterState.kt`, and `OdometerSheet.kt` with string resources, `AppFormatters`, and `AppCalendar`.

**Acceptance criteria:**
- [ ] Zero hardcoded Persian display strings remain in the 5 ledger/entry UI files.
- [ ] Expense/fuel/insurance entry forms, detail sheets, history filters, and odometer sheet display localized copy, digits, separators, and active calendar dates.
- [ ] Entering numbers with either Persian or Latin keyboards works identically in both languages.

**Verification:**
- [ ] Tests pass: `./gradlew :app:testDebugUnitTest --tests '*Ledger*' --tests '*History*'`
- [ ] Build succeeds: `./gradlew :app:assembleDebug`
- [ ] Manual check: Log a fuel entry and an expense entry in English mode, view detail sheet, and edit.

**Dependencies:** Task 2, Task 3, Task 6

**Files likely touched:**
- `app/src/main/java/org/unishiasy/vehiclelog/ui/ledger/LedgerScreen.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/ledger/EntryDraft.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/ledger/EntryDetailSheet.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/ledger/HistoryFilterState.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/ledger/OdometerSheet.kt`

**Estimated scope:** Medium (5 files)

---

## Task 10: Externalize hardcoded Persian strings and digits in Reminders, Tools & Settings screens

**Description:** Replace hardcoded Persian strings and direct Persian digit calls across `RemindersScreen.kt`, `ReminderDraft.kt`, `TripCalculatorScreen.kt`, `BackupSettingsScreen.kt`, and `CloudSettingsScreen.kt` with localized resources and `AppFormatters`/`AppCalendar`.

**Acceptance criteria:**
- [ ] Zero hardcoded Persian display strings remain in the 5 files.
- [ ] Trip calculator presets, inputs, and results render with Latin digits and `,`/`.` in English, and Persian digits and `٬`/`٫` in Persian.
- [ ] Reminder cards, thresholds, backup timestamps, and cloud timestamps format according to active `AppLanguage` and `CalendarSystem`.

**Verification:**
- [ ] Tests pass: `./gradlew :app:testDebugUnitTest --tests '*Reminder*' --tests '*TripCalculator*' --tests '*Backup*'`
- [ ] Build succeeds: `./gradlew :app:assembleDebug`
- [ ] Manual check: Exercise Reminders, Trip Calculator, and Settings screens in English mode.

**Dependencies:** Task 2, Task 3, Task 6, Task 7

**Files likely touched:**
- `app/src/main/java/org/unishiasy/vehiclelog/ui/reminders/RemindersScreen.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/reminders/ReminderDraft.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/tools/TripCalculatorScreen.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/settings/BackupSettingsScreen.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/settings/CloudSettingsScreen.kt`

**Estimated scope:** Medium (5 files)

---

## Checkpoint 3: Complete UI Copy in English & Persian
- [ ] Run `./gradlew :app:testDebugUnitTest` — all existing tests pass
- [ ] Run `grep -rnP '[\x{0600}-\x{06FF}]' app/src/main/java/org/unishiasy/vehiclelog/ui/` — confirm only intentional Persian-specific constants remain (e.g., language option label `"فارسی"`)
- [ ] Review English UI across all main tabs with human

---

## Phase 4: Dual-Calendar UI Picker, Reporting & Charts

## Task 11: Support Gregorian and Jalali modes in the date picker dialog

**Description:** Generalize `JalaliDatePickerDialog.kt` (or introduce `AppDatePickerDialog`) so the three snapping wheels (day, month, year) operate in either `CalendarSystem.JALALI` or `CalendarSystem.GREGORIAN` using `AppCalendar`, with localized month names, localized digits, and accurate leap-day clamping (Esfand 29/30 and Feb 28/29).

**Acceptance criteria:**
- [ ] When `CalendarSystem.GREGORIAN` is selected, wheels show Gregorian years, localized Gregorian month names (Jan–Dec / ژانویه–دسامبر), and exact month lengths (28/29/30/31).
- [ ] When `CalendarSystem.JALALI` is selected, existing Jalali wheel behavior and leap Esfand handling are preserved in both Persian and English.
- [ ] Confirming a date always returns the exact ISO-8601 Gregorian `LocalDate` / string for Room persistence, and TalkBack announcements match the active language and calendar.

**Verification:**
- [ ] Tests pass: `./gradlew :app:testDebugUnitTest --tests '*DatePicker*'`
- [ ] Build succeeds: `./gradlew :app:assembleDebug`
- [ ] Manual check: Pick a date in both Jalali and Gregorian modes in Entry and Reminder forms; verify saved date matches after switching calendars.

**Dependencies:** Task 3, Task 5

**Files likely touched:**
- `app/src/main/java/org/unishiasy/vehiclelog/ui/components/JalaliDatePickerDialog.kt`
- `app/src/test/java/org/unishiasy/vehiclelog/ui/P13AccessibilityAndDatePickerRobolectricTest.kt`

**Estimated scope:** Small (2 files)

---

## Task 12: Wire `CalendarSystem` into Monthly Reporting, Vehicle Statistics, Dashboard, and Charts

**Description:** Update `MonthlyReporting.kt`, `VehicleStatistics.kt`, `MonthlyDashboardState.kt`, `MonthlyDashboardScreen.kt`, and `LedgerCharts.kt` so reporting periods (month, 6-month, current/previous year) group by the active `CalendarSystem` and chart labels, tooltips, and axes format numbers and dates using `AppLanguage` and `CalendarSystem`.

**Acceptance criteria:**
- [ ] `calculateMonthlyReport` and `VehicleStatistics` accept `calendarSystem: CalendarSystem` (defaulting to `JALALI` for backward compatibility) and bucket entries by Gregorian or Jalali months/years accurately.
- [ ] `MonthlyDashboardScreen` and `LedgerCharts` display localized month labels, Toman totals, percentages, and LTR/RTL chart orientation cleanly.
- [ ] Switching `CalendarSystem` in Settings immediately recomputes the dashboard without modifying any stored entries.

**Verification:**
- [ ] Tests pass: `./gradlew :app:testDebugUnitTest --tests '*Monthly*' --tests '*Statistics*' --tests '*Chart*'`
- [ ] Build succeeds: `./gradlew :app:assembleDebug`
- [ ] Manual check: View Monthly Dashboard and Charts in all 4 combinations (`fa`/`en` × `Jalali`/`Gregorian`).

**Dependencies:** Task 2, Task 3, Task 7

**Files likely touched:**
- `app/src/main/java/org/unishiasy/vehiclelog/data/MonthlyReporting.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/domain/VehicleStatistics.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/ledger/MonthlyDashboardState.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/ledger/MonthlyDashboardScreen.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/components/LedgerCharts.kt`

**Estimated scope:** Medium (5 files)

---

## Checkpoint 4: End-to-End Calendar & Reporting
- [ ] All JVM/Robolectric tests pass
- [ ] Build succeeds with zero errors
- [ ] Verify identical underlying entries appear under the right Jalali and Gregorian months when toggling calendar

---

## Phase 5: Notifications & Exports (CSV/PDF)

## Task 13: Localize reminder notifications, channels, and new policy reminder titles

**Description:** Wrap the context used by `NotificationChannels.kt` and `ReminderNotifications.kt` with `LocaleContextWrapper` based on the persisted `AppLanguage`, replace hardcoded Persian strings/digits in notification titles/bodies with localized resources and `AppCalendar`, and localize newly created insurance policy reminder titles in `LedgerRepository.kt` (without altering existing stored reminders).

**Acceptance criteria:**
- [ ] Notification channel names/descriptions and delivered reminder notifications (including test notifications and WorkManager background runs) use the active `AppLanguage` and `CalendarSystem`.
- [ ] Creating a new third-party or body insurance policy entry with a reminder generates an English title when English is active and a Persian title when Persian is active.
- [ ] Existing stored reminders in Room and backups remain untouched and valid.

**Verification:**
- [ ] Tests pass: `./gradlew :app:testDebugUnitTest --tests '*Reminder*'`
- [ ] Build succeeds: `./gradlew :app:assembleDebug`
- [ ] Manual check: Trigger a test notification in Settings in both Persian and English modes.

**Dependencies:** Task 1, Task 3, Task 7

**Files likely touched:**
- `app/src/main/java/org/unishiasy/vehiclelog/reminders/NotificationChannels.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/reminders/ReminderNotifications.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/data/LedgerRepository.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/ui/settings/ReminderPreferences.kt`

**Estimated scope:** Medium (4 files)

---

## Task 14: Localize and calendar-enable CSV and PDF report exports

**Description:** Update `ExportModels.kt`, `VehicleCsvExporter.kt`, `VehiclePdfReportRenderer.kt`, and `ReportExportRepository.kt` to accept `AppLanguage` and `CalendarSystem`. Localize CSV headers, category names, and formatted dates/numbers; update `VehiclePdfReportRenderer` to render clean LTR layout with `BidiFormatter(Locale.ENGLISH)` in English and preserve RTL `BidiFormatter("fa")` in Persian.

**Acceptance criteria:**
- [ ] CSV export produces localized headers, category labels, and dates matching `AppLanguage` and `CalendarSystem` (while retaining an ISO Gregorian date column for spreadsheet interoperability).
- [ ] PDF service history and annual summary reports render cleanly in English (LTR alignment, Latin digits, English labels, no Persian leakage) and Persian (RTL alignment, Persian digits, unchanged layout).
- [ ] Annual summary export honors the active `CalendarSystem` (Jalali year vs Gregorian year).

**Verification:**
- [ ] Tests pass: `./gradlew :app:testDebugUnitTest --tests '*Export*' --tests '*Csv*' --tests '*Pdf*'`
- [ ] Build succeeds: `./gradlew :app:assembleDebug`
- [ ] Manual check: Export both CSV and PDF in English + Gregorian and Persian + Jalali; open and visually inspect both outputs.

**Dependencies:** Task 2, Task 3, Task 7

**Files likely touched:**
- `app/src/main/java/org/unishiasy/vehiclelog/data/export/ExportModels.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/data/export/VehicleCsvExporter.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/data/export/VehiclePdfReportRenderer.kt`
- `app/src/main/java/org/unishiasy/vehiclelog/data/export/ReportExportRepository.kt`

**Estimated scope:** Medium (4 files)

---

## Checkpoint 5: Full Feature Parity
- [ ] All export and notification unit tests pass
- [ ] Build and lint succeed cleanly
- [ ] Visually inspect exported English PDF and CSV files

---

## Phase 6: Verification, Regression & Release Readiness

## Task 15: Add automated bilingual and dual-calendar JVM/Robolectric test suite

**Description:** Add focused tests verifying end-to-end English LTR rendering, language/calendar switching persistence, 320 dp / 150% font overflow checks in English, dual-calendar reporting/date-picker round trips, and English CSV/PDF/notification generation.

**Acceptance criteria:**
- [ ] Robolectric test verifies `MainActivity` / `HomeScreen` / `LedgerScreen` / `TripCalculatorScreen` render English copy in `LayoutDirection.Ltr` with Latin digits when `AppLanguage.ENGLISH` is set.
- [ ] Narrow-screen (320 dp) + 150% font scale test passes in English without text clipping or unreachable actions.
- [ ] Backup export/restore round-trip remains 100% compatible regardless of which language or calendar is active.

**Verification:**
- [ ] Tests pass: `./gradlew :app:testDebugUnitTest --tests '*Localization*'`
- [ ] Full JVM suite: `./gradlew :app:testDebugUnitTest`

**Dependencies:** Tasks 1–14

**Files likely touched:**
- `app/src/test/java/org/unishiasy/vehiclelog/e2e/EnglishLocalizationRobolectricTest.kt` (new)
- `app/src/test/java/org/unishiasy/vehiclelog/domain/DualCalendarReportingTest.kt` (new)

**Estimated scope:** Small (2 files)

---

## Task 16: Run full build, lint, emulator/device checks, and record evidence

**Description:** Run the project's full verification gates (`:app:testDebugUnitTest`, `:app:lintRelease`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, and emulator instrumented tests), capture light/dark screenshots in English + Gregorian and Persian + Jalali, and record verification evidence and any remaining RC physical/TalkBack items in `PLANS.md`.

**Acceptance criteria:**
- [ ] `./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug :app:assembleDebugAndroidTest` passes with 0 lint errors.
- [ ] Emulator/device visual inspection confirms clean English LTR and Persian RTL layouts in light and dark themes.
- [x] Evidence, commands, and any remaining physical-device/TalkBack items are logged in `PLANS.md`.

**Verification:**
- [ ] Commands pass: `./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug :app:assembleDebugAndroidTest`
- [ ] Instrumented check (when emulator/device available): `./gradlew :app:connectedDebugAndroidTest`
- [ ] Manual check: Review light/dark screenshots and `git diff --stat` before any commit.

**Dependencies:** Task 15

**Files likely touched:**
- `PLANS.md`

**Estimated scope:** Small (1 file)

---

## Checkpoint 6: Complete
- [ ] All acceptance criteria met across Phases 1–6
- [ ] Zero lint errors and full test suite green
- [ ] Ready for human review and approval
