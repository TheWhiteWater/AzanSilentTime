package nz.co.redice.azansilenttime.ui

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertIs
import nz.co.redice.azansilenttime.prayer.Coordinates
import nz.co.redice.azansilenttime.prayer.Prayer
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
    fun `setup exposes all prayer controls and disabled save on narrow screen`() {
        compose.setContent {
            MaterialTheme {
                AzanSetupScreen(
                    state = AzanSetupUiState(
                        latitude = "bad",
                        longitude = "174.7633",
                        zoneId = "Pacific/Auckland",
                        enabledPrayers = Prayer.entries.toSet(),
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

        Prayer.entries.forEach { prayer ->
            compose.onNodeWithText(prayer.displayName).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithTag("setup-save").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithText("Enter valid latitude, longitude, and IANA timezone").assertIsDisplayed()
    }
}
