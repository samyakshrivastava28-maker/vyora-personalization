package com.prismstudio.personalization.engine.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import com.prismstudio.personalization.core.model.BatteryWidgetState
import com.prismstudio.personalization.core.model.LiquidGlassLook
import com.prismstudio.personalization.core.model.WeatherSnapshot
import com.prismstudio.personalization.core.model.WidgetConfig
import com.prismstudio.personalization.core.model.WidgetSurfaceStyle
import com.prismstudio.personalization.core.model.WidgetTextAlignment
import com.prismstudio.personalization.core.model.WidgetType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Shared Canvas/Bitmap renderer used identically by both home-screen AppWidgetProviders
 * (RemoteViews) and the in-app Widget Visual Editor preview.
 */
object WidgetBitmapRenderer {

    fun computeTargetSizePx(widthDp: Int, heightDp: Int, density: Float = 2.5f): Pair<Int, Int> {
        val rawW = (widthDp.coerceAtLeast(110) * density).toInt()
        val rawH = (heightDp.coerceAtLeast(110) * density).toInt()
        val maxDim = 960
        val scale = if (maxOf(rawW, rawH) > maxDim) maxDim.toFloat() / maxOf(rawW, rawH) else 1f
        return (rawW * scale).toInt().coerceIn(220, maxDim) to
            (rawH * scale).toInt().coerceIn(220, maxDim)
    }

    /**
     * Renders the widget surface (Normal, Liquid Glass, Gradient, AMOLED, Transparent, Solid).
     * When [includeDynamicContent] is true, draws the full preview content (for Editor / Analog /
     * Battery / Weather / Calendar). When false, draws only the styled backdrop for RemoteViews
     * layouts that overlay native Android TextClock views.
     */
    fun render(
        config: WidgetConfig,
        widthPx: Int,
        heightPx: Int,
        includeDynamicContent: Boolean = true,
        batteryState: BatteryWidgetState = BatteryWidgetState(),
        weather: WeatherSnapshot? = null,
        cryptoItems: List<Triple<String, Double, Double>> = emptyList(),
        dailyQuote: String = "Design with light, build with precision.",
        nowMillis: Long = System.currentTimeMillis(),
    ): Bitmap {
        val w = widthPx.coerceIn(160, 960)
        val h = heightPx.coerceIn(160, 960)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        drawSurfaceBackdrop(canvas, config, w.toFloat(), h.toFloat())

        if (!includeDynamicContent) {
            return bitmap
        }

        when (config.resolvedWidgetType()) {
            WidgetType.CLOCK_DIGITAL -> drawDigitalClockPreview(canvas, config, w.toFloat(), h.toFloat(), nowMillis)
            WidgetType.CLOCK_ANALOG -> drawAnalogClock(canvas, config, w.toFloat(), h.toFloat(), nowMillis)
            WidgetType.BATTERY -> drawBatteryWidget(canvas, config, w.toFloat(), h.toFloat(), batteryState)
            WidgetType.CALENDAR -> drawCalendarWidget(canvas, config, w.toFloat(), h.toFloat(), nowMillis)
            WidgetType.WEATHER -> drawWeatherWidget(canvas, config, w.toFloat(), h.toFloat(), weather)
            WidgetType.CRYPTO_TICKER -> drawCryptoWidget(canvas, config, w.toFloat(), h.toFloat(), cryptoItems)
            WidgetType.DAILY_QUOTE -> drawQuoteWidget(canvas, config, w.toFloat(), h.toFloat(), dailyQuote)
        }
        return bitmap
    }

