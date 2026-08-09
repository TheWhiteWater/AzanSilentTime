package nz.co.redice.azansilenttime

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.modekit.core.Transition
import dev.modekit.core.TriggerSource
import dev.modekit.dnd.android.NotificationManagerZenRulePlatform
import dev.modekit.runtime.RegistrationEvidenceStatus
import dev.modekit.runtime.RoomRuntimeStore
import dev.modekit.runtime.RuntimeReconcileReason
import dev.modekit.schedule.android.AlarmManagerExactAlarmPlatform
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.launch
import nz.co.redice.azansilenttime.configuration.AzanConfiguration
import nz.co.redice.azansilenttime.configuration.AzanConfigurationDraft
import nz.co.redice.azansilenttime.configuration.AzanConfigurationRepository
import nz.co.redice.azansilenttime.configuration.LocationMode
import nz.co.redice.azansilenttime.prayer.Prayer
import nz.co.redice.azansilenttime.prayer.PrayerCalculationInput
import nz.co.redice.azansilenttime.prayer.PrayerDay
import nz.co.redice.azansilenttime.prayer.PrayerTimeCalculator
import nz.co.redice.azansilenttime.runtime.AzanCoordinator
import nz.co.redice.azansilenttime.ui.AzanSetupScreen
import nz.co.redice.azansilenttime.ui.AzanSetupUiState
import nz.co.redice.azansilenttime.ui.AzanSetupValidation
import nz.co.redice.azansilenttime.ui.displayName

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var configurationRepository: AzanConfigurationRepository
    @Inject lateinit var calculator: PrayerTimeCalculator
    @Inject lateinit var coordinator: AzanCoordinator
    @Inject lateinit var alarmPlatform: AlarmManagerExactAlarmPlatform
    @Inject lateinit var dndPlatform: NotificationManagerZenRulePlatform
    @Inject lateinit var runtimeStore: RoomRuntimeStore

    private var setupState by mutableStateOf(AzanSetupUiState())
    private var todayState by mutableStateOf<TodayUiState?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val today = todayState
                    if (today == null) {
                        AzanSetupScreen(
                            state = setupState,
                            onLatitudeChange = { setupState = setupState.copy(latitude = it, message = null) },
                            onLongitudeChange = { setupState = setupState.copy(longitude = it, message = null) },
                            onZoneChange = { setupState = setupState.copy(zoneId = it, message = null) },
                            onMethodChange = { setupState = setupState.copy(method = it) },
                            onMadhabChange = { setupState = setupState.copy(madhab = it) },
                            onPrayerToggle = { prayer, enabled ->
                                setupState = setupState.copy(
                                    enabledPrayers = if (enabled) {
                                        setupState.enabledPrayers + prayer
                                    } else {
                                        setupState.enabledPrayers - prayer
                                    },
                                )
                            },
                            onDurationChange = { setupState = setupState.copy(durationMinutes = it) },
                            onSave = ::save,
                        )
                    } else {
                        TodayScreen(
                            state = today,
                            onEdit = { todayState = null },
                            onExactAlarmSettings = ::openExactAlarmSettings,
                            onDndSettings = ::openDndSettings,
                            onRefresh = ::load,
                            onTestTransition = ::testNextTransition,
                        )
                    }
                }
            }
        }
        load()
    }

    override fun onResume() {
        super.onResume()
        if (todayState != null) load()
    }

    private fun load() {
        lifecycleScope.launch {
            val configuration = configurationRepository.get() ?: return@launch
            setupState = configuration.toSetupState()
            val result = runCatching { coordinator.recover(RuntimeReconcileReason.PROCESS_START) }
            todayState = buildTodayState(configuration, result.exceptionOrNull()?.message)
        }
    }

    private fun save() {
        val valid = setupState.validation as? AzanSetupValidation.Valid ?: return
        setupState = setupState.copy(saving = true, message = null)
        lifecycleScope.launch {
            runCatching {
                val configuration = configurationRepository.save(
                    AzanConfigurationDraft(
                        locationMode = LocationMode.MANUAL,
                        coordinates = valid.coordinates,
                        zoneId = valid.zoneId,
                        locationNeedsConfirmation = false,
                        method = setupState.method,
                        madhab = setupState.madhab,
                        enabledPrayers = setupState.enabledPrayers,
                        silentDuration = Duration.ofMinutes(setupState.durationMinutes),
                        locationLabel = null,
                    ),
                    Instant.now(),
                )
                coordinator.recover(RuntimeReconcileReason.RULE_MUTATED)
                configuration
            }.onSuccess { configuration ->
                setupState = configuration.toSetupState()
                todayState = buildTodayState(configuration, null)
            }.onFailure { error ->
                setupState = setupState.copy(saving = false, message = error.message ?: "Save failed")
            }
        }
    }

    private fun buildTodayState(configuration: AzanConfiguration, runtimeIssue: String?): TodayUiState {
        val date = LocalDate.now(configuration.zoneId)
        val day = calculator.calculate(
            PrayerCalculationInput(
                date = date,
                coordinates = configuration.coordinates,
                zoneId = configuration.zoneId,
                method = configuration.method,
                madhab = configuration.madhab,
                silentDuration = configuration.silentDuration,
            ),
        )
        return TodayUiState(
            configuration = configuration,
            day = day,
            exactAlarmReady = alarmPlatform.canScheduleExactAlarms(),
            dndReady = dndPlatform.hasPolicyAccess() && dndPlatform.supportsOwnedRuleStateControl(),
            runtimeIssue = runtimeIssue,
        )
    }

    private fun testNextTransition() {
        lifecycleScope.launch {
            val snapshot = runtimeStore.snapshot()
            val openSession = snapshot.sessions.firstOrNull { it.closedAt == null }
            val processed = snapshot.transitionReceipts.mapTo(mutableSetOf()) { it.transitionId }
            val registration = snapshot.registrations
                .asSequence()
                .filter {
                    it.status == RegistrationEvidenceStatus.DESIRED ||
                        it.status == RegistrationEvidenceStatus.REGISTERED
                }
                .filter { evidence ->
                    if (openSession == null) {
                        evidence.kind == dev.modekit.core.TransitionKind.ENTER &&
                            evidence.transitionId !in processed
                    } else {
                        evidence.kind == dev.modekit.core.TransitionKind.EXIT &&
                            evidence.ruleId == openSession.ruleId &&
                            evidence.ruleRevision == openSession.ruleRevision
                    }
                }
                .minByOrNull { it.triggerAt }
                ?: return@launch
            runCatching {
                coordinator.deliver(
                    Transition(
                        id = registration.transitionId,
                        ruleId = registration.ruleId,
                        ruleRevision = registration.ruleRevision,
                        kind = registration.kind,
                        effectiveAt = registration.triggerAt,
                        observedAt = registration.triggerAt,
                        source = TriggerSource.SCHEDULE,
                    ),
                )
            }
            load()
        }
    }

    private fun openExactAlarmSettings() {
        startActivity(
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(
                Uri.parse("package:$packageName"),
            ),
        )
    }

    private fun openDndSettings() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    }

    private fun AzanConfiguration.toSetupState(): AzanSetupUiState = AzanSetupUiState(
        latitude = coordinates.latitude.toString(),
        longitude = coordinates.longitude.toString(),
        zoneId = zoneId.id,
        method = method,
        madhab = madhab,
        enabledPrayers = enabledPrayers,
        durationMinutes = silentDuration.toMinutes(),
    )
}

