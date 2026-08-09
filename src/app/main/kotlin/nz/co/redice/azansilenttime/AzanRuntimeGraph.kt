package nz.co.redice.azansilenttime

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.modekit.dnd.DefaultDndActionController
import dev.modekit.dnd.android.AndroidZenRuleFactory
import dev.modekit.dnd.android.ModeKitZenConditionProviderService
import dev.modekit.dnd.android.NotificationManagerZenRulePlatform
import dev.modekit.dnd.android.PersistentLegacyZenConditionPublisher
import dev.modekit.dnd.runtime.DndPendingEffectHandler
import dev.modekit.runtime.RoomRuntimeStore
import dev.modekit.runtime.RuntimePendingEffectExecutor
import dev.modekit.schedule.android.AlarmManagerExactAlarmPlatform
import dev.modekit.schedule.android.AndroidScheduleRegistrationAdapter
import dev.modekit.schedule.android.AndroidTransitionPendingIntentFactory
import dev.modekit.schedule.runtime.SchedulePendingEffectHandler
import java.time.Clock
import java.time.ZoneId
import javax.inject.Singleton
import nz.co.redice.azansilenttime.configuration.AzanConfigurationDatabase
import nz.co.redice.azansilenttime.configuration.AzanConfigurationRepository
import nz.co.redice.azansilenttime.configuration.RoomAzanConfigurationRepository
import nz.co.redice.azansilenttime.prayer.AdhanPrayerTimeCalculator
import nz.co.redice.azansilenttime.prayer.PrayerTimeCalculator
import nz.co.redice.azansilenttime.runtime.AzanBackgroundRuntime
import nz.co.redice.azansilenttime.runtime.AzanCoordinator
import nz.co.redice.azansilenttime.runtime.AzanEffectDrainer
import nz.co.redice.azansilenttime.runtime.AzanTransitionReceiver
import nz.co.redice.azansilenttime.runtime.CoordinatorAzanBackgroundRuntime
import nz.co.redice.azansilenttime.runtime.CurrentSystemZoneProvider
import nz.co.redice.azansilenttime.runtime.ModeKitEffectDrainer

@Module
@InstallIn(SingletonComponent::class)
object AzanRuntimeGraph {
    @Provides
    @Singleton
    fun configurationDatabase(
        @ApplicationContext context: Context,
    ): AzanConfigurationDatabase = AzanConfigurationDatabase.open(context)

    @Provides
    @Singleton
    fun configurationRepository(
        database: AzanConfigurationDatabase,
    ): AzanConfigurationRepository = RoomAzanConfigurationRepository(database)

    @Provides
    @Singleton
    fun runtimeStore(
        @ApplicationContext context: Context,
    ): RoomRuntimeStore = RoomRuntimeStore.open(context, MODEKIT_RUNTIME_DATABASE_NAME)

    @Provides
    @Singleton
    fun calculator(): PrayerTimeCalculator = AdhanPrayerTimeCalculator()

    @Provides
    @Singleton
    fun clock(): Clock = Clock.systemUTC()

    @Provides
    @Singleton
    fun currentSystemZoneProvider(): CurrentSystemZoneProvider =
        CurrentSystemZoneProvider { ZoneId.systemDefault() }

    @Provides
    @Singleton
    fun dndPlatform(
        @ApplicationContext context: Context,
    ): NotificationManagerZenRulePlatform {
        val owner = ComponentName(context, ModeKitZenConditionProviderService::class.java)
        val ruleFactory = AndroidZenRuleFactory(context, owner)
        return NotificationManagerZenRulePlatform(
            notificationManager = context.getSystemService(NotificationManager::class.java),
            ruleFactory = ruleFactory,
            ownedConditionId = ruleFactory.conditionId,
            legacyPublisher = PersistentLegacyZenConditionPublisher(context),
        )
    }

    @Provides
    @Singleton
    fun dndController(
        platform: NotificationManagerZenRulePlatform,
    ): DefaultDndActionController = DefaultDndActionController(platform)

    @Provides
    @Singleton
    fun alarmPlatform(
        @ApplicationContext context: Context,
    ): AlarmManagerExactAlarmPlatform = AlarmManagerExactAlarmPlatform(
        context.getSystemService(AlarmManager::class.java),
    )

    @Provides
    @Singleton
    fun effectExecutor(
        @ApplicationContext context: Context,
        store: RoomRuntimeStore,
        dndController: DefaultDndActionController,
        alarmPlatform: AlarmManagerExactAlarmPlatform,
    ): RuntimePendingEffectExecutor {
        val scheduleAdapter = AndroidScheduleRegistrationAdapter(
            alarmPlatform,
            AndroidTransitionPendingIntentFactory(context, AzanTransitionReceiver::class.java),
        )
        return RuntimePendingEffectExecutor(
            store,
            listOf(
                DndPendingEffectHandler(dndController),
                SchedulePendingEffectHandler(scheduleAdapter),
            ),
        )
    }

    @Provides
    @Singleton
    fun effectDrainer(
        executor: RuntimePendingEffectExecutor,
    ): AzanEffectDrainer = ModeKitEffectDrainer(executor)

    @Provides
    @Singleton
    fun coordinator(
        configurationRepository: AzanConfigurationRepository,
        calculator: PrayerTimeCalculator,
        runtimeStore: RoomRuntimeStore,
        effectDrainer: AzanEffectDrainer,
        clock: Clock,
    ): AzanCoordinator = AzanCoordinator(
        configurationRepository = configurationRepository,
        calculator = calculator,
        runtimeStore = runtimeStore,
        effectDrainer = effectDrainer,
        clock = clock,
    )

    @Provides
    @Singleton
    fun backgroundRuntime(
        coordinator: AzanCoordinator,
        configurationRepository: AzanConfigurationRepository,
        clock: Clock,
        currentSystemZoneProvider: CurrentSystemZoneProvider,
    ): AzanBackgroundRuntime = CoordinatorAzanBackgroundRuntime(
        coordinator = coordinator,
        configurationRepository = configurationRepository,
        clock = clock,
        currentSystemZoneProvider = currentSystemZoneProvider,
    )

    private const val MODEKIT_RUNTIME_DATABASE_NAME = "azan-modekit-runtime.db"
}
