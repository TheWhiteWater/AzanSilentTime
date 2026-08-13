package nz.co.redice.azansilenttime.prayer

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.HighLatitudeRule
import com.batoulapps.adhan.Madhab
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PrayerDomainTest {
    @Test
    fun `prayer order is the five daily prayers`() {
        assertEquals(
            listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA),
            Prayer.entries,
        )
    }

    @Test
    fun `coordinates accept inclusive earth bounds and reject non-finite or out-of-range values`() {
        listOf(
            Coordinates(-90.0, -180.0),
            Coordinates(0.0, 0.0),
            Coordinates(90.0, 180.0),
        )

        listOf(
            Double.NaN to 0.0,
            Double.POSITIVE_INFINITY to 0.0,
            -90.0001 to 0.0,
            90.0001 to 0.0,
            0.0 to -180.0001,
            0.0 to 180.0001,
        ).forEach { (latitude, longitude) ->
            assertFailsWith<IllegalArgumentException> { Coordinates(latitude, longitude) }
        }
    }

    @Test
    fun `calculation input accepts every whole-minute silent duration in the bounded range`() {
        listOf(5L, 11L, 37L, 60L, 120L).forEach { minutes ->
            calculationInput(duration = Duration.ofMinutes(minutes))
        }

        listOf(
            Duration.ZERO,
            Duration.ofMinutes(121),
            Duration.ofMinutes(15).plusSeconds(1),
        ).forEach { duration ->
            assertFailsWith<IllegalArgumentException> { calculationInput(duration = duration) }
        }
    }

    @Test
    fun `domain methods map exactly to accepted Adhan presets`() {
        val expected = mapOf(
            PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE to CalculationMethod.MUSLIM_WORLD_LEAGUE,
            PrayerCalculationMethod.EGYPTIAN to CalculationMethod.EGYPTIAN,
            PrayerCalculationMethod.KARACHI to CalculationMethod.KARACHI,
            PrayerCalculationMethod.UMM_AL_QURA to CalculationMethod.UMM_AL_QURA,
            PrayerCalculationMethod.DUBAI to CalculationMethod.DUBAI,
            PrayerCalculationMethod.MOON_SIGHTING_COMMITTEE to CalculationMethod.MOON_SIGHTING_COMMITTEE,
            PrayerCalculationMethod.NORTH_AMERICA to CalculationMethod.NORTH_AMERICA,
            PrayerCalculationMethod.KUWAIT to CalculationMethod.KUWAIT,
            PrayerCalculationMethod.QATAR to CalculationMethod.QATAR,
            PrayerCalculationMethod.SINGAPORE to CalculationMethod.SINGAPORE,
        )

        assertEquals(expected.keys, PrayerCalculationMethod.entries.toSet())
        expected.forEach { (domain, adhan) ->
            assertEquals(adhan, AdhanCalculationMapping.method(domain))
        }
    }

    @Test
    fun `madhab mapping is direct and high latitude rule is frozen`() {
        val shafi = AdhanCalculationMapping.parameters(
            PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE,
            PrayerMadhab.SHAFI,
        )
        val hanafi = AdhanCalculationMapping.parameters(
            PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE,
            PrayerMadhab.HANAFI,
        )

        assertEquals(Madhab.SHAFI, shafi.madhab)
        assertEquals(Madhab.HANAFI, hanafi.madhab)
        assertEquals(HighLatitudeRule.MIDDLE_OF_THE_NIGHT, shafi.highLatitudeRule)
        assertEquals(HighLatitudeRule.MIDDLE_OF_THE_NIGHT, hanafi.highLatitudeRule)
    }

    private fun calculationInput(
        duration: Duration,
    ): PrayerCalculationInput = PrayerCalculationInput(
        date = LocalDate.of(2026, 8, 10),
        coordinates = Coordinates(-36.8485, 174.7633),
        zoneId = ZoneId.of("Pacific/Auckland"),
        method = PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE,
        madhab = PrayerMadhab.SHAFI,
        silentDuration = duration,
    )
}
