package nz.co.redice.azansilenttime.configuration

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.room.migration.Migration
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import nz.co.redice.azansilenttime.prayer.Coordinates
import nz.co.redice.azansilenttime.prayer.Prayer
import nz.co.redice.azansilenttime.prayer.PrayerCalculationMethod
import nz.co.redice.azansilenttime.prayer.PrayerMadhab

object AzanConfigurationSchema {
    const val VERSION = 3
    const val DATABASE_NAME = "azan-configuration.db"
}

object AzanConfigurationMigrations {
    val VERSION_1_TO_2 = object : Migration(1, 2) {
        override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
            database.execSQL(
                "ALTER TABLE azan_configuration ADD COLUMN automationEnabled INTEGER NOT NULL DEFAULT 1",
            )
        }
    }

    val VERSION_2_TO_3 = object : Migration(2, 3) {
        override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
            database.execSQL(
                "ALTER TABLE azan_configuration ADD COLUMN showTravelReminder INTEGER NOT NULL DEFAULT 1",
            )
        }
    }

    val ALL: Array<Migration> = arrayOf(VERSION_1_TO_2, VERSION_2_TO_3)
}

@Entity(tableName = "azan_configuration")
internal data class AzanConfigurationEntity(
    @PrimaryKey val singletonId: Int,
    val locationMode: String,
    val latitude: Double,
    val longitude: Double,
    val zoneId: String,
    val locationNeedsConfirmation: Boolean,
    val calculationMethod: String,
    val madhab: String,
    val automationEnabled: Boolean,
    val showTravelReminder: Boolean,
    val enabledPrayers: String,
    val silentDurationMinutes: Long,
    val locationLabel: String?,
    val revision: Long,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

@Dao
internal interface AzanConfigurationDao {
    @Query("SELECT * FROM azan_configuration WHERE singletonId = 1")
    fun observe(): Flow<AzanConfigurationEntity?>

    @Query("SELECT * FROM azan_configuration WHERE singletonId = 1")
    suspend fun get(): AzanConfigurationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AzanConfigurationEntity)
}

@Database(
    entities = [AzanConfigurationEntity::class],
    version = AzanConfigurationSchema.VERSION,
    exportSchema = true,
)
abstract class AzanConfigurationDatabase : RoomDatabase() {
    internal abstract fun configurationDao(): AzanConfigurationDao

    companion object {
        fun open(
            context: Context,
            name: String = AzanConfigurationSchema.DATABASE_NAME,
        ): AzanConfigurationDatabase = Room.databaseBuilder(
            context.applicationContext,
            AzanConfigurationDatabase::class.java,
            name,
        ).addMigrations(*AzanConfigurationMigrations.ALL).build()

        internal fun inMemory(context: Context): AzanConfigurationDatabase =
            Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                AzanConfigurationDatabase::class.java,
            ).allowMainThreadQueries().build()
    }
}

enum class AzanConfigurationStorageFailureCode {
    UNKNOWN_LOCATION_MODE,
    UNKNOWN_CALCULATION_METHOD,
    UNKNOWN_MADHAB,
    UNKNOWN_PRAYER,
    INVALID_ZONE_ID,
    INVALID_STORED_VALUE,
}

class AzanConfigurationStorageException(
    val code: AzanConfigurationStorageFailureCode,
    message: String,
    cause: Throwable? = null,
) : IllegalStateException(message, cause)

private object AzanConfigurationCodec {
    fun encode(configuration: AzanConfiguration): AzanConfigurationEntity = AzanConfigurationEntity(
        singletonId = SINGLETON_ID,
        locationMode = configuration.locationMode.name,
        latitude = configuration.coordinates.latitude,
        longitude = configuration.coordinates.longitude,
        zoneId = configuration.zoneId.id,
        locationNeedsConfirmation = configuration.locationNeedsConfirmation,
        calculationMethod = configuration.method.name,
        madhab = configuration.madhab.name,
        automationEnabled = configuration.automationEnabled,
        showTravelReminder = configuration.showTravelReminder,
        enabledPrayers = Prayer.entries.joinToString(",", transform = Prayer::name),
        silentDurationMinutes = configuration.silentDuration.toMinutes(),
        locationLabel = configuration.locationLabel,
        revision = configuration.revision,
        createdAtEpochMillis = configuration.createdAt.toEpochMilli(),
        updatedAtEpochMillis = configuration.updatedAt.toEpochMilli(),
    )

