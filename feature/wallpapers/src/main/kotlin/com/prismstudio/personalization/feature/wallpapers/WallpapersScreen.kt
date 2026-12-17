package com.prismstudio.personalization.feature.wallpapers

import android.app.WallpaperManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.prismstudio.personalization.core.data.StudioProjectRepository
import com.prismstudio.personalization.core.designsystem.LiquidGlassCard
import com.prismstudio.personalization.core.designsystem.LiquidGlassLoader
import com.prismstudio.personalization.core.designsystem.StudioColors
import com.prismstudio.personalization.core.designsystem.StudioSpacing
import com.prismstudio.personalization.core.designsystem.VyoraColorPicker
import com.prismstudio.personalization.core.designsystem.liquidGlassLensOverlay
import com.prismstudio.personalization.core.model.ClockDesignCatalog
import com.prismstudio.personalization.core.model.ClockDesignCategory
import com.prismstudio.personalization.core.model.ClockOverlayConfig
import com.prismstudio.personalization.core.model.ConfigJson
import com.prismstudio.personalization.core.model.GlassMaterialConfig
import com.prismstudio.personalization.core.model.GlassObjectConfig
import com.prismstudio.personalization.core.model.GlassShapeType
import com.prismstudio.personalization.core.model.LiquidGlassLook
import com.prismstudio.personalization.core.model.LiveCompositionConfig
import com.prismstudio.personalization.core.model.MotionProfile
import com.prismstudio.personalization.core.model.SceneConfig
import com.prismstudio.personalization.core.model.SceneType
import com.prismstudio.personalization.engine.wallpaper.ClockFaceCanvasRenderer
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

private enum class EditorSection(val label: String) {
    CLOCK("Clock & Time"),
    COLORS("Color"),
    GLASS("Glass Objects"),
    MOTION("Motion"),
    BACKGROUND("Background"),
}

private data class GlassAppearancePreset(
    val id: String,
    val label: String,
    val transparency: Float,
    val refraction: Float,
    val frostBlur: Float,
    val reflection: Float,
    val specular: Float,
    val chromatic: Float,
    val glow: Float,
)

private val glassAppearances = listOf(
    GlassAppearancePreset("CLEAR", "Clear", 0.78f, 0.70f, 0.05f, 0.70f, 0.85f, 0.25f, 0.30f),
    GlassAppearancePreset("CRYSTAL", "Crystal", 0.88f, 0.92f, 0.10f, 0.88f, 0.95f, 0.65f, 0.55f),
    GlassAppearancePreset("FROSTED", "Frosted", 0.72f, 0.30f, 0.65f, 0.45f, 0.55f, 0.15f, 0.25f),
    GlassAppearancePreset("TINTED", "Tinted", 0.90f, 0.60f, 0.22f, 0.65f, 0.70f, 0.40f, 0.65f),
    GlassAppearancePreset("PRISM", "Prism", 0.86f, 1.00f, 0.08f, 0.92f, 0.96f, 1.00f, 0.70f),
    GlassAppearancePreset("CHROME", "Chrome", 0.95f, 0.55f, 0.04f, 1.00f, 1.00f, 0.30f, 0.45f),
)

private data class ColorPaletteOption(
    val name: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val bgHex: Long,
)

private val wallpaperPalettes = listOf(
    ColorPaletteOption("Cyan Prism", 0xFF67E8F9, 0xFFA855F7, 0xFF050811),
    ColorPaletteOption("Solar Amber", 0xFFFACC15, 0xFFFB923C, 0xFF0B0704),
    ColorPaletteOption("Emerald Neon", 0xFFA3E635, 0xFF10B981, 0xFF030B08),
    ColorPaletteOption("Crimson Aurora", 0xFFF43F5E, 0xFF8B5CF6, 0xFF0C040A),
    ColorPaletteOption("Pure Obsidian", 0xFFF8FAFC, 0xFF64748B, 0xFF000000),
)

private val clockColorSwatches = listOf(
    0xFFF8FAFC,
    0xFF67E8F9,
    0xFFFACC15,
    0xFFBEF264,
    0xFFC084FC,
    0xFFF43F5E,
)

private fun GlassShapeType.displayName(): String = when (this) {
    GlassShapeType.SPHERE -> "Sphere"
    GlassShapeType.BUBBLE -> "Bubble"
    GlassShapeType.RING_TORUS -> "Ring"
    GlassShapeType.CAPSULE -> "Capsule"
    GlassShapeType.CUBE -> "Cube"
    GlassShapeType.PRISM -> "Prism"
    GlassShapeType.CRYSTAL -> "Crystal"
    GlassShapeType.LIQUID_BLOB -> "Liquid Blob"
    GlassShapeType.CURVED_PANEL -> "Curved Panel"
}

