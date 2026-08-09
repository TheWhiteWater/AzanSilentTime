package nz.co.redice.azansilenttime.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter
import java.util.Locale
import nz.co.redice.azansilenttime.BuildConfig
import nz.co.redice.azansilenttime.configuration.AzanConfiguration
import nz.co.redice.azansilenttime.prayer.Prayer
import nz.co.redice.azansilenttime.prayer.PrayerCalculationMethod
import nz.co.redice.azansilenttime.prayer.PrayerDay
import nz.co.redice.azansilenttime.prayer.PrayerMadhab
import nz.co.redice.azansilenttime.ui.location.CityPlace

enum class AzanDestination(
    val label: String,
    val icon: ImageVector,
) {
    TODAY("Today", Icons.Filled.Home),
    LOCATION("Location", Icons.Filled.Place),
    SETTINGS("Settings", Icons.Filled.Settings),
}

data class AzanTodayUiState(
    val configuration: AzanConfiguration,
    val day: PrayerDay,
    val exactAlarmReady: Boolean,
    val dndReady: Boolean,
    val runtimeIssue: String?,
)

@Composable
fun AzanBottomBar(
    selected: AzanDestination,
    onDestination: (AzanDestination) -> Unit,
) {
    NavigationBar {
        AzanDestination.entries.forEach { destination ->
            NavigationBarItem(
                selected = selected == destination,
                onClick = { onDestination(destination) },
                icon = {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                },
                label = { Text(destination.label) },
                modifier = Modifier.testTag("navigation-${destination.name.lowercase()}"),
            )
        }
    }
}

@Composable
fun AzanTodayScreen(
    state: AzanTodayUiState,
    onPrayerToggle: (Prayer, Boolean) -> Unit,
) {
    val configuration = state.configuration
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm").withZone(configuration.zoneId)
    val dateFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault())
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = state.day.date.format(dateFormatter),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = configuration.locationLabel ?: configuration.zoneId.id,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${configuration.enabledPrayers.size} silent windows · ${configuration.silentDuration.toMinutes()} minutes each",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )

        if (!state.exactAlarmReady || !state.dndReady) {
            ReadinessSummary(state.exactAlarmReady, state.dndReady)
        }

        Spacer(modifier = Modifier.height(4.dp))
        state.day.occurrences.forEach { occurrence ->
            val enabled = occurrence.prayer in configuration.enabledPrayers
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(
                    containerColor = if (enabled) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                ),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = if (enabled) 2.dp else 0.dp),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = occurrence.prayer.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (enabled) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Text(
                            text = timeFormatter.format(occurrence.prayerAt),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { onPrayerToggle(occurrence.prayer, it) },
                        modifier = Modifier
                            .testTag("prayer-${occurrence.prayer.name.lowercase()}")
                            .semantics {
                                contentDescription = "${occurrence.prayer.displayName} silent window"
                                stateDescription = if (enabled) "Enabled" else "Disabled"
                            },
                    )
                }
            }
        }

        Text(
            text = "Calculated guidance only. Check the times against a trusted local timetable.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
        )
    }
}

@Composable
fun AzanLocationScreen(
    state: AzanSetupUiState,
    firstRun: Boolean,
    onLatitudeChange: (String) -> Unit,
    onLongitudeChange: (String) -> Unit,
    onZoneChange: (String) -> Unit,
    onUseCurrentLocation: () -> Unit,
    onSave: () -> Unit,
    onCityQueryChange: (String) -> Unit = {},
    onCitySelected: (CityPlace) -> Unit = {},
    advancedInitiallyExpanded: Boolean = true,
) {
    var advancedExpanded by rememberSaveable { mutableStateOf(advancedInitiallyExpanded) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val locationReady = state.validation is AzanSetupValidation.Valid &&
        (state.locationLabel != null || advancedExpanded)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (firstRun) {
            Text("Set your location", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "Prayer times are calculated on this device. Use your current location once, or enter coordinates manually.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text("Location", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(
                "Used only to calculate prayer times locally.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        OutlinedTextField(
            value = state.cityQuery,
            onValueChange = onCityQueryChange,
            label = { Text("City or town") },
            supportingText = { Text("Search works offline") },
            modifier = Modifier.fillMaxWidth().testTag("location-city-query"),
            singleLine = true,
        )
        if (state.citySearchInProgress) {
            Text("Searching offline…", style = MaterialTheme.typography.bodySmall)
        }
        state.citySuggestions.forEach { city ->
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onCitySelected(city)
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }
                    .testTag("city-suggestion"),
            ) {
                Text(
                    city.displayLabel,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            }
        }

        OutlinedButton(
            onClick = onUseCurrentLocation,
            enabled = !state.locating && !state.saving,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("location-current"),
        ) {
            Text(if (state.locating) "Finding location…" else "Use current location")
        }

        TextButton(
            onClick = { advancedExpanded = !advancedExpanded },
            modifier = Modifier.fillMaxWidth().testTag("location-advanced"),
        ) {
            Text(if (advancedExpanded) "Hide advanced" else "Advanced")
        }

        if (advancedExpanded) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f))
                Text("Coordinates", style = MaterialTheme.typography.labelMedium)
                HorizontalDivider(modifier = Modifier.weight(1f))
            }
            OutlinedTextField(
                value = state.latitude,
                onValueChange = onLatitudeChange,
                label = { Text("Latitude") },
                modifier = Modifier.fillMaxWidth().testTag("location-latitude"),
                singleLine = true,
            )
            OutlinedTextField(
                value = state.longitude,
                onValueChange = onLongitudeChange,
                label = { Text("Longitude") },
                modifier = Modifier.fillMaxWidth().testTag("location-longitude"),
                singleLine = true,
            )
            OutlinedTextField(
                value = state.zoneId,
                onValueChange = onZoneChange,
                label = { Text("Timezone") },
                supportingText = { Text("IANA name, for example Pacific/Auckland") },
                modifier = Modifier.fillMaxWidth().testTag("location-timezone"),
                singleLine = true,
            )
        }

        state.message?.let {
            Text(
                text = it,
                color = if (state.validation is AzanSetupValidation.Invalid) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        if (advancedExpanded && state.validation is AzanSetupValidation.Invalid && state.message == null) {
            Text(
                "Enter valid latitude, longitude, and IANA timezone",
                color = MaterialTheme.colorScheme.error,
            )
        }

        Button(
            onClick = onSave,
            enabled = locationReady && !state.saving && !state.locating,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("location-save"),
        ) {
            Text(
                when {
                    state.saving -> "Saving…"
                    firstRun -> "Save and continue"
                    else -> "Save location"
                },
            )
        }
    }
}