    fun decode(entity: AzanConfigurationEntity): AzanConfiguration {
        val locationMode = enumValue<LocationMode>(
            entity.locationMode,
            AzanConfigurationStorageFailureCode.UNKNOWN_LOCATION_MODE,
        )
        val method = enumValue<PrayerCalculationMethod>(
            entity.calculationMethod,
            AzanConfigurationStorageFailureCode.UNKNOWN_CALCULATION_METHOD,
        )
        val madhab = enumValue<PrayerMadhab>(
            entity.madhab,
            AzanConfigurationStorageFailureCode.UNKNOWN_MADHAB,
        )
        val prayers = entity.enabledPrayers
            .split(',')
            .filter(String::isNotBlank)
            .mapTo(linkedSetOf()) { value ->
                enumValue<Prayer>(value, AzanConfigurationStorageFailureCode.UNKNOWN_PRAYER)
            }
        val zone = try {
            ZoneId.of(entity.zoneId)
        } catch (error: Exception) {
            throw AzanConfigurationStorageException(
                AzanConfigurationStorageFailureCode.INVALID_ZONE_ID,
                "Unknown stored zone ${entity.zoneId}",
                error,
            )
        }
        return try {
            AzanConfiguration(
                locationMode = locationMode,
                coordinates = Coordinates(entity.latitude, entity.longitude),
                zoneId = zone,
                locationNeedsConfirmation = entity.locationNeedsConfirmation,
                method = method,
                madhab = madhab,
                automationEnabled = entity.automationEnabled,
                showTravelReminder = entity.showTravelReminder,
                enabledPrayers = Prayer.entries.toCollection(linkedSetOf()),
                silentDuration = Duration.ofMinutes(entity.silentDurationMinutes),
                locationLabel = entity.locationLabel,
                revision = entity.revision,
                createdAt = Instant.ofEpochMilli(entity.createdAtEpochMillis),
                updatedAt = Instant.ofEpochMilli(entity.updatedAtEpochMillis),
            )
        } catch (error: IllegalArgumentException) {
            throw AzanConfigurationStorageException(
                AzanConfigurationStorageFailureCode.INVALID_STORED_VALUE,
                "Stored Azan configuration violates domain invariants",
                error,
            )
        }
    }

    private inline fun <reified T : Enum<T>> enumValue(
        value: String,
        code: AzanConfigurationStorageFailureCode,
    ): T = try {
        enumValueOf<T>(value)
    } catch (error: IllegalArgumentException) {
        throw AzanConfigurationStorageException(code, "Unknown stored ${T::class.simpleName}: $value", error)
    }

    private const val SINGLETON_ID = 1
}

interface AzanConfigurationRepository {
    fun observe(): Flow<AzanConfiguration?>
    suspend fun get(): AzanConfiguration?
    suspend fun save(draft: AzanConfigurationDraft, now: Instant): AzanConfiguration
    suspend fun onSystemTimezoneChanged(zoneId: ZoneId, now: Instant): AzanConfiguration?
}

class RoomAzanConfigurationRepository(
    private val database: AzanConfigurationDatabase,
) : AzanConfigurationRepository {
    private val dao = database.configurationDao()

    override fun observe(): Flow<AzanConfiguration?> = dao.observe().map { entity ->
        entity?.let(AzanConfigurationCodec::decode)
    }

    override suspend fun get(): AzanConfiguration? = dao.get()?.let(AzanConfigurationCodec::decode)

    override suspend fun save(
        draft: AzanConfigurationDraft,
        now: Instant,
    ): AzanConfiguration = database.withTransaction {
        val normalized = draft.normalized()
        val existing = dao.get()?.let(AzanConfigurationCodec::decode)
        if (existing != null && existing.toDraft() == normalized) {
            return@withTransaction existing
        }
        val saved = AzanConfiguration.fromDraft(
            draft = normalized,
            revision = (existing?.revision ?: 0L) + 1L,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        dao.upsert(AzanConfigurationCodec.encode(saved))
        saved
    }

    override suspend fun onSystemTimezoneChanged(
        zoneId: ZoneId,
        now: Instant,
    ): AzanConfiguration? = database.withTransaction {
        val existing = dao.get()?.let(AzanConfigurationCodec::decode) ?: return@withTransaction null
        if (existing.locationMode == LocationMode.MANUAL || existing.zoneId == zoneId) {
            return@withTransaction existing
        }
        val changed = AzanConfiguration.fromDraft(
            draft = existing.toDraft().copy(
                zoneId = zoneId,
                locationNeedsConfirmation = true,
            ),
            revision = existing.revision + 1L,
            createdAt = existing.createdAt,
            updatedAt = now,
        )
        dao.upsert(AzanConfigurationCodec.encode(changed))
        changed
    }
}