private fun LiquidGlassWallpaperPreset.toCleanComposition(): LiveCompositionConfig {
    val primaryLong = primaryColor.toLong() and 0xFFFFFFFFL
    val secondaryLong = secondaryColor.toLong() and 0xFFFFFFFFL
    val bgLong = bgBottomColor.toLong() and 0xFFFFFFFFL
    val clockLong = clockColor.toLong() and 0xFFFFFFFFL

    val (sceneType, clockStyle) = when (category) {
        WallpaperCategory.DEPTH_CLOCK -> SceneType.DEPTH_PARALLAX to if (outlinedClock) "DIGITAL_OUTLINE" else "DIGITAL_BOLD"
        WallpaperCategory.AMOLED -> SceneType.FLUID_GRADIENT to "DIGITAL_MINIMAL"
        WallpaperCategory.ABSTRACT_3D -> SceneType.LIQUID_GLASS_ORBS to "DIGITAL_BOLD"
        WallpaperCategory.LIQUID_GLASS -> SceneType.FLUID_RIBBONS to "DIGITAL_GLASS"
        WallpaperCategory.FLUID_WAVES -> SceneType.WAVE_FIELD to "DIGITAL_GRADIENT"
        WallpaperCategory.LANDSCAPE -> SceneType.DEPTH_PARALLAX to if (outlinedClock) "DIGITAL_OUTLINE" else "DIGITAL_SERIF"
        WallpaperCategory.SPACE_SKY -> SceneType.PARTICLE_NEBULA to "ANALOG_ORBITAL"
    }

    return LiveCompositionConfig(
        scene = SceneConfig(
            id = "scene-$id",
            name = title,
            sceneType = sceneType,
            animationSpeed = 0.45f,
            touchEnabled = true,
            gyroEnabled = true,
            glassMaterial = GlassMaterialConfig(look = look),
            primaryColorHex = primaryLong,
            secondaryColorHex = secondaryLong,
            backgroundColorHex = bgLong,
            clockOverlay = ClockOverlayConfig(
                enabled = category == WallpaperCategory.DEPTH_CLOCK,
                clockStyle = clockStyle,
                clockColorHex = clockLong,
                positionY = 0.26f,
            ),
            backgroundAssetPath = backgroundAssetPath,
        ),
        objects = emptyList(), // Clean by default: zero optional glass objects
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

    val savedWallpaperConfigs by (studioProjectRepository?.observeByType("WALLPAPER_CONFIG")
        ?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    val perWallpaperConfigMap = remember(savedWallpaperConfigs) {
        savedWallpaperConfigs.mapNotNull { entity ->
            val presetId = entity.id.removePrefix("wallpaper-")
            val comp = runCatching { ConfigJson.decode<LiveCompositionConfig>(entity.configJson) }.getOrNull()
            if (comp != null) presetId to comp else null
        }.toMap()
    }

    val savedDraftProjects by (studioProjectRepository?.observeByType("WALLPAPER_DRAFT")
        ?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    var draftStatusMsg by remember { mutableStateOf<String?>(null) }

    val favoriteIds = remember { mutableStateMapOf<String, Boolean>() }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("All") }

    var selectedPreset by remember { mutableStateOf<LiquidGlassWallpaperPreset?>(null) }
    var customComposition by remember { mutableStateOf<LiveCompositionConfig?>(null) }
    var selectedSystemUri by remember { mutableStateOf<Uri?>(null) }
    var applyGlassToSystem by remember { mutableStateOf(false) } // Clean by default
    var applyStep by remember { mutableStateOf<ApplyStep>(ApplyStep.Idle) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            selectedSystemUri = uri
            applyStep = ApplyStep.ChooseDestination
        }
    }

    // Clean thumbnails: zero baked optical glass circle
    val carouselPreviews = remember {
        LiquidGlassWallpaperEngine.presets.associateWith { preset ->
            if (preset.backgroundAssetPath.isNotEmpty()) {
                runCatching {
                    context.assets.open(preset.backgroundAssetPath).use { stream ->
                        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                }.getOrNull() ?: LiquidGlassWallpaperEngine.renderWallpaper(
                    preset = preset,
                    width = 360,
                    height = 780,
                    includeRefractedGlassTile = false,
                )
            } else {
                LiquidGlassWallpaperEngine.renderWallpaper(
                    preset = preset,
                    width = 360,
                    height = 780,
                    includeRefractedGlassTile = false,
                )
            }
        }
    }

    suspend fun persistPerWallpaperConfig(presetId: String, comp: LiveCompositionConfig) {
        studioProjectRepository?.saveProject(
            id = "wallpaper-$presetId",
            name = comp.scene.name,
            projectType = "WALLPAPER_CONFIG",
            configJson = ConfigJson.encode(comp),
        )
    }

    suspend fun persistLiveCompositionSuspend(comp: LiveCompositionConfig) {
        studioProjectRepository?.saveProject(
            id = "live-active-wallpaper",
            name = comp.scene.name,
            projectType = "LIVE_SCENE",
            configJson = ConfigJson.encode(comp),
        )
    }

    suspend fun saveDraftSuspend(comp: LiveCompositionConfig, labelSuffix: String = "") {
        val draftId = "draft-${comp.scene.id}-${System.currentTimeMillis() / 1000}"
        val draftName = if (labelSuffix.isBlank()) comp.scene.name else "${comp.scene.name} $labelSuffix"
        studioProjectRepository?.saveProject(
            id = draftId,
            name = draftName,
            projectType = "WALLPAPER_DRAFT",
            configJson = ConfigJson.encode(comp.copy(scene = comp.scene.copy(name = draftName))),
        )
    }

    fun openCustomizerFor(preset: LiquidGlassWallpaperPreset, overrideComp: LiveCompositionConfig? = null) {
        val comp = overrideComp
            ?: perWallpaperConfigMap[preset.id]
            ?: preset.toCleanComposition()
        selectedPreset = preset
        customComposition = comp
        selectedSystemUri = null
        applyStep = ApplyStep.Idle
    }

    val filterOptions = remember {
        listOf("All", "Favorites") + WallpaperCategory.entries.map { it.title }
    }

    val filteredPresets = remember(activeFilter, searchQuery, favoriteIds.toMap()) {
        LiquidGlassWallpaperEngine.presets.filter { preset ->
            val matchesCategory = when (activeFilter) {
                "All" -> true
                "Favorites" -> favoriteIds[preset.id] == true
                else -> preset.category.title == activeFilter
            }
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                preset.title.contains(q, ignoreCase = true) ||
                preset.subtitle.contains(q, ignoreCase = true) ||
                preset.category.title.contains(q, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = StudioSpacing.md, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(StudioSpacing.md),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StudioSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("VYORA Studio", style = MaterialTheme.typography.labelMedium, color = StudioColors.CyanPrism)
                    Text("Wallpapers", style = MaterialTheme.typography.displaySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text("My Photo", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = {
                            val comp = customComposition
                                ?: savedActiveComposition
                                ?: LiquidGlassWallpaperEngine.presets.first().toCleanComposition()
                            scope.launch {
                                persistLiveCompositionSuspend(comp)
                                LiquidGlassWallpaperEngine.launchLiveWallpaperPicker(context)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioColors.CyanPrism,
                            contentColor = Color.Black,
                        ),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text("Go Live", style = MaterialTheme.typography.labelMedium, color = Color.Black)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StudioSpacing.md),
                placeholder = { Text("Search ${LiquidGlassWallpaperEngine.presets.size} wallpapers…") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
            )
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = StudioSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filterOptions) { filter ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text(filter) },
                    )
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
                            Text("Active Live Wallpaper", style = MaterialTheme.typography.labelMedium, color = StudioColors.CyanPrism)
                            Text(savedActiveComposition.scene.name, style = MaterialTheme.typography.titleMedium)
                            val objCount = savedActiveComposition.objects.size
                            Text(
                                if (objCount == 0) "Clean • No glass objects" else "$objCount glass object${if (objCount == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextSecondary,
                            )
                        }
                        Button(
                            onClick = {
                                val matched = LiquidGlassWallpaperEngine.findPresetOrDefault(savedActiveComposition.scene.id)
                                openCustomizerFor(matched, savedActiveComposition)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioColors.CyanPrism,
                                contentColor = Color.Black,
                            ),
                        ) { Text("Customize", color = Color.Black) }
                    }
                }
            }
        }

        if (filteredPresets.isEmpty()) {
            item {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StudioSpacing.md),
                    look = LiquidGlassLook.FROST,
                ) {
                    Text("No wallpapers match \"$searchQuery\".", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        items(filteredPresets.chunked(2)) { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StudioSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(StudioSpacing.sm),
            ) {
                pair.forEach { preset ->
                    Box(modifier = Modifier.weight(1f)) {
                        WallpaperGalleryCard(
                            preset = preset,
                            bitmap = carouselPreviews[preset],
                            isFavorite = favoriteIds[preset.id] == true,
                            hasSavedCustomization = perWallpaperConfigMap.containsKey(preset.id),
                            onToggleFavorite = {
                                favoriteIds[preset.id] = !(favoriteIds[preset.id] ?: false)
                            },
                            onClick = {
                                applyStep = ApplyStep.PresetAction(preset)
                                selectedSystemUri = null
                            },
                        )
                    }
                }
                if (pair.size == 1) {
                    Box(modifier = Modifier.weight(1f))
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
                        Text(it, style = MaterialTheme.typography.labelMedium, color = StudioColors.CyanPrism)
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
                                        "${draftComp.objects.size} glass layer${if (draftComp.objects.size == 1) "" else "s"} • ${if (draftComp.scene.clockOverlay.enabled) "Clock on" else "No clock"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StudioColors.TextSecondary,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                val matched = LiquidGlassWallpaperEngine.findPresetOrDefault(draftComp.scene.id)
                                                openCustomizerFor(matched, draftComp)
                                            },
                                        ) { Text("Edit") }
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    persistLiveCompositionSuspend(draftComp)
                                                    LiquidGlassWallpaperEngine.launchLiveWallpaperPicker(context)
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = StudioColors.CyanPrism,
                                                contentColor = Color.Black,
                                            ),
                                        ) { Text("Set Live", color = Color.Black) }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    studioProjectRepository?.deleteProject(entity.id)
                                                    draftStatusMsg = "Deleted draft ${draftComp.scene.name}."
                                                }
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

    // Guided Full-Screen Wallpaper Customizer
    val editingPreset = selectedPreset
    val editingComp = customComposition
    if (editingPreset != null && editingComp != null) {
        GuidedWallpaperCustomizerDialog(
            preset = editingPreset,
            composition = editingComp,
            enableGlPreview = enableGlPreview,
            onCompositionChange = { updated ->
                customComposition = updated
            },
            onResetClick = {
                val clean = editingPreset.toCleanComposition()
                customComposition = clean
            },
            onDuplicateClick = {
                scope.launch {
                    saveDraftSuspend(editingComp, "(Copy)")
                    draftStatusMsg = "Duplicated '${editingComp.scene.name}' to drafts."
                }
            },
            onSaveDraftClick = {
                scope.launch {
                    persistPerWallpaperConfig(editingPreset.id, editingComp)
                    saveDraftSuspend(editingComp)
                    draftStatusMsg = "Saved '${editingComp.scene.name}'."
                }
            },
            onApplyClick = {
                scope.launch {
                    persistPerWallpaperConfig(editingPreset.id, editingComp)
                    persistLiveCompositionSuspend(editingComp)
                    applyStep = ApplyStep.ChooseDestination
                }
            },
            onDismiss = {
                selectedPreset = null
                customComposition = null
            },
        )
    }

    // Clean Preview & Apply Destination Sheet
    if (applyStep !is ApplyStep.Idle) {
        ModalBottomSheet(
            onDismissRequest = {
                if (applyStep !is ApplyStep.Processing) applyStep = ApplyStep.Idle
            },
            containerColor = Color(0xFF0C1018),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = StudioSpacing.lg, vertical = StudioSpacing.md),
                verticalArrangement = Arrangement.spacedBy(StudioSpacing.md),
            ) {
                when (val step = applyStep) {
                    is ApplyStep.PresetAction -> {
                        val previewBmp = carouselPreviews[step.preset]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(StudioSpacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (previewBmp != null) {
                                Image(
                                    bitmap = previewBmp.asImageBitmap(),
                                    contentDescription = step.preset.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(86.dp)
                                        .aspectRatio(9f / 16f)
                                        .clip(RoundedCornerShape(16.dp)),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(step.preset.category.title, style = MaterialTheme.typography.labelMedium, color = StudioColors.CyanPrism)
                                Text(step.preset.title, style = MaterialTheme.typography.headlineSmall)
                                Text(step.preset.subtitle, style = MaterialTheme.typography.bodySmall, color = StudioColors.TextSecondary)
                            }
                        }

                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioColors.CyanPrism,
                                contentColor = Color.Black,
                            ),
                            onClick = { openCustomizerFor(step.preset) },
                        ) { Text("Customize", color = Color.Black) }

                        fun applyPresetStatic(label: String, flags: Int) {
                            scope.launch {
                                val comp = perWallpaperConfigMap[step.preset.id] ?: step.preset.toCleanComposition()
                                applyStep = ApplyStep.Processing("Preparing ${step.preset.title}…")
                                delay(180)
                                applyStep = ApplyStep.Processing("Applying to $label…")
                                val res = LiquidGlassWallpaperEngine.applyCompositionWallpaper(
                                    context = context,
                                    preset = step.preset,
                                    composition = comp,
                                    flags = flags,
                                )
                                applyStep = res.fold(
                                    onSuccess = { ApplyStep.Done("Applied '${step.preset.title}' to $label.") },
                                    onFailure = { ApplyStep.Done("Could not apply wallpaper: ${it.message}") },
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = { applyPresetStatic("Home Screen", WallpaperManager.FLAG_SYSTEM) },
                            ) { Text("Home") }
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = { applyPresetStatic("Lock Screen", WallpaperManager.FLAG_LOCK) },
                            ) { Text("Lock") }
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    applyPresetStatic(
                                        "Home & Lock",
                                        WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK,
                                    )
                                },
                            ) { Text("Both") }
                        }

                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    val comp = perWallpaperConfigMap[step.preset.id] ?: step.preset.toCleanComposition()
                                    persistLiveCompositionSuspend(comp)
                                    applyStep = ApplyStep.Idle
                                    LiquidGlassWallpaperEngine.launchLiveWallpaperPicker(context)
                                }
                            },
                        ) { Text("Set as Live Wallpaper") }
                    }

                    ApplyStep.ChooseDestination -> {
                        val activeComp = customComposition
                        val activePreset = selectedPreset
                        if (activeComp != null && activePreset != null) {
                            Text("Apply Wallpaper", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Choose Home Screen, Lock Screen, or Live Wallpaper. Android applies the exact layers you configured.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextSecondary,
                            )

                            fun applyCustomStatic(label: String, flags: Int) {
                                scope.launch {
                                    applyStep = ApplyStep.Processing("Rendering ${activePreset.title}…")
                                    delay(180)
                                    applyStep = ApplyStep.Processing("Applying to $label…")
                                    val res = LiquidGlassWallpaperEngine.applyCompositionWallpaper(
                                        context = context,
                                        preset = activePreset,
                                        composition = activeComp,
                                        flags = flags,
                                    )
                                    applyStep = res.fold(
                                        onSuccess = { ApplyStep.Done("Applied '${activeComp.scene.name}' to $label.") },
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
                                    onClick = { applyCustomStatic("Home Screen", WallpaperManager.FLAG_SYSTEM) },
                                ) { Text("Home") }
                                OutlinedButton(
                                    modifier = Modifier.weight(1f),
                                    onClick = { applyCustomStatic("Lock Screen", WallpaperManager.FLAG_LOCK) },
                                ) { Text("Lock") }
                                OutlinedButton(
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        applyCustomStatic(
                                            "Home & Lock",
                                            WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK,
                                        )
                                    },
                                ) { Text("Both") }
                            }

                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioColors.CyanPrism,
                                    contentColor = Color.Black,
                                ),
                                onClick = {
                                    scope.launch {
                                        persistLiveCompositionSuspend(activeComp)
                                        applyStep = ApplyStep.Idle
                                        selectedPreset = null
                                        customComposition = null
                                        LiquidGlassWallpaperEngine.launchLiveWallpaperPicker(context)
                                    }
                                },
                            ) { Text("Set as Live Wallpaper", color = Color.Black) }
                        } else if (selectedSystemUri != null) {
                            Text("Your Photo Selected", style = MaterialTheme.typography.headlineSmall)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Add Optional Glass Layer", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = applyGlassToSystem, onCheckedChange = { applyGlassToSystem = it })
                            }
                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioColors.CyanPrism,
                                    contentColor = Color.Black,
                                ),
                                onClick = {
                                    val basePreset = LiquidGlassWallpaperEngine.presets.first()
                                    val photoComp = basePreset.toCleanComposition().copy(
                                        scene = basePreset.toCleanComposition().scene.copy(
                                            id = "user-photo-${System.currentTimeMillis() / 1000}",
                                            name = "My Custom Photo",
                                            backgroundAssetPath = selectedSystemUri.toString(),
                                        ),
                                    )
                                    openCustomizerFor(basePreset, photoComp)
                                },
                            ) { Text("Customize Photo", color = Color.Black) }

                            fun runStaticPhoto(label: String, flags: Int) {
                                scope.launch {
                                    applyStep = ApplyStep.Processing("Applying photo to $label…")
                                    val res = LiquidGlassWallpaperEngine.applySystemImageWallpaper(
                                        context, selectedSystemUri!!, applyGlassToSystem, flags,
                                    )
                                    applyStep = res.fold(
                                        onSuccess = { ApplyStep.Done("Applied photo wallpaper to $label.") },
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
                                    onClick = { runStaticPhoto("Home Screen", WallpaperManager.FLAG_SYSTEM) },
                                ) { Text("Home") }
                                OutlinedButton(
                                    modifier = Modifier.weight(1f),
                                    onClick = { runStaticPhoto("Lock Screen", WallpaperManager.FLAG_LOCK) },
                                ) { Text("Lock") }
                                OutlinedButton(
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        runStaticPhoto(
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
                        Text(step.message, style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanPrism)
                        Button(
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioColors.CyanPrism,
                                contentColor = Color.Black,
                            ),
                            onClick = { applyStep = ApplyStep.Idle },
                        ) { Text("Done", color = Color.Black) }
                    }

                    ApplyStep.Idle -> Unit
                }
            }
        }
    }
}

