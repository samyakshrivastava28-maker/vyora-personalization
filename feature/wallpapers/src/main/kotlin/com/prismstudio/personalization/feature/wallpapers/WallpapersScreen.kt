package com.prismstudio.personalization.feature.wallpapers

import android.app.WallpaperManager
import android.graphics.Bitmap
import android.net.Uri
import android.opengl.GLSurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.prismstudio.personalization.core.data.StudioProjectRepository
import com.prismstudio.personalization.core.designsystem.LiquidGlassCard
import com.prismstudio.personalization.core.designsystem.LiquidGlassLoader
import com.prismstudio.personalization.core.designsystem.StudioColors
import com.prismstudio.personalization.core.designsystem.StudioSpacing
import com.prismstudio.personalization.core.designsystem.liquidGlassLensOverlay
import com.prismstudio.personalization.core.model.ClockOverlayConfig
import com.prismstudio.personalization.core.model.ConfigJson
import com.prismstudio.personalization.core.model.GlassMaterialConfig
import com.prismstudio.personalization.core.model.GlassObjectConfig
import com.prismstudio.personalization.core.model.GlassShapeType
import com.prismstudio.personalization.core.model.LiquidGlassLook
import com.prismstudio.personalization.core.model.LiveCompositionConfig
import com.prismstudio.personalization.core.model.MotionAxis
import com.prismstudio.personalization.core.model.MotionProfile
import com.prismstudio.personalization.core.model.SceneConfig
import com.prismstudio.personalization.core.model.SceneType
import com.prismstudio.personalization.engine.wallpaper.RotationVectorMotionController
import com.prismstudio.personalization.engine.wallpaper.VyoraSceneShaderRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

private sealed interface ApplyStep {
    data object Idle : ApplyStep
    data class PresetAction(val preset: LiquidGlassWallpaperPreset) : ApplyStep
    data object ChooseDestination : ApplyStep
    data class Processing(val message: String) : ApplyStep
    data class Done(val message: String) : ApplyStep
}

private data class ColorPaletteOption(
    val name: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val bgHex: Long,
)

private val wallpaperPalettes = listOf(
    ColorPaletteOption("Cyan Prism", 0xFF67E8F9, 0xFFA855F7, 0xFF050811),
    ColorPaletteOption("Solar Gold", 0xFFFACC15, 0xFFFB923C, 0xFF0B0704),
    ColorPaletteOption("Emerald Neon", 0xFFA3E635, 0xFF10B981, 0xFF030B08),
    ColorPaletteOption("Crimson Aurora", 0xFFF43F5E, 0xFF8B5CF6, 0xFF0C040A),
)

private val clockColorSwatches = listOf(
    0xFFF8FAFC,
    0xFFFACC15,
    0xFF67E8F9,
    0xFFBEF264,
    0xFFC084FC,
)

