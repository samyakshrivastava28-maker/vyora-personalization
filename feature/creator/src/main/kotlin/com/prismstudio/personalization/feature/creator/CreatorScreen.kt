package com.prismstudio.personalization.feature.creator

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.opengl.GLSurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.prismstudio.personalization.core.data.StudioProjectRepository
import com.prismstudio.personalization.core.designsystem.LiquidGlassCard
import com.prismstudio.personalization.core.designsystem.LiquidGlassLoader
import com.prismstudio.personalization.core.designsystem.StudioColors
import com.prismstudio.personalization.core.designsystem.StudioSpacing
import com.prismstudio.personalization.core.designsystem.VyoraSurfaceStyle
import com.prismstudio.personalization.core.model.ClockOverlayConfig
import com.prismstudio.personalization.core.model.ConfigJson
import com.prismstudio.personalization.core.model.GlassObjectConfig
import com.prismstudio.personalization.core.model.GlassShapeType
import com.prismstudio.personalization.core.model.LiquidGlassLook
import com.prismstudio.personalization.core.model.LiveCompositionConfig
import com.prismstudio.personalization.core.model.MotionAxis
import com.prismstudio.personalization.core.model.MotionProfile
import com.prismstudio.personalization.core.model.SceneType
import com.prismstudio.personalization.engine.depth.DepthComposerEngine
import com.prismstudio.personalization.engine.depth.DepthSegmentationResult
import com.prismstudio.personalization.engine.wallpaper.RotationVectorMotionController
import com.prismstudio.personalization.engine.wallpaper.VyoraSceneShaderRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

