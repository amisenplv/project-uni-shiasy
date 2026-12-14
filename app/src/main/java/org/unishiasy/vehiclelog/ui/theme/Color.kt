package org.unishiasy.vehiclelog.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import org.unishiasy.vehiclelog.ui.settings.ThemePalette

/** Shared brand colors for the Farmoon Material and semantic themes. */
private object VehicleLogColors {
    // Light Palette
    val CanvasLight = Color(0xFFF3F6F8)
    val SurfaceLight = Color(0xFFFFFFFF)
    val InkLight = Color(0xFF112D34)
    val MutedInkLight = Color(0xFF4D6269)
    val ActionLight = Color(0xFF075A63)
    val OnActionLight = Color(0xFFFFFFFF)
    val WashLight = Color(0xFFDBECEF)
    val RuleLight = Color(0xFFD2E0E3)
    val ControlOutlineLight = Color(0xFF71858B)
    val FocusLight = Color(0xFF125D9A)
    val WarningSurfaceLight = Color(0xFFFFF0D3)
    val OnWarningLight = Color(0xFF694414)
    val WarningEdgeLight = Color(0xFFDDA133)
    val ErrorBackgroundLight = Color(0xFFFAE9E7)
    val DangerLight = Color(0xFFA12C30)
    val OnDangerLight = Color(0xFFFFFFFF)
    val SuccessSurfaceLight = Color(0xFFE4F1E9)
    val SuccessInkLight = Color(0xFF23533B)
    val SuccessEdgeLight = Color(0xFF2E7D32)
    val ScrimLight = Color(0xA3142E35)

    // Graphite & Mint
    val CanvasDark = Color(0xFF101412)
    val SurfaceDark = Color(0xFF1A211E)
    val SurfaceElevatedDark = Color(0xFF232D28)
    val InkDark = Color(0xFFECF3EF)
    val MutedInkDark = Color(0xFF9AA9A1)
    val ActionDark = Color(0xFF59DDB0)
    val OnActionDark = Color(0xFF0B2119)
    val ActionContainerDark = Color(0xFF263A32)
    val SecondaryDark = Color(0xFF87B7A4)
    val RuleDark = Color(0xFF35423B)
    val ControlOutlineDark = Color(0xFF788B81)
    val InformationDark = Color(0xFF79B8F3)
    val InformationContainerDark = Color(0xFF1C3449)
    val WarningSurfaceDark = Color(0xFF382A16)
    val OnWarningDark = Color(0xFFF2BC66)
    val ErrorBackgroundDark = Color(0xFF40242A)
    val DangerDark = Color(0xFFFF7B85)
    val OnDangerDark = Color(0xFF301217)
    val SuccessSurfaceDark = Color(0xFF1C3426)
    val SuccessInkDark = Color(0xFF82D98B)
    val PrimaryFixed = Color(0xFFA9F5DB)
    val OnPrimaryFixedVariant = Color(0xFF294D41)
    val SecondaryFixed = Color(0xFFC4E8D9)
    val OnSecondaryFixedVariant = Color(0xFF294338)
    val TertiaryFixed = Color(0xFFCCE6FC)
    val OnInformation = Color(0xFF10283B)
    val OnTertiaryFixedVariant = Color(0xFF25465F)
    val ScrimDark = Color(0xBD060B08)

}

@Immutable
data class VehicleLogSemanticColors(
    val canvas: Color,
    val surface: Color,
    val ink: Color,
    val mutedInk: Color,
    val action: Color,
    val onAction: Color,
    val wash: Color,
    val rule: Color,
    val controlOutline: Color,
    val focus: Color,
    val warningSurface: Color,
    val onWarning: Color,
    val warningEdge: Color,
    val onWarningEdge: Color,
    val dangerSurface: Color,
    val onDanger: Color,
    val dangerEdge: Color,
    val destructiveButtonFill: Color,
    val onDestructiveButton: Color,
    val successSurface: Color,
    val onSuccess: Color,
    val successEdge: Color,
    val modalScrim: Color,
    val information: Color,
    val dueSurface: Color,
    val onDue: Color,
    val dueEdge: Color,
    val urgencyNormal: Color,
    val urgencyApproaching: Color,
    val urgencyDue: Color,
    private val categorySeries: Map<String, Color>,
) {
    fun chartColor(category: String): Color = categorySeries[category] ?: mutedInk
}

