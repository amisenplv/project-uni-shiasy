package org.unishiasy.vehiclelog.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.unishiasy.vehiclelog.ui.settings.ThemePalette

class VehicleLogThemeTest {

    @Test
    fun lightColorSchemeMatchesApprovedDesign() {
        assertEquals(Color(0xFF075A63), VehicleLogLightColorScheme.primary)
        assertEquals(Color(0xFFA12C30), VehicleLogLightColorScheme.error)
        assertEquals(Color(0xFFF3F6F8), VehicleLogLightColorScheme.background)
        assertEquals(Color(0xFFFFFFFF), VehicleLogLightColorScheme.surface)
        assertEquals(Color(0xFFFFF0D3), VehicleLogLightSemanticColors.warningSurface)
    }

    @Test
    fun darkColorSchemeMatchesApprovedDesign() {
        assertEquals(Color(0xFF59DDB0), VehicleLogDarkColorScheme.primary)
        assertEquals(Color(0xFFFF7B85), VehicleLogDarkColorScheme.error)
        assertEquals(Color(0xFF101412), VehicleLogDarkColorScheme.background)
        assertEquals(Color(0xFF1A211E), VehicleLogDarkColorScheme.surface)
        assertEquals(Color(0xFF382A16), VehicleLogDarkSemanticColors.warningSurface)
    }

    @Test
    fun cardAndModalCornersUseDistinctMaterialRoles() {
        val size = androidx.compose.ui.geometry.Size(100f, 100f)
        val density = androidx.compose.ui.unit.Density(1f)
        assertEquals(12.dp, (VehicleLogShapes.medium as RoundedCornerShape).topStart.toPx(size, density).dp)
        assertEquals(28.dp, (VehicleLogShapes.extraLarge as RoundedCornerShape).topStart.toPx(size, density).dp)
        assertEquals(28.dp, SheetShape.topStart.toPx(size, density).dp)
        assertEquals(0.dp, SheetShape.bottomStart.toPx(size, density).dp)
    }

    @Test
    fun typographyConfiguredForPersianWithoutLetterSpacing() {
        assertEquals(0.sp, VehicleLogTypography.headlineLarge.letterSpacing)
        assertEquals(0.sp, VehicleLogTypography.headlineMedium.letterSpacing)
        assertEquals(0.sp, VehicleLogTypography.bodyLarge.letterSpacing)
        assertEquals("fa", VehicleLogTypography.bodyLarge.localeList?.get(0)?.language)
    }

    @Test
    fun warningTokensMeetWcagAaContrastInLightAndDarkThemes() {
        assertTrue(contrastRatio(VehicleLogLightSemanticColors.onWarningEdge, VehicleLogLightSemanticColors.warningEdge) >= 4.5)
        assertTrue(contrastRatio(VehicleLogDarkSemanticColors.onWarningEdge, VehicleLogDarkSemanticColors.warningEdge) >= 4.5)
        assertTrue(contrastRatio(VehicleLogLightSemanticColors.onWarning, VehicleLogLightSemanticColors.warningSurface) >= 4.5)
        assertTrue(contrastRatio(VehicleLogDarkSemanticColors.onWarning, VehicleLogDarkSemanticColors.warningSurface) >= 4.5)
    }

    @Test
    fun darkTextAndStatusPairsMeetWcagAa() {
        val scheme = VehicleLogDarkColorScheme
        val semantic = VehicleLogDarkSemanticColors
        assertContrast("Canvas text", scheme.onBackground, scheme.background)
        assertContrast("Primary button and selected navigation", scheme.onPrimary, scheme.primary)
        assertContrast("Primary container", scheme.onPrimaryContainer, scheme.primaryContainer)
        assertContrast("Secondary role", scheme.onSecondary, scheme.secondary)
        assertContrast("Secondary container", scheme.onSecondaryContainer, scheme.secondaryContainer)
        assertContrast("Information role", scheme.onTertiary, scheme.tertiary)
        assertContrast("Information container", scheme.onTertiaryContainer, scheme.tertiaryContainer)
        assertContrast("Information text", semantic.information, scheme.background)
        assertContrast("Warning badge", semantic.onWarning, semantic.warningSurface)
        assertContrast("Due badge", semantic.onDue, semantic.dueSurface)
        assertContrast("Completed badge", semantic.onSuccess, semantic.successSurface)
        assertContrast("Error container", scheme.onErrorContainer, scheme.errorContainer)
        assertContrast("Error button", scheme.onError, scheme.error)
        assertContrast("Snackbar", scheme.inverseOnSurface, scheme.inverseSurface)
        assertContrast("Snackbar action", scheme.inversePrimary, scheme.inverseSurface)
        for (surface in listOf(scheme.surface, scheme.surfaceContainerHigh, scheme.surfaceContainerHighest, scheme.surfaceBright)) {
            assertContrast("Primary text on $surface", scheme.onSurface, surface)
            assertContrast("Secondary text on $surface", scheme.onSurfaceVariant, surface)
            assertContrast("Control outline on $surface", scheme.outline, surface, 3.0)
            assertContrast("Focus indicator on $surface", scheme.primary, surface, 3.0)
        }
    }

