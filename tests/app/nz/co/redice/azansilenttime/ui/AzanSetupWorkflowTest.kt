package nz.co.redice.azansilenttime.ui

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertIs
import nz.co.redice.azansilenttime.prayer.Coordinates
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h900dp", application = Application::class)
class AzanSetupWorkflowTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `validator returns typed coordinates and IANA timezone`() {
        val result = AzanSetupInputValidator.validate("-36.8485", "174.7633", "Pacific/Auckland")

        val valid = assertIs<AzanSetupValidation.Valid>(result)
        assertEquals(Coordinates(-36.8485, 174.7633), valid.coordinates)
        assertEquals(ZoneId.of("Pacific/Auckland"), valid.zoneId)
    }

    @Test
    fun `validator rejects invalid coordinates and timezone without defaults`() {
        assertIs<AzanSetupValidation.Invalid>(AzanSetupInputValidator.validate("91", "174", "Pacific/Auckland"))
        assertIs<AzanSetupValidation.Invalid>(AzanSetupInputValidator.validate("-36", "181", "Pacific/Auckland"))
        assertIs<AzanSetupValidation.Invalid>(AzanSetupInputValidator.validate("-36", "174", "Auckland"))
    }

    @Test
    fun `first location onboarding owns duration and cannot be dismissed`() {
        var duration = 15L
        compose.setContent {
            MaterialTheme {
                AzanLocationScreen(
                    state = AzanSetupUiState(durationMinutes = duration),
                    firstRun = true,
                    onLatitudeChange = {},
                    onLongitudeChange = {},
                    onZoneChange = {},
                    onUseCurrentLocation = {},
                    onSave = {},
                    onDurationChange = { duration = it },
                    advancedInitiallyExpanded = false,
                )
            }
        }

        compose.onNodeWithText("1 · Choose your location").assertIsDisplayed()
        compose.onNodeWithText("2 · Choose silent duration").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("onboarding-duration-custom").performScrollTo().performTextReplacement("37")
        assertEquals(37L, duration)
        compose.onNodeWithText("Save and start").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithTag("onboarding-dismiss").assertDoesNotExist()
    }

    @Test
    fun `setup omits per-prayer controls and keeps disabled save on narrow screen`() {
        compose.setContent {
            MaterialTheme {
                AzanSetupScreen(
                    state = AzanSetupUiState(
                        latitude = "bad",
                        longitude = "174.7633",
                        zoneId = "Pacific/Auckland",
                    ),
                    onLatitudeChange = {},
                    onLongitudeChange = {},
                    onZoneChange = {},
                    onMethodChange = {},
                    onMadhabChange = {},
                    onPrayerToggle = { _, _ -> },
                    onDurationChange = {},
                    onSave = {},
                )
            }
        }

        compose.onNodeWithText("All five daily prayers are silenced automatically.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("setup-save").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithText("Enter valid latitude, longitude, and IANA timezone").assertIsDisplayed()
    }
}
