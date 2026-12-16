package com.prismstudio.personalization.core.designsystem

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prismstudio.personalization.core.model.LiquidGlassLook

/**
 * Calibrated optical & motion constants from charles-liquid-glass.
 * These values are preserved across Compose UI (M0-M1) and OpenGL ES / AGSL shaders (M6).
 */
object LiquidGlassSpec {
    const val PRESS_SCALE = 0.945f
    const val LIFT_SCALE = 1.044f
    const val LANDING_SQUASH = 0.965f
    const val TILT_DEG_PER_UNIT = 0.142f
    const val MAX_TILT_DEG = 3.25f

    const val DOME_BLUR_FRACTION = 0.096f
    const val FROST_BLUR_FRACTION = 0.041f
    const val CRYSTAL_TRUE_CENTER = 0.62f
    const val CRYSTAL_SQUEEZE_BAND = 0.19f
    const val CRYSTAL_MIRROR_RIM = 0.08f

    fun supportsNativeBlur(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    fun supportsAgslShaders(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    look: LiquidGlassLook = LiquidGlassLook.FROST,
    cornerRadius: Dp = StudioRadii.md,
    interactive: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && interactive) LiquidGlassSpec.PRESS_SCALE else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "liquidGlassScale",
    )

    val shape = RoundedCornerShape(cornerRadius)
    val rimBrush = when (look) {
        LiquidGlassLook.PRISM -> Brush.linearGradient(
            listOf(
                StudioColors.CyanPrism.copy(alpha = 0.45f),
                StudioColors.GlassHighlight,
                StudioColors.VioletPulse.copy(alpha = 0.45f),
            ),
        )
        LiquidGlassLook.CRYSTAL -> Brush.linearGradient(
            listOf(StudioColors.GlassHighlight, Color.White.copy(alpha = 0.12f)),
        )
        LiquidGlassLook.DOME, LiquidGlassLook.FROST -> Brush.linearGradient(
            listOf(StudioColors.GlassBorder, Color.White.copy(alpha = 0.08f)),
        )
    }

    val fillAlpha = when (look) {
        LiquidGlassLook.CRYSTAL -> 0.24f
        LiquidGlassLook.PRISM -> 0.32f
        LiquidGlassLook.DOME -> 0.48f
        LiquidGlassLook.FROST -> 0.62f
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(
                if (interactive || onClick != null) {
                    Modifier.pointerInput(onClick) {
                        detectTapGestures(
                            onPress = {
                                pressed = true
                                tryAwaitRelease()
                                pressed = false
                            },
                            onTap = { onClick?.invoke() },
                        )
                    }
                } else {
                    Modifier
                },
            ),
        shape = shape,
        color = StudioColors.SurfaceGlass.copy(alpha = fillAlpha),
        border = BorderStroke(1.dp, rimBrush),
        tonalElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(StudioSpacing.md),
            content = content,
        )
    }
}
