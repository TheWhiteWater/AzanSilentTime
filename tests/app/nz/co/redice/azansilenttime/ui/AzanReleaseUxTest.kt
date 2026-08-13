package nz.co.redice.azansilenttime.ui

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
class AzanReleaseUxTest {
    @get:Rule
    val compose = createComposeRule()

    private val akl = ZoneId.of("Pacific/Auckland")

    // ── window resolver ──

    @Test
    fun `active window with matching open session resolves ACTIVE`() {
        val day = fajrDay(LocalDate.of(2026, 8, 9))
        val now = day.occurrences[0].prayerAt.plusSeconds(120)
        val state = todayState(day = day, activeRuleIds = setOf("azan:fajr"))

        val window = resolvePrimaryAutomationWindow(state, now)

        assertEquals(AzanAutomationWindowStatus.ACTIVE, window.status)
        assertNotNull(window.occurrence)
        assertEquals(Prayer.FAJR, window.occurrence!!.prayer)
        assertNotNull(window.date)
    }

    @Test
    fun `no open session inside window is not ACTIVE resolves next future`() {
        val day = fajrDay(LocalDate.of(2026, 8, 9))
        val now = day.occurrences[0].prayerAt.plusSeconds(120)
        val state = todayState(day = day)

        val window = resolvePrimaryAutomationWindow(state, now)

        assertEquals(AzanAutomationWindowStatus.UPCOMING, window.status)
        assertNotNull(window.occurrence)
        assertEquals(Prayer.DHUHR, window.occurrence!!.prayer)
        assertNull(window.date)
    }

    @Test
    fun `stale session past its window is not ACTIVE`() {
        val day = dhuhrEndedDay(LocalDate.of(2026, 8, 9))
        val now = day.occurrences[1].silentUntil.plusSeconds(60)
        val state = todayState(day = day, activeRuleIds = setOf("azan:dhuhr"))

        val window = resolvePrimaryAutomationWindow(state, now)

        assertEquals(AzanAutomationWindowStatus.UPCOMING, window.status)
    }

    @Test
    fun `after Isha resolves tomorrow enabled Fajr`() {
        val today = ishaEndedDay(LocalDate.of(2026, 8, 9))
        val tomorrow = tomorrowFajrDay(LocalDate.of(2026, 8, 10))
        val now = today.occurrences.last().silentUntil.plusSeconds(60)
        val state = todayState(day = today, prayerDays = listOf(today, tomorrow))

        val window = resolvePrimaryAutomationWindow(state, now)

        assertEquals(AzanAutomationWindowStatus.UPCOMING, window.status)
        assertNotNull(window.occurrence)
        assertEquals(Prayer.FAJR, window.occurrence!!.prayer)
        assertEquals(LocalDate.of(2026, 8, 10), window.date)
    }

    @Test
    fun `legacy partial selection cannot hide a daily prayer from the automatic sequence`() {
        val day = fajrDay(LocalDate.of(2026, 8, 9))
        val now = Instant.parse("2026-08-08T18:00:00Z")
        val config = baseConfig.copy(enabledPrayers = setOf(Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA))
        val state = todayState(config = config, day = day)

        val window = resolvePrimaryAutomationWindow(state, now)

        assertEquals(AzanAutomationWindowStatus.UPCOMING, window.status)
        assertEquals(Prayer.FAJR, window.occurrence!!.prayer)
    }

    @Test
    fun `paused automation still resolves the next prayer`() {
        val day = fajrDay(LocalDate.of(2026, 8, 9))
        val now = Instant.parse("2026-08-08T18:00:00Z")
        val config = baseConfig.copy(automationEnabled = false)
        val state = todayState(config = config, day = day)

        val window = resolvePrimaryAutomationWindow(state, now)

        assertEquals(AzanAutomationWindowStatus.UPCOMING, window.status)
        assertEquals(Prayer.FAJR, window.occurrence?.prayer)
    }

    // ── time formatting ──

    @Test
    fun `formatPrayerTime uses 12-hour clock`() {
        val instant = Instant.parse("2026-08-08T18:12:00Z")

        val result = formatPrayerTime(instant, akl, use24Hour = false, Locale.getDefault())

        assertTrue(result.contains("6:12") || result.contains("06:12"))
        assertTrue(result.contains("AM", ignoreCase = true) || result.contains("am", ignoreCase = true))
    }

    @Test
    fun `formatPrayerTime uses 24-hour clock`() {
        val instant = Instant.parse("2026-08-08T18:12:00Z")

        val result = formatPrayerTime(instant, akl, use24Hour = true, Locale.getDefault())

        assertTrue(result.contains("06:12"))
        assertTrue(!result.contains("AM", ignoreCase = true) && !result.contains("PM", ignoreCase = true))
    }

    // ── hero ──