    private fun drawSurfaceBackdrop(canvas: Canvas, config: WidgetConfig, w: Float, h: Float) {
        val pad = (config.paddingDp * 0.25f).coerceIn(2f, 16f)
        val rect = RectF(pad, pad, w - pad, h - pad)
        val radius = (config.cornerRadiusDp * (min(w, h) / 180f)).coerceIn(12f, min(w, h) * 0.45f)
        val alpha = (config.backdropOpacity.coerceIn(0f, 1f) * 255).toInt()
        val bgColor = config.backgroundColorHex.toInt()
        val accent = config.accentColorHex.toInt()
        val primary = config.primaryColorHex.toInt()

        when (config.surfaceStyle) {
            WidgetSurfaceStyle.TRANSPARENT -> {
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                    color = Color.argb(90, Color.red(primary), Color.green(primary), Color.blue(primary))
                }
                canvas.drawRoundRect(rect, radius, radius, border)
            }

            WidgetSurfaceStyle.AMOLED -> {
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(alpha, 0, 0, 0)
                }
                canvas.drawRoundRect(rect, radius, radius, fill)
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                    color = Color.argb(70, 255, 255, 255)
                }
                canvas.drawRoundRect(rect, radius, radius, border)
            }

            WidgetSurfaceStyle.SOLID, WidgetSurfaceStyle.NORMAL -> {
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(
                        alpha,
                        Color.red(bgColor),
                        Color.green(bgColor),
                        Color.blue(bgColor),
                    )
                }
                canvas.drawRoundRect(rect, radius, radius, fill)
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                    color = Color.argb(55, 255, 255, 255)
                }
                canvas.drawRoundRect(rect, radius, radius, border)
            }

            WidgetSurfaceStyle.GRADIENT -> {
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, w, h,
                        intArrayOf(
                            Color.argb(alpha, Color.red(bgColor), Color.green(bgColor), Color.blue(bgColor)),
                            Color.argb((alpha * 0.85f).toInt(), Color.red(accent), Color.green(accent), Color.blue(accent)),
                        ),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRoundRect(rect, radius, radius, fill)
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    color = Color.argb(120, 255, 255, 255)
                }
                canvas.drawRoundRect(rect, radius, radius, border)
            }

            WidgetSurfaceStyle.LIQUID_GLASS -> {
                val saveCount = canvas.save()
                val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
                canvas.clipPath(clipPath)

                // 1. Crystal-clear translucent optical glass core (minimal center haze, crisp specular edge)
                val coreAlpha = (alpha * 0.24f).toInt().coerceIn(14, 110)
                val base = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, w, h,
                        intArrayOf(
                            Color.argb((coreAlpha * 1.45f).toInt().coerceAtMost(150), 235, 245, 255),
                            Color.argb((coreAlpha * 0.55f).toInt(), Color.red(bgColor), Color.green(bgColor), Color.blue(bgColor)),
                            Color.argb((coreAlpha * 1.15f).toInt().coerceAtMost(135), 14, 22, 38),
                        ),
                        floatArrayOf(0f, 0.46f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRoundRect(rect, radius, radius, base)

                // 2. Diagonal internal light-scattering band (refraction across curved glass thickness)
                val scatterStrength = (0.35f + config.blurIntensity.coerceIn(0f, 1f) * 0.65f)
                val scatterBand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                    shader = LinearGradient(
                        0f, h * 0.10f, w * 0.85f, h * 0.90f,
                        intArrayOf(
                            Color.TRANSPARENT,
                            Color.argb((68 * scatterStrength).toInt().coerceAtMost(140), 255, 255, 255),
                            Color.argb((54 * scatterStrength).toInt().coerceAtMost(120), Color.red(accent), Color.green(accent), Color.blue(accent)),
                            Color.TRANSPARENT,
                        ),
                        floatArrayOf(0.05f, 0.36f, 0.58f, 0.92f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRoundRect(rect, radius, radius, scatterBand)

                // 3. Multi-lobe volumetric caustic focus (top-left entry + bottom-right exit scatter)
                val glowAlpha = (95 * scatterStrength).toInt().coerceAtMost(160)
                val entryScatter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                    shader = RadialGradient(
                        w * 0.18f, h * 0.16f, maxOf(w, h) * 0.55f,
                        intArrayOf(
                            Color.argb(glowAlpha, 255, 255, 255),
                            Color.argb((glowAlpha * 0.65f).toInt(), Color.red(accent), Color.green(accent), Color.blue(accent)),
                            Color.TRANSPARENT,
                        ),
                        floatArrayOf(0f, 0.42f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRoundRect(rect, radius, radius, entryScatter)

                val exitCaustic = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                    shader = RadialGradient(
                        w * 0.82f, h * 0.84f, maxOf(w, h) * 0.48f,
                        intArrayOf(
                            Color.argb((glowAlpha * 0.80f).toInt(), Color.red(primary), Color.green(primary), Color.blue(primary)),
                            Color.argb((glowAlpha * 0.40f).toInt(), 168, 85, 247),
                            Color.TRANSPARENT,
                        ),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRoundRect(rect, radius, radius, exitCaustic)

                // 4. Recessed inner bevel shadow for physical 3D glass thickness
                val innerBevelRect = RectF(rect.left + 3f, rect.top + 3f, rect.right - 3f, rect.bottom - 3f)
                val innerBevel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 5f
                    color = Color.argb(46, 8, 12, 24)
                }
                canvas.drawRoundRect(innerBevelRect, (radius - 3f).coerceAtLeast(8f), (radius - 3f).coerceAtLeast(8f), innerBevel)

                canvas.restoreToCount(saveCount)

                // 5. Fresnel SweepGradient specular rim (catches light on top-left & bottom-right corners)
                val rimStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = if (config.stylePreset == LiquidGlassLook.PRISM) 4.2f else 3.2f
                    shader = SweepGradient(
                        w * 0.5f, h * 0.5f,
                        intArrayOf(
                            Color.argb(210, 255, 255, 255),
                            Color.argb(145, Color.red(accent), Color.green(accent), Color.blue(accent)),
                            Color.argb(45, 255, 255, 255),
                            Color.argb(220, 255, 255, 255),
                            Color.argb(165, 168, 85, 247),
                            Color.argb(55, 255, 255, 255),
                            Color.argb(210, 255, 255, 255),
                        ),
                        null,
                    )
                }
                canvas.drawRoundRect(rect, radius, radius, rimStroke)
            }
        }
    }

    private fun resolveTypeface(config: WidgetConfig): Typeface {
        val base = when (config.fontFamily.uppercase(Locale.US)) {
            "SERIF" -> Typeface.SERIF
            "MONO" -> Typeface.MONOSPACE
            else -> Typeface.SANS_SERIF
        }
        val style = if (config.fontWeight >= 600) Typeface.BOLD else Typeface.NORMAL
        return Typeface.create(base, style)
    }

    private fun resolveAlign(alignment: WidgetTextAlignment, w: Float, pad: Float): Pair<Paint.Align, Float> =
        when (alignment) {
            WidgetTextAlignment.START -> Paint.Align.LEFT to pad
            WidgetTextAlignment.CENTER -> Paint.Align.CENTER to (w * 0.5f)
            WidgetTextAlignment.END -> Paint.Align.RIGHT to (w - pad)
        }

    private fun drawDigitalClockPreview(canvas: Canvas, config: WidgetConfig, w: Float, h: Float, nowMillis: Long) {
        val now = Date(nowMillis)
        val pattern = when {
            config.clockFormat.name == "HOUR_12" && config.showSeconds -> "hh:mm:ss a"
            config.clockFormat.name == "HOUR_12" -> "hh:mm a"
            config.showSeconds -> "HH:mm:ss"
            else -> "HH:mm"
        }
        val timeText = SimpleDateFormat(pattern, Locale.getDefault()).format(now)
        val dateText = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now).uppercase(Locale.getDefault())
        val pad = (config.paddingDp * (w / 320f)).coerceIn(20f, 64f)
        val (align, xPos) = resolveAlign(config.textAlignment, w, pad)

        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.primaryColorHex.toInt()
            textSize = (h * 0.34f * config.typographyScale).coerceIn(28f, h * 0.48f)
            textAlign = align
            typeface = resolveTypeface(config)
        }
        val yTime = if (config.showDate) h * 0.52f else h * 0.60f
        canvas.drawText(timeText, xPos, yTime, timePaint)

        if (config.showDate) {
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = config.accentColorHex.toInt()
                textSize = (h * 0.11f * config.typographyScale).coerceIn(14f, 34f)
                textAlign = align
                typeface = resolveTypeface(config)
                letterSpacing = 0.08f
            }
            canvas.drawText(dateText, xPos, yTime + (h * 0.17f), datePaint)
        }

        val label = config.customLabel.ifBlank { "VYORA • S WEB HUB" }
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 148, 163, 184)
            textSize = (h * 0.075f).coerceIn(11f, 24f)
            textAlign = align
            letterSpacing = 0.12f
        }
        canvas.drawText(label, xPos, h - pad * 0.7f, tagPaint)
    }

    private fun drawAnalogClock(canvas: Canvas, config: WidgetConfig, w: Float, h: Float, nowMillis: Long) {
        val cx = w * 0.5f
        val cy = h * 0.5f
        val radius = min(w, h) * 0.38f
        val accent = config.accentColorHex.toInt()
        val primary = config.primaryColorHex.toInt()

        val dialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(130, Color.red(primary), Color.green(primary), Color.blue(primary))
        }
        canvas.drawCircle(cx, cy, radius, dialPaint)

        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 3f
            color = accent
        }
        for (i in 0 until 12) {
            val angle = Math.toRadians((i * 30 - 90).toDouble())
            val inner = if (i % 3 == 0) radius * 0.80f else radius * 0.88f
            canvas.drawLine(
                cx + (cos(angle) * inner).toFloat(),
                cy + (sin(angle) * inner).toFloat(),
                cx + (cos(angle) * radius * 0.96f).toFloat(),
                cy + (sin(angle) * radius * 0.96f).toFloat(),
                tickPaint,
            )
        }

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR)
        val minute = cal.get(Calendar.MINUTE)
        val second = cal.get(Calendar.SECOND)

        val hourAngle = Math.toRadians(((hour + minute / 60.0) * 30.0) - 90.0)
        val minAngle = Math.toRadians((minute * 6.0) - 90.0)

        val hourHand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primary
            strokeWidth = 8f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(
            cx,
            cy,
            cx + (cos(hourAngle) * radius * 0.52f).toFloat(),
            cy + (sin(hourAngle) * radius * 0.52f).toFloat(),
            hourHand,
        )

        val minHand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(
            cx,
            cy,
            cx + (cos(minAngle) * radius * 0.74f).toFloat(),
            cy + (sin(minAngle) * radius * 0.74f).toFloat(),
            minHand,
        )

        if (config.showSeconds) {
            val secAngle = Math.toRadians((second * 6.0) - 90.0)
            val secHand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(250, 204, 21)
                strokeWidth = 2.5f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(
                cx,
                cy,
                cx + (cos(secAngle) * radius * 0.82f).toFloat(),
                cy + (sin(secAngle) * radius * 0.82f).toFloat(),
                secHand,
            )
        }

        val centerDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primary }
        canvas.drawCircle(cx, cy, 7f, centerDot)
    }

    private fun drawBatteryWidget(
        canvas: Canvas,
        config: WidgetConfig,
        w: Float,
        h: Float,
        state: BatteryWidgetState,
    ) {
        val cx = w * 0.5f
        val cy = h * 0.5f
        val ringR = min(w, h) * 0.36f
        val arcRect = RectF(cx - ringR, cy - ringR, cx + ringR, cy + ringR)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = min(w, h) * 0.055f
            color = Color.argb(45, 255, 255, 255)
        }
        canvas.drawArc(arcRect, 0f, 360f, false, trackPaint)

        val lowThresholdColor = if (state.levelPercent <= 20 && !state.isCharging) {
            Color.rgb(248, 113, 113)
        } else {
            config.accentColorHex.toInt()
        }

        val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = min(w, h) * 0.055f
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(Color.rgb(250, 204, 21), lowThresholdColor),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawArc(arcRect, -90f, 360f * (state.levelPercent.coerceIn(0, 100) / 100f), false, progressPaint)

        val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.primaryColorHex.toInt()
            textSize = min(w, h) * 0.20f * config.typographyScale
            textAlign = Paint.Align.CENTER
            typeface = resolveTypeface(config)
        }
        canvas.drawText("${state.levelPercent}%", cx, cy + (min(w, h) * 0.05f), pctPaint)

        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(250, 204, 21)
            textSize = min(w, h) * 0.075f
            textAlign = Paint.Align.CENTER
            typeface = resolveTypeface(config)
        }
        canvas.drawText(state.statusText, cx, cy + (min(w, h) * 0.16f), statusPaint)
    }

    private fun drawCalendarWidget(canvas: Canvas, config: WidgetConfig, w: Float, h: Float, nowMillis: Long) {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val monthTitle = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(nowMillis)).uppercase(Locale.getDefault())
        val today = cal.get(Calendar.DAY_OF_MONTH)
        val pad = w * 0.08f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.accentColorHex.toInt()
            textSize = (h * 0.12f).coerceIn(16f, 34f)
            typeface = resolveTypeface(config)
            letterSpacing = 0.08f
        }
        canvas.drawText(monthTitle, pad, pad + titlePaint.textSize, titlePaint)

        val days = listOf("S", "M", "T", "W", "T", "F", "S")
        val colW = (w - pad * 2) / 7f
        val headerY = pad + titlePaint.textSize + h * 0.12f
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 156, 163, 175)
            textSize = (h * 0.075f).coerceIn(12f, 22f)
            textAlign = Paint.Align.CENTER
        }
        days.forEachIndexed { idx, d ->
            canvas.drawText(d, pad + colW * (idx + 0.5f), headerY, headerPaint)
        }

        val tempCal = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        val firstDow = tempCal.get(Calendar.DAY_OF_WEEK) - 1
        val maxDays = tempCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val rowH = (h - headerY - pad) / 5.5f
        val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = (h * 0.08f).coerceIn(13f, 24f)
            textAlign = Paint.Align.CENTER
        }
        val todayPill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.accentColorHex.toInt()
        }

        for (day in 1..maxDays) {
            val cell = firstDow + (day - 1)
            val col = cell % 7
            val row = cell / 7
            if (row > 4) break
            val cx = pad + colW * (col + 0.5f)
            val cy = headerY + rowH * (row + 1)
            if (day == today) {
                canvas.drawCircle(cx, cy - dayPaint.textSize * 0.35f, dayPaint.textSize * 0.85f, todayPill)
                dayPaint.color = Color.BLACK
            } else {
                dayPaint.color = config.primaryColorHex.toInt()
            }
            canvas.drawText(day.toString(), cx, cy, dayPaint)
        }
    }

    private fun drawWeatherWidget(
        canvas: Canvas,
        config: WidgetConfig,
        w: Float,
        h: Float,
        weather: WeatherSnapshot?,
    ) {
        val pad = w * 0.08f
        val tempStr = if (weather != null) {
            val value = if (config.tempUnit == "F") weather.temperatureC * 9.0 / 5.0 + 32.0 else weather.temperatureC
            "${value.toInt()}°${config.tempUnit}"
        } else {
            "--°${config.tempUnit}"
        }
        val city = weather?.cityName?.ifBlank { config.cityQuery } ?: config.cityQuery.ifBlank { "Select City" }
        val condition = weather?.let {
            if (it.errorMessage != null) it.errorMessage else "Feels ${it.apparentTempC.toInt()}° • Humidity ${it.humidityPct}%"
        } ?: "Tap to configure Open-Meteo"

        val tempPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.primaryColorHex.toInt()
            textSize = (h * 0.30f * config.typographyScale).coerceIn(28f, 92f)
            typeface = resolveTypeface(config)
        }
        canvas.drawText(tempStr, pad, h * 0.44f, tempPaint)

        val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.accentColorHex.toInt()
            textSize = (h * 0.12f).coerceIn(16f, 36f)
            typeface = resolveTypeface(config)
        }
        canvas.drawText(city, pad, h * 0.64f, cityPaint)

        val condPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(200, 203, 213, 225)
            textSize = (h * 0.085f).coerceIn(12f, 24f)
        }
        canvas.drawText(condition, pad, h * 0.78f, condPaint)

        val attrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(155, 148, 163, 184)
            textSize = (h * 0.065f).coerceIn(10f, 18f)
        }
        canvas.drawText(weather?.attribution ?: "Weather data by Open-Meteo.com", pad, h - pad * 0.65f, attrPaint)
    }

    private fun drawCryptoWidget(
        canvas: Canvas,
        config: WidgetConfig,
        w: Float,
        h: Float,
        items: List<Triple<String, Double, Double>>,
    ) {
        val pad = w * 0.08f
        val rows = items.ifEmpty {
            listOf(
                Triple("BTC", 94250.0, 2.4),
                Triple("ETH", 3420.0, 1.8),
                Triple("SOL", 198.5, 4.1),
            )
        }.take(3)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.accentColorHex.toInt()
            textSize = (h * 0.10f).coerceIn(14f, 26f)
            typeface = resolveTypeface(config)
            letterSpacing = 0.10f
        }
        canvas.drawText("LIVE MARKETS • COINGECKO", pad, h * 0.22f, titlePaint)

        val symPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.primaryColorHex.toInt()
            textSize = (h * 0.14f * config.typographyScale).coerceIn(18f, 38f)
            typeface = resolveTypeface(config)
        }
        val pricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.primaryColorHex.toInt()
            textSize = (h * 0.13f * config.typographyScale).coerceIn(16f, 34f)
            textAlign = Paint.Align.RIGHT
            typeface = resolveTypeface(config)
        }
        val chgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = (h * 0.10f).coerceIn(12f, 26f)
            textAlign = Paint.Align.RIGHT
        }

        rows.forEachIndexed { idx, (sym, price, chg) ->
            val y = h * (0.44f + idx * 0.22f)
            canvas.drawText(sym, pad, y, symPaint)
            val formatted = if (price >= 1000) "$${"%,.0f".format(price)}" else "$${"%.2f".format(price)}"
            canvas.drawText(formatted, w - pad - w * 0.22f, y, pricePaint)
            chgPaint.color = if (chg >= 0) Color.rgb(52, 211, 153) else Color.rgb(248, 113, 113)
            val sign = if (chg >= 0) "+" else ""
            canvas.drawText("$sign${"%.1f".format(chg)}%", w - pad, y, chgPaint)
        }
    }

    private fun drawQuoteWidget(
        canvas: Canvas,
        config: WidgetConfig,
        w: Float,
        h: Float,
        quote: String,
    ) {
        val pad = w * 0.09f
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.accentColorHex.toInt()
            textSize = (h * 0.095f).coerceIn(13f, 24f)
            typeface = resolveTypeface(config)
            letterSpacing = 0.12f
        }
        canvas.drawText("DAILY FOCUS", pad, h * 0.22f, headerPaint)

        val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.primaryColorHex.toInt()
            textSize = (h * 0.135f * config.typographyScale).coerceIn(16f, 34f)
            typeface = resolveTypeface(config)
        }
        val maxW = w - pad * 2f
        val words = quote.split(" ")
        val lines = mutableListOf<String>()
        var current = ""
        for (word in words) {
            val cand = if (current.isEmpty()) word else "$current $word"
            if (quotePaint.measureText(cand) <= maxW) {
                current = cand
            } else {
                if (current.isNotEmpty()) lines += current
                current = word
            }
        }
        if (current.isNotEmpty()) lines += current
        lines.take(3).forEachIndexed { idx, line ->
            canvas.drawText(line, pad, h * (0.44f + idx * 0.18f), quotePaint)
        }
    }
}
