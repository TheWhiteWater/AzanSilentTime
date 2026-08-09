package nz.co.redice.azansilenttime.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import java.time.ZoneId
import nz.co.redice.azansilenttime.configuration.LocationMode
import nz.co.redice.azansilenttime.prayer.Coordinates
import nz.co.redice.azansilenttime.prayer.Prayer
import nz.co.redice.azansilenttime.prayer.PrayerCalculationMethod
import nz.co.redice.azansilenttime.prayer.PrayerMadhab
import nz.co.redice.azansilenttime.ui.location.CityPlace

sealed interface AzanSetupValidation {
    data class Valid(val coordinates: Coordinates, val zoneId: ZoneId) : AzanSetupValidation
    data object Invalid : AzanSetupValidation
}

object AzanSetupInputValidator {
    fun validate(latitude: String, longitude: String, zoneId: String): AzanSetupValidation {
        val latitudeValue = latitude.trim().toDoubleOrNull() ?: return AzanSetupValidation.Invalid
        val longitudeValue = longitude.trim().toDoubleOrNull() ?: return AzanSetupValidation.Invalid
        val coordinates = runCatching { Coordinates(latitudeValue, longitudeValue) }.getOrNull()
            ?: return AzanSetupValidation.Invalid
        val zone = runCatching { ZoneId.of(zoneId.trim()) }.getOrNull()
            ?: return AzanSetupValidation.Invalid
        return AzanSetupValidation.Valid(coordinates, zone)
    }
}

data class AzanSetupUiState(
    val latitude: String = "",
    val longitude: String = "",
    val zoneId: String = ZoneId.systemDefault().id,
    val locationMode: LocationMode = LocationMode.MANUAL,
    val locationLabel: String? = null,
    val cityQuery: String = "",
    val citySuggestions: List<CityPlace> = emptyList(),
    val citySearchInProgress: Boolean = false,
    val method: PrayerCalculationMethod = PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE,
    val madhab: PrayerMadhab = PrayerMadhab.SHAFI,
    val enabledPrayers: Set<Prayer> = Prayer.entries.toSet(),
    val durationMinutes: Long = 15,
    val saving: Boolean = false,
    val locating: Boolean = false,
    val message: String? = null,
) {
    val validation: AzanSetupValidation
        get() = AzanSetupInputValidator.validate(latitude, longitude, zoneId)
}

fun AzanSetupUiState.withCurrentLocation(
    latitude: Double,
    longitude: Double,
    zoneId: ZoneId,
): AzanSetupUiState = copy(
    latitude = latitude.toString(),
    longitude = longitude.toString(),
    zoneId = zoneId.id,
    locationMode = LocationMode.CURRENT_DEVICE,
    locationLabel = "Current device",
    cityQuery = "Current device",
    citySuggestions = emptyList(),
    citySearchInProgress = false,
    locating = false,
    message = "Current location found. Review it, then save.",
)

fun AzanSetupUiState.withCity(city: CityPlace): AzanSetupUiState = copy(
    latitude = city.coordinates.latitude.toString(),
    longitude = city.coordinates.longitude.toString(),
    zoneId = city.zoneId.id,
    locationMode = LocationMode.MANUAL,
    locationLabel = city.displayLabel,
    cityQuery = city.displayLabel,
    citySuggestions = emptyList(),
    citySearchInProgress = false,
    message = null,
)

fun shouldReloadConfigurationOnResume(configured: Boolean, locating: Boolean): Boolean =
    configured && !locating

val Prayer.displayName: String
    get() = name.lowercase().replaceFirstChar(Char::uppercase)

@Composable
fun AzanSetupScreen(
    state: AzanSetupUiState,
    onLatitudeChange: (String) -> Unit,
    onLongitudeChange: (String) -> Unit,
    onZoneChange: (String) -> Unit,
    onMethodChange: (PrayerCalculationMethod) -> Unit,
    onMadhabChange: (PrayerMadhab) -> Unit,
    onPrayerToggle: (Prayer, Boolean) -> Unit,
    onDurationChange: (Long) -> Unit,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Set up silent prayer windows", style = MaterialTheme.typography.headlineSmall)
        Text("Prayer times are calculated locally. Check them against your trusted local timetable.")
        OutlinedTextField(
            value = state.latitude,
            onValueChange = onLatitudeChange,
            label = { Text("Latitude") },
            modifier = Modifier.fillMaxWidth().testTag("setup-latitude"),
            singleLine = true,
        )
        OutlinedTextField(
            value = state.longitude,
            onValueChange = onLongitudeChange,
            label = { Text("Longitude") },
            modifier = Modifier.fillMaxWidth().testTag("setup-longitude"),
            singleLine = true,
        )
        OutlinedTextField(
            value = state.zoneId,
            onValueChange = onZoneChange,
            label = { Text("IANA timezone") },
            supportingText = { Text("Example: Pacific/Auckland") },
            modifier = Modifier.fillMaxWidth().testTag("setup-timezone"),
            singleLine = true,
        )
        MethodPicker(state.method, onMethodChange)
        Text("Madhab", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrayerMadhab.entries.forEach { madhab ->
                FilterChip(
                    selected = state.madhab == madhab,
                    onClick = { onMadhabChange(madhab) },
                    label = { Text(madhab.name.lowercase().replaceFirstChar(Char::uppercase)) },
                )
            }
        }
        Text("Silent prayers", style = MaterialTheme.typography.titleMedium)
        Prayer.entries.forEach { prayer ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(prayer.displayName)
                Switch(
                    checked = prayer in state.enabledPrayers,
                    onCheckedChange = { onPrayerToggle(prayer, it) },
                )
            }
        }
        Text("Duration", style = MaterialTheme.typography.titleMedium)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(10L, 15L, 20L, 30L, 60L).forEach { minutes ->
                FilterChip(
                    selected = state.durationMinutes == minutes,
                    onClick = { onDurationChange(minutes) },
                    label = { Text("$minutes minutes") },
                )
            }
        }
        state.message?.let { Text(it) }
        if (state.validation is AzanSetupValidation.Invalid) {
            Text(
                "Enter valid latitude, longitude, and IANA timezone",
                color = MaterialTheme.colorScheme.error,
            )
        }
        Button(
            onClick = onSave,
            enabled = state.validation is AzanSetupValidation.Valid && !state.saving,
            modifier = Modifier.fillMaxWidth().testTag("setup-save"),
        ) {
            Text(if (state.saving) "Saving…" else "Save and calculate")
        }
    }
}

@Composable
fun MethodPicker(
    selected: PrayerCalculationMethod,
    onSelected: (PrayerCalculationMethod) -> Unit,
    showHeading: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showHeading) {
            Text("Calculation method", style = MaterialTheme.typography.titleMedium)
        }
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(selected.displayLabel)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                PrayerCalculationMethod.entries.forEach { method ->
                    DropdownMenuItem(
                        text = { Text(method.name.replace('_', ' ')) },
                        onClick = { expanded = false; onSelected(method) },
                    )
                }
            }
        }
    }
}
