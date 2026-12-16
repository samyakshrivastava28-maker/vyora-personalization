package com.prismstudio.personalization.core.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.prismstudio.personalization.core.database.AppDatabase
import com.prismstudio.personalization.core.database.WidgetInstanceEntity
import com.prismstudio.personalization.core.model.ClockFormat
import com.prismstudio.personalization.core.model.DepthCompositionConfig
import com.prismstudio.personalization.core.model.SceneConfig
import com.prismstudio.personalization.core.model.SceneType
import com.prismstudio.personalization.core.model.WidgetConfig
import com.prismstudio.personalization.core.model.WidgetSurfaceStyle
import com.prismstudio.personalization.core.model.WidgetType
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

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class RepositoriesTest {

    private lateinit var db: AppDatabase
    private lateinit var widgetRepo: WidgetInstanceRepository
    private lateinit var projectRepo: StudioProjectRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        widgetRepo = WidgetInstanceRepository(db.widgetInstanceDao(), nowMs = { 42_000L })
        projectRepo = StudioProjectRepository(db.studioProjectDao(), nowMs = { 42_000L })
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `widget instance repository returns defaults handles save load corrupt fallback remap and delete`() = runTest {
        val defaultWeather = widgetRepo.loadConfig(10, WidgetType.WEATHER)
        assertEquals(10, defaultWeather.appWidgetId)
        assertEquals(WidgetType.WEATHER, defaultWeather.resolvedWidgetType())

        val custom = defaultWeather.copy(
            cityQuery = "Tokyo",
            surfaceStyle = WidgetSurfaceStyle.AMOLED,
            clockFormat = ClockFormat.HOUR_12,
        )
        widgetRepo.saveConfig(custom)
        assertEquals(custom, widgetRepo.loadConfig(10, WidgetType.WEATHER))

        widgetRepo.remapWidgetId(oldId = 10, newId = 42)
        assertNull(db.widgetInstanceDao().getByWidgetId(10))
        val remapped = widgetRepo.loadConfig(42, WidgetType.WEATHER)
        assertEquals(42, remapped.appWidgetId)
        assertEquals("Tokyo", remapped.cityQuery)

        // Corrupt JSON must not crash; falls back gracefully
        db.widgetInstanceDao().upsert(
            WidgetInstanceEntity(
                appWidgetId = 55,
                widgetType = "BATTERY",
                configJson = "{not-valid-json",
                schemaVersion = 1,
                updatedAtEpochMs = 100L,
            ),
        )
        val fallback = widgetRepo.loadConfig(55, WidgetType.CLOCK_DIGITAL)
        assertEquals(55, fallback.appWidgetId)
        assertEquals(WidgetType.BATTERY, fallback.resolvedWidgetType())

        widgetRepo.deleteConfig(42)
        assertNull(db.widgetInstanceDao().getByWidgetId(42))
    }

    @Test
    fun `studio project repository saves loads observes duplicates and deletes projects`() = runTest {
        val widgetPreset = WidgetConfig(appWidgetId = 0, widgetType = WidgetType.CALENDAR.name, customLabel = "Editorial")
        projectRepo.saveWidgetPreset(id = "wp-1", name = "Editorial Calendar", config = widgetPreset)

        val scene = SceneConfig(id = "sc-1", name = "Wave Field", sceneType = SceneType.WAVE_FIELD)
        projectRepo.saveSceneProject(scene)

        val depth = DepthCompositionConfig(id = "dp-1", sourceImageUri = "file:///photo.jpg")
        projectRepo.saveDepthProject(name = "Portrait Depth", config = depth)

        assertEquals(widgetPreset, projectRepo.loadWidgetPreset("wp-1"))
        assertEquals(scene, projectRepo.loadSceneProject("sc-1"))
        assertEquals(depth, projectRepo.loadDepthProject("dp-1"))
        assertEquals(1, projectRepo.observeByType(StudioProjectTypes.WIDGET_PRESET).first().size)

        val duplicated = projectRepo.duplicateProject("wp-1", "wp-2", "Editorial Copy")
        assertNotNull(duplicated)
        assertEquals("Editorial Copy", projectRepo.getById("wp-2")?.name)

        projectRepo.deleteProject("wp-1")
        assertNull(projectRepo.getById("wp-1"))
    }
}