val LocalVehicleLogSemanticColors = staticCompositionLocalOf {
    VehicleLogLightSemanticColors
}

internal val VehicleLogLightSemanticColors = VehicleLogSemanticColors(
    canvas = VehicleLogColors.CanvasLight,
    surface = VehicleLogColors.SurfaceLight,
    ink = VehicleLogColors.InkLight,
    mutedInk = VehicleLogColors.MutedInkLight,
    action = VehicleLogColors.ActionLight,
    onAction = VehicleLogColors.OnActionLight,
    wash = VehicleLogColors.WashLight,
    rule = VehicleLogColors.RuleLight,
    controlOutline = VehicleLogColors.ControlOutlineLight,
    focus = VehicleLogColors.FocusLight,
    warningSurface = VehicleLogColors.WarningSurfaceLight,
    onWarning = VehicleLogColors.OnWarningLight,
    warningEdge = VehicleLogColors.WarningEdgeLight,
    onWarningEdge = VehicleLogColors.InkLight,
    dangerSurface = VehicleLogColors.ErrorBackgroundLight,
    onDanger = VehicleLogColors.DangerLight,
    dangerEdge = VehicleLogColors.DangerLight,
    destructiveButtonFill = VehicleLogColors.DangerLight,
    onDestructiveButton = VehicleLogColors.OnDangerLight,
    successSurface = VehicleLogColors.SuccessSurfaceLight,
    onSuccess = VehicleLogColors.SuccessInkLight,
    successEdge = VehicleLogColors.SuccessEdgeLight,
    modalScrim = VehicleLogColors.ScrimLight,
    information = VehicleLogColors.FocusLight,
    dueSurface = VehicleLogColors.WarningSurfaceLight,
    onDue = VehicleLogColors.OnWarningLight,
    dueEdge = VehicleLogColors.WarningEdgeLight,
    urgencyNormal = VehicleLogColors.ActionLight,
    urgencyApproaching = VehicleLogColors.OnWarningLight,
    urgencyDue = VehicleLogColors.DangerLight,
    categorySeries = mapOf(
        "fuel" to VehicleLogColors.ActionLight,
        "oil_change" to VehicleLogColors.OnWarningLight,
        "repair" to VehicleLogColors.DangerLight,
        "insurance" to VehicleLogColors.FocusLight,
        "parts" to Color(0xFF516126),
        "wash" to VehicleLogColors.MutedInkLight,
    ),
)

internal val VehicleLogDarkSemanticColors = VehicleLogSemanticColors(
    canvas = VehicleLogColors.CanvasDark,
    surface = VehicleLogColors.SurfaceDark,
    ink = VehicleLogColors.InkDark,
    mutedInk = VehicleLogColors.MutedInkDark,
    action = VehicleLogColors.ActionDark,
    onAction = VehicleLogColors.OnActionDark,
    wash = VehicleLogColors.SurfaceElevatedDark,
    rule = VehicleLogColors.RuleDark,
    controlOutline = VehicleLogColors.ControlOutlineDark,
    focus = VehicleLogColors.ActionDark,
    warningSurface = VehicleLogColors.WarningSurfaceDark,
    onWarning = VehicleLogColors.OnWarningDark,
    warningEdge = VehicleLogColors.OnWarningDark,
    onWarningEdge = VehicleLogColors.InkLight,
    dangerSurface = VehicleLogColors.ErrorBackgroundDark,
    onDanger = VehicleLogColors.DangerDark,
    dangerEdge = VehicleLogColors.DangerDark,
    destructiveButtonFill = VehicleLogColors.OnDangerDark,
    onDestructiveButton = VehicleLogColors.DangerDark,
    successSurface = VehicleLogColors.SuccessSurfaceDark,
    onSuccess = VehicleLogColors.SuccessInkDark,
    successEdge = VehicleLogColors.SuccessInkDark,
    modalScrim = VehicleLogColors.ScrimDark,
    information = VehicleLogColors.InformationDark,
    dueSurface = VehicleLogColors.ErrorBackgroundDark,
    onDue = VehicleLogColors.DangerDark,
    dueEdge = VehicleLogColors.DangerDark,
    urgencyNormal = VehicleLogColors.ActionDark,
    urgencyApproaching = VehicleLogColors.OnWarningDark,
    urgencyDue = VehicleLogColors.DangerDark,
    categorySeries = mapOf(
        "fuel" to VehicleLogColors.ActionDark,
        "oil_change" to VehicleLogColors.OnWarningDark,
        "repair" to Color(0xFFE6A78D),
        "insurance" to VehicleLogColors.InformationDark,
        "parts" to Color(0xFFCBD68B),
        "wash" to Color(0xFFB8CEBD),
    ),
)