@Composable
private fun WallpaperGalleryCard(
    preset: LiquidGlassWallpaperPreset,
    bitmap: Bitmap?,
    isFavorite: Boolean,
    hasSavedCustomization: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(9f / 16f)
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
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (hasSavedCustomization) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text("Edited", style = MaterialTheme.typography.labelSmall, color = StudioColors.CyanPrism)
                }
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(onClick = onToggleFavorite)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    if (isFavorite) "♥" else "♡",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isFavorite) Color(0xFFF43F5E) else Color.White,
                )
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(10.dp),
        ) {
            Text(preset.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(preset.category.title, style = MaterialTheme.typography.labelSmall, color = StudioColors.CyanPrism)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuidedWallpaperCustomizerDialog(
    preset: LiquidGlassWallpaperPreset,
    composition: LiveCompositionConfig,
    enableGlPreview: Boolean,
    onCompositionChange: (LiveCompositionConfig) -> Unit,
    onResetClick: () -> Unit,
    onDuplicateClick: () -> Unit,
    onSaveDraftClick: () -> Unit,
    onApplyClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    var showControls by remember { mutableStateOf(true) }
    var activeSection by remember { mutableStateOf(EditorSection.CLOCK) }
    var selectedObjectId by remember(composition.scene.id) {
        mutableStateOf(composition.objects.firstOrNull()?.id)
    }
    var showAdvancedMotion by remember { mutableStateOf(false) }
    var clockCategoryFilter by remember { mutableStateOf<ClockDesignCategory?>(null) }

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
                // Non-GL test/fallback preview: renders exact clean composition without forced glass overlay
                val previewBitmap = remember(preset.id, composition) {
                    LiquidGlassWallpaperEngine.renderCompositionBitmap(
                        context = context,
                        preset = preset,
                        composition = composition,
                        width = 450,
                        height = 975,
                    )
                }
                val hasVisibleGlass = composition.objects.any { it.visible }
                val baseModifier = if (hasVisibleGlass) {
                    val firstObj = composition.objects.first { it.visible }
                    Modifier
                        .fillMaxSize()
                        .liquidGlassLensOverlay(
                            look = composition.scene.glassMaterial.look,
                            lensCenterNormalized = Offset(firstObj.posX, firstObj.posY),
                            lensScale = (0.35f * firstObj.widthScale).coerceIn(0.20f, 0.70f),
                            timeSec = 0f,
                        )
                } else {
                    Modifier.fillMaxSize()
                }
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = preset.title,
                    contentScale = ContentScale.Crop,
                    modifier = baseModifier,
                )
            }

            // Top bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = StudioSpacing.md, vertical = StudioSpacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(preset.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (composition.objects.isEmpty()) "Clean • ${if (composition.scene.clockOverlay.enabled) "Clock On" else "No Clock"}"
                        else "${composition.objects.count { it.visible }} glass object${if (composition.objects.count { it.visible } == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.CyanPrism,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = onResetClick) { Text("Reset") }
                    OutlinedButton(onClick = { showControls = !showControls }) {
                        Text(if (showControls) "Preview" else "Edit")
                    }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }

            // Guided Bottom Editor Panel
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0xE8080B12))
                    .navigationBarsPadding()
                    .padding(horizontal = StudioSpacing.md, vertical = StudioSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm),
            ) {
                if (showControls) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(EditorSection.entries) { section ->
                            FilterChip(
                                selected = activeSection == section,
                                onClick = { activeSection = section },
                                label = { Text(section.label) },
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp, max = 330.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm),
                    ) {
                        val scene = composition.scene
                        val clock = scene.clockOverlay

                        when (activeSection) {
                            EditorSection.CLOCK -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Show Clock on Wallpaper", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = clock.enabled,
                                        onCheckedChange = {
                                            onCompositionChange(
                                                composition.copy(scene = scene.copy(clockOverlay = clock.copy(enabled = it))),
                                            )
                                        },
                                    )
                                }

                                if (clock.enabled) {
                                    Text("Clock & Time Gallery", style = MaterialTheme.typography.labelMedium, color = StudioColors.CyanPrism)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = clockCategoryFilter == null,
                                            onClick = { clockCategoryFilter = null },
                                            label = { Text("All (${ClockDesignCatalog.designs.size})") },
                                        )
                                        ClockDesignCategory.entries.forEach { cat ->
                                            FilterChip(
                                                selected = clockCategoryFilter == cat,
                                                onClick = { clockCategoryFilter = cat },
                                                label = { Text(cat.title) },
                                            )
                                        }
                                    }

                                    val visibleClockDesigns = remember(clockCategoryFilter) {
                                        ClockDesignCatalog.designs.filter { clockCategoryFilter == null || it.category == clockCategoryFilter }
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        items(visibleClockDesigns, key = { it.id }) { design ->
                                            ClockDesignThumbnailCard(
                                                design = design,
                                                clockConfig = clock.copy(clockStyle = design.id),
                                                selected = clock.clockStyle == design.id,
                                                onClick = {
                                                    onCompositionChange(
                                                        composition.copy(
                                                            scene = scene.copy(
                                                                clockOverlay = clock.copy(
                                                                    clockStyle = design.id,
                                                                    fontFamily = design.defaultFontFamily,
                                                                ),
                                                            ),
                                                        ),
                                                    )
                                                },
                                            )
                                        }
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
                                                onCompositionChange(composition.copy(scene = scene.copy(clockOverlay = clock.copy(is24Hour = it))))
                                            },
                                        )
                                    }
                                    if (!clock.is24Hour) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text("Show AM/PM", style = MaterialTheme.typography.bodyMedium)
                                            Switch(
                                                checked = clock.showAmPm,
                                                onCheckedChange = {
                                                    onCompositionChange(composition.copy(scene = scene.copy(clockOverlay = clock.copy(showAmPm = it))))
                                                },
                                            )
                                        }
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
                                                onCompositionChange(composition.copy(scene = scene.copy(clockOverlay = clock.copy(showSeconds = it))))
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
                                                onCompositionChange(composition.copy(scene = scene.copy(clockOverlay = clock.copy(showDate = it))))
                                            },
                                        )
                                    }

                                    Text("Position Preset", style = MaterialTheme.typography.labelMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("Top" to 0.22f, "Center" to 0.44f, "Lower" to 0.66f).forEach { (label, py) ->
                                            FilterChip(
                                                selected = kotlin.math.abs(clock.positionY - py) < 0.06f,
                                                onClick = {
                                                    onCompositionChange(composition.copy(scene = scene.copy(clockOverlay = clock.copy(positionY = py))))
                                                },
                                                label = { Text(label) },
                                            )
                                        }
                                    }

                                    Text("Alignment", style = MaterialTheme.typography.labelMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("START" to "Left", "CENTER" to "Center", "END" to "Right").forEach { (alignId, label) ->
                                            FilterChip(
                                                selected = clock.alignment == alignId,
                                                onClick = {
                                                    onCompositionChange(composition.copy(scene = scene.copy(clockOverlay = clock.copy(alignment = alignId))))
                                                },
                                                label = { Text(label) },
                                            )
                                        }
                                    }

                                    Text("Size: ${"%.2f".format(clock.clockScale)}x", style = MaterialTheme.typography.labelMedium)
                                    Slider(
                                        value = clock.clockScale,
                                        onValueChange = {
                                            onCompositionChange(composition.copy(scene = scene.copy(clockOverlay = clock.copy(clockScale = it))))
                                        },
                                        valueRange = 0.70f..1.45f,
                                    )

                                    Text("Clock Color", style = MaterialTheme.typography.labelMedium)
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
                                                        color = if (selected) StudioColors.CyanPrism else Color.White.copy(alpha = 0.3f),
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
                            }

                            EditorSection.GLASS -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Glass Object Layers", style = MaterialTheme.typography.labelMedium, color = StudioColors.CyanPrism)
                                    Button(
                                        onClick = {
                                            val nextNum = composition.objects.size + 1
                                            val newObj = GlassObjectConfig(
                                                id = "glass-${System.currentTimeMillis()}-$nextNum",
                                                label = "Glass Layer $nextNum",
                                                shape = GlassShapeType.entries[composition.objects.size % GlassShapeType.entries.size],
                                                posX = (0.35f + (composition.objects.size % 3) * 0.15f).coerceIn(0.2f, 0.8f),
                                                posY = (0.45f + (composition.objects.size % 2) * 0.15f).coerceIn(0.25f, 0.75f),
                                                tintColorHex = scene.primaryColorHex,
                                                secondaryColorHex = scene.secondaryColorHex,
                                            )
                                            selectedObjectId = newObj.id
                                            onCompositionChange(composition.copy(objects = composition.objects + newObj))
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StudioColors.CyanPrism,
                                            contentColor = Color.Black,
                                        ),
                                    ) { Text("Add Glass Object", color = Color.Black) }
                                }

                                if (composition.objects.isEmpty()) {
                                    LiquidGlassCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        look = LiquidGlassLook.FROST,
                                    ) {
                                        Text("No glass objects added", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Your wallpaper stays completely clean until you add an optional glass layer.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StudioColors.TextSecondary,
                                        )
                                    }
                                } else {
                                    val activeObj = composition.objects.firstOrNull { it.id == selectedObjectId }
                                        ?: composition.objects.first()

                                    // Layer list
                                    composition.objects.forEachIndexed { idx, obj ->
                                        val isSelected = obj.id == activeObj.id
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (isSelected) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.05f))
                                                .border(
                                                    width = if (isSelected) 1.5.dp else 1.dp,
                                                    color = if (isSelected) StudioColors.CyanPrism else Color.White.copy(alpha = 0.12f),
                                                    shape = RoundedCornerShape(14.dp),
                                                )
                                                .clickable { selectedObjectId = obj.id }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    obj.label.ifBlank { "${obj.shape.displayName()} ${idx + 1}" },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                )
                                                Text(
                                                    if (obj.visible) obj.shape.displayName() else "${obj.shape.displayName()} • Hidden",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = StudioColors.TextSecondary,
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                TextButton(
                                                    onClick = {
                                                        val updated = composition.objects.map {
                                                            if (it.id == obj.id) it.copy(visible = !it.visible) else it
                                                        }
                                                        onCompositionChange(composition.copy(objects = updated))
                                                    },
                                                ) { Text(if (obj.visible) "Hide" else "Show") }
                                                TextButton(
                                                    onClick = {
                                                        val remaining = composition.objects.filterNot { it.id == obj.id }
                                                        if (selectedObjectId == obj.id) {
                                                            selectedObjectId = remaining.firstOrNull()?.id
                                                        }
                                                        onCompositionChange(composition.copy(objects = remaining))
                                                    },
                                                ) { Text("Remove", color = Color(0xFFF43F5E)) }
                                            }
                                        }
                                    }

                                    // Independent controls for activeObj only
                                    Text("Shape", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassShapeType.entries.forEach { shape ->
                                            FilterChip(
                                                selected = activeObj.shape == shape,
                                                onClick = {
                                                    val updated = composition.objects.map {
                                                        if (it.id == activeObj.id) it.copy(shape = shape) else it
                                                    }
                                                    onCompositionChange(composition.copy(objects = updated))
                                                },
                                                label = { Text(shape.displayName()) },
                                            )
                                        }
                                    }

                                    Text("Glass Appearance", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        glassAppearances.forEach { presetLook ->
                                            FilterChip(
                                                selected = kotlin.math.abs(activeObj.refractionIntensity - presetLook.refraction) < 0.05f &&
                                                    kotlin.math.abs(activeObj.frostBlur - presetLook.frostBlur) < 0.05f,
                                                onClick = {
                                                    val updated = composition.objects.map {
                                                        if (it.id == activeObj.id) {
                                                            it.copy(
                                                                transparency = presetLook.transparency,
                                                                refractionIntensity = presetLook.refraction,
                                                                frostBlur = presetLook.frostBlur,
                                                                reflectionIntensity = presetLook.reflection,
                                                                specularHighlight = presetLook.specular,
                                                                chromaticDispersion = presetLook.chromatic,
                                                                glowIntensity = presetLook.glow,
                                                            )
                                                        } else {
                                                            it
                                                        }
                                                    }
                                                    onCompositionChange(composition.copy(objects = updated))
                                                },
                                                label = { Text(presetLook.label) },
                                            )
                                        }
                                    }

                                    Text("Scale: ${"%.2f".format(activeObj.widthScale)}x", style = MaterialTheme.typography.labelMedium)
                                    Slider(
                                        value = activeObj.widthScale,
                                        onValueChange = { s ->
                                            onCompositionChange(
                                                composition.copy(
                                                    objects = composition.objects.map {
                                                        if (it.id == activeObj.id) it.copy(widthScale = s, heightScale = s) else it
                                                    },
                                                ),
                                            )
                                        },
                                        valueRange = 0.45f..1.85f,
                                    )

                                    Text("Horizontal Position: ${(activeObj.posX * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                    Slider(
                                        value = activeObj.posX,
                                        onValueChange = { px ->
                                            onCompositionChange(
                                                composition.copy(
                                                    objects = composition.objects.map {
                                                        if (it.id == activeObj.id) it.copy(posX = px) else it
                                                    },
                                                ),
                                            )
                                        },
                                        valueRange = 0.12f..0.88f,
                                    )

                                    Text("Vertical Position: ${(activeObj.posY * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                    Slider(
                                        value = activeObj.posY,
                                        onValueChange = { py ->
                                            onCompositionChange(
                                                composition.copy(
                                                    objects = composition.objects.map {
                                                        if (it.id == activeObj.id) it.copy(posY = py) else it
                                                    },
                                                ),
                                            )
                                        },
                                        valueRange = 0.14f..0.86f,
                                    )

                                    Text("Rotation: ${activeObj.rotationDeg.toInt()}°", style = MaterialTheme.typography.labelMedium)
                                    Slider(
                                        value = activeObj.rotationDeg,
                                        onValueChange = { deg ->
                                            onCompositionChange(
                                                composition.copy(
                                                    objects = composition.objects.map {
                                                        if (it.id == activeObj.id) it.copy(rotationDeg = deg) else it
                                                    },
                                                ),
                                            )
                                        },
                                        valueRange = -180f..180f,
                                    )

                                    Text("Transparency: ${(activeObj.transparency * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                    Slider(
                                        value = activeObj.transparency,
                                        onValueChange = { t ->
                                            onCompositionChange(
                                                composition.copy(
                                                    objects = composition.objects.map {
                                                        if (it.id == activeObj.id) it.copy(transparency = t) else it
                                                    },
                                                ),
                                            )
                                        },
                                        valueRange = 0.20f..1.0f,
                                    )

                                    Text("Object Tint", style = MaterialTheme.typography.labelMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        clockColorSwatches.forEach { hex ->
                                            val selected = activeObj.tintColorHex == hex
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(hex))
                                                    .border(
                                                        width = if (selected) 2.5.dp else 1.dp,
                                                        color = if (selected) StudioColors.CyanPrism else Color.White.copy(alpha = 0.3f),
                                                        shape = CircleShape,
                                                    )
                                                    .clickable {
                                                        onCompositionChange(
                                                            composition.copy(
                                                                objects = composition.objects.map {
                                                                    if (it.id == activeObj.id) it.copy(tintColorHex = hex) else it
                                                                },
                                                            ),
                                                        )
                                                    },
                                            )
                                        }
                                    }
                                }
                            }

                            EditorSection.COLORS -> {
                                Text("Color Palette", style = MaterialTheme.typography.labelMedium, color = StudioColors.CyanPrism)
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
                                                    ),
                                                )
                                            },
                                            label = { Text(pal.name) },
                                        )
                                    }
                                }

                                Text("Optical Material Look", style = MaterialTheme.typography.labelMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LiquidGlassLook.entries.forEach { look ->
                                        FilterChip(
                                            selected = scene.glassMaterial.look == look,
                                            onClick = {
                                                onCompositionChange(
                                                    composition.copy(scene = scene.copy(glassMaterial = scene.glassMaterial.copy(look = look))),
                                                )
                                            },
                                            label = { Text(look.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                        )
                                    }
                                }

                                var colorTarget by remember { mutableIntStateOf(2) } // 0=Primary, 1=Accent, 2=Clock, 3=Glass Object, 4=Backdrop
                                val savedCustomColors = remember { androidx.compose.runtime.mutableStateListOf<Long>() }
                                val selectedGlass = composition.objects.firstOrNull { it.id == selectedObjectId }
                                    ?: composition.objects.firstOrNull()
                                val currentTargetHex = when (colorTarget) {
                                    0 -> scene.primaryColorHex
                                    1 -> scene.secondaryColorHex
                                    2 -> clock.clockColorHex
                                    3 -> selectedGlass?.tintColorHex ?: scene.primaryColorHex
                                    else -> scene.backgroundColorHex
                                }
                                Text("Full Color Studio", style = MaterialTheme.typography.labelMedium, color = StudioColors.CyanPrism)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val targets = buildList {
                                        add(2 to "Clock")
                                        if (selectedGlass != null) add(3 to "Glass Object")
                                        add(0 to "Primary Glow")
                                        add(1 to "Accent Glow")
                                        add(4 to "Backdrop")
                                    }
                                    targets.forEach { (idx, label) ->
                                        FilterChip(
                                            selected = colorTarget == idx,
                                            onClick = { colorTarget = idx },
                                            label = { Text(label) },
                                        )
                                    }
                                }
                                VyoraColorPicker(
                                    colorHex = currentTargetHex,
                                    defaultColorHex = 0xFFFFFFFFL,
                                    savedColors = savedCustomColors,
                                    onSaveCustomColor = { hex ->
                                        if (!savedCustomColors.contains(hex)) savedCustomColors.add(0, hex)
                                    },
                                    onColorChange = { hex ->
                                        when (colorTarget) {
                                            0 -> onCompositionChange(composition.copy(scene = scene.copy(primaryColorHex = hex)))
                                            1 -> onCompositionChange(composition.copy(scene = scene.copy(secondaryColorHex = hex)))
                                            2 -> onCompositionChange(composition.copy(scene = scene.copy(clockOverlay = clock.copy(clockColorHex = hex))))
                                            3 -> if (selectedGlass != null) {
                                                onCompositionChange(
                                                    composition.copy(
                                                        objects = composition.objects.map {
                                                            if (it.id == selectedGlass.id) it.copy(tintColorHex = hex) else it
                                                        },
                                                    ),
                                                )
                                            }
                                            else -> onCompositionChange(composition.copy(scene = scene.copy(backgroundColorHex = hex)))
                                        }
                                    },
                                )
                            }

                            EditorSection.MOTION -> {
                                Text("Motion Feel", style = MaterialTheme.typography.labelMedium, color = StudioColors.CyanPrism)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val isStill = !scene.gyroEnabled && scene.animationSpeed < 0.05f
                                    val isGentle = scene.gyroEnabled && scene.animationSpeed in 0.25f..0.75f
                                    val isResponsive = scene.gyroEnabled && scene.animationSpeed > 0.75f

                                    FilterChip(
                                        selected = isStill,
                                        onClick = {
                                            onCompositionChange(
                                                composition.copy(
                                                    scene = scene.copy(gyroEnabled = false, touchEnabled = false, animationSpeed = 0f),
                                                ),
                                            )
                                        },
                                        label = { Text("Still") },
                                    )
                                    FilterChip(
                                        selected = isGentle,
                                        onClick = {
                                            onCompositionChange(
                                                composition.copy(
                                                    scene = scene.copy(gyroEnabled = true, touchEnabled = true, animationSpeed = 0.55f),
                                                    objects = composition.objects.map { it.copy(motionProfile = MotionProfile.SUBTLE) },
                                                ),
                                            )
                                        },
                                        label = { Text("Gentle") },
                                    )
                                    FilterChip(
                                        selected = isResponsive,
                                        onClick = {
                                            onCompositionChange(
                                                composition.copy(
                                                    scene = scene.copy(gyroEnabled = true, touchEnabled = true, animationSpeed = 1.15f),
                                                    objects = composition.objects.map { it.copy(motionProfile = MotionProfile.RESPONSIVE) },
                                                ),
                                            )
                                        },
                                        label = { Text("Responsive") },
                                    )
                                }

                                TextButton(onClick = { showAdvancedMotion = !showAdvancedMotion }) {
                                    Text(if (showAdvancedMotion) "Hide Advanced Motion" else "Advanced Motion Settings")
                                }

                                if (showAdvancedMotion) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Tilt & Parallax Response", style = MaterialTheme.typography.bodyMedium)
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
                                    Text("Animation Speed: ${"%.2f".format(scene.animationSpeed)}x", style = MaterialTheme.typography.labelMedium)
                                    Slider(
                                        value = scene.animationSpeed,
                                        onValueChange = {
                                            onCompositionChange(composition.copy(scene = scene.copy(animationSpeed = it)))
                                        },
                                        valueRange = 0f..1.8f,
                                    )
                                }
                            }

                            EditorSection.BACKGROUND -> {
                                Text("Live Scene Backdrop", style = MaterialTheme.typography.labelMedium, color = StudioColors.CyanPrism)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        SceneType.DEPTH_PARALLAX to "Clean Depth",
                                        SceneType.LIQUID_GLASS_ORBS to "Ambient Orbs",
                                        SceneType.FLUID_RIBBONS to "Silk Ribbons",
                                        SceneType.WAVE_FIELD to "Wave Field",
                                        SceneType.PARTICLE_NEBULA to "Starfield",
                                    ).forEach { (sType, label) ->
                                        FilterChip(
                                            selected = scene.sceneType == sType,
                                            onClick = {
                                                onCompositionChange(composition.copy(scene = scene.copy(sceneType = sType)))
                                            },
                                            label = { Text(label) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = onDuplicateClick,
                    ) { Text("Duplicate") }
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = onSaveDraftClick,
                    ) { Text("Save") }
                    Button(
                        modifier = Modifier.weight(1.2f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioColors.CyanPrism,
                            contentColor = Color.Black,
                        ),
                        onClick = onApplyClick,
                    ) { Text("Apply", color = Color.Black) }
                }
            }
        }
    }
}

@Composable
private fun ClockDesignThumbnailCard(
    design: com.prismstudio.personalization.core.model.ClockDesignPreset,
    clockConfig: ClockOverlayConfig,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val previewBmp = remember(design.id, clockConfig.is24Hour, clockConfig.showDate, clockConfig.clockColorHex) {
        val bmp = Bitmap.createBitmap(260, 140, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(android.graphics.Color.rgb(12, 16, 28))
        ClockFaceCanvasRenderer.drawClock(canvas, 260f, 140f, clockConfig)
        bmp
    }
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0E1320))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) StudioColors.CyanPrism else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Image(
            bitmap = previewBmp.asImageBitmap(),
            contentDescription = design.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(10.dp)),
        )
        Text(
            design.title,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) StudioColors.CyanPrism else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