private data class TodayUiState(
    val configuration: AzanConfiguration,
    val day: PrayerDay,
    val exactAlarmReady: Boolean,
    val dndReady: Boolean,
    val runtimeIssue: String?,
)

@androidx.compose.runtime.Composable
private fun TodayScreen(
    state: TodayUiState,
    onEdit: () -> Unit,
    onExactAlarmSettings: () -> Unit,
    onDndSettings: () -> Unit,
    onRefresh: () -> Unit,
    onTestTransition: () -> Unit,
) {
    val configuration = state.configuration
    val formatter = DateTimeFormatter.ofPattern("HH:mm").withZone(configuration.zoneId)
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Today", style = MaterialTheme.typography.headlineMedium)
        Text("${state.day.date} • ${configuration.zoneId.id}")
        state.day.occurrences.forEach { occurrence ->
            Text(
                "${occurrence.prayer.displayName}: ${formatter.format(occurrence.prayerAt)} · silent ${configuration.silentDuration.toMinutes()} min" +
                    if (occurrence.prayer in configuration.enabledPrayers) "" else " · off",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Text("Calculation provenance", style = MaterialTheme.typography.titleMedium)
        Text("${configuration.method.name} • ${configuration.madhab.name}")
        Text("${configuration.coordinates.latitude}, ${configuration.coordinates.longitude}")
        Text(state.day.calculationFingerprint, style = MaterialTheme.typography.bodySmall)
        Text("Readiness", style = MaterialTheme.typography.titleMedium)
        Text(if (state.exactAlarmReady) "Exact alarms: ready" else "Exact alarms: access required")
        if (!state.exactAlarmReady) {
            Button(onClick = onExactAlarmSettings, modifier = Modifier.fillMaxWidth()) {
                Text("Allow exact alarms")
            }
        }
        Text(if (state.dndReady) "Do Not Disturb: ready" else "Do Not Disturb: access required")
        if (!state.dndReady) {
            Button(onClick = onDndSettings, modifier = Modifier.fillMaxWidth()) {
                Text("Allow Do Not Disturb")
            }
        }
        state.runtimeIssue?.let { Text("Runtime: $it", color = MaterialTheme.colorScheme.error) }
        if (BuildConfig.DEBUG) {
            Button(onClick = onTestTransition, modifier = Modifier.fillMaxWidth()) {
                Text("Run next transition now (debug)")
            }
        }
        OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) { Text("Refresh") }
        OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) { Text("Edit setup") }
        Text("Calculated guidance only; verify against your trusted local timetable.")
    }
}
