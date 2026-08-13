package nz.co.redice.azansilenttime

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.provider.Settings
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.view.WindowCompat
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
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nz.co.redice.azansilenttime.configuration.AzanConfiguration
import nz.co.redice.azansilenttime.configuration.AzanConfigurationDraft
import nz.co.redice.azansilenttime.configuration.AzanConfigurationRepository
import nz.co.redice.azansilenttime.configuration.LocationMode
import nz.co.redice.azansilenttime.prayer.Prayer
import nz.co.redice.azansilenttime.prayer.PrayerCalculationInput
import nz.co.redice.azansilenttime.prayer.PrayerTimeCalculator
import nz.co.redice.azansilenttime.runtime.AzanCoordinator
import nz.co.redice.azansilenttime.ui.AzanBottomBar
import nz.co.redice.azansilenttime.ui.AzanDestination
import nz.co.redice.azansilenttime.ui.AzanLocationScreen
import nz.co.redice.azansilenttime.ui.AzanSettingsScreen
import nz.co.redice.azansilenttime.ui.AzanSplashScreen
import nz.co.redice.azansilenttime.ui.AzanSetupUiState
import nz.co.redice.azansilenttime.ui.AzanSetupValidation
import nz.co.redice.azansilenttime.ui.AzanSilentTimeTheme
import nz.co.redice.azansilenttime.ui.AzanTodayScreen
import nz.co.redice.azansilenttime.ui.AzanTodayUiState
import nz.co.redice.azansilenttime.ui.shouldReloadConfigurationOnResume
import nz.co.redice.azansilenttime.ui.location.CityPlace
import nz.co.redice.azansilenttime.ui.location.OfflineCityIndex
import nz.co.redice.azansilenttime.ui.withCity
import nz.co.redice.azansilenttime.ui.withCurrentLocation

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var configurationRepository: AzanConfigurationRepository
    @Inject lateinit var calculator: PrayerTimeCalculator
    @Inject lateinit var coordinator: AzanCoordinator
    @Inject lateinit var alarmPlatform: AlarmManagerExactAlarmPlatform
    @Inject lateinit var dndPlatform: NotificationManagerZenRulePlatform
    @Inject lateinit var runtimeStore: RoomRuntimeStore

    private var setupState by mutableStateOf(AzanSetupUiState())
    private var todayState by mutableStateOf<AzanTodayUiState?>(null)
    private var initialLoadComplete by mutableStateOf(false)
    private var splashComplete by mutableStateOf(false)
    private var locationCancellation: CancellationSignal? = null
    private var citySearchJob: Job? = null
    private var cityPreloadJob: Job? = null
    private var cityIndex: OfflineCityIndex? = null
    private val cityIndexLock = Any()

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            acquireCurrentLocation()
        } else {
            setupState = setupState.copy(
                locating = false,
                message = "Location permission was not granted. You can enter coordinates manually.",
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applySystemBarAppearance(contentReady = false)
        setContent {
            AzanSilentTimeTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val today = todayState
                    if (!splashComplete || !initialLoadComplete) {
                        AzanSplashScreen()
                    } else if (today == null) {
                        AzanLocationScreen(
                            state = setupState,
                            firstRun = true,
                            onLatitudeChange = ::setManualLatitude,
                            onLongitudeChange = ::setManualLongitude,
                            onZoneChange = ::setManualZone,
                            onUseCurrentLocation = ::requestCurrentLocation,
                            onSave = { save(setupState) },
                            onDurationChange = {
                                setupState = setupState.copy(durationMinutes = it, message = null)
                            },
                            onCityQueryChange = ::searchCity,
                            onCitySelected = ::selectCity,
                            advancedInitiallyExpanded = false,
                        )
                    } else {
                        var destinationName by rememberSaveable { mutableStateOf(AzanDestination.TODAY.name) }
                        val destination = runCatching { AzanDestination.valueOf(destinationName) }
                            .getOrDefault(AzanDestination.TODAY)
                        Scaffold(
                            bottomBar = {
                                AzanBottomBar(
                                    selected = destination,
                                    onDestination = {
                                        destinationName = it.name
                                        if (it == AzanDestination.LOCATION) preloadCityIndex()
                                    },
                                )
                            },
                        ) { contentPadding ->
                            Surface(modifier = Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                                Box(
                                    modifier = Modifier.fillMaxSize().then(Modifier.padding(contentPadding)),
                                ) {
                                    when (destination) {
                                        AzanDestination.TODAY -> AzanTodayScreen(
                                            state = today,
                                            onPrayerToggle = ::setPrayerEnabled,
                                            onExactAlarmSettings = ::openExactAlarmSettings,
                                            onDndSettings = ::openDndSettings,
                                            onLocationSettings = {
                                                destinationName = AzanDestination.LOCATION.name
                                                preloadCityIndex()
                                            },
                                        )
                                        AzanDestination.LOCATION -> AzanLocationScreen(
                                            state = setupState,
                                            firstRun = false,
                                            onLatitudeChange = ::setManualLatitude,
                                            onLongitudeChange = ::setManualLongitude,
                                            onZoneChange = ::setManualZone,
                                            onUseCurrentLocation = ::requestCurrentLocation,
                                            onSave = { save(setupState) },
                                            onCityQueryChange = ::searchCity,
                                            onCitySelected = ::selectCity,
                                            advancedInitiallyExpanded = false,
                                        )
                                        AzanDestination.SETTINGS -> AzanSettingsScreen(
                                            state = setupState,
                                            today = today,
                                            onMethodChange = { setupState = setupState.copy(method = it, message = null) },
                                            onMadhabChange = { setupState = setupState.copy(madhab = it, message = null) },
                                            onDurationChange = {
                                                setupState = setupState.copy(durationMinutes = it, message = null)
                                            },
                                            onTravelReminderChange = {
                                                setupState = setupState.copy(showTravelReminder = it, message = null)
                                            },
                                            onExactAlarmSettings = ::openExactAlarmSettings,
                                            onDndSettings = ::openDndSettings,
                                            onSave = { save(setupState) },
                                            onTestTransition = ::testNextTransition,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        load()
        lifecycleScope.launch {
            delay(1_200L)
            splashComplete = true
            showContentIfReady()
        }
    }

    private fun showContentIfReady() {
        if (splashComplete && initialLoadComplete) applySystemBarAppearance(contentReady = true)
    }

    private fun applySystemBarAppearance(contentReady: Boolean) {
        val color = if (contentReady) Color.rgb(245, 241, 234) else Color.rgb(53, 105, 146)
        @Suppress("DEPRECATION")
        window.statusBarColor = color
        @Suppress("DEPRECATION")
        window.navigationBarColor = color
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = contentReady
            isAppearanceLightNavigationBars = contentReady
        }
    }

    override fun onResume() {
        super.onResume()
        if (shouldReloadConfigurationOnResume(todayState != null, setupState.locating)) load()
    }

    override fun onDestroy() {
        locationCancellation?.cancel()
        locationCancellation = null
        citySearchJob?.cancel()
        citySearchJob = null
        cityPreloadJob?.cancel()
        cityPreloadJob = null
        super.onDestroy()
    }

    private fun load() {
        lifecycleScope.launch {
            val configuration = configurationRepository.get()
            if (configuration == null) {
                todayState = null
                initialLoadComplete = true
                showContentIfReady()
                preloadCityIndex()
                return@launch
            }
            setupState = configuration.toSetupState()
            todayState = buildTodayState(configuration, null)
            initialLoadComplete = true
            showContentIfReady()
            val result = runCatching { coordinator.recover(RuntimeReconcileReason.PROCESS_START) }
            if (result.isFailure) {
                todayState = buildTodayState(configuration, result.exceptionOrNull()?.message)
            }
        }
    }

    private fun save(nextState: AzanSetupUiState) {
        val valid = nextState.validation as? AzanSetupValidation.Valid ?: return
        val savingState = nextState.copy(saving = true, message = null)
        setupState = savingState
        lifecycleScope.launch {
            runCatching {
                val configuration = configurationRepository.save(
                    AzanConfigurationDraft(
                        locationMode = savingState.locationMode,
                        coordinates = valid.coordinates,
                        zoneId = valid.zoneId,
                        locationNeedsConfirmation = false,
                        method = savingState.method,
                        madhab = savingState.madhab,
                        automationEnabled = savingState.automationEnabled,
                        showTravelReminder = savingState.showTravelReminder,
                        enabledPrayers = Prayer.entries.toSet(),
                        silentDuration = Duration.ofMinutes(savingState.durationMinutes),
                        locationLabel = savingState.locationLabel,
                    ),
                    Instant.now(),
                )
                coordinator.recover(RuntimeReconcileReason.RULE_MUTATED)
                configuration
            }.onSuccess { configuration ->
                setupState = configuration.toSetupState()
                todayState = buildTodayState(configuration, null)
            }.onFailure { error ->
                setupState = savingState.copy(
                    saving = false,
                    message = error.message ?: "Could not save changes",
                )
            }
        }
    }

    private fun setPrayerEnabled(prayer: Prayer, enabled: Boolean) {
        if (setupState.automationEnabled == enabled) return
        val nextState = setupState.copy(
            automationEnabled = enabled,
            enabledPrayers = Prayer.entries.toSet(),
            message = null,
        )
        setupState = nextState
        save(nextState)
    }

    private fun setManualLatitude(value: String) {
        setupState = setupState.copy(
            latitude = value,
            locationMode = LocationMode.MANUAL,
            locationLabel = null,
            message = null,
        )
    }

    private fun setManualLongitude(value: String) {
        setupState = setupState.copy(
            longitude = value,
            locationMode = LocationMode.MANUAL,
            locationLabel = null,
            message = null,
        )
    }

    private fun setManualZone(value: String) {
        setupState = setupState.copy(
            zoneId = value,
            locationMode = LocationMode.MANUAL,
            locationLabel = null,
            message = null,
        )
    }

    private fun preloadCityIndex() {
        if (cityIndex != null || cityPreloadJob?.isActive == true) return
        cityPreloadJob = lifecycleScope.launch {
            runCatching { withContext(Dispatchers.IO) { loadCityIndex() } }
            cityPreloadJob = null
        }
    }

    private fun searchCity(query: String) {
        citySearchJob?.cancel()
        val shouldSearch = query.trim().length >= MIN_CITY_QUERY_LENGTH
        setupState = setupState.copy(
            cityQuery = query,
            citySuggestions = emptyList(),
            citySearchInProgress = shouldSearch,
            locationLabel = null,
            message = null,
        )
        if (!shouldSearch) return

        citySearchJob = lifecycleScope.launch {
            delay(CITY_SEARCH_DEBOUNCE_MILLIS)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    loadCityIndex().search(query)
                }
            }
            if (setupState.cityQuery != query) return@launch
            setupState = result.fold(
                onSuccess = { suggestions ->
                    setupState.copy(
                        citySuggestions = suggestions,
                        citySearchInProgress = false,
                        message = if (suggestions.isEmpty()) {
                            "No matching city found. Try another spelling or use Advanced."
                        } else {
                            null
                        },
                    )
                },
                onFailure = {
                    setupState.copy(
                        citySuggestions = emptyList(),
                        citySearchInProgress = false,
                        message = "City search is unavailable. Use current location or Advanced.",
                    )
                },
            )
        }
    }

    private fun selectCity(city: CityPlace) {
        citySearchJob?.cancel()
        citySearchJob = null
        setupState = setupState.withCity(city)
    }

    private fun loadCityIndex(): OfflineCityIndex = synchronized(cityIndexLock) {
        cityIndex ?: assets.open(OfflineCityIndex.ASSET_NAME).bufferedReader().use { reader ->
            OfflineCityIndex.fromLines(reader.lineSequence())
        }.also { cityIndex = it }
    }

    private fun requestCurrentLocation() {
        setupState = setupState.copy(locating = true, message = null)
        if (hasLocationPermission()) {
            acquireCurrentLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun acquireCurrentLocation() {
        if (!hasLocationPermission()) {
            setupState = setupState.copy(locating = false, message = "Location permission is required.")
            return
        }
        val manager = getSystemService(LocationManager::class.java)
        val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
        if (provider == null) {
            setupState = setupState.copy(
                locating = false,
                message = "Turn on device location, or enter coordinates manually.",
            )
            return
        }

        locationCancellation?.cancel()
        val cancellation = CancellationSignal()
        locationCancellation = cancellation
        LocationManagerCompat.getCurrentLocation(
            manager,
            provider,
            cancellation,
            ContextCompat.getMainExecutor(this),
        ) { location -> applyCurrentLocation(location, cancellation) }
        lifecycleScope.launch {
            delay(CURRENT_LOCATION_TIMEOUT_MILLIS)
            if (locationCancellation === cancellation) {
                cancellation.cancel()
                locationCancellation = null
                setupState = setupState.copy(
                    locating = false,
                    message = "Location timed out. Try again or enter coordinates manually.",
                )
            }
        }
    }

    private fun applyCurrentLocation(location: Location?, cancellation: CancellationSignal) {
        if (locationCancellation !== cancellation) return
        locationCancellation = null
        if (location == null) {
            setupState = setupState.copy(
                locating = false,
                message = "Could not get a current location. Try again or enter coordinates manually.",
            )
            return
        }
        setupState = setupState.withCurrentLocation(
            latitude = location.latitude,
            longitude = location.longitude,
            zoneId = ZoneId.systemDefault(),
        )
    }

    private suspend fun buildTodayState(
        configuration: AzanConfiguration,
        runtimeIssue: String?,
    ): AzanTodayUiState {
        val date = LocalDate.now(configuration.zoneId)
        val prayerDays = (-1L..1L).map { offset ->
            calculator.calculate(
                PrayerCalculationInput(
                    date = date.plusDays(offset),
                    coordinates = configuration.coordinates,
                    zoneId = configuration.zoneId,
                    method = configuration.method,
                    madhab = configuration.madhab,
                    silentDuration = configuration.silentDuration,
                ),
            )
        }
        val snapshot = runtimeStore.snapshot()
        return AzanTodayUiState(
            configuration = configuration,
            day = prayerDays.first { it.date == date },
            prayerDays = prayerDays,
            activeRuleIds = snapshot.sessions
                .asSequence()
                .filter { it.closedAt == null }
                .map { it.ruleId.value }
                .filter { it.startsWith("azan:") }
                .toSet(),
            exactAlarmReady = alarmPlatform.canScheduleExactAlarms(),
            dndReady = dndPlatform.hasPolicyAccess() && dndPlatform.supportsOwnedRuleStateControl(),
            runtimeIssue = runtimeIssue,
        )
    }

    private fun testNextTransition() {
        if (!BuildConfig.DEBUG) return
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
        locationMode = locationMode,
        locationLabel = locationLabel,
        cityQuery = locationLabel.orEmpty(),
        method = method,
        madhab = madhab,
        automationEnabled = automationEnabled,
        showTravelReminder = showTravelReminder,
        enabledPrayers = Prayer.entries.toSet(),
        durationMinutes = silentDuration.toMinutes(),
    )

    private companion object {
        const val CURRENT_LOCATION_TIMEOUT_MILLIS = 20_000L
        const val CITY_SEARCH_DEBOUNCE_MILLIS = 150L
        const val MIN_CITY_QUERY_LENGTH = 2
    }
}
