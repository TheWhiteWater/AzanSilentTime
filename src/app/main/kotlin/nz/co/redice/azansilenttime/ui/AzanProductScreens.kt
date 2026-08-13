package nz.co.redice.azansilenttime.ui

import android.text.format.DateFormat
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
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import nz.co.redice.azansilenttime.BuildConfig
import nz.co.redice.azansilenttime.R
import nz.co.redice.azansilenttime.configuration.AzanConfiguration
import nz.co.redice.azansilenttime.prayer.Prayer
import nz.co.redice.azansilenttime.prayer.PrayerCalculationInput
import nz.co.redice.azansilenttime.prayer.PrayerCalculationMethod
import nz.co.redice.azansilenttime.prayer.PrayerDay
import nz.co.redice.azansilenttime.prayer.PrayerMadhab
import nz.co.redice.azansilenttime.ui.location.CityPlace

@Composable
fun AzanSplashScreen() {
    Surface(color = Color(0xFF356992), modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_legacy_splash_logo),
                contentDescription = "Silent bell",
                modifier = Modifier.size(190.dp).testTag("legacy-splash-logo"),
            )
            Text(
                "Azan Silent Time",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 20.dp),
            )
        }
    }
}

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
    val prayerDays: List<PrayerDay> = listOf(day),
    val activeRuleIds: Set<String> = emptySet(),
    val exactAlarmReady: Boolean,
    val dndReady: Boolean,
    val runtimeIssue: String?,
)

enum class AzanAutomationWindowStatus {
    ACTIVE,
    UPCOMING,
    PAUSED,
}

data class AzanPrimaryAutomationWindow(
    val status: AzanAutomationWindowStatus,
    val occurrence: nz.co.redice.azansilenttime.prayer.PrayerOccurrence?,
    val date: LocalDate?,
)

fun resolvePrimaryAutomationWindow(
    state: AzanTodayUiState,
    now: Instant,
): AzanPrimaryAutomationWindow {
    val candidates = state.prayerDays
        .flatMap { day -> day.occurrences.map { occurrence -> day.date to occurrence } }

    val active = candidates.firstOrNull { (_, occurrence) ->
        occurrence.ruleId in state.activeRuleIds &&
            now >= occurrence.prayerAt &&
            now < occurrence.silentUntil
    }
    if (active != null) {
        return AzanPrimaryAutomationWindow(
            status = AzanAutomationWindowStatus.ACTIVE,
            occurrence = active.second,
            date = active.first,
        )
    }

    val upcoming = candidates
        .filter { (_, occurrence) -> occurrence.prayerAt > now }
        .minByOrNull { (_, occurrence) -> occurrence.prayerAt }
        ?: return AzanPrimaryAutomationWindow(AzanAutomationWindowStatus.PAUSED, null, null)
    return AzanPrimaryAutomationWindow(
        status = AzanAutomationWindowStatus.UPCOMING,
        occurrence = upcoming.second,
        date = upcoming.first.takeUnless { it == state.day.date },
    )
}

fun formatPrayerTime(
    instant: Instant,
    zoneId: ZoneId,
    use24Hour: Boolean,
    locale: Locale,
): String = DateTimeFormatter
    .ofPattern(if (use24Hour) "HH:mm" else "h:mm a", locale)
    .withZone(zoneId)
    .format(instant)

private val nz.co.redice.azansilenttime.prayer.PrayerOccurrence.ruleId: String
    get() = "azan:${prayer.name.lowercase(Locale.ROOT)}"

