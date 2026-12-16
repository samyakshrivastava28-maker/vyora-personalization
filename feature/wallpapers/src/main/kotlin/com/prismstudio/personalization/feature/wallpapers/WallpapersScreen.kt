package com.prismstudio.personalization.feature.wallpapers

import android.app.WallpaperManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.prismstudio.personalization.core.designsystem.LiquidGlassCard
import com.prismstudio.personalization.core.designsystem.LiquidGlassLoader
import com.prismstudio.personalization.core.designsystem.StudioColors
import com.prismstudio.personalization.core.designsystem.StudioSpacing
import com.prismstudio.personalization.core.designsystem.liquidGlassLensOverlay
import com.prismstudio.personalization.core.model.LiquidGlassLook
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface ApplyStep {
    data object Idle : ApplyStep
    data object ChooseDestination : ApplyStep
    data class Processing(val message: String) : ApplyStep
    data class Done(val message: String) : ApplyStep
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpapersScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedPreset by remember { mutableStateOf<LiquidGlassWallpaperPreset?>(null) }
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
            LiquidGlassWallpaperEngine.renderWallpaper(
                preset = preset,
                width = 360,
                height = 780,
                includeRefractedGlassTile = true,
            )
        }
    }

    val depthList = remember {
        LiquidGlassWallpaperEngine.presets.filter { it.category == WallpaperCategory.DEPTH_CLOCK }
    }
    val glassList = remember {
        LiquidGlassWallpaperEngine.presets.filter { it.category == WallpaperCategory.LIQUID_GLASS }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = StudioSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StudioSpacing.lg),
    ) {
        // Top Header matching Collection / Go Live aesthetic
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
                    onClick = { LiquidGlassWallpaperEngine.launchLiveWallpaperPicker(context) },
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

        // Depth & Clock Carousel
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
                    Text("Interactive →", style = MaterialTheme.typography.labelMedium, color = StudioColors.SolarGold)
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
                                selectedPreset = preset
                                selectedSystemUri = null
                            },
                        )
                    }
                }
            }
        }

        // Liquid Glass Carousel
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
                    Text("iOS Refraction →", style = MaterialTheme.typography.labelMedium, color = StudioColors.CyanPrism)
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
                                selectedPreset = preset
                                selectedSystemUri = null
                            },
                        )
                    }
                }
            }
        }

        // System / Gallery Photo Picker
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
    }

    selectedPreset?.let { preset ->
        InteractiveWallpaperPreviewDialog(
            preset = preset,
            onDismiss = { selectedPreset = null },
            onSetWallpaperClick = { applyStep = ApplyStep.ChooseDestination },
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
                verticalArrangement = Arrangement.spacedBy(StudioSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (val step = applyStep) {
                    ApplyStep.ChooseDestination -> {
                        Text("Where do you want to add this?", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Select a screen on your Galaxy S24:",
                            style = MaterialTheme.typography.bodyMedium,
                        )

                        fun runApply(label: String, flags: Int) {
                            scope.launch {
                                applyStep = ApplyStep.Processing("Step 1/2: Rendering Liquid Glass...")
                                delay(350)
                                applyStep = ApplyStep.Processing("Step 2/2: Adding to $label...")
                                val res = if (selectedSystemUri != null) {
                                    LiquidGlassWallpaperEngine.applySystemImageWallpaper(
                                        context, selectedSystemUri!!, applyGlassToSystem, flags,
                                    )
                                } else {
                                    val target = selectedPreset ?: LiquidGlassWallpaperEngine.presets.first()
                                    LiquidGlassWallpaperEngine.applyWallpaper(context, target, flags)
                                }
                                applyStep = res.fold(
                                    onSuccess = { ApplyStep.Done("Added to $label!") },
                                    onFailure = { ApplyStep.Done("Error: ${it.message}") },
                                )
                            }
                        }

                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioColors.SolarGold,
                                contentColor = Color.Black,
                            ),
                            onClick = { runApply("Home Screen", WallpaperManager.FLAG_SYSTEM) },
                        ) { Text("Home Screen", color = Color.Black) }

                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { runApply("Lock Screen", WallpaperManager.FLAG_LOCK) },
                        ) { Text("Lock Screen") }

                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                runApply(
                                    "Home & Lock Screens",
                                    WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK,
                                )
                            },
                        ) { Text("Home & Lock Screens") }

                        TextButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                applyStep = ApplyStep.Idle
                                selectedPreset = null
                                LiquidGlassWallpaperEngine.launchLiveWallpaperPicker(context)
                            },
                        ) { Text("Set as Live Animated Wallpaper (Clock + Gyro)") }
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

@Composable
private fun InteractiveWallpaperPreviewDialog(
    preset: LiquidGlassWallpaperPreset,
    onDismiss: () -> Unit,
    onSetWallpaperClick: () -> Unit,
) {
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
    var animTime by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(16)
            animTime += 0.016f
        }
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
                        look = preset.look,
                        lensCenterNormalized = Offset(lensX, lensY),
                        lensScale = 0.50f,
                        timeSec = animTime,
                    ),
            ) {
                Image(
                    bitmap = backdrop.asImageBitmap(),
                    contentDescription = preset.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(StudioSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(onClick = onDismiss) { Text("Back") }
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioColors.SolarGold,
                        contentColor = Color.Black,
                    ),
                    onClick = onSetWallpaperClick,
                ) { Text("Set As Wallpaper", color = Color.Black) }
            }
        }
    }
}
