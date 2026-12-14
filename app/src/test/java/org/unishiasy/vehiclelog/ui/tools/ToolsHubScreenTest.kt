package org.unishiasy.vehiclelog.ui.tools

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ToolsHubScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun setTestContent(
        darkTheme: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        val act = compose.activity
        act.runOnUiThread {
            act.setContent {
                VehicleLogTheme(darkTheme = darkTheme) {
                    content()
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun defaultFourCardsPreservedWhenReportsExportNull() {
        setTestContent {
            ToolsHubScreen(
                onOpenTripCalculator = {},
                onOpenVehicleManagement = {},
                onOpenReports = {},
                onOpenSettings = {},
            )
        }

        compose.onNodeWithTag("toolsCard:tripCalculator").assertIsDisplayed()
        compose.onNodeWithTag("toolsCard:vehicleManagement").assertIsDisplayed()
        compose.onNodeWithTag("toolsCard:reportsDashboard").assertIsDisplayed()
        compose.onNodeWithTag("toolsCard:settingsBackup").assertIsDisplayed()
        compose.onNodeWithTag("toolsCard:reportsExport").assertDoesNotExist()
    }

    @Test
    fun reportsExportCardRenderedAndClickableWhenProvided() {
        var clicked = false
        setTestContent {
            ToolsHubScreen(
                onOpenTripCalculator = {},
                onOpenVehicleManagement = {},
                onOpenReports = {},
                onOpenSettings = {},
                currentVehicle = VehicleEntity(id = "v1", kind = "car", displayLabel = "پژو ۲۰۶"),
                onOpenReportsExport = { clicked = true },
            )
        }

        val card = compose.onNodeWithTag("toolsCard:reportsExport")
        card.performScrollTo()
        card.assertIsDisplayed()
        card.assertHeightIsAtLeast(48.dp)
        assertFalse(clicked)
        card.performClick()
        assertTrue(clicked)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp")
    fun compact320dp150PercentFontScaleLightAndDarkMeet48dpTargets() {
        for (dark in listOf(false, true)) {
            setTestContent(darkTheme = dark) {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(baseDensity.density, fontScale = 1.5f),
                ) {
                    Box(Modifier.size(320.dp, 640.dp)) {
                        ToolsHubScreen(
                            onOpenTripCalculator = {},
                            onOpenVehicleManagement = {},
                            onOpenReports = {},
                            onOpenSettings = {},
                            currentVehicle = VehicleEntity(id = "v1", kind = "car", displayLabel = "تارا اتومات"),
                            onOpenReportsExport = {},
                        )
                    }
                }
            }

            listOf(
                "toolsCard:tripCalculator",
                "toolsCard:vehicleManagement",
                "toolsCard:reportsDashboard",
                "toolsCard:reportsExport",
                "toolsCard:settingsBackup",
            ).forEach { tag ->
                compose.onNodeWithTag(tag)
                    .performScrollTo()
                    .assertIsDisplayed()
                    .assertWidthIsAtLeast(48.dp)
                    .assertHeightIsAtLeast(48.dp)
            }
        }
    }
}
