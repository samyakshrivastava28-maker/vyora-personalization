package com.prismstudio.personalization.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class AppDatabaseTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `widget instance dao supports upsert observe get and delete`() = runTest {
        val dao = db.widgetInstanceDao()
        val initial = WidgetInstanceEntity(
            appWidgetId = 12,
            widgetType = "CLOCK_DIGITAL",
            configJson = """{"appWidgetId":12}""",
            schemaVersion = 1,
            updatedAtEpochMs = 1000L,
        )
        dao.upsert(initial)

        assertEquals(initial, dao.getByWidgetId(12))
        assertEquals(initial, dao.observeByWidgetId(12).first())
        assertEquals(listOf(initial), dao.observeAll().first())

        val updated = initial.copy(widgetType = "WEATHER", updatedAtEpochMs = 2000L)
        dao.upsert(updated)
        assertEquals(updated, dao.getByWidgetId(12))

        dao.deleteByWidgetId(12)
        assertNull(dao.getByWidgetId(12))
        assertTrueEmpty(dao.observeAll().first())
    }

    @Test
    fun `weather cache dao upserts reads replaces and deletes`() = runTest {
        val dao = db.weatherCacheDao()
        val entry = WeatherCacheEntity(
            locationKey = "12.97,77.59",
            latitude = 12.97,
            longitude = 77.59,
            cityName = "Bengaluru",
            country = "India",
            temperatureC = 24.5,
            apparentTempC = 25.0,
            humidityPct = 60,
            windSpeedKmh = 11.2,
            weatherCode = 2,
            isDay = true,
            dailyMinC = 18.0,
            dailyMaxC = 28.0,
            fetchedAtEpochMs = 5000L,
            attribution = "Weather data by Open-Meteo.com",
        )
        dao.upsert(entry)
        assertEquals(entry, dao.getByLocationKey("12.97,77.59"))

        dao.deleteAll()
        assertNull(dao.getByLocationKey("12.97,77.59"))
    }

    @Test
    fun `studio project dao supports getById observeByType and delete`() = runTest {
        val dao = db.studioProjectDao()
        val preset = StudioProjectEntity(
            id = "preset-1",
            name = "Frost Clock",
            projectType = "WIDGET_PRESET",
            configJson = "{}",
            thumbnailUri = null,
            schemaVersion = 1,
            updatedAtEpochMs = 100L,
        )
        val scene = StudioProjectEntity(
            id = "scene-1",
            name = "Prism Orbs",
            projectType = "WALLPAPER_SCENE",
            configJson = "{}",
            thumbnailUri = null,
            schemaVersion = 1,
            updatedAtEpochMs = 200L,
        )
        dao.upsert(preset)
        dao.upsert(scene)

        assertEquals(preset, dao.getById("preset-1"))
        assertEquals(listOf(preset), dao.observeByType("WIDGET_PRESET").first())
        assertEquals(listOf(scene), dao.observeByType("WALLPAPER_SCENE").first())

        dao.deleteById("preset-1")
        assertNull(dao.getById("preset-1"))
    }

    @Test
    fun `migration1To2 preserves v1 rows`() = runTest {
        val dbFile = context.getDatabasePath("mig.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()
        try {
            SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { sqlite ->
                sqlite.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wallpapers` (
                        `id` TEXT NOT NULL, `title` TEXT NOT NULL, `category` TEXT NOT NULL,
                        `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, `format` TEXT NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL, `isAmoled` INTEGER NOT NULL,
                        `sourceType` TEXT NOT NULL, `localUri` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL,
                        `schemaVersion` INTEGER NOT NULL, `createdAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                sqlite.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `studio_projects` (
                        `id` TEXT NOT NULL, `name` TEXT NOT NULL, `projectType` TEXT NOT NULL,
                        `configJson` TEXT NOT NULL, `thumbnailUri` TEXT, `schemaVersion` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                sqlite.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `theme_presets` (
                        `id` TEXT NOT NULL, `name` TEXT NOT NULL, `configJson` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL, `schemaVersion` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                sqlite.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `widget_instances` (
                        `appWidgetId` INTEGER NOT NULL, `widgetType` TEXT NOT NULL,
                        `configJson` TEXT NOT NULL, `schemaVersion` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`appWidgetId`)
                    )
                    """.trimIndent(),
                )
                sqlite.execSQL(
                    """
                    INSERT INTO `widget_instances` (`appWidgetId`, `widgetType`, `configJson`, `schemaVersion`, `updatedAtEpochMs`)
                    VALUES (99, 'CLOCK', '{"appWidgetId":99,"widgetType":"CLOCK"}', 1, 12345)
                    """.trimIndent(),
                )
                sqlite.version = 1
            }

            val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .addMigrations(AppDatabase.MIGRATION_1_2)
                .allowMainThreadQueries()
                .build()
            try {
                val preserved = migratedDb.widgetInstanceDao().getByWidgetId(99)
                assertNotNull(preserved)
                assertEquals("CLOCK", preserved?.widgetType)

                val cacheEntry = WeatherCacheEntity(
                    locationKey = "51.50,-0.12",
                    latitude = 51.50,
                    longitude = -0.12,
                    cityName = "London",
                    country = "UK",
                    temperatureC = 14.0,
                    apparentTempC = 12.5,
                    humidityPct = 78,
                    windSpeedKmh = 15.0,
                    weatherCode = 3,
                    isDay = false,
                    dailyMinC = 9.0,
                    dailyMaxC = 16.0,
                    fetchedAtEpochMs = 9999L,
                    attribution = "Weather data by Open-Meteo.com",
                )
                migratedDb.weatherCacheDao().upsert(cacheEntry)
                assertEquals(cacheEntry, migratedDb.weatherCacheDao().getByLocationKey("51.50,-0.12"))
            } finally {
                migratedDb.close()
            }
        } finally {
            dbFile.delete()
        }
    }

    private fun <T> assertTrueEmpty(items: List<T>) {
        assertEquals(emptyList<T>(), items)
    }
}