@Composable
fun AzanSettingsScreen(
    state: AzanSetupUiState,
    today: AzanTodayUiState,
    onMethodChange: (PrayerCalculationMethod) -> Unit,
    onMadhabChange: (PrayerMadhab) -> Unit,
    onDurationChange: (Long) -> Unit,
    onExactAlarmSettings: () -> Unit,
    onDndSettings: () -> Unit,
    onSave: () -> Unit,
    onTestTransition: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)

        SettingSection(title = "Calculation method") {
            MethodPicker(selected = state.method, onSelected = onMethodChange, showHeading = false)
        }

        SettingSection(title = "Madhab") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrayerMadhab.entries.forEach { madhab ->
                    FilterChip(
                        selected = state.madhab == madhab,
                        onClick = { onMadhabChange(madhab) },
                        label = { Text(madhab.displayLabel) },
                    )
                }
            }
        }

        SettingSection(title = "Silent duration") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(listOf(10L, 15L, 20L), listOf(30L, 60L)).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { minutes ->
                            FilterChip(
                                selected = state.durationMinutes == minutes,
                                onClick = { onDurationChange(minutes) },
                                label = { Text("$minutes min") },
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onSave,
            enabled = state.validation is AzanSetupValidation.Valid && !state.saving,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("settings-save"),
        ) {
            Text(if (state.saving) "Saving…" else "Save settings")
        }

        HorizontalDivider()
        Text("Automation access", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        ReadinessSetting(
            title = "Exact alarms",
            ready = today.exactAlarmReady,
            explanation = "Starts and ends prayer windows at the calculated time.",
            actionLabel = "Open exact alarm settings",
            onAction = onExactAlarmSettings,
        )
        ReadinessSetting(
            title = "Do Not Disturb",
            ready = today.dndReady,
            explanation = "Allows Azan Silent Time to activate its own alarms-only rule.",
            actionLabel = "Open Do Not Disturb settings",
            onAction = onDndSettings,
        )

        HorizontalDivider()
        Text("Calculation details", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        DetailRow("Coordinates", "${today.configuration.coordinates.latitude}, ${today.configuration.coordinates.longitude}")
        DetailRow("Timezone", today.configuration.zoneId.id)
        DetailRow("Method", today.configuration.method.displayLabel)
        DetailRow("School", today.configuration.madhab.displayLabel)
        DetailRow("Window", "${today.configuration.silentDuration.toMinutes()} minutes")

        today.runtimeIssue?.let {
            Text("Automation issue", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }

        Text(
            "Offline city data © GeoNames, CC BY 4.0",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (shouldShowTransitionDiagnostic(BuildConfig.DEBUG, onTestTransition != null)) {
            OutlinedButton(onClick = requireNotNull(onTestTransition), modifier = Modifier.fillMaxWidth()) {
                Text("Run next transition now (debug)")
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SettingSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun ReadinessSummary(exactAlarmReady: Boolean, dndReady: Boolean) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Setup needs attention", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (!exactAlarmReady) Text("Allow exact alarms in Settings.")
            if (!dndReady) Text("Allow Do Not Disturb access in Settings.")
        }
    }
}

@Composable
private fun ReadinessSetting(
    title: String,
    ready: Boolean,
    explanation: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    if (ready) "Ready" else "Action required",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
            Text(explanation, style = MaterialTheme.typography.bodyMedium)
            if (!ready) {
                OutlinedButton(onClick = onAction, modifier = Modifier.fillMaxWidth()) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.fillMaxWidth(0.62f),
        )
    }
}

fun shouldShowTransitionDiagnostic(debug: Boolean, hasAction: Boolean): Boolean = debug && hasAction

val PrayerCalculationMethod.displayLabel: String
    get() = name.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase)

val PrayerMadhab.displayLabel: String
    get() = name.lowercase().replaceFirstChar(Char::uppercase)
