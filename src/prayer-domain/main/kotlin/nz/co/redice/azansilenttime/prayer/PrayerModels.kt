package nz.co.redice.azansilenttime.prayer

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class Prayer {
    FAJR,
    DHUHR,
    ASR,
    MAGHRIB,
    ISHA,
}

enum class PrayerCalculationMethod {
    MUSLIM_WORLD_LEAGUE,
    EGYPTIAN,
    KARACHI,
    UMM_AL_QURA,
    DUBAI,
    MOON_SIGHTING_COMMITTEE,
    NORTH_AMERICA,
    KUWAIT,
    QATAR,
    SINGAPORE,
}

enum class PrayerMadhab {
    SHAFI,
    HANAFI,
}

data class Coordinates(
    val latitude: Double,
    val longitude: Double,
) {
    init {
        require(latitude.isFinite() && latitude in -90.0..90.0) {
            "Latitude must be finite and between -90 and 90"
        }
        require(longitude.isFinite() && longitude in -180.0..180.0) {
            "Longitude must be finite and between -180 and 180"
        }
    }
}

data class PrayerCalculationInput(
    val date: LocalDate,
    val coordinates: Coordinates,
    val zoneId: ZoneId,
    val method: PrayerCalculationMethod,
    val madhab: PrayerMadhab,
    val silentDuration: Duration,
) {
    init {
        require(isSupportedSilentDuration(silentDuration)) {
            "Silent duration must be a whole number of minutes from $MIN_SILENT_MINUTES to $MAX_SILENT_MINUTES"
        }
    }

    companion object {
        const val MIN_SILENT_MINUTES = 5L
        const val MAX_SILENT_MINUTES = 120L

        fun isSupportedSilentDuration(duration: Duration): Boolean =
            duration.seconds % 60L == 0L &&
                duration.toMinutes() in MIN_SILENT_MINUTES..MAX_SILENT_MINUTES
    }
}

data class PrayerOccurrence(
    val prayer: Prayer,
    val prayerAt: Instant,
    val silentUntil: Instant,
)

data class PrayerDay(
    val date: LocalDate,
    val occurrences: List<PrayerOccurrence>,
    val calculationFingerprint: String,
)

fun interface PrayerTimeCalculator {
    fun calculate(input: PrayerCalculationInput): PrayerDay
}

enum class PrayerCalculationFailureCode {
    MISSING_PRAYER_TIME,
    NON_MONOTONIC_PRAYER_TIMES,
    PRAYER_OUTSIDE_LOCAL_DATE,
}

class PrayerCalculationException(
    val code: PrayerCalculationFailureCode,
    message: String,
) : IllegalArgumentException(message)
