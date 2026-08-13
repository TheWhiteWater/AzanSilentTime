package nz.co.redice.azansilenttime.configuration

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import nz.co.redice.azansilenttime.prayer.Coordinates
import nz.co.redice.azansilenttime.prayer.Prayer
import nz.co.redice.azansilenttime.prayer.PrayerCalculationMethod
import nz.co.redice.azansilenttime.prayer.PrayerMadhab

class AzanConfigurationModelTest {
    @Test
    fun `draft validates manual confirmation and bounded whole-minute duration invariants`() {
        draft(locationMode = LocationMode.MANUAL, locationNeedsConfirmation = false)
        draft(silentDuration = Duration.ofMinutes(37))

        assertFailsWith<IllegalArgumentException> {
            draft(locationMode = LocationMode.MANUAL, locationNeedsConfirmation = true)
        }
        assertFailsWith<IllegalArgumentException> {
            draft(silentDuration = Duration.ofMinutes(15).plusSeconds(1))
        }
    }

    @Test
    fun `durable configuration requires positive revision and ordered timestamps`() {
        val draft = draft()
        val createdAt = Instant.parse("2026-08-09T00:00:00Z")

        assertFailsWith<IllegalArgumentException> {
            AzanConfiguration.fromDraft(draft, revision = 0, createdAt = createdAt, updatedAt = createdAt)
        }
        assertFailsWith<IllegalArgumentException> {
            AzanConfiguration.fromDraft(
                draft,
                revision = 1,
                createdAt = createdAt,
                updatedAt = createdAt.minusSeconds(1),
            )
        }
    }

    @Test
    fun `draft owns typed domain values without Android or persistence types`() {
        val draft = draft()

        assertEquals(LocationMode.CURRENT_DEVICE, draft.locationMode)
        assertEquals(Coordinates(-36.8485, 174.7633), draft.coordinates)
        assertEquals(ZoneId.of("Pacific/Auckland"), draft.zoneId)
        assertEquals(setOf(Prayer.FAJR, Prayer.MAGHRIB), draft.enabledPrayers)
        assertEquals(PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE, draft.method)
        assertEquals(PrayerMadhab.SHAFI, draft.madhab)
    }

    private fun draft(
        locationMode: LocationMode = LocationMode.CURRENT_DEVICE,
        locationNeedsConfirmation: Boolean = false,
        silentDuration: Duration = Duration.ofMinutes(15),
    ) = AzanConfigurationDraft(
        locationMode = locationMode,
        coordinates = Coordinates(-36.8485, 174.7633),
        zoneId = ZoneId.of("Pacific/Auckland"),
        locationNeedsConfirmation = locationNeedsConfirmation,
        method = PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE,
        madhab = PrayerMadhab.SHAFI,
        enabledPrayers = setOf(Prayer.FAJR, Prayer.MAGHRIB),
        silentDuration = silentDuration,
        locationLabel = " Auckland ",
    )
}
