package com.prismstudio.personalization.core.designsystem

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prismstudio.personalization.core.model.LiquidGlassLook
import kotlin.math.cos
import kotlin.math.sin

/**
 * AGSL RuntimeShader (API 33+) porting the charles-liquid-glass optical refraction & chromatic
 * dispersion math (prism, dome, crystal, frost) directly to Compose UI surfaces.
 */
private const val LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 uSize;
uniform float2 uCenter;
uniform float2 uHalfSize;
uniform float uCornerRadius;
uniform float uBevel;
uniform float uRefract;
uniform float uCurve;
uniform float3 uDisp;
uniform float uAimCenter;
uniform float uTime;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float2 boxNormal(float2 p, float2 b, float r) {
    float e = 1.5;
    float dx = sdRoundedBox(p + float2(e, 0.0), b, r) - sdRoundedBox(p - float2(e, 0.0), b, r);
    float dy = sdRoundedBox(p + float2(0.0, e), b, r) - sdRoundedBox(p - float2(0.0, e), b, r);
    float2 n = float2(dx, dy);
    float len = length(n);
    return len > 0.0001 ? n / len : float2(0.0, -1.0);
}

half4 main(float2 fragCoord) {
    float2 rel = fragCoord - uCenter;
    float sd = sdRoundedBox(rel, uHalfSize, uCornerRadius);
    if (sd > 1.5) {
        return content.eval(fragCoord);
    }

    float edgeDist = max(-sd, 0.0);
    float t = clamp(1.0 - edgeDist / max(uBevel, 1.0), 0.0, 1.0);
    float k = uRefract * pow(t, uCurve);

    float2 n = boxNormal(rel, uHalfSize, uCornerRadius);
    float lc = length(rel);
    float2 toCenter = lc > 1.0 ? rel / lc : float2(0.0);
    float2 aim = mix(n, toCenter, uAimCenter);

    float2 uvR = clamp(fragCoord - aim * k * uDisp.r, float2(0.0), uSize - 1.0);
    float2 uvG = clamp(fragCoord - aim * k * uDisp.g, float2(0.0), uSize - 1.0);
    float2 uvB = clamp(fragCoord - aim * k * uDisp.b, float2(0.0), uSize - 1.0);

    half r = content.eval(uvR).r;
    half g = content.eval(uvG).g;
    half b = content.eval(uvB).b;
    half3 col = half3(r, g, b);

    // Specular bevel light + animated Fresnel rim
    float2 lightDir = normalize(float2(cos(uTime * 0.7), sin(uTime * 0.7)));
    float fresnel = pow(t, 2.1);
    float spec = max(dot(n, lightDir), 0.0) * 0.22 * fresnel;
    float rim = smoothstep(3.0, 0.0, edgeDist) * 0.48;

    col += half3(spec + rim * 0.55, spec + rim * 0.85, spec + rim);
    float cover = clamp(0.5 - sd / 1.5, 0.0, 1.0);
    half4 bg = content.eval(fragCoord);
    return half4(mix(bg.rgb, clamp(col, 0.0, 1.0), cover), bg.a);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createLiquidGlassRenderEffect(
    width: Float,
    height: Float,
    centerX: Float,
    centerY: Float,
    lensHalfW: Float,
    lensHalfH: Float,
    look: LiquidGlassLook,
    timeSec: Float,
): RenderEffect {
    val shader = RuntimeShader(LIQUID_GLASS_AGSL)
    shader.setFloatUniform("uSize", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
    shader.setFloatUniform("uCenter", centerX, centerY)
    shader.setFloatUniform("uHalfSize", lensHalfW, lensHalfH)
    shader.setFloatUniform("uCornerRadius", (minOf(lensHalfW, lensHalfH) * 0.45f))
    shader.setFloatUniform("uTime", timeSec)

    when (look) {
        LiquidGlassLook.PRISM -> {
            shader.setFloatUniform("uBevel", minOf(lensHalfW, lensHalfH) * 0.64f)
            shader.setFloatUniform("uRefract", minOf(lensHalfW, lensHalfH) * 0.65f)
            shader.setFloatUniform("uCurve", 3.593f)
            shader.setFloatUniform("uDisp", 1.094f, 1.0f, 0.9055f)
            shader.setFloatUniform("uAimCenter", 1.0f)
        }
        LiquidGlassLook.DOME -> {
            shader.setFloatUniform("uBevel", minOf(lensHalfW, lensHalfH) * 0.38f)
            shader.setFloatUniform("uRefract", minOf(lensHalfW, lensHalfH) * 0.40f)
            shader.setFloatUniform("uCurve", 3.53f)
            shader.setFloatUniform("uDisp", 1.0f, 1.0f, 1.0f)
            shader.setFloatUniform("uAimCenter", 0.0f)
        }
        LiquidGlassLook.CRYSTAL -> {
            shader.setFloatUniform("uBevel", minOf(lensHalfW, lensHalfH) * 0.38f)
            shader.setFloatUniform("uRefract", minOf(lensHalfW, lensHalfH) * 0.40f)
            shader.setFloatUniform("uCurve", 3.53f)
            shader.setFloatUniform("uDisp", 1.0078f, 1.0f, 0.992f)
            shader.setFloatUniform("uAimCenter", 0.0f)
        }
        LiquidGlassLook.FROST -> {
            shader.setFloatUniform("uBevel", minOf(lensHalfW, lensHalfH) * 0.38f)
            shader.setFloatUniform("uRefract", 0.0f)
            shader.setFloatUniform("uCurve", 3.53f)
            shader.setFloatUniform("uDisp", 1.0f, 1.0f, 1.0f)
            shader.setFloatUniform("uAimCenter", 0.0f)
        }
    }

    return RenderEffect.createRuntimeShaderEffect(shader, "content")
}

/**
 * Applies real-time AGSL optical Liquid Glass refraction over the composable's content on API 33+.
 */
fun Modifier.liquidGlassLensOverlay(
    look: LiquidGlassLook,
    lensCenterNormalized: Offset = Offset(0.5f, 0.5f),
    lensScale: Float = 0.46f,
    timeSec: Float = 0f,
): Modifier = composed {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return@composed this
    }
    var widthPx = remember { 1f }
    var heightPx = remember { 1f }

    this
        .onSizeChanged { size ->
            widthPx = size.width.toFloat().coerceAtLeast(1f)
            heightPx = size.height.toFloat().coerceAtLeast(1f)
        }
        .graphicsLayer {
            val side = minOf(widthPx, heightPx) * lensScale
            renderEffect = createLiquidGlassRenderEffect(
                width = widthPx,
                height = heightPx,
                centerX = widthPx * lensCenterNormalized.x,
                centerY = heightPx * lensCenterNormalized.y,
                lensHalfW = side * 0.5f,
                lensHalfH = side * 0.5f,
                look = look,
                timeSec = timeSec,
            ).asComposeRenderEffect()
        }
}

/**
 * Premium Liquid Glass Loader with orbiting cyan-violet caustic light and chromatic glass ring.
 */
@Composable
fun LiquidGlassLoader(
    label: String? = null,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "liquidGlassLoader")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "loaderAngle",
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm),
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(size)) {
                val r = this.size.minDimension / 2f
                val rad = Math.toRadians(angle.toDouble())
                val lightCenter = Offset(
                    x = center.x + (cos(rad) * r * 0.45f).toFloat(),
                    y = center.y + (sin(rad) * r * 0.45f).toFloat(),
                )

                // Translucent glass core
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.24f),
                            StudioColors.CyanPrism.copy(alpha = 0.14f),
                            StudioColors.SurfaceGlass.copy(alpha = 0.65f),
                        ),
                        center = lightCenter,
                        radius = r * 1.1f,
                    ),
                    radius = r * 0.88f,
                )

                // Chromatic prism sweeping arc
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            StudioColors.CyanPrism,
                            Color.White,
                            StudioColors.VioletPulse,
                            Color.Transparent,
                        ),
                    ),
                    startAngle = angle,
                    sweepAngle = 220f,
                    useCenter = false,
                    style = Stroke(width = 3.5.dp.toPx()),
                )

                // Inner specular rim
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f),
                    radius = r * 0.72f,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }

        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = StudioColors.CyanPrism,
            )
        }
    }
}
