package nz.co.redice.azansilenttime.configuration

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import nz.co.redice.azansilenttime.prayer.Coordinates
import nz.co.redice.azansilenttime.prayer.Prayer
import nz.co.redice.azansilenttime.prayer.PrayerCalculationMethod
import nz.co.redice.azansilenttime.prayer.PrayerMadhab
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class RoomAzanConfigurationRepositoryTest {
    private lateinit var database: AzanConfigurationDatabase
    private lateinit var repository: RoomAzanConfigurationRepository

    @Before
    fun setUp() {
        database = AzanConfigurationDatabase.inMemory(ApplicationProvider.getApplicationContext())
        repository = RoomAzanConfigurationRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `first save round trips every typed value through get and Flow`() = runTest {
        assertNull(repository.get())
        val now = Instant.parse("2026-08-09T01:00:00Z")

        val saved = repository.save(draft(), now)
        val observed = repository.observe().filterNotNull().first()

        assertEquals(1, saved.revision)
        assertEquals(now, saved.createdAt)
        assertEquals(now, saved.updatedAt)
        assertEquals(
            draft().copy(
                enabledPrayers = Prayer.entries.toSet(),
                locationLabel = "Auckland",
            ),
            saved.toDraft(),
        )
        assertEquals(saved, repository.get())
        assertEquals(saved, observed)
    }

    @Test
    fun `equivalent normalized save is stable and semantic change increments one revision`() = runTest {
        val created = repository.save(draft(), Instant.parse("2026-08-09T01:00:00Z"))

        val unchanged = repository.save(
            draft().copy(enabledPrayers = linkedSetOf(Prayer.MAGHRIB, Prayer.FAJR)),
            Instant.parse("2026-08-09T02:00:00Z"),
        )
        val changed = repository.save(
            draft().copy(method = PrayerCalculationMethod.EGYPTIAN),
            Instant.parse("2026-08-09T03:00:00Z"),
        )

        assertEquals(created, unchanged)
        assertEquals(2, changed.revision)
        assertEquals(created.createdAt, changed.createdAt)
        assertEquals(Instant.parse("2026-08-09T03:00:00Z"), changed.updatedAt)
        assertEquals(PrayerCalculationMethod.EGYPTIAN, changed.method)
    }

    @Test
    fun `current device timezone change marks coordinates stale and is idempotent`() = runTest {
        val created = repository.save(draft(), Instant.parse("2026-08-09T01:00:00Z"))

        val changed = repository.onSystemTimezoneChanged(
            ZoneId.of("Pacific/Chatham"),
            Instant.parse("2026-08-09T02:00:00Z"),
        )
        val repeated = repository.onSystemTimezoneChanged(
            ZoneId.of("Pacific/Chatham"),
            Instant.parse("2026-08-09T03:00:00Z"),
        )

        requireNotNull(changed)
        assertEquals(ZoneId.of("Pacific/Chatham"), changed.zoneId)
        assertEquals(created.coordinates, changed.coordinates)
        assertTrue(changed.locationNeedsConfirmation)
        assertEquals(2, changed.revision)
        assertEquals(changed, repeated)
    }

    @Test
    fun `manual location ignores system timezone changes byte for byte`() = runTest {
        val manual = repository.save(
            draft().copy(
                locationMode = LocationMode.MANUAL,
                zoneId = ZoneId.of("Europe/Oslo"),
            ),
            Instant.parse("2026-08-09T01:00:00Z"),
        )

        val result = repository.onSystemTimezoneChanged(
            ZoneId.of("Pacific/Auckland"),
            Instant.parse("2026-08-09T02:00:00Z"),
        )

        assertEquals(manual, result)
        assertFalse(requireNotNull(result).locationNeedsConfirmation)
    }

    @Test
    fun `named database survives close and reopen`() = runTest {
        database.close()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "azan-config-${UUID.randomUUID()}.db"
        context.deleteDatabase(name)
        try {
            val firstDatabase = AzanConfigurationDatabase.open(context, name)
            val expected = RoomAzanConfigurationRepository(firstDatabase).save(
                draft(),
                Instant.parse("2026-08-09T01:00:00Z"),
            )
            firstDatabase.close()

            val reopened = AzanConfigurationDatabase.open(context, name)
            assertEquals(expected, RoomAzanConfigurationRepository(reopened).get())
            reopened.close()
        } finally {
            context.deleteDatabase(name)
            database = AzanConfigurationDatabase.inMemory(context)
            repository = RoomAzanConfigurationRepository(database)
        }
    }

    @Test
    fun `unknown persisted enum fails with typed storage code`() = runTest {
        repository.save(draft(), Instant.parse("2026-08-09T01:00:00Z"))
        val valid = requireNotNull(database.configurationDao().get())
        database.configurationDao().upsert(valid.copy(locationMode = "TRAVEL"))

        val failure = assertFailsWith<AzanConfigurationStorageException> { repository.get() }

        assertEquals(AzanConfigurationStorageFailureCode.UNKNOWN_LOCATION_MODE, failure.code)
    }

    @Test
    fun `schema version three registers legacy automation and travel reminder migrations`() {
        assertEquals(3, AzanConfigurationSchema.VERSION)
        assertEquals(2, AzanConfigurationMigrations.ALL.size)
    }

    @Test
    fun `version two migration preserves configuration and enables travel reminder`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "azan-migration-${UUID.randomUUID()}.db"
        context.deleteDatabase(name)
        try {
            object : SQLiteOpenHelper(context, name, null, 2) {
                override fun onCreate(database: SQLiteDatabase) {
                    database.execSQL(VERSION_TWO_CREATE_SQL)
                    database.execSQL(
                        """
                        INSERT INTO azan_configuration (
                            singletonId, locationMode, latitude, longitude, zoneId,
                            locationNeedsConfirmation, calculationMethod, madhab,
                            automationEnabled, enabledPrayers, silentDurationMinutes,
                            locationLabel, revision, createdAtEpochMillis, updatedAtEpochMillis
                        ) VALUES (
                            1, 'MANUAL', -36.8485, 174.7633, 'Pacific/Auckland',
                            0, 'MUSLIM_WORLD_LEAGUE', 'SHAFI',
                            1, 'FAJR,DHUHR,ASR,MAGHRIB,ISHA', 15,
                            'Auckland', 7, 1786233600000, 1786233600000
                        )
                        """.trimIndent(),
                    )
                }

                override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }.use { it.writableDatabase }

            val migratedDatabase = AzanConfigurationDatabase.open(context, name)
            val migrated = requireNotNull(RoomAzanConfigurationRepository(migratedDatabase).get())
            assertEquals("Auckland", migrated.locationLabel)
            assertEquals(7L, migrated.revision)
            assertTrue(migrated.showTravelReminder)
            migratedDatabase.close()
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun `travel reminder defaults on and round trips independently`() = runTest {
        val default = repository.save(draft(), Instant.parse("2026-08-09T01:00:00Z"))
        assertTrue(default.showTravelReminder)

        val hidden = repository.save(
            default.toDraft().copy(showTravelReminder = false),
            Instant.parse("2026-08-09T02:00:00Z"),
        )

        assertFalse(hidden.showTravelReminder)
        assertFalse(requireNotNull(repository.get()).showTravelReminder)
    }

    @Test
    fun `master automation state round trips independently from legacy prayer subset`() = runTest {
        val paused = repository.save(
            draft().copy(automationEnabled = false),
            Instant.parse("2026-08-09T01:00:00Z"),
        )

        assertFalse(paused.automationEnabled)
        assertEquals(Prayer.entries.toSet(), paused.enabledPrayers)
        assertFalse(requireNotNull(repository.get()).automationEnabled)
    }

    private fun draft() = AzanConfigurationDraft(
        locationMode = LocationMode.CURRENT_DEVICE,
        coordinates = Coordinates(-36.8485, 174.7633),
        zoneId = ZoneId.of("Pacific/Auckland"),
        locationNeedsConfirmation = false,
        method = PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE,
        madhab = PrayerMadhab.SHAFI,
        enabledPrayers = setOf(Prayer.FAJR, Prayer.MAGHRIB),
        silentDuration = Duration.ofMinutes(15),
        locationLabel = " Auckland ",
    )

    private companion object {
        const val VERSION_TWO_CREATE_SQL =
            "CREATE TABLE IF NOT EXISTS azan_configuration (" +
                "singletonId INTEGER NOT NULL PRIMARY KEY, " +
                "locationMode TEXT NOT NULL, " +
                "latitude REAL NOT NULL, " +
                "longitude REAL NOT NULL, " +
                "zoneId TEXT NOT NULL, " +
                "locationNeedsConfirmation INTEGER NOT NULL, " +
                "calculationMethod TEXT NOT NULL, " +
                "madhab TEXT NOT NULL, " +
                "automationEnabled INTEGER NOT NULL, " +
                "enabledPrayers TEXT NOT NULL, " +
                "silentDurationMinutes INTEGER NOT NULL, " +
                "locationLabel TEXT, " +
                "revision INTEGER NOT NULL, " +
                "createdAtEpochMillis INTEGER NOT NULL, " +
                "updatedAtEpochMillis INTEGER NOT NULL)"
    }
}