internal val VehicleLogLightColorScheme = lightColorScheme(
    primary = VehicleLogColors.ActionLight,
    onPrimary = VehicleLogColors.OnActionLight,
    primaryContainer = VehicleLogColors.WashLight,
    onPrimaryContainer = VehicleLogColors.InkLight,
    secondary = VehicleLogColors.MutedInkLight,
    onSecondary = VehicleLogColors.OnActionLight,
    secondaryContainer = VehicleLogColors.WashLight,
    onSecondaryContainer = VehicleLogColors.InkLight,
    tertiary = VehicleLogColors.OnWarningLight,
    onTertiary = VehicleLogColors.WarningSurfaceLight,
    tertiaryContainer = VehicleLogColors.WarningSurfaceLight,
    onTertiaryContainer = VehicleLogColors.OnWarningLight,
    error = VehicleLogColors.DangerLight,
    onError = VehicleLogColors.OnDangerLight,
    errorContainer = VehicleLogColors.ErrorBackgroundLight,
    onErrorContainer = VehicleLogColors.DangerLight,
    background = VehicleLogColors.CanvasLight,
    onBackground = VehicleLogColors.InkLight,
    surface = VehicleLogColors.SurfaceLight,
    onSurface = VehicleLogColors.InkLight,
    surfaceVariant = VehicleLogColors.WashLight,
    onSurfaceVariant = VehicleLogColors.MutedInkLight,
    outline = VehicleLogColors.ControlOutlineLight,
    outlineVariant = VehicleLogColors.RuleLight,
    surfaceTint = VehicleLogColors.ActionLight,
    inverseSurface = VehicleLogColors.InkLight,
    inverseOnSurface = VehicleLogColors.CanvasLight,
    inversePrimary = VehicleLogColors.ActionDark,
    scrim = Color.Black,
    surfaceBright = VehicleLogColors.SurfaceLight,
    surfaceDim = Color(0xFFD6E2E5),
    surfaceContainerLowest = VehicleLogColors.SurfaceLight,
    surfaceContainerLow = Color(0xFFF6FAFB),
    surfaceContainer = Color(0xFFEAF1F3),
    surfaceContainerHigh = Color(0xFFE3ECEF),
    surfaceContainerHighest = Color(0xFFDCE8EB),
    primaryFixed = VehicleLogColors.PrimaryFixed,
    primaryFixedDim = VehicleLogColors.ActionDark,
    onPrimaryFixed = VehicleLogColors.OnActionDark,
    onPrimaryFixedVariant = VehicleLogColors.OnPrimaryFixedVariant,
    secondaryFixed = VehicleLogColors.SecondaryFixed,
    secondaryFixedDim = VehicleLogColors.SecondaryDark,
    onSecondaryFixed = VehicleLogColors.OnActionDark,
    onSecondaryFixedVariant = VehicleLogColors.OnSecondaryFixedVariant,
    tertiaryFixed = VehicleLogColors.TertiaryFixed,
    tertiaryFixedDim = VehicleLogColors.InformationDark,
    onTertiaryFixed = VehicleLogColors.OnInformation,
    onTertiaryFixedVariant = VehicleLogColors.OnTertiaryFixedVariant,
)

