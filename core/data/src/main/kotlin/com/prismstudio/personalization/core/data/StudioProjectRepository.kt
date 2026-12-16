package com.prismstudio.personalization.core.data

import com.prismstudio.personalization.core.database.StudioProjectDao
import com.prismstudio.personalization.core.database.StudioProjectEntity
import com.prismstudio.personalization.core.model.CURRENT_SCHEMA_VERSION
import com.prismstudio.personalization.core.model.ConfigJson
import com.prismstudio.personalization.core.model.DepthCompositionConfig
import com.prismstudio.personalization.core.model.SceneConfig
import com.prismstudio.personalization.core.model.WidgetConfig
import kotlinx.coroutines.flow.Flow

object StudioProjectTypes {
    const val WIDGET_PRESET = "WIDGET_PRESET"
    const val WALLPAPER_SCENE = "WALLPAPER_SCENE"
    const val DEPTH_COMPOSITION = "DEPTH_COMPOSITION"
}

class StudioProjectRepository(
    private val dao: StudioProjectDao,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    fun observeAll(): Flow<List<StudioProjectEntity>> = dao.observeAll()

    fun observeByType(projectType: String): Flow<List<StudioProjectEntity>> =
        dao.observeByType(projectType)

    suspend fun getById(id: String): StudioProjectEntity? = dao.getById(id)

    suspend fun saveProject(
        id: String,
        name: String,
        projectType: String,
        configJson: String,
        thumbnailUri: String? = null,
    ) {
        dao.upsert(
            StudioProjectEntity(
                id = id,
                name = name,
                projectType = projectType,
                configJson = configJson,
                thumbnailUri = thumbnailUri,
                schemaVersion = CURRENT_SCHEMA_VERSION,
                updatedAtEpochMs = nowMs(),
            ),
        )
    }

    suspend fun deleteProject(id: String) {
        dao.deleteById(id)
    }

    suspend fun duplicateProject(
        sourceId: String,
        newId: String,
        newName: String,
    ): StudioProjectEntity? {
        val existing = dao.getById(sourceId) ?: return null
        val duplicated = existing.copy(
            id = newId,
            name = newName,
            updatedAtEpochMs = nowMs(),
        )
        dao.upsert(duplicated)
        return duplicated
    }

    suspend fun saveWidgetPreset(
        id: String,
        name: String,
        config: WidgetConfig,
        thumbnailUri: String? = null,
    ) {
        saveProject(
            id = id,
            name = name,
            projectType = StudioProjectTypes.WIDGET_PRESET,
            configJson = ConfigJson.encode(config),
            thumbnailUri = thumbnailUri,
        )
    }

    suspend fun loadWidgetPreset(id: String): WidgetConfig? {
        val entity = dao.getById(id) ?: return null
        return runCatching { ConfigJson.decode<WidgetConfig>(entity.configJson) }.getOrNull()
    }

    suspend fun saveSceneProject(
        config: SceneConfig,
        thumbnailUri: String? = null,
    ) {
        saveProject(
            id = config.id,
            name = config.name,
            projectType = StudioProjectTypes.WALLPAPER_SCENE,
            configJson = ConfigJson.encode(config),
            thumbnailUri = thumbnailUri,
        )
    }

    suspend fun loadSceneProject(id: String): SceneConfig? {
        val entity = dao.getById(id) ?: return null
        return runCatching { ConfigJson.decode<SceneConfig>(entity.configJson) }.getOrNull()
    }

    suspend fun saveDepthProject(
        name: String,
        config: DepthCompositionConfig,
        thumbnailUri: String? = null,
    ) {
        saveProject(
            id = config.id,
            name = name,
            projectType = StudioProjectTypes.DEPTH_COMPOSITION,
            configJson = ConfigJson.encode(config),
            thumbnailUri = thumbnailUri,
        )
    }

    suspend fun loadDepthProject(id: String): DepthCompositionConfig? {
        val entity = dao.getById(id) ?: return null
        return runCatching { ConfigJson.decode<DepthCompositionConfig>(entity.configJson) }.getOrNull()
    }
}
