package com.prismstudio.personalization.engine.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import com.prismstudio.personalization.core.model.ClockOverlayConfig
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders all 12 ClockDesignCatalog styles onto an Android Canvas.
 * Shared by VyoraSceneShaderRenderer (live wallpaper texture) and Clock & Time gallery previews.
 */
object ClockFaceCanvasRenderer {

    private val dotGlyphs: Map<Char, IntArray> = mapOf(
        '0' to intArrayOf(0b01110, 0b10001, 0b10011, 0b10101, 0b11001, 0b10001, 0b01110),
        '1' to intArrayOf(0b00100, 0b01100, 0b00100, 0b00100, 0b00100, 0b00100, 0b01110),
        '2' to intArrayOf(0b01110, 0b10001, 0b00001, 0b00110, 0b01000, 0b10000, 0b11111),
        '3' to intArrayOf(0b11110, 0b00001, 0b00001, 0b01110, 0b00001, 0b00001, 0b11110),
        '4' to intArrayOf(0b00010, 0b00110, 0b01010, 0b10010, 0b11111, 0b00010, 0b00010),
        '5' to intArrayOf(0b11111, 0b10000, 0b11110, 0b00001, 0b00001, 0b10001, 0b01110),
        '6' to intArrayOf(0b00110, 0b01000, 0b10000, 0b11110, 0b10001, 0b10001, 0b01110),
        '7' to intArrayOf(0b11111, 0b00001, 0b00010, 0b00100, 0b01000, 0b01000, 0b01000),
        '8' to intArrayOf(0b01110, 0b10001, 0b10001, 0b01110, 0b10001, 0b10001, 0b01110),
        '9' to intArrayOf(0b01110, 0b10001, 0b10001, 0b01111, 0b00001, 0b00010, 0b01100),
        ':' to intArrayOf(0b00000, 0b00100, 0b00100, 0b00000, 0b00100, 0b00100, 0b00000),
    )

    fun drawClock(
        canvas: Canvas,
        width: Float,
        height: Float,
        clock: ClockOverlayConfig,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val now = Date(nowMillis)
        val cal = Calendar.getInstance().apply { time = now }
        val baseColor = clock.clockColorHex.toInt()
        val cAlpha = Color.alpha(baseColor).coerceIn(20, 255)
        val effectiveFamily = when {
            clock.clockStyle == "DIGITAL_SERIF" -> Typeface.SERIF
            clock.fontFamily.equals("SERIF", ignoreCase = true) -> Typeface.SERIF
            clock.fontFamily.equals("MONO", ignoreCase = true) -> Typeface.MONOSPACE
            else -> Typeface.SANS_SERIF
        }
        val typefaceObj = Typeface.create(
            effectiveFamily,
            if (clock.clockStyle == "DIGITAL_MINIMAL") Typeface.NORMAL else Typeface.BOLD,
        )

        if (clock.clockStyle.startsWith("ANALOG")) {
            drawAnalog(canvas, width, height, clock, cal, now, baseColor, cAlpha, typefaceObj)
        } else {
            drawDigital(canvas, width, height, clock, cal, now, baseColor, cAlpha, typefaceObj)
        }
    }

