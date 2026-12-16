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
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import com.prismstudio.personalization.core.common.ImageSampling
import com.prismstudio.personalization.core.model.LiquidGlassLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

enum class WallpaperCategory(val title: String) {
    DEPTH_CLOCK("Depth & Clock"),
    LIQUID_GLASS("Liquid Glass"),
}

enum class ForegroundSubject {
    LIQUID_PRISM,
    MOUNTAIN_PEAK,
    ORBITAL_RING,
    GLASS_MONOLITH,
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
)

object LiquidGlassWallpaperEngine {

    val presets: List<LiquidGlassWallpaperPreset> = listOf(
        LiquidGlassWallpaperPreset(
            id = "ai-aurora-titanium",
            title = "Aurora Titanium",
            subtitle = "iOS 3D dunes • Refracted Liquid Glass Clock",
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
        ),
        LiquidGlassWallpaperPreset(
            id = "ai-obsidian-waves",
            title = "Obsidian Waves",
            subtitle = "3D spatial waves • Emerald & Gold ribbons",
            category = WallpaperCategory.DEPTH_CLOCK,
            look = LiquidGlassLook.PRISM,
            primaryColor = Color.rgb(52, 211, 153),
            secondaryColor = Color.rgb(250, 204, 21),
            bgTopColor = Color.rgb(6, 12, 16),
            bgBottomColor = Color.rgb(2, 4, 6),
            clockColor = Color.rgb(241, 245, 249),
            outlinedClock = true,
            subject = ForegroundSubject.MOUNTAIN_PEAK,
            backgroundAssetPath = "wallpapers/obsidian_waves.jpg",
        ),
        LiquidGlassWallpaperPreset(
            id = "ai-cyber-prism",
            title = "Cyber Prism 3D",
            subtitle = "Crystalline monoliths • Ray-traced spheres",
            category = WallpaperCategory.LIQUID_GLASS,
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
            subtitle = "Stylized 3D Hero • Volumetric holographic cape",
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
        ),
        LiquidGlassWallpaperPreset(
            id = "depth-skyline",
            title = "Skyline Depth",
            subtitle = "Outlined numerals • Layered Liquid Prism",
            category = WallpaperCategory.DEPTH_CLOCK,
            look = LiquidGlassLook.CRYSTAL,
            primaryColor = Color.rgb(103, 232, 249),
            secondaryColor = Color.rgb(250, 204, 21),
            bgTopColor = Color.rgb(18, 38, 68),
            bgBottomColor = Color.rgb(7, 13, 26),
            clockColor = Color.rgb(248, 250, 252),
            outlinedClock = true,
            subject = ForegroundSubject.LIQUID_PRISM,
        ),
        LiquidGlassWallpaperPreset(
            id = "depth-neon-peak",
            title = "Neon Peak",
            subtitle = "Vibrant lime & outline • Depth mountain",
            category = WallpaperCategory.DEPTH_CLOCK,
            look = LiquidGlassLook.PRISM,
            primaryColor = Color.rgb(163, 230, 53),
            secondaryColor = Color.rgb(16, 185, 129),
            bgTopColor = Color.rgb(8, 32, 24),
            bgBottomColor = Color.rgb(2, 8, 6),
            clockColor = Color.rgb(190, 242, 100),
            outlinedClock = false,
            subject = ForegroundSubject.MOUNTAIN_PEAK,
        ),
        LiquidGlassWallpaperPreset(
            id = "depth-solar-eclipse",
            title = "Solar Eclipse",
            subtitle = "Warm amber depth • Orbital glass ring",
            category = WallpaperCategory.DEPTH_CLOCK,
            look = LiquidGlassLook.DOME,
            primaryColor = Color.rgb(251, 146, 60),
            secondaryColor = Color.rgb(250, 204, 21),
            bgTopColor = Color.rgb(36, 18, 12),
            bgBottomColor = Color.rgb(5, 3, 2),
            clockColor = Color.rgb(253, 186, 116),
            outlinedClock = true,
            subject = ForegroundSubject.ORBITAL_RING,
        ),
        LiquidGlassWallpaperPreset(
            id = "glass-prism-obsidian",
            title = "Prism Obsidian",
            subtitle = "Chromatic dispersion • 9:16 AMOLED",
            category = WallpaperCategory.LIQUID_GLASS,
            look = LiquidGlassLook.PRISM,
            primaryColor = Color.rgb(103, 232, 249),
            secondaryColor = Color.rgb(168, 85, 247),
            bgTopColor = Color.rgb(7, 10, 20),
            bgBottomColor = Color.rgb(2, 3, 7),
            clockColor = Color.rgb(224, 242, 254),
            outlinedClock = false,
            subject = ForegroundSubject.GLASS_MONOLITH,
        ),
        LiquidGlassWallpaperPreset(
            id = "glass-dome-nebula",
            title = "Deep Dome",
            subtitle = "Refracted rim • Soft core",
            category = WallpaperCategory.LIQUID_GLASS,
            look = LiquidGlassLook.DOME,
            primaryColor = Color.rgb(56, 189, 248),
            secondaryColor = Color.rgb(236, 72, 153),
            bgTopColor = Color.rgb(24, 10, 38),
            bgBottomColor = Color.rgb(5, 3, 10),
            clockColor = Color.rgb(244, 114, 182),
            outlinedClock = true,
            subject = ForegroundSubject.LIQUID_PRISM,
        ),
        LiquidGlassWallpaperPreset(
            id = "glass-crystal-emerald",
            title = "Clear Crystal",
            subtitle = "62% true center • Squeezed rim",
            category = WallpaperCategory.LIQUID_GLASS,
            look = LiquidGlassLook.CRYSTAL,
            primaryColor = Color.rgb(52, 211, 153),
            secondaryColor = Color.rgb(59, 130, 246),
            bgTopColor = Color.rgb(6, 26, 28),
            bgBottomColor = Color.rgb(2, 7, 10),
            clockColor = Color.rgb(167, 243, 208),
            outlinedClock = false,
            subject = ForegroundSubject.ORBITAL_RING,
        ),
    )