internal val VehicleLogDarkColorScheme = darkColorScheme(
    primary = VehicleLogColors.ActionDark,
    onPrimary = VehicleLogColors.OnActionDark,
    primaryContainer = VehicleLogColors.ActionContainerDark,
    onPrimaryContainer = VehicleLogColors.InkDark,
    secondary = VehicleLogColors.SecondaryDark,
    onSecondary = VehicleLogColors.OnActionDark,
    secondaryContainer = Color(0xFF2B3E35),
    onSecondaryContainer = VehicleLogColors.InkDark,
    tertiary = VehicleLogColors.InformationDark,
    onTertiary = VehicleLogColors.OnInformation,
    tertiaryContainer = VehicleLogColors.InformationContainerDark,
    onTertiaryContainer = VehicleLogColors.InkDark,
    error = VehicleLogColors.DangerDark,
    onError = VehicleLogColors.OnDangerDark,
    errorContainer = VehicleLogColors.ErrorBackgroundDark,
    onErrorContainer = VehicleLogColors.DangerDark,
    background = VehicleLogColors.CanvasDark,
    onBackground = VehicleLogColors.InkDark,
    surface = VehicleLogColors.SurfaceDark,
    onSurface = VehicleLogColors.InkDark,
    surfaceVariant = VehicleLogColors.SurfaceElevatedDark,
    onSurfaceVariant = VehicleLogColors.MutedInkDark,
    outline = VehicleLogColors.ControlOutlineDark,
    outlineVariant = VehicleLogColors.RuleDark,
    surfaceTint = VehicleLogColors.MutedInkDark,
    inverseSurface = VehicleLogColors.InkDark,
    inverseOnSurface = VehicleLogColors.CanvasDark,
    inversePrimary = VehicleLogColors.ActionLight,
    scrim = Color.Black,
    surfaceBright = Color(0xFF303C35),
    surfaceDim = VehicleLogColors.CanvasDark,
    surfaceContainerLowest = Color(0xFF0C100E),
    surfaceContainerLow = Color(0xFF151B18),
    surfaceContainer = VehicleLogColors.SurfaceDark,
    surfaceContainerHigh = VehicleLogColors.SurfaceElevatedDark,
    surfaceContainerHighest = Color(0xFF2D3932),
    primaryFixed = VehicleLogColors.PrimaryFixed,
    primaryFixedDim = VehicleLogColors.ActionDark,
    onPrimaryFixed = VehicleLogColors.OnActionDark,
    onPrimaryFixedVariant = VehicleLogColors.OnPrimaryFixedVariant,
    secondaryFixed = VehicleLogColors.SecondaryFixed,
    secondaryFixedDim = VehicleLogColors.SecondaryDark,
    onSecondaryFixed = VehicleLogColors.OnActionDark,
    onSecondaryFixedVariant = VehicleLogColors.OnSecondaryFixedVariant,
    tertiaryFixed = VehicleLogColors.TertiaryFixed,
    tertiaryFixedDim = VehicleLogColors.InformationDark,
    onTertiaryFixed = VehicleLogColors.OnInformation,
    onTertiaryFixedVariant = VehicleLogColors.OnTertiaryFixedVariant,
)

// Navy Slate Palette (inspired by classic automotive telemetry)
internal val NavySlateLightColorScheme = VehicleLogLightColorScheme.copy(
    primary = Color(0xFF1D4ED8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF0F275E),
    secondary = Color(0xFF475569),
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF1E293B),
    background = Color(0xFFF4F6FA),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFFCBD5E1),
    surfaceTint = Color(0xFF1D4ED8),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFEDF2F7),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFD5DFEA),
    inversePrimary = Color(0xFF8AB4F8),
)

