package com.prismstudio.personalization.feature.wallpapers

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import com.prismstudio.personalization.core.common.ImageSampling
import com.prismstudio.personalization.core.model.ClockOverlayConfig
import com.prismstudio.personalization.core.model.GlassObjectConfig
import com.prismstudio.personalization.core.model.GlassShapeType
import com.prismstudio.personalization.core.model.LiquidGlassLook
import com.prismstudio.personalization.core.model.LiveCompositionConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class WallpaperCategory(val title: String) {
    AMOLED("AMOLED & Minimal"),
    ABSTRACT_3D("Abstract 3D"),
    LIQUID_GLASS("Liquid Glass"),
    FLUID_WAVES("Fluid & Waves"),
    LANDSCAPE("Landscapes"),
    SPACE_SKY("Space & Sky"),
    DEPTH_CLOCK("Depth & Clock"),
}

enum class ForegroundSubject {
    LIQUID_PRISM,
    MOUNTAIN_PEAK,
    ORBITAL_RING,
    GLASS_MONOLITH,
    SILK_RIBBONS,
    CITY_SKYLINE,
    BRUTALIST_ARCH,
    SOLAR_ECLIPSE,
    STAR_NEBULA,
    DOT_MATRIX,
    FJORD_HORIZON,
    FACETED_CRYSTAL,
}

data class LiquidGlassWallpaperPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: WallpaperCategory,
    val look: LiquidGlassLook,
    val primaryColor: Int,
    val secondaryColor: Int,
    val bgTopColor: Int,
    val bgBottomColor: Int,
    val clockColor: Int,
    val outlinedClock: Boolean,
    val subject: ForegroundSubject,
    val backgroundAssetPath: String = "",
    val supportsLive: Boolean = true,
    val supportsDepthSplit: Boolean = false,
)

object LiquidGlassWallpaperEngine {

    val presets: List<LiquidGlassWallpaperPreset> = listOf(
        LiquidGlassWallpaperPreset(
            id = "ai-aurora-titanium",
            title = "Aurora Titanium",
            subtitle = "AI 3D dunes • Depth-ready composition",
            category = WallpaperCategory.DEPTH_CLOCK,
            look = LiquidGlassLook.CRYSTAL,
            primaryColor = Color.rgb(103, 232, 249),
            secondaryColor = Color.rgb(168, 85, 247),
            bgTopColor = Color.rgb(10, 14, 24),
            bgBottomColor = Color.rgb(3, 5, 10),
            clockColor = Color.rgb(248, 250, 252),
            outlinedClock = false,
            subject = ForegroundSubject.LIQUID_PRISM,
            backgroundAssetPath = "wallpapers/aurora_titanium.jpg",
            supportsDepthSplit = true,
        ),
        LiquidGlassWallpaperPreset(
            id = "ai-obsidian-waves",
            title = "Obsidian Waves",
            subtitle = "AI spatial silk • Emerald & gold ribbons",
            category = WallpaperCategory.FLUID_WAVES,
            look = LiquidGlassLook.PRISM,
            primaryColor = Color.rgb(52, 211, 153),
            secondaryColor = Color.rgb(250, 204, 21),
            bgTopColor = Color.rgb(6, 12, 16),
            bgBottomColor = Color.rgb(2, 4, 6),
            clockColor = Color.rgb(241, 245, 249),
            outlinedClock = true,
            subject = ForegroundSubject.SILK_RIBBONS,
            backgroundAssetPath = "wallpapers/obsidian_waves.jpg",
        ),
        LiquidGlassWallpaperPreset(
            id = "ai-cyber-prism",
            title = "Cyber Prism 3D",
            subtitle = "AI crystalline monoliths • Deep violet",
            category = WallpaperCategory.ABSTRACT_3D,
            look = LiquidGlassLook.PRISM,
            primaryColor = Color.rgb(244, 114, 182),
            secondaryColor = Color.rgb(103, 232, 249),
            bgTopColor = Color.rgb(10, 8, 24),
            bgBottomColor = Color.rgb(3, 2, 10),
            clockColor = Color.rgb(248, 250, 252),
            outlinedClock = false,
            subject = ForegroundSubject.GLASS_MONOLITH,
            backgroundAssetPath = "wallpapers/cyber_prism.jpg",
        ),
        LiquidGlassWallpaperPreset(
            id = "ai-cyber-sentinel",
            title = "Cyber Sentinel",
            subtitle = "AI stylized 3D hero • Volumetric rim",
            category = WallpaperCategory.DEPTH_CLOCK,
            look = LiquidGlassLook.DOME,
            primaryColor = Color.rgb(56, 189, 248),
            secondaryColor = Color.rgb(244, 63, 94),
            bgTopColor = Color.rgb(8, 12, 22),
            bgBottomColor = Color.rgb(3, 4, 9),
            clockColor = Color.rgb(224, 242, 254),
            outlinedClock = false,
            subject = ForegroundSubject.ORBITAL_RING,
            backgroundAssetPath = "wallpapers/cyber_hero.jpg",
            supportsDepthSplit = true,
        ),
        LiquidGlassWallpaperPreset(
            id = "ai-amoled-monolith",
            title = "Obsidian Monolith",
            subtitle = "AI AMOLED black • Cyan architectural rim",
            category = WallpaperCategory.AMOLED,
            look = LiquidGlassLook.CRYSTAL,
            primaryColor = Color.rgb(103, 232, 249),
            secondaryColor = Color.rgb(59, 130, 246),
            bgTopColor = Color.BLACK,
            bgBottomColor = Color.BLACK,
            clockColor = Color.WHITE,
            outlinedClock = false,
            subject = ForegroundSubject.GLASS_MONOLITH,
            backgroundAssetPath = "wallpapers/amoled_monolith.jpg",
        ),
        LiquidGlassWallpaperPreset(
            id = "ai-aurora-silk",
            title = "Aurora Silk",
            subtitle = "AI northern lights • Emerald & violet",
            category = WallpaperCategory.FLUID_WAVES,
            look = LiquidGlassLook.FROST,
            primaryColor = Color.rgb(45, 212, 191),
            secondaryColor = Color.rgb(168, 85, 247),
            bgTopColor = Color.rgb(6, 22, 32),
            bgBottomColor = Color.rgb(3, 7, 14),
            clockColor = Color.rgb(240, 253, 250),
            outlinedClock = false,
            subject = ForegroundSubject.SILK_RIBBONS,
            backgroundAssetPath = "wallpapers/aurora_silk.jpg",
        ),
        LiquidGlassWallpaperPreset(
            id = "ai-nordic-fjord",
            title = "Nordic Twilight Fjord",
            subtitle = "AI twilight cliffs • Mirror water",
            category = WallpaperCategory.LANDSCAPE,
            look = LiquidGlassLook.CRYSTAL,
            primaryColor = Color.rgb(56, 189, 248),
            secondaryColor = Color.rgb(99, 102, 241),
            bgTopColor = Color.rgb(14, 26, 48),
            bgBottomColor = Color.rgb(4, 8, 16),
            clockColor = Color.rgb(224, 242, 254),
            outlinedClock = false,
            subject = ForegroundSubject.FJORD_HORIZON,
            backgroundAssetPath = "wallpapers/nordic_fjord.jpg",
        ),
    )