    fun renderWallpaper(
        preset: LiquidGlassWallpaperPreset,
        width: Int = 1080,
        height: Int = 2340,
        includeRefractedGlassTile: Boolean = true,
    ): Bitmap {
        val base = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(base)

        // Rich atmospheric gradient sky/backdrop
        val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                preset.bgTopColor,
                preset.bgBottomColor,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), skyPaint)

        val bloom1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.25f, height * 0.28f, width * 0.85f,
                preset.primaryColor, Color.TRANSPARENT, Shader.TileMode.CLAMP,
            )
            alpha = 160
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bloom1)

        val bloom2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.78f, height * 0.70f, width * 0.85f,
                preset.secondaryColor, Color.TRANSPARENT, Shader.TileMode.CLAMP,
            )
            alpha = 145
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bloom2)

        // Depth-layered giant stacked clock (sits BEHIND the foreground subject)
        if (preset.category == WallpaperCategory.DEPTH_CLOCK) {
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

        // Foreground subject occluding the middle of the clock (creating genuine depth layering)
        drawForegroundSubject(canvas, preset, width.toFloat(), height.toFloat())

        if (!includeRefractedGlassTile) return base
        val refracted = applyOpticalGlassTile(base, preset.look)
        base.recycle()
        return refracted
    }

    private fun drawForegroundSubject(
        canvas: Canvas,
        preset: LiquidGlassWallpaperPreset,
        w: Float,
        h: Float,
    ) {
        when (preset.subject) {
            ForegroundSubject.MOUNTAIN_PEAK -> {
                val path = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * 0.66f)
                    lineTo(w * 0.28f, h * 0.50f)
                    lineTo(w * 0.48f, h * 0.58f)
                    lineTo(w * 0.72f, h * 0.43f)
                    lineTo(w, h * 0.64f)
                    lineTo(w, h)
                    close()
                }
                val mountainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, h * 0.43f, 0f, h,
                        intArrayOf(Color.rgb(18, 28, 36), Color.rgb(4, 7, 12)),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawPath(path, mountainPaint)

                val ridgeRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = w * 0.006f
                    color = preset.primaryColor
                    alpha = 190
                }
                canvas.drawPath(path, ridgeRim)
            }

            ForegroundSubject.ORBITAL_RING -> {
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = w * 0.075f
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
                val prismPath = Path().apply {
                    moveTo(w * 0.5f, h * 0.36f)
                    lineTo(w * 0.80f, h * 0.66f)
                    lineTo(w * 0.20f, h * 0.66f)
                    close()
                }
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        w * 0.25f, h * 0.36f, w * 0.75f, h * 0.66f,
                        intArrayOf(
                            Color.argb(190, Color.red(preset.primaryColor), Color.green(preset.primaryColor), Color.blue(preset.primaryColor)),
                            Color.argb(210, 14, 18, 30),
                            Color.argb(190, Color.red(preset.secondaryColor), Color.green(preset.secondaryColor), Color.blue(preset.secondaryColor)),
                        ),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawPath(prismPath, fill)

                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = w * 0.008f
                    color = Color.argb(220, 255, 255, 255)
                }
                canvas.drawPath(prismPath, stroke)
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
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = renderWallpaper(preset, width = 1080, height = 2340, includeRefractedGlassTile = true)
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
