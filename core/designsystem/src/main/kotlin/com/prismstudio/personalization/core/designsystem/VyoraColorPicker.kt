package com.prismstudio.personalization.core.designsystem

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Full-featured mobile-friendly HSV + Alpha + HEX + RGB color picker with checkerboard
 * transparency preview, reset, recent colors, and saved custom colors.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VyoraColorPicker(
    colorHex: Long,
    defaultColorHex: Long = 0xFF67E8F9L,
    onColorChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    showAlpha: Boolean = true,
    savedColors: List<Long> = emptyList(),
    onSaveCustomColor: ((Long) -> Unit)? = null,
) {
    val initialInt = colorHex.toInt()
    val initialHsv = remember(colorHex) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialInt, it) }
    }
    var hue by remember(colorHex) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(colorHex) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(colorHex) { mutableFloatStateOf(initialHsv[2]) }
    var alpha by remember(colorHex) {
        mutableFloatStateOf(if (showAlpha) AndroidColor.alpha(initialInt) / 255f else 1f)
    }

    var hexInput by remember(colorHex) {
        mutableStateOf(formatColorHex(colorHex, showAlpha))
    }
    val recentColors = remember { mutableStateListOf<Long>() }

    LaunchedEffect(colorHex) {
        if (recentColors.firstOrNull() != colorHex) {
            recentColors.remove(colorHex)
            recentColors.add(0, colorHex)
            if (recentColors.size > 6) recentColors.removeAt(recentColors.lastIndex)
        }
    }

    fun emitColor(h: Float = hue, s: Float = sat, v: Float = value, a: Float = alpha) {
        hue = h.coerceIn(0f, 360f)
        sat = s.coerceIn(0f, 1f)
        value = v.coerceIn(0f, 1f)
        alpha = if (showAlpha) a.coerceIn(0f, 1f) else 1f
        val aInt = (alpha * 255f).roundToInt().coerceIn(0, 255)
        val argb = AndroidColor.HSVToColor(aInt, floatArrayOf(hue, sat, value))
        val hex = argb.toLong() and 0xFFFFFFFFL
        hexInput = formatColorHex(hex, showAlpha)
        onColorChange(hex)
    }

    val currentColor = Color(colorHex.toInt())
    val rVal = AndroidColor.red(colorHex.toInt())
    val gVal = AndroidColor.green(colorHex.toInt())
    val bVal = AndroidColor.blue(colorHex.toInt())

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm),
    ) {
        // Preview swatch with checkerboard transparency indicator + HEX + RGB readout + Reset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.5.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
            ) {
                CheckerboardBackground(modifier = Modifier.fillMaxSize())
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(currentColor),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "RGB($rVal, $gVal, $bVal) • ${(alpha * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                )
                Text(
                    "H:${hue.roundToInt()}° S:${(sat * 100).roundToInt()}% V:${(value * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.TextSecondary,
                )
            }
            TextButton(onClick = { onColorChange(defaultColorHex) }) {
                Text("Reset")
            }
        }

        // 2D Saturation × Brightness (Value) Chart
        val pureHueColor = remember(hue) {
            Color(AndroidColor.HSVToColor(255, floatArrayOf(hue, 1f, 1f)))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp)),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(hue, alpha) {
                        detectTapGestures { pos ->
                            val newS = (pos.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val newV = 1f - (pos.y / size.height.toFloat()).coerceIn(0f, 1f)
                            emitColor(s = newS, v = newV)
                        }
                    }
                    .pointerInput(hue, alpha) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val newS = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val newV = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                            emitColor(s = newS, v = newV)
                        }
                    },
            ) {
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color.White, pureHueColor)),
                )
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)),
                )
                val cx = sat * size.width
                val cy = (1f - value) * size.height
                drawCircle(
                    color = Color.White,
                    radius = 9.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5.dp.toPx()),
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.6f),
                    radius = 11.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }

        // Hue Spectrum Bar (0 - 360°)
        Text("Hue: ${hue.roundToInt()}°", style = MaterialTheme.typography.labelSmall)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(RoundedCornerShape(999.dp))
                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(999.dp)),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(sat, value, alpha) {
                        detectTapGestures { pos ->
                            val newH = ((pos.x / size.width.toFloat()).coerceIn(0f, 1f) * 360f)
                            emitColor(h = newH)
                        }
                    }
                    .pointerInput(sat, value, alpha) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val newH = ((change.position.x / size.width.toFloat()).coerceIn(0f, 1f) * 360f)
                            emitColor(h = newH)
                        }
                    },
            ) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Red,
                            Color.Yellow,
                            Color.Green,
                            Color.Cyan,
                            Color.Blue,
                            Color.Magenta,
                            Color.Red,
                        ),
                    ),
                )
                val hx = (hue / 360f) * size.width
                drawCircle(
                    color = Color.White,
                    radius = 9.dp.toPx(),
                    center = Offset(hx, size.height * 0.5f),
                    style = Stroke(width = 2.5.dp.toPx()),
                )
            }
        }

        // Precision Saturation & Brightness Sliders
        Text("Saturation: ${(sat * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
        Slider(
            value = sat,
            onValueChange = { emitColor(s = it) },
            valueRange = 0f..1f,
        )
        Text("Brightness: ${(value * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
        Slider(
            value = value,
            onValueChange = { emitColor(v = it) },
            valueRange = 0f..1f,
        )

        // Real 0-100% Alpha / Opacity with Checkerboard
        if (showAlpha) {
            Text("Opacity / Alpha: ${(alpha * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(999.dp)),
            ) {
                CheckerboardBackground(modifier = Modifier.fillMaxSize())
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(hue, sat, value) {
                            detectTapGestures { pos ->
                                val newA = (pos.x / size.width.toFloat()).coerceIn(0f, 1f)
                                emitColor(a = newA)
                            }
                        }
                        .pointerInput(hue, sat, value) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val newA = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                emitColor(a = newA)
                            }
                        },
                ) {
                    val solid = Color(AndroidColor.HSVToColor(255, floatArrayOf(hue, sat, value)))
                    drawRect(brush = Brush.horizontalGradient(listOf(solid.copy(alpha = 0f), solid)))
                    val ax = alpha * size.width
                    drawCircle(
                        color = Color.White,
                        radius = 9.dp.toPx(),
                        center = Offset(ax, size.height * 0.5f),
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                }
            }
        }

        // Direct HEX Input + Save Custom Swatch
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    hexInput = raw
                    parseColorHex(raw, showAlpha)?.let { parsed ->
                        onColorChange(parsed)
                    }
                },
                label = { Text(if (showAlpha) "HEX (#AARRGGBB)" else "HEX (#RRGGBB)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            if (onSaveCustomColor != null) {
                OutlinedButton(onClick = { onSaveCustomColor(colorHex) }) {
                    Text("Save Swatch")
                }
            }
        }

        // Recent & Saved Custom Colors
        if (recentColors.isNotEmpty() || savedColors.isNotEmpty()) {
            Text("Recent & Saved", style = MaterialTheme.typography.labelSmall, color = StudioColors.TextSecondary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                (savedColors + recentColors).distinct().take(10).forEach { hex ->
                    val selected = hex == colorHex
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) StudioColors.CyanPrism else Color.White.copy(alpha = 0.35f),
                                shape = CircleShape,
                            )
                            .clickable { onColorChange(hex) },
                    ) {
                        CheckerboardBackground(modifier = Modifier.fillMaxSize())
                        Box(modifier = Modifier.fillMaxSize().background(Color(hex.toInt())))
                    }
                }
            }
        }
    }
}

@Composable
fun CheckerboardBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cell = 6.dp.toPx()
        val cols = (size.width / cell).toInt() + 1
        val rows = (size.height / cell).toInt() + 1
        val light = Color(0xFF334155)
        val dark = Color(0xFF1E293B)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                drawRect(
                    color = if ((r + c) % 2 == 0) light else dark,
                    topLeft = Offset(c * cell, r * cell),
                    size = Size(cell, cell),
                )
            }
        }
    }
}

fun formatColorHex(colorHex: Long, includeAlpha: Boolean): String {
    val argb = colorHex.toInt()
    return if (includeAlpha) {
        String.format("#%08X", argb)
    } else {
        String.format("#%06X", argb and 0x00FFFFFF)
    }
}

fun parseColorHex(raw: String, allowAlpha: Boolean): Long? {
    val cleaned = raw.trim().removePrefix("#")
    return when {
        cleaned.length == 6 -> cleaned.toLongOrNull(16)?.let { (0xFF000000L or it) and 0xFFFFFFFFL }
        cleaned.length == 8 && allowAlpha -> cleaned.toLongOrNull(16)?.let { it and 0xFFFFFFFFL }
        else -> null
    }
}