    fun findPresetOrDefault(id: String?): LiquidGlassWallpaperPreset {
        if (id.isNullOrBlank()) return presets.first()
        val normalized = id.removePrefix("scene-")
        return presets.firstOrNull { it.id == id || it.id == normalized } ?: presets.first()
    }

    /**
     * Renders clean wallpaper artwork. [includeRefractedGlassTile] defaults to false so no
     * unwanted glass circle or tile is baked into gallery thumbnails or applied wallpapers.
     */
    fun renderWallpaper(
        preset: LiquidGlassWallpaperPreset,
        width: Int = 1080,
        height: Int = 2340,
        includeRefractedGlassTile: Boolean = false,
        includeDepthSampleClock: Boolean = false,
    ): Bitmap {
        val base = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(base)

        val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                preset.bgTopColor,
                preset.bgBottomColor,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), skyPaint)

        if (preset.category != WallpaperCategory.AMOLED) {
            val bloom1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    width * 0.25f, height * 0.28f, width * 0.85f,
                    preset.primaryColor, Color.TRANSPARENT, Shader.TileMode.CLAMP,
                )
                alpha = 145
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bloom1)

            val bloom2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    width * 0.78f, height * 0.70f, width * 0.85f,
                    preset.secondaryColor, Color.TRANSPARENT, Shader.TileMode.CLAMP,
                )
                alpha = 135
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bloom2)
        }

        if (includeDepthSampleClock) {
            drawDepthSampleClock(canvas, preset, width.toFloat(), height.toFloat())
        }

        drawForegroundSubject(canvas, preset, width.toFloat(), height.toFloat())

        if (!includeRefractedGlassTile) return base
        val refracted = applyOpticalGlassTile(base, preset.look)
        base.recycle()
        return refracted
    }

    /**
     * Renders a full static composition from clean base artwork + optional user clock +
     * ONLY user-added visible [GlassObjectConfig] layers (zero objects when empty).
     */
    fun renderCompositionBitmap(
        context: Context,
        preset: LiquidGlassWallpaperPreset,
        composition: LiveCompositionConfig,
        width: Int = 1080,
        height: Int = 2340,
    ): Bitmap {
        val loadedAsset = loadBackgroundBitmap(context, composition.scene.backgroundAssetPath, width, height)
        val base = if (loadedAsset != null) {
            val scaled = Bitmap.createScaledBitmap(loadedAsset, width, height, true)
            if (scaled !== loadedAsset) loadedAsset.recycle()
            scaled
        } else {
            val tintedPreset = preset.copy(
                primaryColor = composition.scene.primaryColorHex.toInt(),
                secondaryColor = composition.scene.secondaryColorHex.toInt(),
                bgBottomColor = composition.scene.backgroundColorHex.toInt(),
            )
            renderWallpaper(
                preset = tintedPreset,
                width = width,
                height = height,
                includeRefractedGlassTile = false,
                includeDepthSampleClock = false,
            )
        }

        val out = base.copy(Bitmap.Config.ARGB_8888, true)
        if (out !== base) base.recycle()
        val canvas = Canvas(out)

        if (composition.scene.clockOverlay.enabled) {
            drawClockOverlay(canvas, composition.scene.clockOverlay, width.toFloat(), height.toFloat())
        }

        val visibleObjects = composition.objects.filter { it.visible }
        visibleObjects.forEach { obj ->
            refractGlassObjectIntoBitmap(out, obj, width, height)
        }

        return out
    }

    /**
     * Physically-inspired optical glass pass for static export/preview: refracts and disperses
     * the underlying wallpaper pixels per-pixel according to each [GlassObjectConfig]'s SDF,
     * refraction intensity, chromatic dispersion, Fresnel rim, and tint.
     */
    private fun refractGlassObjectIntoBitmap(
        bitmap: Bitmap,
        obj: GlassObjectConfig,
        w: Int,
        h: Int,
    ) {
        val srcPixels = IntArray(w * h)
        bitmap.getPixels(srcPixels, 0, w, 0, 0, w, h)
        val outPixels = srcPixels.copyOf()

        val cx = w * obj.posX.coerceIn(0.08f, 0.92f)
        val cy = h * obj.posY.coerceIn(0.08f, 0.92f)
        val rx = (w * 0.16f * obj.widthScale).coerceAtLeast(16f)
        val ry = (w * 0.16f * obj.heightScale).coerceAtLeast(16f)
        val rad = Math.toRadians(-obj.rotationDeg.toDouble())
        val cosR = cos(rad).toFloat()
        val sinR = sin(rad).toFloat()

        val maxR = max(rx, ry) * 1.45f
        val minX = max(0, (cx - maxR - 4).toInt())
        val maxX = min(w - 1, (cx + maxR + 4).toInt())
        val minY = max(0, (cy - maxR - 4).toInt())
        val maxY = min(h - 1, (cy + maxR + 4).toInt())

        val tintInt = obj.tintColorHex.toInt()
        val tintR = Color.red(tintInt) / 255f
        val tintG = Color.green(tintInt) / 255f
        val tintB = Color.blue(tintInt) / 255f
        val tintAlpha = (Color.alpha(tintInt) / 255f) * 0.22f
        val bevel = max(min(rx, ry) * 0.72f, 8f)
        val refractAmp = min(rx, ry) * 0.42f * obj.refractionIntensity.coerceIn(0f, 1.5f)
        val dispAmp = obj.chromaticDispersion.coerceIn(0f, 1.5f) * 0.16f
        val specAmp = obj.specularHighlight.coerceIn(0f, 1.5f)
        val coverAlpha = obj.transparency.coerceIn(0.10f, 1f)

        for (y in minY..maxY) {
            val dy = y - cy
            for (x in minX..maxX) {
                val dx = x - cx
                val lx = dx * cosR - dy * sinR
                val ly = dx * sinR + dy * cosR

                val sd = when (obj.shape) {
                    GlassShapeType.SPHERE, GlassShapeType.BUBBLE -> {
                        val r = min(rx, ry)
                        sqrt(lx * lx + ly * ly) - r
                    }
                    GlassShapeType.RING_TORUS -> {
                        val r = min(rx, ry) * 0.76f
                        abs(sqrt(lx * lx + ly * ly) - r) - r * 0.28f
                    }
                    GlassShapeType.CAPSULE -> {
                        val cr = min(rx, ry) * 0.58f
                        val qx = abs(lx) - rx * 1.15f + cr
                        val qy = abs(ly) - ry * 0.58f + cr
                        min(max(qx, qy), 0f) + sqrt(max(qx, 0f) * max(qx, 0f) + max(qy, 0f) * max(qy, 0f)) - cr
                    }
                    GlassShapeType.CUBE, GlassShapeType.CURVED_PANEL -> {
                        val cr = if (obj.shape == GlassShapeType.CURVED_PANEL) min(rx, ry) * 0.42f else min(rx, ry) * 0.18f
                        val qx = abs(lx) - rx + cr
                        val qy = abs(ly) - ry + cr
                        min(max(qx, qy), 0f) + sqrt(max(qx, 0f) * max(qx, 0f) + max(qy, 0f) * max(qy, 0f)) - cr
                    }
                    GlassShapeType.PRISM, GlassShapeType.CRYSTAL -> {
                        val nx = abs(lx) / rx
                        val ny = abs(ly) / ry
                        (nx + ny - 1f) * min(rx, ry) * 0.72f
                    }
                    GlassShapeType.LIQUID_BLOB -> {
                        val r = min(rx, ry) * (0.92f + 0.12f * sin(lx * 0.04f) * cos(ly * 0.04f))
                        sqrt(lx * lx + ly * ly) - r
                    }
                }
                if (sd > 2f) continue

                val edgeDist = max(-sd, 0f)
                val t = (1f - edgeDist / bevel).coerceIn(0f, 1f)
                val k = refractAmp * t.pow(2.8f)
                val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                val aimX = dx / len
                val aimY = dy / len

                val rPx = samplePixel(srcPixels, w, h, x - aimX * k * (1f + dispAmp), y - aimY * k * (1f + dispAmp))
                val gPx = samplePixel(srcPixels, w, h, x - aimX * k, y - aimY * k)
                val bPx = samplePixel(srcPixels, w, h, x - aimX * k * (1f - dispAmp), y - aimY * k * (1f - dispAmp))

                val rim = ((3.5f - edgeDist) / 3.5f).coerceIn(0f, 1f) * 0.52f * obj.edgeThickness.coerceIn(0.4f, 1.8f)
                val spec = t.pow(2.0f) * max(0f, -aimX * 0.6f - aimY * 0.8f) * 0.34f * specAmp

                val rGlass = (((rPx shr 16) and 0xFF) / 255f * (1f - tintAlpha) + tintR * tintAlpha + rim * 0.8f + spec).coerceIn(0f, 1f)
                val gGlass = (((gPx shr 8) and 0xFF) / 255f * (1f - tintAlpha) + tintG * tintAlpha + rim * 0.9f + spec).coerceIn(0f, 1f)
                val bGlass = ((bPx and 0xFF) / 255f * (1f - tintAlpha) + tintB * tintAlpha + rim + spec).coerceIn(0f, 1f)

                val cover = ((0.6f - sd / 2f).coerceIn(0f, 1f)) * coverAlpha
                val bg = srcPixels[y * w + x]
                val bgR = ((bg shr 16) and 0xFF) / 255f
                val bgG = ((bg shr 8) and 0xFF) / 255f
                val bgB = (bg and 0xFF) / 255f

                val finalR = ((bgR + (rGlass - bgR) * cover) * 255f).toInt().coerceIn(0, 255)
                val finalG = ((bgG + (gGlass - bgG) * cover) * 255f).toInt().coerceIn(0, 255)
                val finalB = ((bgB + (bGlass - bgB) * cover) * 255f).toInt().coerceIn(0, 255)
                outPixels[y * w + x] = (0xFF shl 24) or (finalR shl 16) or (finalG shl 8) or finalB
            }
        }
        bitmap.setPixels(outPixels, 0, w, 0, 0, w, h)
    }

    private fun loadBackgroundBitmap(
        context: Context,
        assetPath: String,
        targetW: Int,
        targetH: Int,
    ): Bitmap? {
        if (assetPath.isBlank()) return null
        return runCatching {
            if (assetPath.startsWith("content://") || assetPath.startsWith("file://")) {
                ImageSampling.decodeSampledBitmap(
                    resolver = context.contentResolver,
                    uri = Uri.parse(assetPath),
                    maxWidth = targetW,
                    maxHeight = targetH,
                )
            } else {
                context.assets.open(assetPath).use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
        }.getOrNull()
    }

    private fun drawDepthSampleClock(
        canvas: Canvas,
        preset: LiquidGlassWallpaperPreset,
        width: Float,
        height: Float,
    ) {
        val now = Date()
        val hh = SimpleDateFormat("HH", Locale.getDefault()).format(now)
        val mm = SimpleDateFormat("mm", Locale.getDefault()).format(now)
        val dateLabel = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(now).uppercase(Locale.getDefault())

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 248, 250, 252)
            textSize = width * 0.045f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        canvas.drawText(dateLabel, width * 0.5f, height * 0.14f, datePaint)

        val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = preset.clockColor
            textSize = width * 0.44f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = -0.05f
            if (preset.outlinedClock) {
                style = Paint.Style.STROKE
                strokeWidth = width * 0.009f
            }
        }
        canvas.drawText(hh, width * 0.5f, height * 0.38f, hourPaint)

        val minPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = preset.clockColor
            textSize = width * 0.44f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = -0.05f
            style = Paint.Style.STROKE
            strokeWidth = width * 0.009f
        }
        canvas.drawText(mm, width * 0.5f, height * 0.63f, minPaint)
    }

    private fun drawClockOverlay(
        canvas: Canvas,
        clock: ClockOverlayConfig,
        w: Float,
        h: Float,
    ) {
        val boxW = (w * 0.84f * clock.clockScale).coerceIn(w * 0.45f, w * 0.96f)
        val boxH = boxW * 0.5f
        val cx = w * clock.positionX.coerceIn(0.20f, 0.80f)
        val cy = h * clock.positionY.coerceIn(0.14f, 0.82f)
        canvas.save()
        canvas.translate(cx - boxW * 0.5f, cy - boxH * 0.5f)
        com.prismstudio.personalization.engine.wallpaper.ClockFaceCanvasRenderer.drawClock(
            canvas = canvas,
            width = boxW,
            height = boxH,
            clock = clock,
        )
        canvas.restore()
    }

    private fun drawGlassObjectLayer(
        canvas: Canvas,
        obj: GlassObjectConfig,
        w: Float,
        h: Float,
    ) {
        val cx = w * obj.posX.coerceIn(0.08f, 0.92f)
        val cy = h * obj.posY.coerceIn(0.08f, 0.92f)
        val rx = w * 0.16f * obj.widthScale
        val ry = w * 0.16f * obj.heightScale
        val alpha = (obj.transparency.coerceIn(0.15f, 1f) * 195).toInt()
        val primary = obj.tintColorHex.toInt()
        val secondary = obj.secondaryColorHex.toInt()

        canvas.save()
        canvas.rotate(obj.rotationDeg, cx, cy)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - rx, cy - ry, cx + rx, cy + ry,
                intArrayOf(
                    Color.argb(alpha, Color.red(primary), Color.green(primary), Color.blue(primary)),
                    Color.argb((alpha * 0.35f).toInt(), 255, 255, 255),
                    Color.argb(alpha, Color.red(secondary), Color.green(secondary), Color.blue(secondary)),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (3f * obj.edgeThickness).coerceIn(1.5f, 10f)
            color = Color.argb((obj.specularHighlight.coerceIn(0.2f, 1f) * 235).toInt(), 255, 255, 255)
        }

        when (obj.shape) {
            GlassShapeType.SPHERE, GlassShapeType.BUBBLE -> {
                val r = min(rx, ry)
                canvas.drawCircle(cx, cy, r, fillPaint)
                canvas.drawCircle(cx, cy, r, rimPaint)
            }
            GlassShapeType.RING_TORUS -> {
                val r = min(rx, ry)
                val ring = Paint(rimPaint).apply {
                    strokeWidth = r * 0.38f
                    shader = fillPaint.shader
                }
                canvas.drawCircle(cx, cy, r * 0.78f, ring)
                canvas.drawCircle(cx, cy, r * 0.96f, rimPaint)
            }
            GlassShapeType.CAPSULE -> {
                val rect = RectF(cx - rx * 1.25f, cy - ry * 0.65f, cx + rx * 1.25f, cy + ry * 0.65f)
                val cr = min(rect.width(), rect.height()) * 0.5f
                canvas.drawRoundRect(rect, cr, cr, fillPaint)
                canvas.drawRoundRect(rect, cr, cr, rimPaint)
            }
            GlassShapeType.CUBE, GlassShapeType.CURVED_PANEL -> {
                val rect = RectF(cx - rx, cy - ry, cx + rx, cy + ry)
                val cr = if (obj.shape == GlassShapeType.CURVED_PANEL) min(rx, ry) * 0.42f else min(rx, ry) * 0.16f
                canvas.drawRoundRect(rect, cr, cr, fillPaint)
                canvas.drawRoundRect(rect, cr, cr, rimPaint)
            }
            GlassShapeType.PRISM, GlassShapeType.CRYSTAL -> {
                val path = Path().apply {
                    moveTo(cx, cy - ry * 1.1f)
                    lineTo(cx + rx, cy + ry * 0.25f)
                    lineTo(cx, cy + ry * 1.05f)
                    lineTo(cx - rx, cy + ry * 0.25f)
                    close()
                }
                canvas.drawPath(path, fillPaint)
                canvas.drawPath(path, rimPaint)
            }
            GlassShapeType.LIQUID_BLOB -> {
                val path = Path().apply {
                    moveTo(cx, cy - ry)
                    cubicTo(cx + rx * 1.1f, cy - ry * 0.7f, cx + rx * 0.9f, cy + ry * 0.8f, cx, cy + ry * 0.95f)
                    cubicTo(cx - rx * 1.1f, cy + ry * 0.7f, cx - rx * 0.9f, cy - ry * 0.8f, cx, cy - ry)
                    close()
                }
                canvas.drawPath(path, fillPaint)
                canvas.drawPath(path, rimPaint)
            }
        }
        canvas.restore()
    }

    private fun drawForegroundSubject(
        canvas: Canvas,
        preset: LiquidGlassWallpaperPreset,
        w: Float,
        h: Float,
    ) {
        when (preset.subject) {
            ForegroundSubject.MOUNTAIN_PEAK -> {
                val backRidge = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * 0.56f)
                    lineTo(w * 0.34f, h * 0.42f)
                    lineTo(w * 0.62f, h * 0.52f)
                    lineTo(w, h * 0.44f)
                    lineTo(w, h)
                    close()
                }
                val backPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, h * 0.42f, 0f, h,
                        intArrayOf(
                            Color.argb(150, Color.red(preset.secondaryColor), Color.green(preset.secondaryColor), Color.blue(preset.secondaryColor)),
                            Color.rgb(6, 10, 16),
                        ),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawPath(backRidge, backPaint)

                val path = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * 0.68f)
                    lineTo(w * 0.28f, h * 0.53f)
                    lineTo(w * 0.50f, h * 0.62f)
                    lineTo(w * 0.75f, h * 0.47f)
                    lineTo(w, h * 0.66f)
                    lineTo(w, h)
                    close()
                }
                val mountainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, h * 0.47f, 0f, h,
                        intArrayOf(Color.rgb(18, 28, 36), Color.rgb(4, 7, 12)),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawPath(path, mountainPaint)

                val ridgeRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = w * 0.005f
                    color = preset.primaryColor
                    alpha = 180
                }
                canvas.drawPath(path, ridgeRim)
            }

            ForegroundSubject.ORBITAL_RING -> {
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = w * 0.07f
                    shader = LinearGradient(
                        w * 0.15f, h * 0.35f, w * 0.85f, h * 0.65f,
                        intArrayOf(preset.primaryColor, Color.WHITE, preset.secondaryColor),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawCircle(w * 0.5f, h * 0.52f, w * 0.28f, ringPaint)
            }

            ForegroundSubject.LIQUID_PRISM, ForegroundSubject.GLASS_MONOLITH -> {
                val slitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        w * 0.5f, h * 0.22f, w * 0.5f, h * 0.78f,
                        intArrayOf(Color.TRANSPARENT, preset.primaryColor, preset.secondaryColor, Color.TRANSPARENT),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(w * 0.485f, h * 0.22f, w * 0.515f, h * 0.78f, slitPaint)

                val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.5f, h * 0.5f, w * 0.42f,
                        Color.argb(95, Color.red(preset.primaryColor), Color.green(preset.primaryColor), Color.blue(preset.primaryColor)),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawCircle(w * 0.5f, h * 0.5f, w * 0.42f, beamPaint)
            }

            ForegroundSubject.SILK_RIBBONS -> {
                for (i in 0..3) {
                    val offset = i * h * 0.06f
                    val ribbon = Path().apply {
                        moveTo(-w * 0.1f, h * 0.62f + offset)
                        cubicTo(
                            w * 0.30f, h * 0.34f + offset,
                            w * 0.70f, h * 0.80f - offset,
                            w * 1.1f, h * 0.42f + offset * 0.5f,
                        )
                    }
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = w * (0.14f - i * 0.025f)
                        strokeCap = Paint.Cap.ROUND
                        shader = LinearGradient(
                            0f, h * 0.3f, w, h * 0.75f,
                            intArrayOf(preset.primaryColor, preset.secondaryColor),
                            null,
                            Shader.TileMode.CLAMP,
                        )
                        alpha = 150 - i * 25
                    }
                    canvas.drawPath(ribbon, p)
                }
            }

            ForegroundSubject.CITY_SKYLINE -> {
                val buildingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(7, 12, 22)
                }
                val towers = listOf(0.05f to 0.68f, 0.16f to 0.56f, 0.28f to 0.62f, 0.40f to 0.48f, 0.55f to 0.54f, 0.68f to 0.45f, 0.82f to 0.59f)
                towers.forEachIndexed { idx, (leftFrac, topFrac) ->
                    val bw = w * 0.13f
                    val x = w * leftFrac
                    val y = h * topFrac
                    canvas.drawRect(x, y, x + bw, h, buildingPaint)
                    val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (idx % 2 == 0) preset.primaryColor else preset.secondaryColor
                        alpha = 140
                        strokeWidth = 2.5f
                    }
                    canvas.drawLine(x, y, x + bw, y, rim)
                }
            }

            ForegroundSubject.BRUTALIST_ARCH -> {
                val archPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(24, 22, 20)
                }
                val outer = RectF(w * 0.18f, h * 0.30f, w * 0.82f, h)
                canvas.drawRoundRect(outer, w * 0.32f, w * 0.32f, archPaint)
                val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        w * 0.3f, h * 0.4f, w * 0.7f, h * 0.8f,
                        intArrayOf(preset.primaryColor, preset.bgBottomColor),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                val inner = RectF(w * 0.30f, h * 0.42f, w * 0.70f, h)
                canvas.drawRoundRect(inner, w * 0.20f, w * 0.20f, innerPaint)
            }

            ForegroundSubject.SOLAR_ECLIPSE -> {
                val corona = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.5f, h * 0.46f, w * 0.34f,
                        intArrayOf(Color.TRANSPARENT, preset.primaryColor, Color.TRANSPARENT),
                        floatArrayOf(0.58f, 0.68f, 1.0f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawCircle(w * 0.5f, h * 0.46f, w * 0.34f, corona)
                val moon = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
                canvas.drawCircle(w * 0.5f, h * 0.46f, w * 0.20f, moon)
            }

            ForegroundSubject.STAR_NEBULA -> {
                val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                for (i in 0 until 75) {
                    val sx = ((i * 73 + 19) % 100) / 100f * w
                    val sy = ((i * 137 + 41) % 100) / 100f * h
                    val sr = if (i % 5 == 0) w * 0.0045f else w * 0.002f
                    starPaint.alpha = 110 + (i * 23) % 145
                    canvas.drawCircle(sx, sy, sr, starPaint)
                }
            }

            ForegroundSubject.DOT_MATRIX -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                val cols = 16
                val rows = 28
                val dx = w / (cols + 1)
                val dy = h / (rows + 1)
                for (r in 1..rows) {
                    for (c in 1..cols) {
                        val wave = sin(c * 0.45f + r * 0.28f)
                        if (wave > 0.05f) {
                            dotPaint.color = if (wave > 0.65f) preset.secondaryColor else preset.primaryColor
                            dotPaint.alpha = (wave * 220).toInt().coerceIn(40, 230)
                            canvas.drawCircle(c * dx, r * dy, w * 0.0045f * wave, dotPaint)
                        }
                    }
                }
            }

            ForegroundSubject.FJORD_HORIZON -> {
                val horizonY = h * 0.58f
                val waterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, horizonY, 0f, h,
                        intArrayOf(
                            Color.argb(120, Color.red(preset.primaryColor), Color.green(preset.primaryColor), Color.blue(preset.primaryColor)),
                            preset.bgBottomColor,
                        ),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, horizonY, w, h, waterPaint)
                val cliffLeft = Path().apply {
                    moveTo(0f, horizonY)
                    lineTo(0f, h * 0.42f)
                    lineTo(w * 0.44f, horizonY)
                    close()
                }
                val cliffRight = Path().apply {
                    moveTo(w, horizonY)
                    lineTo(w, h * 0.36f)
                    lineTo(w * 0.52f, horizonY)
                    close()
                }
                val cliffPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(8, 14, 24) }
                canvas.drawPath(cliffLeft, cliffPaint)
                canvas.drawPath(cliffRight, cliffPaint)
            }

            ForegroundSubject.FACETED_CRYSTAL -> {
                val cx = w * 0.5f
                val cy = h * 0.52f
                val r = w * 0.30f
                val shard1 = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + r * 0.72f, cy - r * 0.1f)
                    lineTo(cx, cy + r * 0.95f)
                    lineTo(cx - r * 0.72f, cy - r * 0.1f)
                    close()
                }
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        cx - r, cy - r, cx + r, cy + r,
                        intArrayOf(preset.primaryColor, Color.rgb(12, 16, 30), preset.secondaryColor),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                    alpha = 200
                }
                canvas.drawPath(shard1, fill)
                val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = w * 0.005f
                    color = Color.argb(190, 255, 255, 255)
                }
                canvas.drawPath(shard1, edge)
                canvas.drawLine(cx, cy - r, cx, cy + r * 0.95f, edge)
            }
        }
    }

    fun applyOpticalGlassTile(src: Bitmap, look: LiquidGlassLook): Bitmap {
        val w = src.width
        val h = src.height
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val srcPixels = IntArray(w * h)
        val outPixels = IntArray(w * h)
        src.getPixels(srcPixels, 0, w, 0, 0, w, h)
        srcPixels.copyInto(outPixels)

        val cx = w * 0.5f
        val cy = h * 0.52f
        val halfSide = min(w, h) * 0.33f
        val cornerR = halfSide * 0.46f
        val bevel = if (look == LiquidGlassLook.PRISM) halfSide * 0.64f else halfSide * 0.38f
        val refract = when (look) {
            LiquidGlassLook.PRISM -> halfSide * 0.65f
            LiquidGlassLook.FROST -> 0f
            else -> halfSide * 0.40f
        }
        val curve = if (look == LiquidGlassLook.PRISM) 3.593f else 3.53f
        val dispR = when (look) {
            LiquidGlassLook.PRISM -> 1.094f
            LiquidGlassLook.CRYSTAL -> 1.0078f
            else -> 1.0f
        }
        val dispG = 1.0f
        val dispB = when (look) {
            LiquidGlassLook.PRISM -> 0.9055f
            LiquidGlassLook.CRYSTAL -> 0.992f
            else -> 1.0f
        }

        val minX = max(0, (cx - halfSide - 4).toInt())
        val maxX = min(w - 1, (cx + halfSide + 4).toInt())
        val minY = max(0, (cy - halfSide - 4).toInt())
        val maxY = min(h - 1, (cy + halfSide + 4).toInt())

        for (y in minY..maxY) {
            val ry = y - cy
            for (x in minX..maxX) {
                val rx = x - cx
                val qx = abs(rx) - halfSide + cornerR
                val qy = abs(ry) - halfSide + cornerR
                val sd = min(max(qx, qy), 0f) + sqrt(max(qx, 0f) * max(qx, 0f) + max(qy, 0f) * max(qy, 0f)) - cornerR
                if (sd > 1.5f) continue

                val edgeDist = max(-sd, 0f)
                val t = (1f - edgeDist / bevel).coerceIn(0f, 1f)
                val k = refract * t.pow(curve)

                val len = sqrt(rx * rx + ry * ry).coerceAtLeast(1f)
                val aimX = rx / len
                val aimY = ry / len

                val rPx = samplePixel(srcPixels, w, h, x - aimX * k * dispR, y - aimY * k * dispR)
                val gPx = samplePixel(srcPixels, w, h, x - aimX * k * dispG, y - aimY * k * dispG)
                val bPx = samplePixel(srcPixels, w, h, x - aimX * k * dispB, y - aimY * k * dispB)

                val rim = ((3.5f - edgeDist) / 3.5f).coerceIn(0f, 1f) * 0.55f
                val spec = t.pow(2.0f) * max(0f, -aimX * 0.6f - aimY * 0.8f) * 0.28f

                val rOut = (((rPx shr 16) and 0xFF) / 255f + rim * 0.65f + spec).coerceIn(0f, 1f)
                val gOut = (((gPx shr 8) and 0xFF) / 255f + rim * 0.88f + spec).coerceIn(0f, 1f)
                val bOut = ((bPx and 0xFF) / 255f + rim + spec).coerceIn(0f, 1f)

                val cover = (0.5f - sd / 1.5f).coerceIn(0f, 1f)
                val bg = srcPixels[y * w + x]
                val bgR = ((bg shr 16) and 0xFF) / 255f
                val bgG = ((bg shr 8) and 0xFF) / 255f
                val bgB = (bg and 0xFF) / 255f

                val finalR = ((bgR + (rOut - bgR) * cover) * 255f).toInt().coerceIn(0, 255)
                val finalG = ((bgG + (gOut - bgG) * cover) * 255f).toInt().coerceIn(0, 255)
                val finalB = ((bgB + (bOut - bgB) * cover) * 255f).toInt().coerceIn(0, 255)
                outPixels[y * w + x] = (0xFF shl 24) or (finalR shl 16) or (finalG shl 8) or finalB
            }
        }

        out.setPixels(outPixels, 0, w, 0, 0, w, h)
        return out
    }

    private fun samplePixel(pixels: IntArray, w: Int, h: Int, fx: Float, fy: Float): Int {
        val ix = fx.toInt().coerceIn(0, w - 1)
        val iy = fy.toInt().coerceIn(0, h - 1)
        return pixels[iy * w + ix]
    }

    suspend fun applyWallpaper(
        context: Context,
        preset: LiquidGlassWallpaperPreset,
        flags: Int,
        includeRefractedGlassTile: Boolean = false,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = renderWallpaper(
                preset = preset,
                width = 1080,
                height = 2340,
                includeRefractedGlassTile = includeRefractedGlassTile,
            )
            val manager = WallpaperManager.getInstance(context)
            manager.setBitmap(bitmap, null, true, flags)
            bitmap.recycle()
        }
    }

    suspend fun applyCompositionWallpaper(
        context: Context,
        preset: LiquidGlassWallpaperPreset,
        composition: LiveCompositionConfig,
        flags: Int,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = renderCompositionBitmap(
                context = context,
                preset = preset,
                composition = composition,
                width = 1080,
                height = 2340,
            )
            val manager = WallpaperManager.getInstance(context)
            manager.setBitmap(bitmap, null, true, flags)
            bitmap.recycle()
        }
    }

    suspend fun applySystemImageWallpaper(
        context: Context,
        imageUri: Uri,
        withLiquidGlassOverlay: Boolean,
        flags: Int,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val decoded = ImageSampling.decodeSampledBitmap(
                resolver = context.contentResolver,
                uri = imageUri,
                maxWidth = 2160,
                maxHeight = 2340,
            )

            val targetBitmap = if (withLiquidGlassOverlay) {
                val glassed = applyOpticalGlassTile(decoded, LiquidGlassLook.PRISM)
                decoded.recycle()
                glassed
            } else {
                decoded
            }

            val manager = WallpaperManager.getInstance(context)
            manager.setBitmap(targetBitmap, null, true, flags)
            targetBitmap.recycle()
        }
    }

    fun launchLiveWallpaperPicker(context: Context) {
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(context.packageName, "com.prismstudio.personalization.wallpaper.VyoraLiveWallpaperService"),
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