@Composable
fun CreatorScreen(
    studioProjectRepository: StudioProjectRepository? = null,
    enableGlPreview: Boolean = true,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab, containerColor = StudioColors.SurfaceElevated) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("3D Motion Studio") },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Depth Photo Studio") },
            )
        }

        if (selectedTab == 0) {
            MotionStudioTab(
                studioProjectRepository = studioProjectRepository,
                enableGlPreview = enableGlPreview,
            )
        } else {
            DepthPhotoStudioTab()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MotionStudioTab(
    studioProjectRepository: StudioProjectRepository?,
    enableGlPreview: Boolean,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var composition by remember { mutableStateOf(LiveCompositionConfig()) }
    var selectedObjIndex by remember { mutableIntStateOf(0) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var showAdvancedMotion by remember { mutableStateOf(false) }

    val motionController = remember { RotationVectorMotionController(context) }
    DisposableEffect(Unit) {
        motionController.start()
        onDispose { motionController.stop() }
    }

    val currentObj = composition.objects.getOrNull(selectedObjIndex)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = StudioSpacing.md,
            end = StudioSpacing.md,
            top = StudioSpacing.md,
            bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(StudioSpacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                Text("3D Motion Studio", style = MaterialTheme.typography.displaySmall)
                Text(
                    "Design your own interactive Liquid Glass scene and customize shapes, depth, and motion.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                statusMsg?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Live OpenGL ES Preview
        if (enableGlPreview) {
            item {
                val compositionRef = remember { mutableStateOf(composition) }
                compositionRef.value = composition

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.Black),
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val renderer = VyoraSceneShaderRenderer()
                            val startNs = System.nanoTime()
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(2)
                                setRenderer(object : GLSurfaceView.Renderer {
                                    private var w = 720
                                    private var h = 720
                                    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                                        renderer.initGl()
                                    }

                                    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                                        w = width
                                        h = height
                                    }

                                    override fun onDrawFrame(gl: GL10?) {
                                        val t = (System.nanoTime() - startNs) / 1_000_000_000f
                                        renderer.renderFrame(
                                            width = w,
                                            height = h,
                                            timeSec = t,
                                            composition = compositionRef.value,
                                            axisX = motionController.smoothX,
                                            axisY = motionController.smoothY,
                                            axisZ = motionController.smoothZ,
                                            touchX = 0.5f,
                                            touchY = 0.5f,
                                        )
                                    }
                                })
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                            }
                        },
                    )
                }
            }
        }

        // Scene & Clock Controls
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                look = LiquidGlassLook.FROST,
                surfaceStyle = VyoraSurfaceStyle.NORMAL,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Text("Background Scene", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            SceneType.LIQUID_GLASS_ORBS to "Liquid Orbs",
                            SceneType.FLUID_RIBBONS to "Fluid Ribbons",
                            SceneType.WAVE_FIELD to "Wave Field",
                            SceneType.PARTICLE_NEBULA to "Nebula",
                            SceneType.FLUID_GRADIENT to "Gradient",
                        ).forEach { (scene, label) ->
                            FilterChip(
                                selected = composition.scene.sceneType == scene,
                                onClick = {
                                    composition = composition.copy(
                                        scene = composition.scene.copy(sceneType = scene),
                                    )
                                },
                                label = { Text(label) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Live Clock Overlay", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = composition.scene.clockOverlay.enabled,
                            onCheckedChange = { on ->
                                composition = composition.copy(
                                    scene = composition.scene.copy(
                                        clockOverlay = composition.scene.clockOverlay.copy(enabled = on),
                                    ),
                                )
                            },
                        )
                    }
                }
            }
        }

        // 3D Glass Object Library & Selection
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                look = LiquidGlassLook.PRISM,
                surfaceStyle = VyoraSurfaceStyle.GLASS,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Glass Objects (${composition.objects.size}/4)", style = MaterialTheme.typography.titleMedium)
                        if (composition.objects.size < 4) {
                            OutlinedButton(
                                onClick = {
                                    val newObj = GlassObjectConfig(
                                        id = "obj-${UUID.randomUUID().toString().take(6)}",
                                        shape = GlassShapeType.CRYSTAL,
                                        posX = 0.5f,
                                        posY = 0.5f,
                                    )
                                    composition = composition.copy(objects = composition.objects + newObj)
                                    selectedObjIndex = composition.objects.lastIndex
                                },
                            ) { Text("+ Add Shape") }
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        composition.objects.forEachIndexed { idx, obj ->
                            FilterChip(
                                selected = selectedObjIndex == idx,
                                onClick = { selectedObjIndex = idx },
                                label = { Text("#${idx + 1} ${obj.shape.name}") },
                            )
                        }
                    }

                    currentObj?.let { obj ->
                        Text("Shape Type", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            GlassShapeType.entries.forEach { shape ->
                                FilterChip(
                                    selected = obj.shape == shape,
                                    onClick = {
                                        val updated = composition.objects.toMutableList()
                                        updated[selectedObjIndex] = obj.copy(shape = shape)
                                        composition = composition.copy(objects = updated)
                                    },
                                    label = { Text(shape.name.replace('_', ' ')) },
                                )
                            }
                        }

                        Text("Refraction (${(obj.refractionIntensity * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = obj.refractionIntensity,
                            onValueChange = { v ->
                                val updated = composition.objects.toMutableList()
                                updated[selectedObjIndex] = obj.copy(refractionIntensity = v)
                                composition = composition.copy(objects = updated)
                            },
                            valueRange = 0f..1.5f,
                        )

                        Text("Chromatic Dispersion (${(obj.chromaticDispersion * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = obj.chromaticDispersion,
                            onValueChange = { v ->
                                val updated = composition.objects.toMutableList()
                                updated[selectedObjIndex] = obj.copy(chromaticDispersion = v)
                                composition = composition.copy(objects = updated)
                            },
                            valueRange = 0f..1.5f,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Motion Feel", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(onClick = { showAdvancedMotion = !showAdvancedMotion }) {
                                Text(if (showAdvancedMotion) "Hide Advanced" else "Advanced")
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MotionProfile.entries.forEach { profile ->
                                FilterChip(
                                    selected = obj.motionProfile == profile,
                                    onClick = {
                                        val updated = composition.objects.toMutableList()
                                        updated[selectedObjIndex] = obj.copy(
                                            motionProfile = profile,
                                            motionBindings = obj.motionBindings.map {
                                                it.copy(
                                                    sensitivity = profile.defaultSensitivity,
                                                    smoothing = profile.smoothing,
                                                    deadZone = profile.deadZone,
                                                )
                                            },
                                        )
                                        composition = composition.copy(objects = updated)
                                    },
                                    label = { Text(profile.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                )
                            }
                        }

                        if (showAdvancedMotion) {
                            Text("Advanced Axis Mapping & Calibration", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            obj.motionBindings.forEachIndexed { bIdx, binding ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "${binding.axis.name} → ${binding.target.name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        FilterChip(
                                            selected = binding.inverted,
                                            onClick = {
                                                val newBindings = obj.motionBindings.toMutableList()
                                                newBindings[bIdx] = binding.copy(inverted = !binding.inverted)
                                                val updated = composition.objects.toMutableList()
                                                updated[selectedObjIndex] = obj.copy(motionBindings = newBindings)
                                                composition = composition.copy(objects = updated)
                                            },
                                            label = { Text("Invert") },
                                        )
                                        Switch(
                                            checked = binding.enabled,
                                            onCheckedChange = { en ->
                                                val newBindings = obj.motionBindings.toMutableList()
                                                newBindings[bIdx] = binding.copy(enabled = en)
                                                val updated = composition.objects.toMutableList()
                                                updated[selectedObjIndex] = obj.copy(motionBindings = newBindings)
                                                composition = composition.copy(objects = updated)
                                            },
                                        )
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    motionController.resetCalibration()
                                    statusMsg = "Motion center calibrated."
                                },
                            ) { Text("Calibrate Neutral Angle") }
                        }
                    }
                }
            }
        }

        // Calibrate, Save & Apply Live Wallpaper
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(StudioSpacing.sm),
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        motionController.resetCalibration()
                        statusMsg = "Sensor zero calibrated."
                    },
                ) { Text("Calibrate") }

                Button(
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.SolarGold, contentColor = Color.Black),
                    onClick = {
                        scope.launch {
                            studioProjectRepository?.saveProject(
                                id = composition.scene.id,
                                name = composition.scene.name,
                                projectType = "LIVE_SCENE",
                                configJson = ConfigJson.encode(composition),
                            )
                            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                                putExtra(
                                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                                    ComponentName(
                                        context.packageName,
                                        "com.prismstudio.personalization.wallpaper.VyoraLiveWallpaperService",
                                    ),
                                )
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                            statusMsg = "Saved composition & opened Live Wallpaper."
                        }
                    },
                ) { Text("Apply Live", color = Color.Black) }
            }
        }
    }
}

