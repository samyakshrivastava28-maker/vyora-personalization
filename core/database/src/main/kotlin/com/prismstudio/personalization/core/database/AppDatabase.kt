package com.prismstudio.personalization.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WallpaperEntity::class,
        StudioProjectEntity::class,
        ThemePresetEntity::class,
        WidgetInstanceEntity::class,
        WeatherCacheEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun wallpaperDao(): WallpaperDao
    abstract fun studioProjectDao(): StudioProjectDao
    abstract fun themePresetDao(): ThemePresetDao
    abstract fun widgetInstanceDao(): WidgetInstanceDao
    abstract fun weatherCacheDao(): WeatherCacheDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `weather_cache` (
                        `locationKey` TEXT NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `cityName` TEXT NOT NULL,
                        `country` TEXT NOT NULL,
                        `temperatureC` REAL NOT NULL,
                        `apparentTempC` REAL NOT NULL,
                        `humidityPct` INTEGER NOT NULL,
                        `windSpeedKmh` REAL NOT NULL,
                        `weatherCode` INTEGER NOT NULL,
                        `isDay` INTEGER NOT NULL,
                        `dailyMinC` REAL NOT NULL,
                        `dailyMaxC` REAL NOT NULL,
                        `fetchedAtEpochMs` INTEGER NOT NULL,
                        `attribution` TEXT NOT NULL,
                        PRIMARY KEY(`locationKey`)
                    )
                    """.trimIndent(),
                )
            }
        }

        fun create(context: Context): AppDatabase = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "prism_studio.db",
        )
            .addMigrations(MIGRATION_1_2)
            .build()
    }
}