fun upcomingPrayerOccurrences(
    state: AzanTodayUiState,
    now: Instant,
): List<Pair<LocalDate, nz.co.redice.azansilenttime.prayer.PrayerOccurrence>> = state.prayerDays
    .flatMap { day -> day.occurrences.map { occurrence -> day.date to occurrence } }
    .filter { (_, occurrence) -> occurrence.prayerAt > now }
    .sortedBy { (_, occurrence) -> occurrence.prayerAt }
    .take(5)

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
    now: Instant? = null,
    use24Hour: Boolean? = null,
    onExactAlarmSettings: () -> Unit = {},
    onDndSettings: () -> Unit = {},
    onLocationSettings: () -> Unit = {},
) {
    val configuration = state.configuration
    val locale = Locale.getDefault()
    val context = LocalContext.current
    val uses24HourClock = use24Hour ?: DateFormat.is24HourFormat(context)
    var clock by remember(now) { mutableStateOf(now ?: Instant.now()) }
    LaunchedEffect(now) {
        if (now == null) {
            while (true) {
                clock = Instant.now()
                delay(30_000L)
            }
        } else {
            clock = now
        }
    }
    val primaryWindow = resolvePrimaryAutomationWindow(state, clock)
    val dateFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM", locale)
    val ready = state.exactAlarmReady && state.dndReady && state.runtimeIssue == null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "AZAN SILENT TIME",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = state.day.date.format(dateFormatter),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = configuration.locationLabel ?: configuration.zoneId.id,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (configuration.showTravelReminder) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("location-recalculation-help"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    Text(
                        "Travelling? Save your new location so prayer times can be recalculated.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = onLocationSettings,
                        modifier = Modifier.testTag("travel-recalculate"),
                    ) {
                        Text("Open Location")
                    }
                }
            }
        }
        Surface(
            color = if (ready) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            },
            shape = RoundedCornerShape(50),
        ) {
            Text(
                text = when {
                    !ready -> "Setup needed"
                    !configuration.automationEnabled -> "Automation paused"
                    else -> "Automation running"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (ready) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        PrimaryAutomationCard(
            window = primaryWindow,
            now = clock,
            zoneId = configuration.zoneId,
            use24Hour = uses24HourClock,
            locale = locale,
            automationRunning = configuration.automationEnabled,
        )

        if (!ready) {
            ReadinessSummary(
                exactAlarmReady = state.exactAlarmReady,
                dndReady = state.dndReady,
                runtimeIssue = state.runtimeIssue,
                onExactAlarmSettings = onExactAlarmSettings,
                onDndSettings = onDndSettings,
            )
        }

        val automationRunning = configuration.automationEnabled
        Button(
            onClick = { onPrayerToggle(Prayer.FAJR, !automationRunning) },
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("automation-master"),
        ) {
            Text(if (automationRunning) "Pause automatic silence" else "Resume automatic silence")
        }

        Text(
            text = "Upcoming prayers",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp),
        )

        upcomingPrayerOccurrences(state, clock).forEach { (date, occurrence) ->
            if (occurrence.prayerAt != primaryWindow.occurrence?.prayerAt) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = occurrence.prayer.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            if (date != state.day.date) {
                                Text(
                                    text = date.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = formatPrayerTime(occurrence.prayerAt, configuration.zoneId, uses24HourClock, locale),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Text(
            text = "Calculated guidance only. Check the times against a trusted local timetable.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp),
        )
    }
}

@Composable
private fun PrimaryAutomationCard(
    window: AzanPrimaryAutomationWindow,
    now: Instant,
    zoneId: ZoneId,
    use24Hour: Boolean,
    locale: Locale,
    automationRunning: Boolean,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when (window.status) {
                AzanAutomationWindowStatus.ACTIVE -> {
                    val occurrence = requireNotNull(window.occurrence)
                    Text(
                        "ACTIVE NOW",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f),
                    )
                    Text(
                        "In progress · ${occurrence.prayer.displayName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Text(
                        formatPrayerTime(occurrence.silentUntil, zoneId, use24Hour, locale),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Text(
                        "Alarms only until ${formatPrayerTime(occurrence.silentUntil, zoneId, use24Hour, locale)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.86f),
                    )
                }
                AzanAutomationWindowStatus.UPCOMING -> {
                    val occurrence = requireNotNull(window.occurrence)
                    Text(
                        buildString {
                            if (!automationRunning) append("PAUSED · ")
                            append(
                                if (window.date == null) "NEXT WINDOW"
                                else "${window.date.format(DateTimeFormatter.ofPattern("EEE", locale)).uppercase(locale)} · NEXT WINDOW",
                            )
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f),
                    )
                    Text(
                        "Next · ${occurrence.prayer.displayName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Text(
                        formatPrayerTime(occurrence.prayerAt, zoneId, use24Hour, locale),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Text(
                        "Quiet until ${formatPrayerTime(occurrence.silentUntil, zoneId, use24Hour, locale)} · ${countdownLabel(now, occurrence.prayerAt)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.86f),
                    )
                }
                AzanAutomationWindowStatus.PAUSED -> {
                    Text(
                        "SCHEDULE UNAVAILABLE",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f),
                    )
                    Text(
                        "Recalculate prayer times",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}

private fun countdownLabel(now: Instant, target: Instant): String {
    val totalMinutes = ((Duration.between(now, target).seconds.coerceAtLeast(0L) + 59L) / 60L)
    return when {
        totalMinutes >= 24L * 60L -> "in ${totalMinutes / (24L * 60L)}d ${(totalMinutes / 60L) % 24L}h"
        totalMinutes >= 60L -> "in ${totalMinutes / 60L}h ${totalMinutes % 60L}m"
        else -> "in ${totalMinutes.coerceAtLeast(1L)} min"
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
    onDurationChange: (Long) -> Unit = {},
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
            Text("Set up automatic silence", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "Two quick choices, then the app handles all five daily prayers automatically.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("1 · Choose your location", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        } else {
            Text("Location", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(
                "Choose a city or use current location, then tap Save location to recalculate prayer times.",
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

        if (firstRun) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
            Text("2 · Choose silent duration", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            SilentDurationControl(
                durationMinutes = state.durationMinutes,
                onDurationChange = onDurationChange,
                tagPrefix = "onboarding-duration",
            )
            Text(
                "Azan Silent Time calculates all five daily prayer times and manages the quiet windows automatically.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    firstRun -> "Save and start"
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
    appVersion: String = BuildConfig.VERSION_NAME,
    onMethodChange: (PrayerCalculationMethod) -> Unit,
    onMadhabChange: (PrayerMadhab) -> Unit,
    onDurationChange: (Long) -> Unit,
    onTravelReminderChange: (Boolean) -> Unit = {},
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

        SettingSection(title = "Prayer-time method") {
            Text(
                "Match your local mosque or Islamic authority. Methods can change calculated times, especially Fajr and Isha.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MethodPicker(selected = state.method, onSelected = onMethodChange, showHeading = false)
            Text(
                state.method.guidance,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.method.hasImportantCaveat) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }

        SettingSection(title = "Asr time calculation") {
            Text(
                "This changes Asr only. Match your local mosque or timetable.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrayerMadhab.entries.forEach { madhab ->
                    FilterChip(
                        selected = state.madhab == madhab,
                        onClick = { onMadhabChange(madhab) },
                        label = { Text(madhab.displayLabel) },
                    )
                }
            }
            Text(
                state.madhab.guidance,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettingSection(title = "Silent duration") {
            SilentDurationControl(
                durationMinutes = state.durationMinutes,
                onDurationChange = onDurationChange,
                tagPrefix = "silent-duration",
            )
        }

        SettingSection(title = "Travel reminder") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Show travel reminder on Today",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                Switch(
                    checked = state.showTravelReminder,
                    onCheckedChange = onTravelReminderChange,
                    modifier = Modifier.testTag("travel-reminder-switch"),
                )
            }
            Text(
                "Turn this off to hide only the reminder shown after setup.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "First-location setup stays visible until a location is saved.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
            explanation = "Starts and ends quiet windows at the calculated prayer times.",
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
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DetailRow("Latitude", today.configuration.coordinates.latitude.toString(), "latitude")
                DetailRow("Longitude", today.configuration.coordinates.longitude.toString(), "longitude")
                DetailRow("Timezone", today.configuration.zoneId.id, "timezone")
                DetailRow("Method", today.configuration.method.displayLabel, "method")
                DetailRow("Asr", today.configuration.madhab.displayLabel, "asr")
                DetailRow("Duration", "${today.configuration.silentDuration.toMinutes()} minutes", "window")
            }
        }

        today.runtimeIssue?.let {
            Text("Automation issue", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }

        HorizontalDivider()
        Text("About & privacy", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text("Azan Silent Time · Version $appVersion", style = MaterialTheme.typography.bodyMedium)
        Text(
            "Prayer times are calculated locally on this device. No ads. No analytics. No account. This app does not use the Internet.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            "Location is requested only when you choose one-time location. City search and saved coordinates remain offline.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            "Azan Silent Time controls only its package-owned alarms-only Do Not Disturb rule. At the end of every prayer window it turns that rule off automatically, so the phone returns to the mode determined by you and any other system rules.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            "Calculated guidance only. Check prayer times against a trusted local mosque or authority.",
            style = MaterialTheme.typography.bodyMedium,
        )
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
private fun SilentDurationControl(
    durationMinutes: Long,
    onDurationChange: (Long) -> Unit,
    tagPrefix: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "$durationMinutes minutes",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Slider(
            value = durationMinutes.toFloat(),
            onValueChange = { value -> onDurationChange(value.toLong().coerceIn(5L, 120L)) },
            valueRange = 5f..120f,
            modifier = Modifier.fillMaxWidth().testTag("$tagPrefix-slider"),
        )
        OutlinedTextField(
            value = durationMinutes.toString(),
            onValueChange = { value ->
                value.filter(Char::isDigit).toLongOrNull()
                    ?.takeIf { it in 5L..120L }
                    ?.let(onDurationChange)
            },
            label = { Text("Custom minutes") },
            supportingText = { Text("Enter any whole minute value from 5 to 120") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("$tagPrefix-custom"),
        )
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
private fun ReadinessSummary(
    exactAlarmReady: Boolean,
    dndReady: Boolean,
    runtimeIssue: String?,
    onExactAlarmSettings: () -> Unit,
    onDndSettings: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Setup needs attention", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            runtimeIssue?.let { Text(it, color = MaterialTheme.colorScheme.onErrorContainer) }
            if (!exactAlarmReady) {
                OutlinedButton(onClick = onExactAlarmSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Open exact alarm settings")
                }
            }
            if (!dndReady) {
                OutlinedButton(onClick = onDndSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Open Do Not Disturb settings")
                }
            }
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
private fun DetailRow(label: String, value: String, tag: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.62f).testTag("detail-value-$tag"),
        )
    }
}

fun shouldShowTransitionDiagnostic(debug: Boolean, hasAction: Boolean): Boolean = debug && hasAction

val PrayerCalculationMethod.displayLabel: String
    get() = when (this) {
        PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE -> "Muslim World League (MWL)"
        PrayerCalculationMethod.EGYPTIAN -> "Egyptian General Authority of Survey"
        PrayerCalculationMethod.KARACHI -> "University of Islamic Sciences, Karachi"
        PrayerCalculationMethod.UMM_AL_QURA -> "Umm al-Qura University, Makkah"
        PrayerCalculationMethod.DUBAI -> "Dubai"
        PrayerCalculationMethod.MOON_SIGHTING_COMMITTEE -> "Moonsighting Committee"
        PrayerCalculationMethod.NORTH_AMERICA -> "Islamic Society of North America (ISNA)"
        PrayerCalculationMethod.KUWAIT -> "Kuwait"
        PrayerCalculationMethod.QATAR -> "Qatar"
        PrayerCalculationMethod.SINGAPORE -> "Majlis Ugama Islam Singapura (MUIS)"
    }

val PrayerCalculationMethod.guidance: String
    get() = when (this) {
        PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE -> "Fajr 18° · Isha 17°. Common international preset; confirm against your local timetable."
        PrayerCalculationMethod.EGYPTIAN -> "Fajr 19.5° · Isha 17.5°."
        PrayerCalculationMethod.KARACHI -> "Fajr 18° · Isha 18°."
        PrayerCalculationMethod.UMM_AL_QURA -> "Fajr 18.5° · Isha 90 minutes after Maghrib. Important: this app does not add the Ramadan-specific Isha adjustment documented by Adhan; verify locally."
        PrayerCalculationMethod.DUBAI -> "Fajr and Isha 18.2°, with the Adhan library's Dubai minute adjustments."
        PrayerCalculationMethod.MOON_SIGHTING_COMMITTEE -> "Fajr 18° · Isha 18°, with seasonal adjustments."
        PrayerCalculationMethod.NORTH_AMERICA -> "Fajr 15° · Isha 15°. The Adhan library includes this ISNA preset for completeness but marks it as not recommended; verify locally."
        PrayerCalculationMethod.KUWAIT -> "Fajr 18° · Isha 17.5°."
        PrayerCalculationMethod.QATAR -> "Fajr 18° · Isha 90 minutes after Maghrib."
        PrayerCalculationMethod.SINGAPORE -> "Fajr 20° · Isha 18°, using the Adhan library's Singapore preset."
    }

val PrayerCalculationMethod.hasImportantCaveat: Boolean
    get() = this == PrayerCalculationMethod.UMM_AL_QURA ||
        this == PrayerCalculationMethod.NORTH_AMERICA

val PrayerMadhab.displayLabel: String
    get() = when (this) {
        PrayerMadhab.SHAFI -> "Earlier Asr"
        PrayerMadhab.HANAFI -> "Later Asr"
    }

val PrayerMadhab.guidance: String
    get() = when (this) {
        PrayerMadhab.SHAFI -> "Earlier Asr convention used by Shafi'i, Maliki, Hanbali, and others."
        PrayerMadhab.HANAFI -> "Later Asr convention used by the Hanafi school."
    }