    @Test
    fun `upcoming hero shows prayer label and time`() {
        val day = fajrDay(LocalDate.of(2026, 8, 9))
        val now = Instant.parse("2026-08-08T17:30:00Z")
        compose.setContent {
            MaterialTheme {
                AzanTodayScreen(
                    state = todayState(day = day),
                    now = now,
                    use24Hour = false,
                    onPrayerToggle = { _, _ -> },
                    onExactAlarmSettings = {},
                    onDndSettings = {},
                )
            }
        }
        compose.onNodeWithText("Next · Fajr").assertIsDisplayed()
        compose.onAllNodesWithText("6:12", substring = true).assertCountEquals(2)
    }

    @Test
    fun `active hero shows alarms-only until copy`() {
        val day = activeFajrDay(LocalDate.of(2026, 8, 9))
        val now = day.occurrences[0].prayerAt.plusSeconds(120)
        compose.setContent {
            MaterialTheme {
                AzanTodayScreen(
                    state = todayState(day = day, activeRuleIds = setOf("azan:fajr")),
                    now = now,
                    use24Hour = false,
                    onPrayerToggle = { _, _ -> },
                    onExactAlarmSettings = {},
                    onDndSettings = {},
                )
            }
        }
        compose.onNodeWithText("Alarms only until", substring = true).assertIsDisplayed()
    }

    @Test
    fun `today hides elapsed prayers and exposes one global automation control`() {
        val day = fajrDay(LocalDate.of(2026, 8, 9))
        val now = day.occurrences[1].silentUntil.plusSeconds(60)
        compose.setContent {
            MaterialTheme {
                AzanTodayScreen(
                    state = todayState(day = day),
                    now = now,
                    use24Hour = true,
                    onPrayerToggle = { _, _ -> },
                )
            }
        }

        compose.onAllNodesWithText("Fajr").assertCountEquals(0)
        compose.onAllNodesWithText("Dhuhr").assertCountEquals(0)
        compose.onNodeWithText("Pause automatic silence").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Open Location").assertIsDisplayed()
    }

    @Test
    fun `paused today still shows next prayer and resume action`() {
        val day = fajrDay(LocalDate.of(2026, 8, 9))
        val config = baseConfig.copy(automationEnabled = false)
        compose.setContent {
            MaterialTheme {
                AzanTodayScreen(
                    state = todayState(config = config, day = day),
                    now = Instant.parse("2026-08-08T18:00:00Z"),
                    use24Hour = true,
                    onPrayerToggle = { _, _ -> },
                )
            }
        }

        compose.onNodeWithText("Next · Fajr").assertIsDisplayed()
        compose.onNodeWithText("Resume automatic silence").performScrollTo().assertIsDisplayed()
    }

    // ── readiness ──

    @Test
    fun `ready shows Automation running when both access granted and no runtime issue`() {
        compose.setContent {
            MaterialTheme {
                AzanTodayScreen(
                    state = todayState(),
                    now = Instant.parse("2026-08-08T18:12:00Z"),
                    use24Hour = false,
                    onPrayerToggle = { _, _ -> },
                    onExactAlarmSettings = {},
                    onDndSettings = {},
                )
            }
        }
        compose.onNodeWithText("Automation running").assertIsDisplayed()
    }

