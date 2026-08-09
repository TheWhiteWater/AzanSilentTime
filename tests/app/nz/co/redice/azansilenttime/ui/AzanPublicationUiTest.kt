package nz.co.redice.azansilenttime.ui

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals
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
class AzanPublicationUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `today preserves five-prayer legacy home model without technical fingerprint`() {
        compose.setContent {
            MaterialTheme {
                AzanTodayScreen(state = todayState(), onPrayerToggle = { _, _ -> })
            }
        }

        Prayer.entries.forEach { prayer ->
            compose.onNodeWithText(prayer.displayName).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("06:12").assertIsDisplayed()
        compose.onAllNodesWithText("raw-fingerprint").assertCountEquals(0)
    }

    @Test
    fun `location is a focused screen with explicit one-shot action`() {
        var requested = false
        compose.setContent {
            MaterialTheme {
                AzanLocationScreen(
                    state = AzanSetupUiState(),
                    firstRun = false,
                    onLatitudeChange = {},
                    onLongitudeChange = {},
                    onZoneChange = {},
                    onUseCurrentLocation = { requested = true },
                    onSave = {},
                )
            }
        }

        compose.onNodeWithText("Use current location").performClick()
        assertTrue(requested)
        compose.onNodeWithTag("location-latitude").assertIsDisplayed()
        compose.onAllNodesWithText("Calculation method").assertCountEquals(0)
        compose.onAllNodesWithText("Silent duration").assertCountEquals(0)
    }

    @Test
    fun `settings owns calculation duration readiness and provenance`() {
        compose.setContent {
            MaterialTheme {
                AzanSettingsScreen(
                    state = AzanSetupUiState(latitude = "-36.8485", longitude = "174.7633"),
                    today = todayState(exactAlarmReady = false, dndReady = false),
                    onMethodChange = {},
                    onMadhabChange = {},
                    onDurationChange = {},
                    onExactAlarmSettings = {},
                    onDndSettings = {},
                    onSave = {},
                )
            }
        }

        listOf(
            "Calculation method",
            "Madhab",
            "Silent duration",
            "Exact alarms",
            "Do Not Disturb",
            "Calculation details",
        ).forEach { label ->
            compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
        }
        compose.onAllNodesWithTag("location-latitude").assertCountEquals(0)
    }

    @Test
    fun `configured navigation exposes three destinations`() {
        var selected = AzanDestination.TODAY
        compose.setContent {
            MaterialTheme {
                AzanBottomBar(selected = selected, onDestination = { selected = it })
            }
        }

        AzanDestination.entries.forEach { destination ->
            compose.onNodeWithText(destination.label).assertIsDisplayed()
        }
        compose.onNodeWithText("Settings").performClick()
        assertEquals(AzanDestination.SETTINGS, selected)
    }

    private fun todayState(
        exactAlarmReady: Boolean = true,
        dndReady: Boolean = true,
    ): AzanTodayUiState {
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
                calculationFingerprint = "raw-fingerprint",
            ),
            exactAlarmReady = exactAlarmReady,
            dndReady = dndReady,
            runtimeIssue = null,
        )
    }
}