    private fun drawAnalog(
        canvas: Canvas,
        width: Float,
        height: Float,
        clock: ClockOverlayConfig,
        cal: Calendar,
        now: Date,
        baseColor: Int,
        cAlpha: Int,
        typefaceObj: Typeface,
    ) {
        val cx = width * 0.5f
        val cy = if (clock.showDate) height * 0.43f else height * 0.5f
        val radius = min(width, height) * (if (clock.showDate) 0.35f else 0.40f)
        val style = clock.clockStyle

        when (style) {
            "ANALOG_CLASSIC" -> {
                val dialBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((cAlpha * 0.35f).toInt(), 12, 16, 26)
                }
                canvas.drawCircle(cx, cy, radius, dialBg)
                val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = radius * 0.03f
                    color = baseColor
                }
                canvas.drawCircle(cx, cy, radius, rimPaint)
            }
            "ANALOG_ORBITAL" -> {
                val outerRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = radius * 0.06f
                    shader = LinearGradient(
                        cx - radius, cy - radius, cx + radius, cy + radius,
                        intArrayOf(Color.argb(cAlpha, 103, 232, 249), Color.argb(cAlpha, 168, 85, 247)),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawCircle(cx, cy, radius * 0.96f, outerRing)
                val innerRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = radius * 0.015f
                    color = Color.argb((cAlpha * 0.45f).toInt(), 255, 255, 255)
                }
                canvas.drawCircle(cx, cy, radius * 0.62f, innerRing)
            }
            "ANALOG_MINIMAL" -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((cAlpha * 0.85f).toInt(), Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                }
                for (i in 0 until 4) {
                    val a = Math.toRadians(i * 90.0 - 90.0)
                    canvas.drawCircle(
                        cx + (cos(a) * radius * 0.90f).toFloat(),
                        cy + (sin(a) * radius * 0.90f).toFloat(),
                        radius * 0.04f,
                        dotPaint,
                    )
                }
            }
            else -> {
                // ANALOG_GLASS: translucent rim only (GL shader adds glass refraction behind it)
                val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = radius * 0.025f
                    color = Color.argb((cAlpha * 0.55f).toInt(), 255, 255, 255)
                }
                canvas.drawCircle(cx, cy, radius, rim)
            }
        }

        if (style != "ANALOG_MINIMAL") {
            val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((cAlpha * 0.7f).toInt(), Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                strokeWidth = radius * 0.024f
                strokeCap = Paint.Cap.ROUND
            }
            for (i in 0 until 12) {
                val angle = Math.toRadians(i * 30.0 - 90.0)
                val inner = if (i % 3 == 0) radius * 0.78f else radius * 0.86f
                canvas.drawLine(
                    cx + (cos(angle) * inner).toFloat(),
                    cy + (sin(angle) * inner).toFloat(),
                    cx + (cos(angle) * (radius * 0.94f)).toFloat(),
                    cy + (sin(angle) * (radius * 0.94f)).toFloat(),
                    tickPaint,
                )
            }
        }

        val hr = cal.get(Calendar.HOUR)
        val min = cal.get(Calendar.MINUTE)
        val sec = cal.get(Calendar.SECOND)
        val hrAngle = Math.toRadians(((hr + min / 60.0) * 30.0) - 90.0)
        val minAngle = Math.toRadians(((min + sec / 60.0) * 6.0) - 90.0)

        val hrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            strokeWidth = radius * 0.065f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx, cy, cx + (cos(hrAngle) * radius * 0.52f).toFloat(), cy + (sin(hrAngle) * radius * 0.52f).toFloat(), hrPaint)

        val minPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            strokeWidth = radius * 0.042f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx, cy, cx + (cos(minAngle) * radius * 0.76f).toFloat(), cy + (sin(minAngle) * radius * 0.76f).toFloat(), minPaint)

        if (clock.showSeconds || style == "ANALOG_MINIMAL") {
            val secAngle = Math.toRadians((sec * 6.0) - 90.0)
            val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (style == "ANALOG_MINIMAL") Color.argb(cAlpha, 244, 63, 94) else Color.argb(cAlpha, 103, 232, 249)
                strokeWidth = radius * 0.022f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(cx, cy, cx + (cos(secAngle) * radius * 0.84f).toFloat(), cy + (sin(secAngle) * radius * 0.84f).toFloat(), secPaint)
        }
        canvas.drawCircle(cx, cy, radius * 0.05f, hrPaint)

        if (clock.showDate) {
            val dateText = SimpleDateFormat(clock.dateFormat, Locale.getDefault()).format(now).uppercase(Locale.getDefault())
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(cAlpha, 103, 232, 249)
                textSize = height * 0.082f
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.14f
                typeface = typefaceObj
            }
            canvas.drawText(dateText, width * 0.5f, height * 0.91f, datePaint)
        }
    }

    private fun drawDigital(
        canvas: Canvas,
        width: Float,
        height: Float,
        clock: ClockOverlayConfig,
        cal: Calendar,
        now: Date,
        baseColor: Int,
        cAlpha: Int,
        typefaceObj: Typeface,
    ) {
        val pattern = when {
            clock.is24Hour && clock.showSeconds -> "HH:mm:ss"
            clock.is24Hour -> "HH:mm"
            clock.showSeconds && clock.showAmPm -> "hh:mm:ss a"
            clock.showSeconds -> "hh:mm:ss"
            clock.showAmPm -> "hh:mm a"
            else -> "hh:mm"
        }
        val timeText = SimpleDateFormat(pattern, Locale.getDefault()).format(now)
        val align = when (clock.alignment.uppercase(Locale.US)) {
            "START" -> Paint.Align.LEFT
            "END" -> Paint.Align.RIGHT
            else -> Paint.Align.CENTER
        }
        val xPos = when (align) {
            Paint.Align.LEFT -> width * 0.10f
            Paint.Align.RIGHT -> width * 0.90f
            else -> width * 0.5f
        }

        when (clock.clockStyle) {
            "DIGITAL_STACKED" -> {
                val hhPattern = if (clock.is24Hour) "HH" else "hh"
                val hh = SimpleDateFormat(hhPattern, Locale.getDefault()).format(now)
                val mm = SimpleDateFormat("mm", Locale.getDefault()).format(now)
                val hhPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = baseColor
                    textSize = height * 0.36f
                    textAlign = align
                    typeface = typefaceObj
                }
                val mmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((cAlpha * 0.85f).toInt(), 103, 232, 249)
                    textSize = height * 0.36f
                    textAlign = align
                    typeface = typefaceObj
                }
                canvas.drawText(hh, xPos, height * 0.40f, hhPaint)
                canvas.drawText(mm, xPos, height * 0.72f, mmPaint)
            }
            "DIGITAL_DOT_MATRIX" -> {
                val dotText = SimpleDateFormat(if (clock.is24Hour) "HH:mm" else "hh:mm", Locale.getDefault()).format(now)
                drawDotMatrixString(canvas, dotText, width, height * 0.58f, baseColor)
            }
            else -> {
                val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = baseColor
                    textSize = if (clock.showSeconds || clock.showAmPm) height * 0.32f else height * 0.42f
                    textAlign = align
                    typeface = typefaceObj
                    letterSpacing = if (clock.clockStyle == "DIGITAL_MINIMAL") 0.08f else -0.04f
                    when (clock.clockStyle) {
                        "DIGITAL_OUTLINE" -> {
                            this.style = Paint.Style.STROKE
                            strokeWidth = height * 0.014f
                        }
                        "DIGITAL_GRADIENT" -> {
                            shader = LinearGradient(
                                width * 0.18f, height * 0.2f, width * 0.82f, height * 0.65f,
                                intArrayOf(
                                    baseColor,
                                    Color.argb(cAlpha, 103, 232, 249),
                                    Color.argb(cAlpha, 168, 85, 247),
                                ),
                                null,
                                Shader.TileMode.CLAMP,
                            )
                        }
                    }
                }
                canvas.drawText(timeText, xPos, height * 0.55f, timePaint)

                if (clock.clockStyle == "DIGITAL_MINIMAL") {
                    val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((cAlpha * 0.45f).toInt(), Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                        strokeWidth = 2.5f
                    }
                    canvas.drawLine(width * 0.32f, height * 0.62f, width * 0.68f, height * 0.62f, rulePaint)
                }
            }
        }

        if (clock.showDate) {
            val dateText = SimpleDateFormat(clock.dateFormat, Locale.getDefault()).format(now).uppercase(Locale.getDefault())
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((cAlpha * 0.88f).toInt(), 103, 232, 249)
                textSize = height * 0.092f
                textAlign = align
                letterSpacing = 0.14f
                typeface = typefaceObj
            }
            val dateY = if (clock.clockStyle == "DIGITAL_STACKED") height * 0.88f else height * 0.78f
            canvas.drawText(dateText, xPos, dateY, datePaint)
        }
    }

    private fun drawDotMatrixString(
        canvas: Canvas,
        text: String,
        width: Float,
        baselineY: Float,
        color: Int,
    ) {
        val glyphs = text.map { dotGlyphs[it] ?: dotGlyphs[':']!! }
        val colsPerChar = 5
        val gapCols = 1.5f
        val totalCols = glyphs.size * colsPerChar + (glyphs.size - 1) * gapCols
        val pitch = (width * 0.68f) / totalCols.coerceAtLeast(1f)
        val startX = (width - totalCols * pitch) * 0.5f
        val startY = baselineY - 7f * pitch
        val dotR = pitch * 0.38f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        glyphs.forEachIndexed { gIdx, rows ->
            val gx = startX + gIdx * (colsPerChar + gapCols) * pitch
            for (r in rows.indices) {
                val mask = rows[r]
                for (c in 0 until colsPerChar) {
                    if ((mask and (1 shl (colsPerChar - 1 - c))) != 0) {
                        canvas.drawCircle(gx + (c + 0.5f) * pitch, startY + (r + 0.5f) * pitch, dotR, paint)
                    }
                }
            }
        }
    }
}