    @Test
    fun `missing alarm or DND access surfaces direct action callbacks`() {
        var alarmClicked = false
        var dndClicked = false
        compose.setContent {
            MaterialTheme {
                AzanTodayScreen(
                    state = todayState(exactAlarmReady = false, dndReady = false),
                    now = Instant.parse("2026-08-08T18:12:00Z"),
                    use24Hour = false,
                    onPrayerToggle = { _, _ -> },
                    onExactAlarmSettings = { alarmClicked = true },
                    onDndSettings = { dndClicked = true },
                )
            }
        }
        compose.onNodeWithText("Open exact alarm settings").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Open Do Not Disturb settings").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Open exact alarm settings").performClick()
        assertTrue(alarmClicked)
        compose.onNodeWithText("Open Do Not Disturb settings").performClick()
        assertTrue(dndClicked)
    }

    @Test
    fun `runtime issue suppresses ready and stays visible`() {
        compose.setContent {
            MaterialTheme {
                AzanTodayScreen(
                    state = todayState(runtimeIssue = "ModeKit recovery failed"),
                    now = Instant.parse("2026-08-08T18:12:00Z"),
                    use24Hour = false,
                    onPrayerToggle = { _, _ -> },
                    onExactAlarmSettings = {},
                    onDndSettings = {},
                )
            }
        }
        compose.onNodeWithText("Automation running").assertIsNotDisplayed()
        compose.onNodeWithText("ModeKit recovery failed").assertIsDisplayed()
    }

    // ── settings About and privacy ──

    @Test
    fun `settings About and privacy asserts all contract disclosures`() {
        compose.setContent {
            MaterialTheme {
                AzanSettingsScreen(
                    state = nz.co.redice.azansilenttime.ui.AzanSetupUiState(
                        latitude = "-36.8485",
                        longitude = "174.7633",
                    ),
                    today = todayState(),
                    appVersion = "0.1.0",
                    onMethodChange = {},
                    onMadhabChange = {},
                    onDurationChange = {},
                    onExactAlarmSettings = {},
                    onDndSettings = {},
                    onSave = {},
                )
            }
        }
        val disclosures = listOf(
            "0.1.0",
            "locally on this device",
            "No ads",
            "No analytics",
            "No account",
            "does not use the Internet",
            "one-time location",
            "Calculated guidance only",
            "GeoNames",
        )
        disclosures.forEach { text ->
            compose.onNodeWithText(text, substring = true).performScrollTo().assertIsDisplayed()
        }
        compose.onAllNodesWithText("alarms-only", substring = true).assertCountEquals(2)
    }

    // ── fixtures ──

    private val baseConfig = AzanConfiguration(
        locationMode = LocationMode.MANUAL,
        coordinates = Coordinates(-36.8485, 174.7633),
        zoneId = akl,
        locationNeedsConfirmation = false,
        method = PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE,
        madhab = PrayerMadhab.SHAFI,
        enabledPrayers = Prayer.entries.toSet(),
        silentDuration = Duration.ofMinutes(15),
        locationLabel = "Auckland",
        revision = 1,
        createdAt = Instant.parse("2026-08-08T18:12:00Z"),
        updatedAt = Instant.parse("2026-08-08T18:12:00Z"),
    )

    private fun todayState(
        config: AzanConfiguration = baseConfig,
        day: PrayerDay = fajrDay(LocalDate.of(2026, 8, 9)),
        prayerDays: List<PrayerDay> = listOf(day),
        activeRuleIds: Set<String> = emptySet(),
        exactAlarmReady: Boolean = true,
        dndReady: Boolean = true,
        runtimeIssue: String? = null,
    ): AzanTodayUiState = AzanTodayUiState(
        configuration = config,
        day = day,
        prayerDays = prayerDays,
        activeRuleIds = activeRuleIds,
        exactAlarmReady = exactAlarmReady,
        dndReady = dndReady,
        runtimeIssue = runtimeIssue,
    )

    private fun fajrDay(date: LocalDate): PrayerDay {
        val base = Instant.parse("2026-08-08T18:12:00Z")
        return PrayerDay(
            date = date,
            occurrences = Prayer.entries.mapIndexed { index, prayer ->
                val at = base.plusSeconds(index * 10_800L)
                PrayerOccurrence(prayer, at, at.plusSeconds(900))
            },
            calculationFingerprint = "test-fingerprint",
        )
    }

    private fun tomorrowFajrDay(date: LocalDate): PrayerDay {
        val base = Instant.parse("2026-08-09T18:12:00Z")
        return PrayerDay(
            date = date,
            occurrences = Prayer.entries.mapIndexed { index, prayer ->
                val at = base.plusSeconds(index * 10_800L)
                PrayerOccurrence(prayer, at, at.plusSeconds(900))
            },
            calculationFingerprint = "test-fingerprint",
        )
    }

    private fun activeFajrDay(date: LocalDate): PrayerDay {
        val base = Instant.parse("2026-08-08T18:12:00Z")
        return PrayerDay(
            date = date,
            occurrences = listOf(
                PrayerOccurrence(Prayer.FAJR, base, base.plusSeconds(900)),
            ) + Prayer.entries.drop(1).mapIndexed { index, prayer ->
                val at = base.plusSeconds((index + 1) * 10_800L)
                PrayerOccurrence(prayer, at, at.plusSeconds(900))
            },
            calculationFingerprint = "test-fingerprint",
        )
    }

    private fun dhuhrEndedDay(date: LocalDate): PrayerDay {
        val base = Instant.parse("2026-08-08T18:12:00Z")
        val past = base.minusSeconds(86_400)
        return PrayerDay(
            date = date,
            occurrences = listOf(
                PrayerOccurrence(Prayer.FAJR, past, past.plusSeconds(900)),
                PrayerOccurrence(Prayer.DHUHR, past.plusSeconds(10_800), past.plusSeconds(11_700)),
            ) + Prayer.entries.drop(2).mapIndexed { index, prayer ->
                val at = base.plusSeconds((index + 2) * 10_800L)
                PrayerOccurrence(prayer, at, at.plusSeconds(900))
            },
            calculationFingerprint = "test-fingerprint",
        )
    }

    private fun ishaEndedDay(date: LocalDate): PrayerDay {
        val base = Instant.parse("2026-08-08T18:12:00Z")
        return PrayerDay(
            date = date,
            occurrences = Prayer.entries.mapIndexed { index, prayer ->
                val at = base.plusSeconds(index * 7_200L)
                PrayerOccurrence(prayer, at, at.plusSeconds(900))
            },
            calculationFingerprint = "test-fingerprint",
        )
    }
}
