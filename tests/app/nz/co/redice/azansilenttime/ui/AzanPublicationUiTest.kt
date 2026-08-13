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
import androidx.compose.ui.test.performTextReplacement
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
    fun `launch splash carries the legacy bell identity`() {
        compose.setContent { AzanSplashScreen() }

        compose.onNodeWithText("Azan Silent Time").assertIsDisplayed()
        compose.onNodeWithTag("legacy-splash-logo").assertIsDisplayed()
    }

    @Test
    fun `today presents only the forward prayer schedule without technical fingerprint`() {
        val now = Instant.parse("2026-08-09T00:00:00Z")
        compose.setContent {
            MaterialTheme {
                AzanTodayScreen(
                    state = todayState(),
                    onPrayerToggle = { _, _ -> },
                    now = now,
                    use24Hour = true,
                )
            }
        }

        compose.onAllNodesWithText("Fajr").assertCountEquals(0)
        compose.onAllNodesWithText("Dhuhr").assertCountEquals(0)
        compose.onNodeWithText("Next · Asr").assertIsDisplayed()
        listOf("Maghrib", "Isha").forEach { prayer ->
            compose.onNodeWithText(prayer).performScrollTo().assertIsDisplayed()
        }
        compose.onAllNodesWithText("raw-fingerprint").assertCountEquals(0)
        compose.onAllNodesWithTag("prayer-toggle").assertCountEquals(0)
    }

    @Test
    fun `today shows the saved-location travel reminder and opens Location`() {
        var openedLocation = false
        compose.setContent {
            MaterialTheme {
                AzanTodayScreen(
                    state = todayState(showTravelReminder = true),
                    onPrayerToggle = { _, _ -> },
                    now = Instant.parse("2026-08-09T00:00:00Z"),
                    use24Hour = true,
                    onLocationSettings = { openedLocation = true },
                )
            }
        }

        compose.onNodeWithText("Travelling? Save your new location so prayer times can be recalculated.")
            .assertIsDisplayed()
        compose.onNodeWithText("Open Location").performClick()
        assertTrue(openedLocation)
    }

    @Test
    fun `today hides the optional travel reminder when disabled`() {
        compose.setContent {
            MaterialTheme {
                AzanTodayScreen(
                    state = todayState(showTravelReminder = false),
                    onPrayerToggle = { _, _ -> },
                    now = Instant.parse("2026-08-09T00:00:00Z"),
                    use24Hour = true,
                )
            }
        }

        compose.onAllNodesWithTag("location-recalculation-help").assertCountEquals(0)
        compose.onAllNodesWithText("Open Location").assertCountEquals(0)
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

        compose.onNodeWithText("Choose a city or use current location, then tap Save location to recalculate prayer times.")
            .assertIsDisplayed()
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
            "Prayer-time method",
            "Asr time calculation",
            "Silent duration",
            "Exact alarms",
            "Do Not Disturb",
            "Calculation details",
        ).forEach { label ->
            compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
        }
        compose.onAllNodesWithText("Madhab").assertCountEquals(0)
        compose.onNodeWithText("Match your local mosque or Islamic authority", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("This changes Asr only", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onAllNodesWithTag("location-latitude").assertCountEquals(0)
        compose.onNodeWithTag("silent-duration-slider").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("silent-duration-custom").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `settings can disable only the saved-location travel reminder`() {
        var showTravelReminder = true
        compose.setContent {
            MaterialTheme {
                AzanSettingsScreen(
                    state = AzanSetupUiState(
                        latitude = "-36.8485",
                        longitude = "174.7633",
                        showTravelReminder = showTravelReminder,
                    ),
                    today = todayState(),
                    onMethodChange = {},
                    onMadhabChange = {},
                    onDurationChange = {},
                    onTravelReminderChange = { showTravelReminder = it },
                    onExactAlarmSettings = {},
                    onDndSettings = {},
                    onSave = {},
                )
            }
        }

        compose.onNodeWithText("Show travel reminder on Today").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("travel-reminder-switch").performClick()
        assertEquals(false, showTravelReminder)
        compose.onNodeWithText("First-location setup stays visible until a location is saved.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `calculation details use one aligned value column`() {
        compose.setContent {
            MaterialTheme {
                AzanSettingsScreen(
                    state = AzanSetupUiState(latitude = "-36.8485", longitude = "174.7633"),
                    today = todayState(),
                    onMethodChange = {},
                    onMadhabChange = {},
                    onDurationChange = {},
                    onExactAlarmSettings = {},
                    onDndSettings = {},
                    onSave = {},
                )
            }
        }

        val tags = listOf("detail-value-latitude", "detail-value-longitude", "detail-value-timezone", "detail-value-method", "detail-value-asr", "detail-value-window")
        val leftEdges = tags.map { tag ->
            compose.onNodeWithTag(tag).performScrollTo().fetchSemanticsNode().boundsInRoot.left
        }
        assertTrue(leftEdges.distinct().size == 1, "Detail values must share one left edge: $leftEdges")
    }

    @Test
    fun `custom duration accepts a non-preset minute value`() {
        var duration = 15L
        compose.setContent {
            MaterialTheme {
                AzanSettingsScreen(
                    state = AzanSetupUiState(
                        latitude = "-36.8485",
                        longitude = "174.7633",
                        durationMinutes = duration,
                    ),
                    today = todayState(),
                    onMethodChange = {},
                    onMadhabChange = {},
                    onDurationChange = { duration = it },
                    onExactAlarmSettings = {},
                    onDndSettings = {},
                    onSave = {},
                )
            }
        }

        compose.onNodeWithTag("silent-duration-custom")
            .performScrollTo()
            .performTextReplacement("37")
        assertEquals(37L, duration)
    }

    @Test
    fun `documented calculation labels and exceptional method warnings are explicit`() {
        assertEquals("Muslim World League (MWL)", PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE.displayLabel)
        assertEquals("Islamic Society of North America (ISNA)", PrayerCalculationMethod.NORTH_AMERICA.displayLabel)
        assertTrue(PrayerCalculationMethod.UMM_AL_QURA.guidance.contains("Ramadan", ignoreCase = true))
        assertTrue(PrayerCalculationMethod.NORTH_AMERICA.guidance.contains("not recommended", ignoreCase = true))
        assertEquals("Earlier Asr", PrayerMadhab.SHAFI.displayLabel)
        assertEquals("Later Asr", PrayerMadhab.HANAFI.displayLabel)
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
        showTravelReminder: Boolean = true,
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
                showTravelReminder = showTravelReminder,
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