private fun LiquidGlassWallpaperPreset.toLiveComposition(): LiveCompositionConfig {
    val primaryLong = primaryColor.toLong() and 0xFFFFFFFFL
    val secondaryLong = secondaryColor.toLong() and 0xFFFFFFFFL
    val bgLong = bgBottomColor.toLong() and 0xFFFFFFFFL
    val clockLong = clockColor.toLong() and 0xFFFFFFFFL

    val (sceneType, clockStyle, customObjects) = when (id) {
        "ai-aurora-titanium" -> Triple(
            SceneType.DEPTH_PARALLAX,
            "DIGITAL_GLASS",
            listOf(
                GlassObjectConfig(id = "obj-1", shape = GlassShapeType.SPHERE, posX = 0.76f, posY = 0.48f, widthScale = 0.75f, heightScale = 0.75f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
                GlassObjectConfig(id = "obj-2", shape = GlassShapeType.BUBBLE, posX = 0.24f, posY = 0.62f, widthScale = 0.55f, heightScale = 0.55f, tintColorHex = secondaryLong, secondaryColorHex = primaryLong),
            ),
        )
        "ai-obsidian-waves" -> Triple(
            SceneType.DEPTH_PARALLAX,
            "DIGITAL_OUTLINE",
            listOf(
                GlassObjectConfig(id = "obj-1", shape = GlassShapeType.PRISM, posX = 0.28f, posY = 0.52f, widthScale = 0.72f, heightScale = 0.72f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
                GlassObjectConfig(id = "obj-2", shape = GlassShapeType.BUBBLE, posX = 0.74f, posY = 0.64f, widthScale = 0.50f, heightScale = 0.50f, tintColorHex = secondaryLong, secondaryColorHex = primaryLong),
            ),
        )
        "ai-cyber-prism" -> Triple(
            SceneType.DEPTH_PARALLAX,
            "DIGITAL_GRADIENT",
            listOf(
                GlassObjectConfig(id = "obj-1", shape = GlassShapeType.RING_TORUS, posX = 0.50f, posY = 0.48f, widthScale = 0.85f, heightScale = 0.85f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
            ),
        )
        "ai-cyber-sentinel" -> Triple(
            SceneType.DEPTH_PARALLAX,
            "ANALOG_GLASS",
            listOf(
                GlassObjectConfig(id = "obj-1", shape = GlassShapeType.BUBBLE, posX = 0.24f, posY = 0.46f, widthScale = 0.58f, heightScale = 0.58f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
                GlassObjectConfig(id = "obj-2", shape = GlassShapeType.BUBBLE, posX = 0.78f, posY = 0.58f, widthScale = 0.46f, heightScale = 0.46f, tintColorHex = secondaryLong, secondaryColorHex = primaryLong),
            ),
        )
        "depth-skyline" -> Triple(
            SceneType.DEPTH_PARALLAX,
            "DIGITAL_OUTLINE",
            listOf(
                GlassObjectConfig(id = "obj-1", shape = GlassShapeType.PRISM, posX = 0.50f, posY = 0.62f, widthScale = 1.25f, heightScale = 1.25f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
                GlassObjectConfig(id = "obj-2", shape = GlassShapeType.CAPSULE, posX = 0.24f, posY = 0.44f, widthScale = 0.72f, heightScale = 0.55f, rotationDeg = -22f, tintColorHex = secondaryLong, secondaryColorHex = primaryLong),
                GlassObjectConfig(id = "obj-3", shape = GlassShapeType.BUBBLE, posX = 0.78f, posY = 0.38f, widthScale = 0.52f, heightScale = 0.52f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
            ),
        )
        "depth-neon-peak" -> Triple(
            SceneType.WAVE_FIELD,
            "DIGITAL_GRADIENT",
            listOf(
                GlassObjectConfig(id = "obj-1", shape = GlassShapeType.CRYSTAL, posX = 0.50f, posY = 0.58f, widthScale = 1.30f, heightScale = 1.40f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
                GlassObjectConfig(id = "obj-2", shape = GlassShapeType.LIQUID_BLOB, posX = 0.74f, posY = 0.46f, widthScale = 0.85f, heightScale = 0.85f, distortion = 0.75f, tintColorHex = secondaryLong, secondaryColorHex = primaryLong),
                GlassObjectConfig(id = "obj-3", shape = GlassShapeType.SPHERE, posX = 0.22f, posY = 0.72f, widthScale = 0.60f, heightScale = 0.60f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
            ),
        )
        "depth-solar-eclipse" -> Triple(
            SceneType.PARTICLE_NEBULA,
            "ANALOG_GLASS",
            listOf(
                GlassObjectConfig(id = "obj-1", shape = GlassShapeType.RING_TORUS, posX = 0.50f, posY = 0.60f, widthScale = 1.35f, heightScale = 1.35f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
                GlassObjectConfig(id = "obj-2", shape = GlassShapeType.SPHERE, posX = 0.50f, posY = 0.60f, widthScale = 0.65f, heightScale = 0.65f, tintColorHex = secondaryLong, secondaryColorHex = primaryLong),
                GlassObjectConfig(id = "obj-3", shape = GlassShapeType.BUBBLE, posX = 0.22f, posY = 0.34f, widthScale = 0.48f, heightScale = 0.48f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
            ),
        )
        "glass-prism-obsidian" -> Triple(
            SceneType.FLUID_RIBBONS,
            "DIGITAL_GLASS",
            listOf(
                GlassObjectConfig(id = "obj-1", shape = GlassShapeType.CUBE, posX = 0.46f, posY = 0.54f, widthScale = 1.15f, heightScale = 1.15f, rotationDeg = 18f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
                GlassObjectConfig(id = "obj-2", shape = GlassShapeType.PRISM, posX = 0.72f, posY = 0.68f, widthScale = 0.90f, heightScale = 0.90f, rotationDeg = -14f, tintColorHex = secondaryLong, secondaryColorHex = primaryLong),
                GlassObjectConfig(id = "obj-3", shape = GlassShapeType.CURVED_PANEL, posX = 0.24f, posY = 0.40f, widthScale = 0.75f, heightScale = 0.55f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
            ),
        )
        "glass-dome-nebula" -> Triple(
            SceneType.LIQUID_GLASS_ORBS,
            "DIGITAL_MINIMAL",
            listOf(
                GlassObjectConfig(id = "obj-1", shape = GlassShapeType.SPHERE, posX = 0.34f, posY = 0.52f, widthScale = 1.10f, heightScale = 1.10f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
                GlassObjectConfig(id = "obj-2", shape = GlassShapeType.LIQUID_BLOB, posX = 0.68f, posY = 0.62f, widthScale = 1.05f, heightScale = 1.05f, distortion = 0.9f, tintColorHex = secondaryLong, secondaryColorHex = primaryLong),
                GlassObjectConfig(id = "obj-3", shape = GlassShapeType.BUBBLE, posX = 0.70f, posY = 0.36f, widthScale = 0.55f, heightScale = 0.55f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
                GlassObjectConfig(id = "obj-4", shape = GlassShapeType.CAPSULE, posX = 0.26f, posY = 0.74f, widthScale = 0.80f, heightScale = 0.50f, tintColorHex = secondaryLong, secondaryColorHex = primaryLong),
            ),
        )
        else -> Triple(
            SceneType.FLUID_GRADIENT,
            "ANALOG_CLASSIC",
            listOf(
                GlassObjectConfig(id = "obj-1", shape = GlassShapeType.RING_TORUS, posX = 0.52f, posY = 0.62f, widthScale = 1.15f, heightScale = 1.15f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
                GlassObjectConfig(id = "obj-2", shape = GlassShapeType.CRYSTAL, posX = 0.26f, posY = 0.48f, widthScale = 0.78f, heightScale = 0.92f, tintColorHex = secondaryLong, secondaryColorHex = primaryLong),
                GlassObjectConfig(id = "obj-3", shape = GlassShapeType.BUBBLE, posX = 0.78f, posY = 0.44f, widthScale = 0.52f, heightScale = 0.52f, tintColorHex = primaryLong, secondaryColorHex = secondaryLong),
            ),
        )
    }

    return LiveCompositionConfig(
        scene = SceneConfig(
            id = "scene-${id}",
            name = title,
            sceneType = sceneType,
            glassMaterial = GlassMaterialConfig(look = look),
            primaryColorHex = primaryLong,
            secondaryColorHex = secondaryLong,
            backgroundColorHex = bgLong,
            clockOverlay = ClockOverlayConfig(
                enabled = true,
                clockStyle = clockStyle,
                clockColorHex = clockLong,
                positionY = 0.26f,
            ),
            backgroundAssetPath = backgroundAssetPath,
        ),
        objects = customObjects,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpapersScreen(
    modifier: Modifier = Modifier,
    studioProjectRepository: StudioProjectRepository? = null,
    enableGlPreview: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val savedLiveProjects by (studioProjectRepository?.observeByType("LIVE_SCENE")
        ?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    val savedActiveComposition = remember(savedLiveProjects) {
        savedLiveProjects.firstOrNull()?.let { entity ->
            runCatching { ConfigJson.decode<LiveCompositionConfig>(entity.configJson) }.getOrNull()
        }
    }

    val savedDraftProjects by (studioProjectRepository?.observeByType("WALLPAPER_DRAFT")
        ?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    var draftStatusMsg by remember { mutableStateOf<String?>(null) }

    var selectedPreset by remember { mutableStateOf<LiquidGlassWallpaperPreset?>(null) }
    var customComposition by remember { mutableStateOf<LiveCompositionConfig?>(null) }
    var selectedSystemUri by remember { mutableStateOf<Uri?>(null) }
    var applyGlassToSystem by remember { mutableStateOf(true) }
    var applyStep by remember { mutableStateOf<ApplyStep>(ApplyStep.Idle) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            selectedSystemUri = uri
            applyStep = ApplyStep.ChooseDestination
        }
    }

    val carouselPreviews = remember {
        LiquidGlassWallpaperEngine.presets.associateWith { preset ->
            if (preset.backgroundAssetPath.isNotEmpty()) {
                runCatching {
                    context.assets.open(preset.backgroundAssetPath).use { stream ->
                        val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
                        android.graphics.BitmapFactory.decodeStream(stream, null, opts)
                    }
                }.getOrNull() ?: LiquidGlassWallpaperEngine.renderWallpaper(
                    preset = preset,
                    width = 360,
                    height = 780,
                    includeRefractedGlassTile = true,
                )
            } else {
                LiquidGlassWallpaperEngine.renderWallpaper(
                    preset = preset,
                    width = 360,
                    height = 780,
                    includeRefractedGlassTile = true,
                )
            }
        }
    }

    val depthList = remember {
        LiquidGlassWallpaperEngine.presets.filter { it.category == WallpaperCategory.DEPTH_CLOCK }
    }
    val glassList = remember {
        LiquidGlassWallpaperEngine.presets.filter { it.category == WallpaperCategory.LIQUID_GLASS }
    }

    suspend fun persistLiveCompositionSuspend(comp: LiveCompositionConfig) {
        studioProjectRepository?.saveProject(
            id = "live-active-wallpaper",
            name = comp.scene.name,
            projectType = "LIVE_SCENE",
            configJson = ConfigJson.encode(comp),
        )
    }

    suspend fun saveDraftSuspend(comp: LiveCompositionConfig) {
        val draftId = "draft-${comp.scene.id}-${System.currentTimeMillis() / 1000}"
        studioProjectRepository?.saveProject(
            id = draftId,
            name = comp.scene.name,
            projectType = "WALLPAPER_DRAFT",
            configJson = ConfigJson.encode(comp),
        )
    }

    fun persistLiveComposition(comp: LiveCompositionConfig) {
        if (studioProjectRepository == null) return
        scope.launch { persistLiveCompositionSuspend(comp) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = StudioSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StudioSpacing.lg),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StudioSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Collection", style = MaterialTheme.typography.displaySmall)
                Button(
                    onClick = {
                        val comp = customComposition
                            ?: savedActiveComposition
                            ?: LiquidGlassWallpaperEngine.presets.first().toLiveComposition()
                        scope.launch {
                            persistLiveCompositionSuspend(comp)
                            LiquidGlassWallpaperEngine.launchLiveWallpaperPicker(context)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioColors.SolarGold,
                        contentColor = Color.Black,
                    ),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text("Live Clock", style = MaterialTheme.typography.labelMedium, color = Color.Black)
                }
            }
        }

        if (savedActiveComposition != null) {
            item {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StudioSpacing.md),
                    look = savedActiveComposition.scene.glassMaterial.look,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Active Live Wallpaper", style = MaterialTheme.typography.labelMedium, color = StudioColors.SolarGold)
                            Text(savedActiveComposition.scene.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${savedActiveComposition.scene.sceneType.name.replace('_', ' ')} • ${savedActiveComposition.scene.clockOverlay.clockStyle.replace('_', ' ')}",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextSecondary,
                            )
                        }
                        Button(
                            onClick = {
                                selectedPreset = LiquidGlassWallpaperEngine.presets.first()
                                customComposition = savedActiveComposition
                                selectedSystemUri = null
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioColors.SolarGold,
                                contentColor = Color.Black,
                            ),
                        ) { Text("Customize", color = Color.Black) }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StudioSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Depth & Clock", style = MaterialTheme.typography.headlineSmall)
                    Text("Customize →", style = MaterialTheme.typography.labelMedium, color = StudioColors.SolarGold)
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = StudioSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(StudioSpacing.sm),
                ) {
                    items(depthList, key = { it.id }) { preset ->
                        WallpaperCarouselCard(
                            preset = preset,
                            bitmap = carouselPreviews[preset],
                            onClick = {
                                applyStep = ApplyStep.PresetAction(preset)
                                selectedSystemUri = null
                            },
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StudioSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Liquid Glass", style = MaterialTheme.typography.headlineSmall)
                    Text("Customize →", style = MaterialTheme.typography.labelMedium, color = StudioColors.CyanPrism)
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = StudioSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(StudioSpacing.sm),
                ) {
                    items(glassList, key = { it.id }) { preset ->
                        WallpaperCarouselCard(
                            preset = preset,
                            bitmap = carouselPreviews[preset],
                            onClick = {
                                applyStep = ApplyStep.PresetAction(preset)
                                selectedSystemUri = null
                            },
                        )
                    }
                }
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StudioSpacing.md),
                look = LiquidGlassLook.CRYSTAL,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Text("Your Phone Photo + Liquid Glass", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Apply Prism Glass Lens", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = applyGlassToSystem, onCheckedChange = { applyGlassToSystem = it })
                    }
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    ) {
                        Text("Choose From Gallery")
                    }
                }
            }
        }

        if (savedDraftProjects.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StudioSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm),
                ) {
                    Text("Saved Wallpaper Drafts", style = MaterialTheme.typography.headlineSmall)
                    draftStatusMsg?.let {
                        Text(it, style = MaterialTheme.typography.labelMedium, color = StudioColors.SolarGold)
                    }
                    savedDraftProjects.forEach { entity ->
                        val draftComp = remember(entity.id, entity.updatedAtEpochMs) {
                            runCatching { ConfigJson.decode<LiveCompositionConfig>(entity.configJson) }.getOrNull()
                        }
                        if (draftComp != null) {
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                look = draftComp.scene.glassMaterial.look,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                                    Text(draftComp.scene.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${draftComp.scene.sceneType.name.replace('_', ' ')} • ${draftComp.scene.clockOverlay.clockStyle.replace('_', ' ')}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StudioColors.TextSecondary,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                selectedPreset = LiquidGlassWallpaperEngine.presets.first()
                                                customComposition = draftComp
                                                selectedSystemUri = null
                                            },
                                        ) { Text("Customize") }
                                        Button(
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.SolarGold, contentColor = Color.Black),
                                            onClick = {
                                                scope.launch {
                                                    persistLiveCompositionSuspend(draftComp)
                                                    LiquidGlassWallpaperEngine.launchLiveWallpaperPicker(context)
                                                }
                                            },
                                        ) { Text("Apply", color = Color.Black) }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch { studioProjectRepository?.deleteProject(entity.id) }
                                            },
                                        ) { Text("Delete") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val activePreset = selectedPreset
    val activeComp = customComposition
    if (activePreset != null && activeComp != null) {
        InteractiveWallpaperCustomizerDialog(
            preset = activePreset,
            composition = activeComp,
            enableGlPreview = enableGlPreview,
            onCompositionChange = { customComposition = it },
            onDismiss = { selectedPreset = null },
            onSaveDraftClick = {
                scope.launch {
                    saveDraftSuspend(activeComp)
                    draftStatusMsg = "Saved '${activeComp.scene.name}' as draft."
                    selectedPreset = null
                    applyStep = ApplyStep.Done("Saved '${activeComp.scene.name}' to Drafts!")
                }
            },
            onSetWallpaperClick = {
                scope.launch {
                    persistLiveCompositionSuspend(activeComp)
                    applyStep = ApplyStep.ChooseDestination
                }
            },
        )
    }

    if (applyStep !is ApplyStep.Idle) {
        ModalBottomSheet(
            onDismissRequest = { applyStep = ApplyStep.Idle },
            containerColor = StudioColors.SurfaceElevated,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(StudioSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (val step = applyStep) {
                    is ApplyStep.PresetAction -> {
                        val preset = step.preset
                        Text(preset.title, style = MaterialTheme.typography.headlineSmall)
                        Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = StudioColors.TextSecondary)

                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioColors.SolarGold,
                                contentColor = Color.Black,
                            ),
                            onClick = {
                                selectedPreset = preset
                                customComposition = preset.toLiveComposition()
                                applyStep = ApplyStep.Idle
                            },
                        ) { Text("Customize", color = Color.Black) }

                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val comp = preset.toLiveComposition()
                                customComposition = comp
                                scope.launch {
                                    persistLiveCompositionSuspend(comp)
                                    applyStep = ApplyStep.Idle
                                    LiquidGlassWallpaperEngine.launchLiveWallpaperPicker(context)
                                }
                            },
                        ) { Text("Apply Directly (Home / Lock)") }

                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val comp = preset.toLiveComposition()
                                scope.launch {
                                    saveDraftSuspend(comp)
                                    applyStep = ApplyStep.Done("Saved '${preset.title}' to Drafts!")
                                }
                            },
                        ) { Text("Save as Draft") }
                    }

                    ApplyStep.ChooseDestination -> {
                        if (selectedSystemUri == null) {
                            Text("Apply Live Motion Wallpaper", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Your customized 3D depth, glass, colors & clock are saved. Tap below and choose Home screen or Home screen and lock screen:",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextSecondary,
                            )

                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioColors.SolarGold,
                                    contentColor = Color.Black,
                                ),
                                onClick = {
                                    val comp = customComposition
                                        ?: savedActiveComposition
                                        ?: selectedPreset?.toLiveComposition()
                                        ?: LiquidGlassWallpaperEngine.presets.first().toLiveComposition()
                                    scope.launch {
                                        persistLiveCompositionSuspend(comp)
                                        applyStep = ApplyStep.Idle
                                        selectedPreset = null
                                        LiquidGlassWallpaperEngine.launchLiveWallpaperPicker(context)
                                    }
                                },
                            ) { Text("Set on Home / Lock Screen (Live)", color = Color.Black) }
                        } else {
                            Text("Your Photo Selected", style = MaterialTheme.typography.headlineSmall)

                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioColors.SolarGold,
                                    contentColor = Color.Black,
                                ),
                                onClick = {
                                    val basePreset = LiquidGlassWallpaperEngine.presets.first()
                                    val photoComp = basePreset.toLiveComposition().copy(
                                        scene = basePreset.toLiveComposition().scene.copy(
                                            id = "user-photo-${System.currentTimeMillis() / 1000}",
                                            name = "My Custom Photo",
                                            backgroundAssetPath = selectedSystemUri.toString(),
                                        ),
                                    )
                                    selectedPreset = basePreset
                                    customComposition = photoComp
                                    selectedSystemUri = null
                                    applyStep = ApplyStep.Idle
                                },
                            ) { Text("Customize with Live Clock & 3D Glass", color = Color.Black) }

                            fun runStaticApply(label: String, flags: Int) {
                                scope.launch {
                                    applyStep = ApplyStep.Processing("Step 1/2: Rendering Liquid Glass...")
                                    delay(250)
                                    applyStep = ApplyStep.Processing("Step 2/2: Adding to $label...")
                                    val res = LiquidGlassWallpaperEngine.applySystemImageWallpaper(
                                        context, selectedSystemUri!!, applyGlassToSystem, flags,
                                    )
                                    applyStep = res.fold(
                                        onSuccess = { ApplyStep.Done("Added photo wallpaper to $label!") },
                                        onFailure = { ApplyStep.Done("Error: ${it.message}") },
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    modifier = Modifier.weight(1f),
                                    onClick = { runStaticApply("Home Screen", WallpaperManager.FLAG_SYSTEM) },
                                ) { Text("Home") }
                                OutlinedButton(
                                    modifier = Modifier.weight(1f),
                                    onClick = { runStaticApply("Lock Screen", WallpaperManager.FLAG_LOCK) },
                                ) { Text("Lock") }
                                OutlinedButton(
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        runStaticApply(
                                            "Home & Lock",
                                            WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK,
                                        )
                                    },
                                ) { Text("Both") }
                            }
                        }
                    }

                    is ApplyStep.Processing -> {
                        LiquidGlassLoader(label = step.message, size = 76.dp)
                    }

                    is ApplyStep.Done -> {
                        Text(step.message, style = MaterialTheme.typography.titleMedium, color = StudioColors.SolarGold)
                        Button(
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioColors.SolarGold,
                                contentColor = Color.Black,
                            ),
                            onClick = {
                                applyStep = ApplyStep.Idle
                                selectedPreset = null
                            },
                        ) { Text("Done", color = Color.Black) }
                    }

                    ApplyStep.Idle -> Unit
                }
            }
        }
    }
}

@Composable
private fun WallpaperCarouselCard(
    preset: LiquidGlassWallpaperPreset,
    bitmap: Bitmap?,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(172.dp)
            .height(306.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = preset.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.50f))
                .padding(10.dp),
        ) {
            Text(preset.title, style = MaterialTheme.typography.titleMedium)
            Text(preset.look.name, style = MaterialTheme.typography.labelMedium, color = StudioColors.SolarGold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveWallpaperCustomizerDialog(
    preset: LiquidGlassWallpaperPreset,
    composition: LiveCompositionConfig,
    enableGlPreview: Boolean,
    onCompositionChange: (LiveCompositionConfig) -> Unit,
    onDismiss: () -> Unit,
    onSaveDraftClick: () -> Unit,
    onSetWallpaperClick: () -> Unit,
) {
    var showControls by remember { mutableStateOf(true) }
    var activeTab by remember { mutableIntStateOf(0) }
    var touchX by remember { mutableFloatStateOf(0.5f) }
    var touchY by remember { mutableFloatStateOf(0.5f) }
    val latestComposition by androidx.compose.runtime.rememberUpdatedState(composition)
    val latestTouchX by androidx.compose.runtime.rememberUpdatedState(touchX)
    val latestTouchY by androidx.compose.runtime.rememberUpdatedState(touchY)
    val context = LocalContext.current
    val motionController = remember(enableGlPreview) {
        if (enableGlPreview) RotationVectorMotionController(context) else null
    }

    DisposableEffect(motionController, composition.scene.gyroEnabled) {
        if (motionController != null && composition.scene.gyroEnabled) {
            motionController.start()
        } else {
            motionController?.stop()
        }
        onDispose { motionController?.stop() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            if (enableGlPreview) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                if (latestComposition.scene.touchEnabled) {
                                    change.consume()
                                    touchX = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    touchY = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                                }
                            }
                        },
                    factory = { ctx ->
                        GLSurfaceView(ctx).apply {
                            setEGLContextClientVersion(2)
                            val shaderRenderer = VyoraSceneShaderRenderer(ctx)
                            val startNs = System.nanoTime()
                            var surfW = 1
                            var surfH = 1
                            setRenderer(
                                object : GLSurfaceView.Renderer {
                                    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                                        shaderRenderer.initGl()
                                    }

                                    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                                        surfW = width.coerceAtLeast(1)
                                        surfH = height.coerceAtLeast(1)
                                    }

                                    override fun onDrawFrame(gl: GL10?) {
                                        val timeSec = (System.nanoTime() - startNs) / 1_000_000_000f
                                        val comp = latestComposition
                                        val axes = if (comp.scene.gyroEnabled && motionController != null) {
                                            Triple(motionController.smoothX, motionController.smoothY, motionController.smoothZ)
                                        } else {
                                            Triple(0f, 0f, 0f)
                                        }
                                        shaderRenderer.renderFrame(
                                            width = surfW,
                                            height = surfH,
                                            timeSec = timeSec,
                                            composition = comp,
                                            axisX = axes.first,
                                            axisY = axes.second,
                                            axisZ = axes.third,
                                            touchX = latestTouchX,
                                            touchY = latestTouchY,
                                        )
                                    }
                                },
                            )
                            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                        }
                    },
                )
            } else {
                val backdrop = remember(preset.id) {
                    LiquidGlassWallpaperEngine.renderWallpaper(
                        preset = preset,
                        width = 540,
                        height = 1170,
                        includeRefractedGlassTile = false,
                    )
                }
                var lensX by remember { mutableFloatStateOf(0.5f) }
                var lensY by remember { mutableFloatStateOf(0.5f) }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                lensX = (change.position.x / size.width.toFloat()).coerceIn(0.2f, 0.8f)
                                lensY = (change.position.y / size.height.toFloat()).coerceIn(0.2f, 0.8f)
                            }
                        }
                        .liquidGlassLensOverlay(
                            look = composition.scene.glassMaterial.look,
                            lensCenterNormalized = Offset(lensX, lensY),
                            lensScale = 0.50f,
                            timeSec = 0f,
                        ),
                ) {
                    Image(
                        bitmap = backdrop.asImageBitmap(),
                        contentDescription = preset.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Top bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = StudioSpacing.md, vertical = StudioSpacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(preset.title, style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = { showControls = !showControls }) {
                    Text(if (showControls) "Hide Controls" else "Customize")
                }
            }

            // Bottom customizer + actions
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(StudioSpacing.md),
                verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm),
            ) {
                if (showControls) {
                    TabRow(
                        selectedTabIndex = activeTab,
                        containerColor = Color.Transparent,
                    ) {
                        Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Clock") })
                        Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Glass & Color") })
                        Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Motion") })
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs),
                    ) {
                        val scene = composition.scene
                        val clock = scene.clockOverlay
                        when (activeTab) {
                            0 -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Live Clock Overlay", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = clock.enabled,
                                        onCheckedChange = {
                                            onCompositionChange(
                                                composition.copy(scene = scene.copy(clockOverlay = clock.copy(enabled = it))),
                                            )
                                        },
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("24-Hour Format", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = clock.is24Hour,
                                        onCheckedChange = {
                                            onCompositionChange(
                                                composition.copy(scene = scene.copy(clockOverlay = clock.copy(is24Hour = it))),
                                            )
                                        },
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Show Seconds", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = clock.showSeconds,
                                        onCheckedChange = {
                                            onCompositionChange(
                                                composition.copy(scene = scene.copy(clockOverlay = clock.copy(showSeconds = it))),
                                            )
                                        },
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Show Date", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = clock.showDate,
                                        onCheckedChange = {
                                            onCompositionChange(
                                                composition.copy(scene = scene.copy(clockOverlay = clock.copy(showDate = it))),
                                            )
                                        },
                                    )
                                }
                                Text("Clock Design", style = MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        "DIGITAL_BOLD" to "Bold",
                                        "DIGITAL_GLASS" to "Liquid Glass",
                                        "DIGITAL_OUTLINE" to "Outline",
                                        "DIGITAL_GRADIENT" to "Gradient",
                                        "DIGITAL_MINIMAL" to "Minimal",
                                        "ANALOG_CLASSIC" to "Analog",
                                        "ANALOG_GLASS" to "Analog Glass",
                                    ).forEach { (styleId, label) ->
                                        FilterChip(
                                            selected = clock.clockStyle == styleId,
                                            onClick = {
                                                onCompositionChange(
                                                    composition.copy(scene = scene.copy(clockOverlay = clock.copy(clockStyle = styleId))),
                                                )
                                            },
                                            label = { Text(label) },
                                        )
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("SANS", "SERIF", "MONO").forEach { fam ->
                                        FilterChip(
                                            selected = clock.fontFamily == fam,
                                            onClick = {
                                                onCompositionChange(
                                                    composition.copy(scene = scene.copy(clockOverlay = clock.copy(fontFamily = fam))),
                                                )
                                            },
                                            label = { Text(fam) },
                                        )
                                    }
                                }
                                Text("Clock Size: ${"%.2f".format(clock.clockScale)}x", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = clock.clockScale,
                                    onValueChange = {
                                        onCompositionChange(
                                            composition.copy(scene = scene.copy(clockOverlay = clock.copy(clockScale = it))),
                                        )
                                    },
                                    valueRange = 0.70f..1.45f,
                                )
                                Text("Clock Position Y: ${(clock.positionY * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = clock.positionY,
                                    onValueChange = {
                                        onCompositionChange(
                                            composition.copy(scene = scene.copy(clockOverlay = clock.copy(positionY = it))),
                                        )
                                    },
                                    valueRange = 0.16f..0.72f,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    clockColorSwatches.forEach { hex ->
                                        val selected = clock.clockColorHex == hex
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color(hex))
                                                .border(
                                                    width = if (selected) 2.5.dp else 1.dp,
                                                    color = if (selected) StudioColors.SolarGold else Color.White.copy(alpha = 0.3f),
                                                    shape = CircleShape,
                                                )
                                                .clickable {
                                                    onCompositionChange(
                                                        composition.copy(scene = scene.copy(clockOverlay = clock.copy(clockColorHex = hex))),
                                                    )
                                                },
                                        )
                                    }
                                }
                            }

                            1 -> {
                                Text("3D Scene Style", style = MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        SceneType.DEPTH_PARALLAX to "3D Depth",
                                        SceneType.LIQUID_GLASS_ORBS to "Liquid Orbs",
                                        SceneType.FLUID_RIBBONS to "Fluid Ribbons",
                                        SceneType.WAVE_FIELD to "Wave Field",
                                        SceneType.PARTICLE_NEBULA to "Nebula",
                                    ).forEach { (sType, label) ->
                                        FilterChip(
                                            selected = scene.sceneType == sType,
                                            onClick = {
                                                onCompositionChange(
                                                    composition.copy(scene = scene.copy(sceneType = sType)),
                                                )
                                            },
                                            label = { Text(label) },
                                        )
                                    }
                                }
                                Text("3D Glass Shape", style = MaterialTheme.typography.labelMedium)
                                val primaryShape = composition.objects.firstOrNull()?.shape ?: GlassShapeType.SPHERE
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        GlassShapeType.SPHERE,
                                        GlassShapeType.RING_TORUS,
                                        GlassShapeType.PRISM,
                                        GlassShapeType.CRYSTAL,
                                        GlassShapeType.LIQUID_BLOB,
                                        GlassShapeType.CUBE,
                                        GlassShapeType.CAPSULE,
                                    ).forEach { shape ->
                                        FilterChip(
                                            selected = primaryShape == shape,
                                            onClick = {
                                                val updated = composition.objects.mapIndexed { idx, obj ->
                                                    if (idx == 0) obj.copy(shape = shape) else obj
                                                }
                                                onCompositionChange(composition.copy(objects = updated))
                                            },
                                            label = { Text(shape.name.replace('_', ' ')) },
                                        )
                                    }
                                }
                                Text("Glass Material", style = MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LiquidGlassLook.entries.forEach { look ->
                                        FilterChip(
                                            selected = scene.glassMaterial.look == look,
                                            onClick = {
                                                onCompositionChange(
                                                    composition.copy(
                                                        scene = scene.copy(glassMaterial = scene.glassMaterial.copy(look = look)),
                                                    ),
                                                )
                                            },
                                            label = { Text(look.name) },
                                        )
                                    }
                                }
                                Text("Light Scattering: ${(scene.glassIntensity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = scene.glassIntensity,
                                    onValueChange = {
                                        onCompositionChange(
                                            composition.copy(scene = scene.copy(glassIntensity = it)),
                                        )
                                    },
                                    valueRange = 0.3f..1.5f,
                                )
                                Text("Color Palette Presets", style = MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    wallpaperPalettes.forEach { pal ->
                                        FilterChip(
                                            selected = scene.primaryColorHex == pal.primaryHex,
                                            onClick = {
                                                onCompositionChange(
                                                    composition.copy(
                                                        scene = scene.copy(
                                                            primaryColorHex = pal.primaryHex,
                                                            secondaryColorHex = pal.secondaryHex,
                                                            backgroundColorHex = pal.bgHex,
                                                        ),
                                                        objects = composition.objects.map { obj ->
                                                            obj.copy(
                                                                tintColorHex = pal.primaryHex,
                                                                secondaryColorHex = pal.secondaryHex,
                                                            )
                                                        },
                                                    ),
                                                )
                                            },
                                            label = { Text(pal.name) },
                                        )
                                    }
                                }

                                // Infinite HSV + Transparency Color Picker
                                var colorTarget by remember { mutableIntStateOf(0) } // 0=Primary, 1=Secondary, 2=Glass Tint, 3=Clock
                                val currentTargetHex = when (colorTarget) {
                                    0 -> scene.primaryColorHex
                                    1 -> scene.secondaryColorHex
                                    2 -> composition.objects.firstOrNull()?.tintColorHex ?: scene.primaryColorHex
                                    else -> clock.clockColorHex
                                }
                                val hsv = remember(currentTargetHex) {
                                    FloatArray(3).also {
                                        android.graphics.Color.colorToHSV(currentTargetHex.toInt(), it)
                                    }
                                }
                                val alphaNorm = remember(currentTargetHex) {
                                    android.graphics.Color.alpha(currentTargetHex.toInt()) / 255f
                                }

                                fun applyInfiniteColor(h: Float, s: Float, v: Float, a: Float) {
                                    val rgb = android.graphics.Color.HSVToColor((a * 255).toInt().coerceIn(15, 255), floatArrayOf(h, s, v))
                                    val hex = rgb.toLong() and 0xFFFFFFFFL
                                    when (colorTarget) {
                                        0 -> onCompositionChange(composition.copy(scene = scene.copy(primaryColorHex = hex)))
                                        1 -> onCompositionChange(composition.copy(scene = scene.copy(secondaryColorHex = hex)))
                                        2 -> onCompositionChange(
                                            composition.copy(
                                                objects = composition.objects.map { it.copy(tintColorHex = hex) },
                                            ),
                                        )
                                        else -> onCompositionChange(
                                            composition.copy(scene = scene.copy(clockOverlay = clock.copy(clockColorHex = hex))),
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Infinite Color + Transparency", style = MaterialTheme.typography.labelMedium)
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color(currentTargetHex))
                                            .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                                    )
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Primary", "Secondary", "Glass Tint", "Clock").forEachIndexed { idx, label ->
                                        FilterChip(
                                            selected = colorTarget == idx,
                                            onClick = { colorTarget = idx },
                                            label = { Text(label) },
                                        )
                                    }
                                }
                                Text("Hue: ${hsv[0].toInt()}°", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = hsv[0],
                                    onValueChange = { applyInfiniteColor(it, hsv[1], hsv[2], alphaNorm) },
                                    valueRange = 0f..360f,
                                )
                                Text("Saturation: ${(hsv[1] * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = hsv[1],
                                    onValueChange = { applyInfiniteColor(hsv[0], it, hsv[2], alphaNorm) },
                                    valueRange = 0f..1f,
                                )
                                Text("Brightness: ${(hsv[2] * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = hsv[2],
                                    onValueChange = { applyInfiniteColor(hsv[0], hsv[1], it, alphaNorm) },
                                    valueRange = 0.1f..1f,
                                )
                                Text("Color Transparency: ${(alphaNorm * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = alphaNorm,
                                    onValueChange = { applyInfiniteColor(hsv[0], hsv[1], hsv[2], it) },
                                    valueRange = 0.1f..1f,
                                )
                                val objAlpha = composition.objects.firstOrNull()?.transparency ?: 0.85f
                                Text("Glass Transparency: ${(objAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = objAlpha,
                                    onValueChange = { t ->
                                        onCompositionChange(
                                            composition.copy(objects = composition.objects.map { it.copy(transparency = t) }),
                                        )
                                    },
                                    valueRange = 0.15f..1f,
                                )
                            }

                            else -> {
                                val currentProfile = composition.objects.firstOrNull()?.motionProfile ?: MotionProfile.SMOOTH
                                Text("Motion Profile Addon", style = MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        MotionProfile.SUBTLE,
                                        MotionProfile.SMOOTH,
                                        MotionProfile.RESPONSIVE,
                                        MotionProfile.DYNAMIC,
                                    ).forEach { profile ->
                                        FilterChip(
                                            selected = currentProfile == profile,
                                            onClick = {
                                                val updated = composition.objects.map { obj ->
                                                    obj.copy(
                                                        motionProfile = profile,
                                                        motionBindings = obj.motionBindings.map { b ->
                                                            b.copy(
                                                                smoothing = profile.smoothing,
                                                                sensitivity = profile.defaultSensitivity,
                                                                deadZone = profile.deadZone,
                                                            )
                                                        },
                                                    )
                                                }
                                                onCompositionChange(composition.copy(objects = updated))
                                            },
                                            label = { Text(profile.name) },
                                        )
                                    }
                                }
                                val currentDepthRange = composition.objects.firstOrNull()
                                    ?.motionBindings?.firstOrNull { it.axis == MotionAxis.X }?.rangeMax ?: 0.25f
                                Text("3D Depth Parallax: ${(currentDepthRange * 200).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = currentDepthRange,
                                    onValueChange = { r ->
                                        val updated = composition.objects.map { obj ->
                                            obj.copy(
                                                motionBindings = obj.motionBindings.map { b ->
                                                    if (b.axis == MotionAxis.X || b.axis == MotionAxis.Y) {
                                                        b.copy(rangeMin = -r, rangeMax = r)
                                                    } else {
                                                        b
                                                    }
                                                },
                                            )
                                        }
                                        onCompositionChange(composition.copy(objects = updated))
                                    },
                                    valueRange = 0.08f..0.48f,
                                )
                                Text("Animation Speed: ${"%.1f".format(scene.animationSpeed)}x", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = scene.animationSpeed,
                                    onValueChange = {
                                        onCompositionChange(
                                            composition.copy(scene = scene.copy(animationSpeed = it)),
                                        )
                                    },
                                    valueRange = 0.0f..2.0f,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Gyroscope 3D Tilt", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = scene.gyroEnabled,
                                        onCheckedChange = {
                                            onCompositionChange(composition.copy(scene = scene.copy(gyroEnabled = it)))
                                        },
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Touch Interaction", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = scene.touchEnabled,
                                        onCheckedChange = {
                                            onCompositionChange(composition.copy(scene = scene.copy(touchEnabled = it)))
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = onDismiss) { Text("Back") }
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = onSaveDraftClick,
                    ) { Text("Save Draft") }
                    Button(
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioColors.SolarGold,
                            contentColor = Color.Black,
                        ),
                        onClick = onSetWallpaperClick,
                    ) { Text("Apply", color = Color.Black) }
                }
            }
        }
    }
}
