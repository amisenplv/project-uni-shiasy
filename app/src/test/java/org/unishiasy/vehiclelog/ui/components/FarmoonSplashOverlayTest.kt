package org.unishiasy.vehiclelog.ui.components

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FarmoonSplashOverlayTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun splashOverlayDisplaysProgressAndDismissesOnceReady() {
        var ready by mutableStateOf(false)
        var finished by mutableStateOf(false)

        compose.mainClock.autoAdvance = false
        compose.runOnUiThread {
            compose.activity.setContent {
                VehicleLogTheme {
                    if (!finished) {
                        FarmoonSplashOverlay(
                            isReady = ready,
                            darkTheme = false,
                            onFinished = { finished = true },
                            animationsEnabled = true,
                        )
                    }
                }
            }
        }

        compose.mainClock.advanceTimeBy(300L)
        compose.onNodeWithTag(SPLASH_OVERLAY_TEST_TAG).assertIsDisplayed()
        compose.onNodeWithTag(SPLASH_PROGRESS_TEST_TAG, useUnmergedTree = true).assertIsDisplayed()
        assertFalse(finished)

        ready = true
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertTrue(finished)
        compose.onNodeWithTag(SPLASH_OVERLAY_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun splashOverlayDismissesImmediatelyWhenAnimationsDisabledAndReady() {
        var finished = false

        compose.runOnUiThread {
            compose.activity.setContent {
                VehicleLogTheme {
                    if (!finished) {
                        FarmoonSplashOverlay(
                            isReady = true,
                            darkTheme = true,
                            onFinished = { finished = true },
                            animationsEnabled = false,
                        )
                    }
                }
            }
        }

        compose.waitForIdle()
        assertTrue(finished)
    }
}
