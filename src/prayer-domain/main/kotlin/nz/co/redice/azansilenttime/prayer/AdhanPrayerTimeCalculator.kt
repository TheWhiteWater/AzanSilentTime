package nz.co.redice.azansilenttime.prayer

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates as AdhanCoordinates
import com.batoulapps.adhan.HighLatitudeRule
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.security.MessageDigest
import java.time.Instant
import java.time.temporal.ChronoUnit

internal object AdhanCalculationMapping {
    fun method(method: PrayerCalculationMethod): CalculationMethod = when (method) {
        PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE -> CalculationMethod.MUSLIM_WORLD_LEAGUE
        PrayerCalculationMethod.EGYPTIAN -> CalculationMethod.EGYPTIAN
        PrayerCalculationMethod.KARACHI -> CalculationMethod.KARACHI
        PrayerCalculationMethod.UMM_AL_QURA -> CalculationMethod.UMM_AL_QURA
        PrayerCalculationMethod.DUBAI -> CalculationMethod.DUBAI
        PrayerCalculationMethod.MOON_SIGHTING_COMMITTEE -> CalculationMethod.MOON_SIGHTING_COMMITTEE
        PrayerCalculationMethod.NORTH_AMERICA -> CalculationMethod.NORTH_AMERICA
        PrayerCalculationMethod.KUWAIT -> CalculationMethod.KUWAIT
        PrayerCalculationMethod.QATAR -> CalculationMethod.QATAR
        PrayerCalculationMethod.SINGAPORE -> CalculationMethod.SINGAPORE
    }

    fun parameters(
        method: PrayerCalculationMethod,
        madhab: PrayerMadhab,
    ): CalculationParameters = method(method).parameters.apply {
        this.madhab = when (madhab) {
            PrayerMadhab.SHAFI -> Madhab.SHAFI
            PrayerMadhab.HANAFI -> Madhab.HANAFI
        }
        highLatitudeRule = HighLatitudeRule.MIDDLE_OF_THE_NIGHT
    }
}

internal data class RawPrayerTimes(
    val fajr: Instant?,
    val dhuhr: Instant?,
    val asr: Instant?,
    val maghrib: Instant?,
    val isha: Instant?,
)

internal fun interface RawPrayerTimesProvider {
    fun calculate(input: PrayerCalculationInput): RawPrayerTimes
}

internal object BatoulAdhanRawPrayerTimesProvider : RawPrayerTimesProvider {
    override fun calculate(input: PrayerCalculationInput): RawPrayerTimes {
        val times = PrayerTimes(
            AdhanCoordinates(input.coordinates.latitude, input.coordinates.longitude),
            DateComponents(input.date.year, input.date.monthValue, input.date.dayOfMonth),
            AdhanCalculationMapping.parameters(input.method, input.madhab),
        )
        return RawPrayerTimes(
            fajr = times.fajr?.toInstant(),
            dhuhr = times.dhuhr?.toInstant(),
            asr = times.asr?.toInstant(),
            maghrib = times.maghrib?.toInstant(),
            isha = times.isha?.toInstant(),
        )
    }
}

class AdhanPrayerTimeCalculator internal constructor(
    private val rawProvider: RawPrayerTimesProvider,
) : PrayerTimeCalculator {
    constructor() : this(BatoulAdhanRawPrayerTimesProvider)

    override fun calculate(input: PrayerCalculationInput): PrayerDay {
        val raw = rawProvider.calculate(input)
        val canonical = linkedMapOf(
            Prayer.FAJR to raw.fajr,
            Prayer.DHUHR to raw.dhuhr,
            Prayer.ASR to raw.asr,
            Prayer.MAGHRIB to raw.maghrib,
            Prayer.ISHA to raw.isha,
        ).mapValues { (prayer, value) ->
            value?.truncatedTo(ChronoUnit.MINUTES)
                ?: throw PrayerCalculationException(
                    PrayerCalculationFailureCode.MISSING_PRAYER_TIME,
                    "Missing calculated time for ${prayer.name}",
                )
        }

        val ordered = Prayer.entries.map(canonical::getValue)
        if (ordered.zipWithNext().any { (earlier, later) -> !later.isAfter(earlier) }) {
            throw PrayerCalculationException(
                PrayerCalculationFailureCode.NON_MONOTONIC_PRAYER_TIMES,
                "Calculated prayer times must be strictly ordered",
            )
        }
        validateLocalDates(input, canonical)

        return PrayerDay(
            date = input.date,
            occurrences = Prayer.entries.map { prayer ->
                val prayerAt = canonical.getValue(prayer)
                PrayerOccurrence(
                    prayer = prayer,
                    prayerAt = prayerAt,
                    silentUntil = prayerAt.plus(input.silentDuration),
                )
            },
            calculationFingerprint = fingerprint(input),
        )
    }

    private fun validateLocalDates(
        input: PrayerCalculationInput,
        times: Map<Prayer, Instant>,
    ) {
        val firstFourValid = Prayer.entries.dropLast(1).all { prayer ->
            times.getValue(prayer).atZone(input.zoneId).toLocalDate() == input.date
        }
        val ishaDate = times.getValue(Prayer.ISHA).atZone(input.zoneId).toLocalDate()
        val ishaValid = ishaDate == input.date || ishaDate == input.date.plusDays(1)
        if (!firstFourValid || !ishaValid) {
            throw PrayerCalculationException(
                PrayerCalculationFailureCode.PRAYER_OUTSIDE_LOCAL_DATE,
                "Calculated prayers do not belong to the requested prayer day",
            )
        }
    }

    private fun fingerprint(input: PrayerCalculationInput): String {
        val canonical = listOf(
            CALCULATOR_ID,
            input.date.toString(),
            input.coordinates.latitude.toString(),
            input.coordinates.longitude.toString(),
            input.zoneId.id,
            input.method.name,
            input.madhab.name,
            HighLatitudeRule.MIDDLE_OF_THE_NIGHT.name,
            input.silentDuration.seconds.toString(),
        ).joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
        return "adhan-1.2.1:${digest.take(FINGERPRINT_DIGEST_LENGTH)}"
    }

    private companion object {
        const val CALCULATOR_ID = "batoul-adhan:1.2.1"
        const val FINGERPRINT_DIGEST_LENGTH = 32
    }
}
