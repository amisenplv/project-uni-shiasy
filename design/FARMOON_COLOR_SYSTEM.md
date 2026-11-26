# Farmoon Graphite & Mint color system

## Foundation

Use the Material 3 scheme in [Color.kt](../app/src/main/java/org/unishiasy/vehiclelog/ui/theme/Color.kt) for ordinary controls and surfaces. Use `LocalVehicleLogSemanticColors` for status and chart roles. The app's Dark, Light and System choices continue to select static schemes. Wallpaper colors have no effect on the palette.

| Token | Color | Use |
| --- | --- | --- |
| Background | `#101412` | Graphite application canvas and startup |
| Surface | `#1A211E` | Cards and bars |
| Elevated surface | `#232D28` | Raised cards, tracks and docks |
| Primary | `#59DDB0` | Primary actions, selection and focus |
| On primary | `#0B2119` | Text and icons on mint |
| Primary container | `#263A32` | Branded containers |
| Secondary | `#87B7A4` | Muted secondary accents |
| On background and surface | `#ECF3EF` | Main content and amounts |
| On surface variant | `#9AA9A1` | Supporting text and metadata |
| Outline | `#35423B` | Decorative rules and container edges |
| Success | `#82D98B` | Completed actions with a status label |
| Warning | `#F2BC66` | Upcoming and attention-required states with a label |
| Error | `#FF7B85` | Due, destructive and validation states with a label |
| Information | `#79B8F3` | Informational status and tertiary roles |

## Material 3 role mapping

The foreground names in each row correspond to the Material role beside them. The implementation declares all dark roles explicitly, including the fixed roles.

| Role family | Background or accent | Foreground |
| --- | --- | --- |
| Primary | `#59DDB0` | `#0B2119` |
| Primary container | `#263A32` | `#ECF3EF` |
| Secondary | `#87B7A4` | `#0B2119` |
| Secondary container | `#2B3E35` | `#ECF3EF` |
| Tertiary | `#79B8F3` | `#10283B` |
| Tertiary container | `#1C3449` | `#ECF3EF` |
| Error | `#FF7B85` | `#301217` |
| Error container | `#40242A` | `#FF7B85` |
| Background and surface | `#101412` and `#1A211E` | `#ECF3EF` |
| Surface variant | `#232D28` | `#9AA9A1` |
| Inverse surface | `#ECF3EF` | `#101412` and deep teal action `#075A63` |
| Primary fixed and dim | `#A9F5DB` and `#59DDB0` | `#0B2119` and variant `#294D41` |
| Secondary fixed and dim | `#C4E8D9` and `#87B7A4` | `#0B2119` and variant `#294338` |
| Tertiary fixed and dim | `#CCE6FC` and `#79B8F3` | `#10283B` and variant `#25465F` |

The graphite elevation ramp uses lowest `#0C100E`, low `#151B18`, base `#1A211E`, high `#232D28`, highest `#2D3932`, and bright `#303C35`. Surface dim uses the canvas. Surface tint uses muted ink to keep elevation neutral. Decorative borders use the approved outline as `outlineVariant`. Meaningful control boundaries use `outline` `#788B81`. Material scrim is black, and app-specific modal scrim is translucent graphite `#BD060B08`.

Warning containers use amber ink on `#382A16`. Completed states use success ink on `#1C3426`. In dark mode the existing due state uses the error pair. The app has no separate reminder severity model. Light mode retains its original base, foreground and action roles, uses mint for inverse actions, and retains its warning treatment for due reminders. The fixed palettes are shared across brightness modes. Disabled treatments use Material state layers. Filter chips use a muted boundary when disabled, a strong outline when enabled, and a thicker primary outline when selected.

## Component and chart use

Reserve mint for actions, focus, and selected controls. Display balances, calculated totals and category amounts in the main text color. Use status colors with the existing Persian status labels and icons. Keep borders subtle where surface hierarchy provides the grouping.

Monthly report bars use mint for fuel, amber for oil, terracotta `#E6A78D` for repair, blue for insurance, soft olive `#CBD68B` for parts, sage `#B8CEBD` for wash, and muted ink for other categories. Light mode uses deep teal `#075A63`, brown `#694414`, deep red `#A12C30`, blue `#125D9A`, olive `#516126`, and slate `#4D6269` in the same order on its existing pale track. Each row includes its category label and amount. The color represents category, while the bar length represents the existing share of spending. Labels remain readable independently of hue or bar length.

## Android integration and accessibility

The startup window and Android 12+ system splash use the graphite canvas before Compose reads the user's appearance preference. The launcher icon also remains the system splash icon. The runtime window canvas and system bar icon appearance follow the resolved theme. Compose remains edge-to-edge and platform navigation contrast handling remains enabled where applicable.

Verify text at 4.5:1 or higher and meaningful non-text indicators at 3:1 or higher. Add semantic colors in the shared palette with both dark and light values. Test the combinations actually used by the control or status, including their container surfaces.

| Checked pair | Contrast |
| --- | --- |
| Graphite canvas and main text | 16.48:1 |
| Mint and button or selected navigation ink | 9.95:1 |
| Secondary text and elevated surface | 5.80:1 |
| Secondary text and brightest surface | 4.70:1 |
| Control outline and brightest surface | 3.19:1 |
| Focus mint and brightest surface | 6.80:1 |
| Warning label and container | 8.05:1 |
| Due or error label and container | 5.60:1 |
| Success label and container | 7.81:1 |
| Information color and tertiary container | 6.09:1 |
| Chart bars and tracks | At least 5.80:1 dark and 5.28:1 light |

## Implementation report

The audit found a static Material 3 scheme with a separate semantic palette, shared components using the scheme, a single color for monthly report bars, and an Android Light window theme behind Compose. The icon vectors use white source shapes for tinting. The launcher artwork keeps its own palette.

| Task | Implementation |
| --- | --- |
| Centralize the palette | Explicit dark Material 3 roles, shared fixed roles and status/category tokens in `ui/theme/Color.kt` |
| Apply role corrections | `ui/components/CommonComponents.kt` for selection borders, `ui/home/HomeScreen.kt` and `ui/reminders/RemindersScreen.kt` for status, `ui/ledger/LedgerScreen.kt` and `ui/ledger/OdometerSheet.kt` for filter and date chips, `ui/ledger/MonthlyDashboardScreen.kt` for categorical bars, `ui/tools/TripCalculatorScreen.kt` for financial text and field borders, and `ui/settings/CloudSettingsScreen.kt` for informational text |
| Integrate startup and system bars | `MainActivity.kt` and `AndroidManifest.xml` use added platform resources in `res/values/farmoon_theme.xml`, `res/values-v27/farmoon_theme.xml` and `res/values-v31/farmoon_theme.xml` |
| Verify contrast and behavior | Added `FarmoonWindowThemeTest.kt`, extended `VehicleLogThemeTest.kt`, and recorded build and device evidence in [PLANS.md](../PLANS.md) |

Home reserves the floating entry button clearance in the scroll viewport. This keeps the History and mileage actions tappable after scrolling.

Kotlin paths in the table are relative to the app's package. No files were removed. The work is on `feature/graphite-mint-theme` with the pre-existing working-tree changes preserved.
