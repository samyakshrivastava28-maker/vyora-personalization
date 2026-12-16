package com.prismstudio.personalization.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WallpaperDao {
    @Query("SELECT * FROM wallpapers ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<WallpaperEntity>>

    @Query("SELECT * FROM wallpapers WHERE isFavorite = 1 ORDER BY createdAtEpochMs DESC")
    fun observeFavorites(): Flow<List<WallpaperEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<WallpaperEntity>)

    @Query("UPDATE wallpapers SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)
}

@Dao
interface StudioProjectDao {
    @Query("SELECT * FROM studio_projects ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<StudioProjectEntity>>

    @Query("SELECT * FROM studio_projects WHERE projectType = :projectType ORDER BY updatedAtEpochMs DESC")
    fun observeByType(projectType: String): Flow<List<StudioProjectEntity>>

    @Query("SELECT * FROM studio_projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): StudioProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: StudioProjectEntity)

    @Query("DELETE FROM studio_projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ThemePresetDao {
    @Query("SELECT * FROM theme_presets ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<ThemePresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(preset: ThemePresetEntity)
}

@Dao
interface WidgetInstanceDao {
    @Query("SELECT * FROM widget_instances WHERE appWidgetId = :appWidgetId LIMIT 1")
    suspend fun getByWidgetId(appWidgetId: Int): WidgetInstanceEntity?

    @Query("SELECT * FROM widget_instances WHERE appWidgetId = :appWidgetId LIMIT 1")
    fun observeByWidgetId(appWidgetId: Int): Flow<WidgetInstanceEntity?>

    @Query("SELECT * FROM widget_instances ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<WidgetInstanceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WidgetInstanceEntity)

    @Query("DELETE FROM widget_instances WHERE appWidgetId = :appWidgetId")
    suspend fun deleteByWidgetId(appWidgetId: Int)
}

@Dao
interface WeatherCacheDao {
    @Query("SELECT * FROM weather_cache WHERE locationKey = :key LIMIT 1")
    suspend fun getByLocationKey(key: String): WeatherCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WeatherCacheEntity)

    @Query("DELETE FROM weather_cache")
    suspend fun deleteAll()
}
