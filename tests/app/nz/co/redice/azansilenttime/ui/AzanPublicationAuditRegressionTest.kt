package nz.co.redice.azansilenttime.ui

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import nz.co.redice.azansilenttime.configuration.AzanConfiguration
import nz.co.redice.azansilenttime.configuration.LocationMode
import nz.co.redice.azansilenttime.prayer.Coordinates
import nz.co.redice.azansilenttime.prayer.Prayer
import nz.co.redice.azansilenttime.prayer.PrayerCalculationMethod
import nz.co.redice.azansilenttime.prayer.PrayerDay
import nz.co.redice.azansilenttime.prayer.PrayerMadhab
import nz.co.redice.azansilenttime.prayer.PrayerOccurrence
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h900dp", application = Application::class)
class AzanPublicationAuditRegressionTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `prayer switches expose prayer-specific accessibility labels`() {
        compose.setContent {
            MaterialTheme {
                AzanTodayScreen(todayState(), onPrayerToggle = { _, _ -> })
            }
        }

        Prayer.entries.forEach { prayer ->
            compose.onNodeWithContentDescription("${prayer.displayName} silent window")
                .assertIsDisplayed()
        }
    }

    @Test
    fun `first launch is focused on location without configured navigation`() {
        compose.setContent {
            MaterialTheme {
                AzanLocationScreen(
                    state = AzanSetupUiState(),
                    firstRun = true,
                    onLatitudeChange = {},
                    onLongitudeChange = {},
                    onZoneChange = {},
                    onUseCurrentLocation = {},
                    onSave = {},
                )
            }
        }

        compose.onNodeWithText("Set your location").assertIsDisplayed()
        compose.onNodeWithText("Use current location").assertIsDisplayed()
        compose.onAllNodesWithText("Today").assertCountEquals(0)
        compose.onAllNodesWithText("Settings").assertCountEquals(0)
    }

    @Test
    fun `one-shot result records current-device provenance and explicit timezone`() {
        val result = AzanSetupUiState().withCurrentLocation(
            latitude = -36.85,
            longitude = 174.76,
            zoneId = ZoneId.of("Pacific/Auckland"),
        )

        assertEquals(LocationMode.CURRENT_DEVICE, result.locationMode)
        assertEquals("Current device", result.locationLabel)
        assertEquals("Pacific/Auckland", result.zoneId)
        assertIs<AzanSetupValidation.Valid>(result.validation)
    }

    @Test
    fun `resume does not overwrite an in-flight location result`() {
        assertFalse(shouldReloadConfigurationOnResume(configured = true, locating = true))
        assertTrue(shouldReloadConfigurationOnResume(configured = true, locating = false))
        assertFalse(shouldReloadConfigurationOnResume(configured = false, locating = false))
    }

    @Test
    fun `transition diagnostic cannot be exposed by release build`() {
        assertFalse(shouldShowTransitionDiagnostic(debug = false, hasAction = true))
        assertFalse(shouldShowTransitionDiagnostic(debug = true, hasAction = false))
        assertTrue(shouldShowTransitionDiagnostic(debug = true, hasAction = true))
    }

    private fun todayState(): AzanTodayUiState {
        val zone = ZoneId.of("Pacific/Auckland")
        val date = LocalDate.of(2026, 8, 9)
        val first = Instant.parse("2026-08-08T18:12:00Z")
        return AzanTodayUiState(
            configuration = AzanConfiguration(
                locationMode = LocationMode.MANUAL,
                coordinates = Coordinates(-36.8485, 174.7633),
                zoneId = zone,
                locationNeedsConfirmation = false,
                method = PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE,
                madhab = PrayerMadhab.SHAFI,
                enabledPrayers = Prayer.entries.toSet(),
                silentDuration = Duration.ofMinutes(15),
                locationLabel = "Auckland",
                revision = 1,
                createdAt = first,
                updatedAt = first,
            ),
            day = PrayerDay(
                date = date,
                occurrences = Prayer.entries.mapIndexed { index, prayer ->
                    val prayerAt = first.plusSeconds(index * 10_800L)
                    PrayerOccurrence(prayer, prayerAt, prayerAt.plusSeconds(900))
                },
                calculationFingerprint = "fingerprint",
            ),
            exactAlarmReady = true,
            dndReady = true,
            runtimeIssue = null,
        )
    }
}
