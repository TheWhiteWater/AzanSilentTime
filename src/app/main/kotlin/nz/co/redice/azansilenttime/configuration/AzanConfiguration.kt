package nz.co.redice.azansilenttime.configuration

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import nz.co.redice.azansilenttime.prayer.Coordinates
import nz.co.redice.azansilenttime.prayer.Prayer
import nz.co.redice.azansilenttime.prayer.PrayerCalculationInput
import nz.co.redice.azansilenttime.prayer.PrayerCalculationMethod
import nz.co.redice.azansilenttime.prayer.PrayerMadhab

enum class LocationMode {
    CURRENT_DEVICE,
    MANUAL,
}

data class AzanConfigurationDraft(
    val locationMode: LocationMode,
    val coordinates: Coordinates,
    val zoneId: ZoneId,
    val locationNeedsConfirmation: Boolean,
    val method: PrayerCalculationMethod,
    val madhab: PrayerMadhab,
    val automationEnabled: Boolean = true,
    val showTravelReminder: Boolean = true,
    val enabledPrayers: Set<Prayer>,
    val silentDuration: Duration,
    val locationLabel: String?,
) {
    init {
        require(locationMode != LocationMode.MANUAL || !locationNeedsConfirmation) {
            "Manual location cannot require current-device confirmation"
        }
        require(PrayerCalculationInput.isSupportedSilentDuration(silentDuration)) {
            "Unsupported silent duration"
        }
    }

    internal fun normalized(): AzanConfigurationDraft = copy(
        enabledPrayers = Prayer.entries.toCollection(linkedSetOf()),
        locationLabel = locationLabel?.trim()?.takeIf(String::isNotEmpty),
    )
}

data class AzanConfiguration(
    val locationMode: LocationMode,
    val coordinates: Coordinates,
    val zoneId: ZoneId,
    val locationNeedsConfirmation: Boolean,
    val method: PrayerCalculationMethod,
    val madhab: PrayerMadhab,
    val automationEnabled: Boolean = true,
    val showTravelReminder: Boolean = true,
    val enabledPrayers: Set<Prayer>,
    val silentDuration: Duration,
    val locationLabel: String?,
    val revision: Long,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    init {
        require(revision > 0) { "Configuration revision must be positive" }
        require(!updatedAt.isBefore(createdAt)) { "updatedAt cannot precede createdAt" }
        require(locationMode != LocationMode.MANUAL || !locationNeedsConfirmation) {
            "Manual location cannot require current-device confirmation"
        }
    }

    fun toDraft(): AzanConfigurationDraft = AzanConfigurationDraft(
        locationMode = locationMode,
        coordinates = coordinates,
        zoneId = zoneId,
        locationNeedsConfirmation = locationNeedsConfirmation,
        method = method,
        madhab = madhab,
        automationEnabled = automationEnabled,
        showTravelReminder = showTravelReminder,
        enabledPrayers = enabledPrayers,
        silentDuration = silentDuration,
        locationLabel = locationLabel,
    )

    companion object {
        fun fromDraft(
            draft: AzanConfigurationDraft,
            revision: Long,
            createdAt: Instant,
            updatedAt: Instant,
        ): AzanConfiguration {
            val normalized = draft.normalized()
            return AzanConfiguration(
                locationMode = normalized.locationMode,
                coordinates = normalized.coordinates,
                zoneId = normalized.zoneId,
                locationNeedsConfirmation = normalized.locationNeedsConfirmation,
                method = normalized.method,
                madhab = normalized.madhab,
                automationEnabled = normalized.automationEnabled,
                showTravelReminder = normalized.showTravelReminder,
                enabledPrayers = normalized.enabledPrayers,
                silentDuration = normalized.silentDuration,
                locationLabel = normalized.locationLabel,
                revision = revision,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )
        }
    }
}
