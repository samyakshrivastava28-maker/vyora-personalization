package com.prismstudio.personalization.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WallpaperEntity::class,
        StudioProjectEntity::class,
        ThemePresetEntity::class,
        WidgetInstanceEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun wallpaperDao(): WallpaperDao
    abstract fun studioProjectDao(): StudioProjectDao
    abstract fun themePresetDao(): ThemePresetDao
    abstract fun widgetInstanceDao(): WidgetInstanceDao

    companion object {
        fun create(context: Context): AppDatabase = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "prism_studio.db",
        ).build()
    }
}