@Composable
private fun DepthPhotoStudioTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var segResult by remember { mutableStateOf<DepthSegmentationResult?>(null) }
    var composedPreview by remember { mutableStateOf<Bitmap?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var eraseMode by remember { mutableStateOf(false) }
    var parallaxStrength by remember { mutableFloatStateOf(0.55f) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var showAdvancedMotion by remember { mutableStateOf(false) }

    fun rebuildPreview(res: DepthSegmentationResult) {
        composedPreview = DepthComposerEngine.composeDepthLayers(
            source = res.sourceBitmap,
            mask = res.maskBitmap,
            clock = ClockOverlayConfig(enabled = true),
            parallaxX = 0.3f,
            parallaxY = -0.2f,
            parallaxStrength = parallaxStrength,
        )
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            isProcessing = true
            statusMsg = "Running on-device subject segmentation..."
            scope.launch {
                val result = DepthComposerEngine.segmentPhoto(context, uri)
                isProcessing = false
                result.fold(
                    onSuccess = { seg ->
                        segResult = seg
                        rebuildPreview(seg)
                        statusMsg = if (seg.usedMlKit) {
                            "ML Kit subject cutout ready. Tap preview to refine mask."
                        } else {
                            "Offline fallback mask ready. Tap preview to refine mask."
                        }
                    },
                    onFailure = { err ->
                        statusMsg = "Segmentation failed: ${err.message}"
                    },
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(StudioSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StudioSpacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                Text("Depth Photo Studio", style = MaterialTheme.typography.displaySmall)
                Text(
                    "Select a photo → ML Kit subject segmentation → Clock between layers → Manual mask brush.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                statusMsg?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = StudioColors.SolarGold)
                }
            }
        }

        item {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = StudioColors.SolarGold, contentColor = Color.Black),
                onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            ) { Text("Select Photo From Gallery", color = Color.Black) }
        }

        if (isProcessing) {
            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    LiquidGlassLoader(label = "Segmenting foreground subject...")
                }
            }
        }

        composedPreview?.let { bmp ->
            item {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Depth 3-Layer Composition Preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(22.dp))
                        .pointerInput(segResult, eraseMode) {
                            detectTapGestures { offset ->
                                val current = segResult ?: return@detectTapGestures
                                val edited = DepthComposerEngine.applyMaskBrush(
                                    mask = current.maskBitmap,
                                    normalizedX = offset.x / size.width.toFloat(),
                                    normalizedY = offset.y / size.height.toFloat(),
                                    radiusPx = current.maskBitmap.width * 0.08f,
                                    erase = eraseMode,
                                )
                                val next = current.copy(maskBitmap = edited)
                                segResult = next
                                rebuildPreview(next)
                            }
                        },
                )
            }

            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), look = LiquidGlassLook.FROST) {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Brush Mode: ${if (eraseMode) "Erase Mask" else "Restore Mask"}", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = eraseMode, onCheckedChange = { eraseMode = it })
                        }
                        Text("Parallax Intensity (${(parallaxStrength * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = parallaxStrength,
                            onValueChange = {
                                parallaxStrength = it
                                segResult?.let { seg -> rebuildPreview(seg) }
                            },
                            valueRange = 0f..1.2f,
                        )
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        WallpaperManager.getInstance(context).setBitmap(
                                            bmp,
                                            null,
                                            true,
                                            WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK,
                                        )
                                    }
                                    statusMsg = "Depth wallpaper applied to Home & Lock screens!"
                                }
                            },
                        ) { Text("Apply Depth Wallpaper") }
                    }
                }
            }
        }
    }
}