internal val NavySlateDarkColorScheme = VehicleLogDarkColorScheme.copy(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF0A1E44),
    primaryContainer = Color(0xFF1E3A6E),
    onPrimaryContainer = Color(0xFFEAF0FF),
    secondary = Color(0xFF94A3B8),
    secondaryContainer = Color(0xFF283548),
    onSecondaryContainer = Color(0xFFE2E8F0),
    background = Color(0xFF0F131A),
    onBackground = Color(0xFFECF1F8),
    surface = Color(0xFF171E29),
    onSurface = Color(0xFFECF1F8),
    surfaceVariant = Color(0xFF212B3B),
    onSurfaceVariant = Color(0xFF9FB0C7),
    outline = Color(0xFF7B8BA3),
    outlineVariant = Color(0xFF313E52),
    surfaceTint = Color(0xFF8AB4F8),
    surfaceContainerLowest = Color(0xFF0B0E14),
    surfaceContainerLow = Color(0xFF131922),
    surfaceContainer = Color(0xFF171E29),
    surfaceContainerHigh = Color(0xFF212B3B),
    surfaceContainerHighest = Color(0xFF2B374B),
    surfaceBright = Color(0xFF334155),
    surfaceDim = Color(0xFF0F131A),
    inversePrimary = Color(0xFF1D4ED8),
)

internal val NavySlateLightSemanticColors = VehicleLogLightSemanticColors.copy(
    canvas = Color(0xFFF4F6FA),
    ink = Color(0xFF0F172A),
    mutedInk = Color(0xFF475569),
    action = Color(0xFF1D4ED8),
    wash = Color(0xFFE2E8F0),
    rule = Color(0xFFCBD5E1),
    controlOutline = Color(0xFF64748B),
    urgencyNormal = Color(0xFF1D4ED8),
)

internal val NavySlateDarkSemanticColors = VehicleLogDarkSemanticColors.copy(
    canvas = Color(0xFF0F131A),
    surface = Color(0xFF171E29),
    ink = Color(0xFFECF1F8),
    mutedInk = Color(0xFF9FB0C7),
    action = Color(0xFF8AB4F8),
    onAction = Color(0xFF0A1E44),
    wash = Color(0xFF212B3B),
    rule = Color(0xFF313E52),
    controlOutline = Color(0xFF7B8BA3),
    focus = Color(0xFF8AB4F8),
    urgencyNormal = Color(0xFF8AB4F8),
)

// Amber Asphalt Palette (warm automotive gauge aesthetic)
internal val AmberAsphaltLightColorScheme = VehicleLogLightColorScheme.copy(
    primary = Color(0xFF9A3412),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFEDD5),
    onPrimaryContainer = Color(0xFF431407),
    secondary = Color(0xFF57534E),
    secondaryContainer = Color(0xFFE7E5E4),
    onSecondaryContainer = Color(0xFF292524),
    background = Color(0xFFF8F6F3),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE7E2DC),
    onSurfaceVariant = Color(0xFF57534E),
    outline = Color(0xFF78716C),
    outlineVariant = Color(0xFFD6D3CE),
    surfaceTint = Color(0xFF9A3412),
    surfaceContainerLow = Color(0xFFFAF8F5),
    surfaceContainer = Color(0xFFF1ECE6),
    surfaceContainerHigh = Color(0xFFEAE3DB),
    surfaceContainerHighest = Color(0xFFE0D7CD),
    inversePrimary = Color(0xFFFDBA74),
)

