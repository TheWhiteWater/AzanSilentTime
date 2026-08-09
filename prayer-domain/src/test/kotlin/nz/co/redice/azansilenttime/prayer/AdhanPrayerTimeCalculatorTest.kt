package nz.co.redice.azansilenttime.prayer

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AdhanPrayerTimeCalculatorTest {
    private val calculator: PrayerTimeCalculator = AdhanPrayerTimeCalculator()

    @Test
    fun `Auckland Muslim World League fixture returns canonical minute instants and windows`() {
        val day = calculator.calculate(aucklandInput())

        assertEquals(LocalDate.of(2026, 8, 10), day.date)
        assertEquals(
            mapOf(
                Prayer.FAJR to Instant.parse("2026-08-09T17:43:00Z"),
                Prayer.DHUHR to Instant.parse("2026-08-10T00:27:00Z"),
                Prayer.ASR to Instant.parse("2026-08-10T03:20:00Z"),
                Prayer.MAGHRIB to Instant.parse("2026-08-10T05:43:00Z"),
                Prayer.ISHA to Instant.parse("2026-08-10T07:06:00Z"),
            ),
            day.occurrences.associate { it.prayer to it.prayerAt },
        )
        assertTrue(day.occurrences.all { it.prayerAt.nano == 0 })
        assertTrue(day.occurrences.all { it.silentUntil == it.prayerAt.plus(Duration.ofMinutes(15)) })
    }

    @Test
    fun `New York DST-day fixture uses requested local date with offset change`() {
        val input = PrayerCalculationInput(
            date = LocalDate.of(2026, 3, 8),
            coordinates = Coordinates(40.7128, -74.0060),
            zoneId = ZoneId.of("America/New_York"),
            method = PrayerCalculationMethod.NORTH_AMERICA,
            madhab = PrayerMadhab.SHAFI,
            silentDuration = Duration.ofMinutes(10),
        )

        val day = calculator.calculate(input)

        assertEquals(
            listOf(
                "2026-03-08T10:04:00Z",
                "2026-03-08T17:08:00Z",
                "2026-03-08T20:23:00Z",
                "2026-03-08T22:55:00Z",
                "2026-03-09T00:10:00Z",
            ).map(Instant::parse),
            day.occurrences.map(PrayerOccurrence::prayerAt),
        )
        assertTrue(day.occurrences.all { it.prayerAt.atZone(input.zoneId).toLocalDate() == input.date })
    }

    @Test
    fun `Tromso fixture uses frozen middle-of-night high-latitude rule`() {
        val input = PrayerCalculationInput(
            date = LocalDate.of(2026, 4, 15),
            coordinates = Coordinates(69.6492, 18.9553),
            zoneId = ZoneId.of("Europe/Oslo"),
            method = PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE,
            madhab = PrayerMadhab.SHAFI,
            silentDuration = Duration.ofMinutes(20),
        )

        val day = calculator.calculate(input)

        assertEquals(
            listOf(
                "2026-04-14T22:48:00Z",
                "2026-04-15T10:45:00Z",
                "2026-04-15T14:35:00Z",
                "2026-04-15T18:49:00Z",
                "2026-04-15T22:43:00Z",
            ).map(Instant::parse),
            day.occurrences.map(PrayerOccurrence::prayerAt),
        )
        assertEquals(input.date.plusDays(1), day.occurrences.last().prayerAt.atZone(input.zoneId).toLocalDate())
    }

    @Test
    fun `Hanafi changes Auckland Asr while other prayer fixtures stay equal`() {
        val shafi = calculator.calculate(aucklandInput(madhab = PrayerMadhab.SHAFI))
        val hanafi = calculator.calculate(aucklandInput(madhab = PrayerMadhab.HANAFI))
        val shafiByPrayer = shafi.occurrences.associateBy(PrayerOccurrence::prayer)
        val hanafiByPrayer = hanafi.occurrences.associateBy(PrayerOccurrence::prayer)

        assertEquals(Instant.parse("2026-08-10T03:20:00Z"), shafiByPrayer.getValue(Prayer.ASR).prayerAt)
        assertEquals(Instant.parse("2026-08-10T04:03:00Z"), hanafiByPrayer.getValue(Prayer.ASR).prayerAt)
        Prayer.entries.filterNot { it == Prayer.ASR }.forEach { prayer ->
            assertEquals(shafiByPrayer.getValue(prayer).prayerAt, hanafiByPrayer.getValue(prayer).prayerAt)
        }
    }

    @Test
    fun `raw sub-minute values are truncated before validation and output`() {
        val raw = validRaw().copy(
            fajr = Instant.parse("2026-08-09T17:43:59.999Z"),
            dhuhr = Instant.parse("2026-08-10T00:27:58.500Z"),
        )
        val day = AdhanPrayerTimeCalculator(RawPrayerTimesProvider { raw }).calculate(aucklandInput())

        assertEquals(Instant.parse("2026-08-09T17:43:00Z"), day.occurrences[0].prayerAt)
        assertEquals(Instant.parse("2026-08-10T00:27:00Z"), day.occurrences[1].prayerAt)
    }

    @Test
    fun `missing non-monotonic and wrong-local-date raw output fail with stable codes`() {
        val missing = assertFailsWith<PrayerCalculationException> {
            AdhanPrayerTimeCalculator(RawPrayerTimesProvider { validRaw().copy(fajr = null) })
                .calculate(aucklandInput())
        }
        assertEquals(PrayerCalculationFailureCode.MISSING_PRAYER_TIME, missing.code)

        val nonMonotonic = assertFailsWith<PrayerCalculationException> {
            AdhanPrayerTimeCalculator(
                RawPrayerTimesProvider {
                    validRaw().copy(asr = Instant.parse("2026-08-10T00:20:00Z"))
                },
            ).calculate(aucklandInput())
        }
        assertEquals(PrayerCalculationFailureCode.NON_MONOTONIC_PRAYER_TIMES, nonMonotonic.code)

        val wrongDate = assertFailsWith<PrayerCalculationException> {
            AdhanPrayerTimeCalculator(
                RawPrayerTimesProvider {
                    RawPrayerTimes(
                        fajr = Instant.parse("2026-08-08T17:43:00Z"),
                        dhuhr = Instant.parse("2026-08-09T00:27:00Z"),
                        asr = Instant.parse("2026-08-09T03:20:00Z"),
                        maghrib = Instant.parse("2026-08-09T05:43:00Z"),
                        isha = Instant.parse("2026-08-09T07:06:00Z"),
                    )
                },
            ).calculate(aucklandInput())
        }
        assertEquals(PrayerCalculationFailureCode.PRAYER_OUTSIDE_LOCAL_DATE, wrongDate.code)
    }

    @Test
    fun `fingerprint is stable and changes with calculation authority inputs`() {
        val provider = RawPrayerTimesProvider { validRaw() }
        val localCalculator = AdhanPrayerTimeCalculator(provider)
        val baseline = localCalculator.calculate(aucklandInput()).calculationFingerprint

        assertEquals(baseline, localCalculator.calculate(aucklandInput()).calculationFingerprint)
        assertNotEquals(
            baseline,
            localCalculator.calculate(
                aucklandInput(method = PrayerCalculationMethod.EGYPTIAN),
            ).calculationFingerprint,
        )
        assertNotEquals(
            baseline,
            localCalculator.calculate(
                aucklandInput(duration = Duration.ofMinutes(30)),
            ).calculationFingerprint,
        )
    }

    private fun aucklandInput(
        method: PrayerCalculationMethod = PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE,
        madhab: PrayerMadhab = PrayerMadhab.SHAFI,
        duration: Duration = Duration.ofMinutes(15),
    ): PrayerCalculationInput = PrayerCalculationInput(
        date = LocalDate.of(2026, 8, 10),
        coordinates = Coordinates(-36.8485, 174.7633),
        zoneId = ZoneId.of("Pacific/Auckland"),
        method = method,
        madhab = madhab,
        silentDuration = duration,
    )

    private fun validRaw(): RawPrayerTimes = RawPrayerTimes(
        fajr = Instant.parse("2026-08-09T17:43:00Z"),
        dhuhr = Instant.parse("2026-08-10T00:27:00Z"),
        asr = Instant.parse("2026-08-10T03:20:00Z"),
        maghrib = Instant.parse("2026-08-10T05:43:00Z"),
        isha = Instant.parse("2026-08-10T07:06:00Z"),
    )
}