    @Test
    fun chartBarsHaveContrastAgainstTheirTracksInBothThemes() {
        for (semantic in listOf(VehicleLogLightSemanticColors, VehicleLogDarkSemanticColors)) {
            for (category in listOf("fuel", "oil_change", "repair", "insurance", "parts", "wash", "other")) {
                assertContrast("$category chart bar", semantic.chartColor(category), semantic.wash, 3.0)
            }
            assertContrast("Report labels", semantic.ink, semantic.surface)
        }
    }

    @Test
    fun urgencyTokensMeetWcagAaContrastInLightAndDarkThemes() {
        for (semantic in listOf(VehicleLogLightSemanticColors, VehicleLogDarkSemanticColors)) {
            assertContrast("urgencyNormal on wash", semantic.urgencyNormal, semantic.wash, 3.0)
            assertContrast("urgencyApproaching on wash", semantic.urgencyApproaching, semantic.wash, 3.0)
            assertContrast("urgencyDue on wash", semantic.urgencyDue, semantic.wash, 3.0)
            assertContrast("urgencyDue on dueSurface", semantic.urgencyDue, semantic.dueSurface, 3.0)
            assertContrast("urgencyApproaching on warningSurface", semantic.urgencyApproaching, semantic.warningSurface, 3.0)
        }
    }

    @Test
    fun allStaticPalettesMeetWcagAaContrastInLightAndDark() {
        for (palette in listOf(ThemePalette.GRAPHITE_MINT, ThemePalette.NAVY_SLATE, ThemePalette.AMBER_ASPHALT)) {
            assertEquals(palette, ThemePalette.fromStorage(palette.name))
            for (dark in listOf(false, true)) {
                val scheme = resolveColorScheme(palette, darkTheme = dark)
                val semantic = resolveSemanticColors(palette, darkTheme = dark, colorScheme = scheme)
                val tag = "$palette/${if (dark) "dark" else "light"}"
                assertContrast("$tag onBackground", scheme.onBackground, scheme.background)
                assertContrast("$tag onPrimary", scheme.onPrimary, scheme.primary)
                assertContrast("$tag onPrimaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer)
                assertContrast("$tag onSurface", scheme.onSurface, scheme.surface)
                assertContrast("$tag onSurfaceVariant", scheme.onSurfaceVariant, scheme.surface)
                assertContrast("$tag urgencyNormal on wash", semantic.urgencyNormal, semantic.wash, 3.0)
            }
        }
    }

    @Test
    fun themeModeDefaultsToLightWhilePreservingExplicitValues() {
        assertEquals(org.unishiasy.vehiclelog.ui.settings.ThemeMode.LIGHT, org.unishiasy.vehiclelog.ui.settings.ThemeMode.fromStorage(null))
        assertEquals(org.unishiasy.vehiclelog.ui.settings.ThemeMode.LIGHT, org.unishiasy.vehiclelog.ui.settings.ThemeMode.fromStorage("UNKNOWN"))
        assertEquals(org.unishiasy.vehiclelog.ui.settings.ThemeMode.LIGHT, org.unishiasy.vehiclelog.ui.settings.ThemeMode.fromStorage("LIGHT"))
        assertEquals(org.unishiasy.vehiclelog.ui.settings.ThemeMode.DARK, org.unishiasy.vehiclelog.ui.settings.ThemeMode.fromStorage("DARK"))
        assertEquals(org.unishiasy.vehiclelog.ui.settings.ThemeMode.SYSTEM, org.unishiasy.vehiclelog.ui.settings.ThemeMode.fromStorage("SYSTEM"))
    }

    private fun assertContrast(label: String, foreground: Color, background: Color, minimum: Double = 4.5) {
        val ratio = contrastRatio(foreground, background)
        assertTrue("$label requires $minimum:1, got $ratio:1", ratio >= minimum)
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = foreground.luminance().toDouble()
        val l2 = background.luminance().toDouble()
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