internal val AmberAsphaltDarkColorScheme = VehicleLogDarkColorScheme.copy(
    primary = Color(0xFFFDBA74),
    onPrimary = Color(0xFF381604),
    primaryContainer = Color(0xFF5C280E),
    onPrimaryContainer = Color(0xFFFFEDD5),
    secondary = Color(0xFFA8A29E),
    secondaryContainer = Color(0xFF35302C),
    onSecondaryContainer = Color(0xFFE7E5E4),
    background = Color(0xFF141210),
    onBackground = Color(0xFFF5F1EC),
    surface = Color(0xFF1E1B18),
    onSurface = Color(0xFFF5F1EC),
    surfaceVariant = Color(0xFF2B2622),
    onSurfaceVariant = Color(0xFFB5ADA5),
    outline = Color(0xFF8A827A),
    outlineVariant = Color(0xFF443C36),
    surfaceTint = Color(0xFFFDBA74),
    surfaceContainerLowest = Color(0xFF0E0D0B),
    surfaceContainerLow = Color(0xFF191614),
    surfaceContainer = Color(0xFF1E1B18),
    surfaceContainerHigh = Color(0xFF2B2622),
    surfaceContainerHighest = Color(0xFF36302A),
    surfaceBright = Color(0xFF3F3832),
    surfaceDim = Color(0xFF141210),
    inversePrimary = Color(0xFF9A3412),
)

internal val AmberAsphaltLightSemanticColors = VehicleLogLightSemanticColors.copy(
    canvas = Color(0xFFF8F6F3),
    ink = Color(0xFF1C1917),
    mutedInk = Color(0xFF57534E),
    action = Color(0xFF9A3412),
    wash = Color(0xFFEAE3DB),
    rule = Color(0xFFD6D3CE),
    controlOutline = Color(0xFF78716C),
    urgencyNormal = Color(0xFF9A3412),
)

internal val AmberAsphaltDarkSemanticColors = VehicleLogDarkSemanticColors.copy(
    canvas = Color(0xFF141210),
    surface = Color(0xFF1E1B18),
    ink = Color(0xFFF5F1EC),
    mutedInk = Color(0xFFB5ADA5),
    action = Color(0xFFFDBA74),
    onAction = Color(0xFF381604),
    wash = Color(0xFF2B2622),
    rule = Color(0xFF443C36),
    controlOutline = Color(0xFF8A827A),
    focus = Color(0xFFFDBA74),
    urgencyNormal = Color(0xFFFDBA74),
)

internal fun resolveColorScheme(
    palette: ThemePalette,
    darkTheme: Boolean,
    context: Context? = null,
): ColorScheme = when (palette) {
    ThemePalette.GRAPHITE_MINT -> if (darkTheme) VehicleLogDarkColorScheme else VehicleLogLightColorScheme
    ThemePalette.NAVY_SLATE -> if (darkTheme) NavySlateDarkColorScheme else NavySlateLightColorScheme
    ThemePalette.AMBER_ASPHALT -> if (darkTheme) AmberAsphaltDarkColorScheme else AmberAsphaltLightColorScheme
    ThemePalette.DYNAMIC -> if (context != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (darkTheme) VehicleLogDarkColorScheme else VehicleLogLightColorScheme
    }
}

internal fun resolveSemanticColors(
    palette: ThemePalette,
    darkTheme: Boolean,
    colorScheme: ColorScheme,
): VehicleLogSemanticColors = when (palette) {
    ThemePalette.GRAPHITE_MINT -> if (darkTheme) VehicleLogDarkSemanticColors else VehicleLogLightSemanticColors
    ThemePalette.NAVY_SLATE -> if (darkTheme) NavySlateDarkSemanticColors else NavySlateLightSemanticColors
    ThemePalette.AMBER_ASPHALT -> if (darkTheme) AmberAsphaltDarkSemanticColors else AmberAsphaltLightSemanticColors
    ThemePalette.DYNAMIC -> {
        val base = if (darkTheme) VehicleLogDarkSemanticColors else VehicleLogLightSemanticColors
        base.copy(
            canvas = colorScheme.background,
            surface = colorScheme.surface,
            ink = colorScheme.onSurface,
            mutedInk = colorScheme.onSurfaceVariant,
            action = colorScheme.primary,
            onAction = colorScheme.onPrimary,
            wash = colorScheme.surfaceVariant,
            rule = colorScheme.outlineVariant,
            controlOutline = colorScheme.outline,
            focus = colorScheme.primary,
            urgencyNormal = colorScheme.primary,
        )
    }
}
