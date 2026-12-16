package com.prismstudio.personalization.engine.depth

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Typeface
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import com.prismstudio.personalization.core.common.ImageSampling
import com.prismstudio.personalization.core.model.ClockOverlayConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.min

data class DepthSegmentationResult(
    val sourceBitmap: Bitmap,
    val maskBitmap: Bitmap,
    val usedMlKit: Boolean,
)

object DepthComposerEngine {

    /**
     * Decodes a user gallery photo safely with inSampleSize downsampling (never OOM on 50MP+ photos)
     * and generates a foreground subject alpha mask using ML Kit Subject Segmentation, with a
     * graceful offline fallback mask if Play Services has not downloaded the model yet.
     */
    suspend fun segmentPhoto(
        context: Context,
        imageUri: Uri,
        maxDimensionPx: Int = 1440,
    ): Result<DepthSegmentationResult> = withContext(Dispatchers.IO) {
        runCatching {
            val decoded = ImageSampling.decodeSampledBitmap(
                resolver = context.contentResolver,
                uri = imageUri,
                maxWidth = maxDimensionPx,
                maxHeight = maxDimensionPx,
            )
            val (mask, usedMlKit) = runMlKitSubjectMask(decoded)
            DepthSegmentationResult(
                sourceBitmap = decoded,
                maskBitmap = mask,
                usedMlKit = usedMlKit,
            )
        }
    }

    private suspend fun runMlKitSubjectMask(bitmap: Bitmap): Pair<Bitmap, Boolean> =
        suspendCancellableCoroutine { cont ->
            val options = SubjectSegmenterOptions.Builder()
                .enableForegroundBitmap()
                .build()
            val segmenter = SubjectSegmentation.getClient(options)
            val input = InputImage.fromBitmap(bitmap, 0)

            segmenter.process(input)
                .addOnSuccessListener { result ->
                    val fg = result.foregroundBitmap
                    if (fg != null) {
                        val mask = extractAlphaMask(fg)
                        cont.resume(mask to true)
                    } else {
                        cont.resume(createFallbackCenterMask(bitmap.width, bitmap.height) to false)
                    }
                }
                .addOnFailureListener {
                    cont.resume(createFallbackCenterMask(bitmap.width, bitmap.height) to false)
                }
        }

    private fun extractAlphaMask(foreground: Bitmap): Bitmap {
        val w = foreground.width
        val h = foreground.height
        val pixels = IntArray(w * h)
        foreground.getPixels(pixels, 0, w, 0, 0, w, h)
        val maskPixels = IntArray(w * h)
        for (i in pixels.indices) {
            val a = (pixels[i] ushr 24) and 0xFF
            maskPixels[i] = (a shl 24) or 0x00FFFFFF
        }
        return Bitmap.createBitmap(maskPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    fun createFallbackCenterMask(width: Int, height: Int): Bitmap {
        val mask = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(mask)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawOval(
            width * 0.18f,
            height * 0.34f,
            width * 0.82f,
            height * 0.92f,
            paint,
        )
        return mask
    }

    /**
     * Manual mask brush tool for correcting segmentation edges (erase = remove from foreground,
     * restore = paint back into foreground).
     */
    fun applyMaskBrush(
        mask: Bitmap,
        normalizedX: Float,
        normalizedY: Float,
        radiusPx: Float,
        erase: Boolean,
    ): Bitmap {
        val mutable = if (mask.isMutable) mask else mask.copy(Bitmap.Config.ARGB_8888, true)
        val w = mutable.width
        val h = mutable.height
        val cx = (normalizedX.coerceIn(0f, 1f) * w).toInt()
        val cy = (normalizedY.coerceIn(0f, 1f) * h).toInt()
        val r = radiusPx.coerceAtLeast(8f).toInt()
        val r2 = r * r

        val minX = (cx - r).coerceIn(0, w - 1)
        val maxX = (cx + r).coerceIn(0, w - 1)
        val minY = (cy - r).coerceIn(0, h - 1)
        val maxY = (cy + r).coerceIn(0, h - 1)
        val targetColor = if (erase) 0x00000000 else Color.WHITE

        for (y in minY..maxY) {
            val dy = y - cy
            for (x in minX..maxX) {
                val dx = x - cx
                if (dx * dx + dy * dy <= r2) {
                    mutable.setPixel(x, y, targetColor)
                }
            }
        }
        return mutable
    }

    /**
     * Genuine 3-layer composition:
     * 1. Background (with subtle parallax shift)
     * 2. Customizable Clock Layer (sandwiched behind foreground subject)
     * 3. Masked Foreground Cutout (with opposite parallax shift)
     */
    fun composeDepthLayers(
        source: Bitmap,
        mask: Bitmap,
        clock: ClockOverlayConfig,
        parallaxX: Float = 0f,
        parallaxY: Float = 0f,
        parallaxStrength: Float = 0.5f,
        nowMillis: Long = System.currentTimeMillis(),
    ): Bitmap {
        val w = source.width
        val h = source.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val maxShift = min(w, h) * 0.04f * parallaxStrength.coerceIn(0f, 1.5f)
        val bgShiftX = -parallaxX * maxShift
        val bgShiftY = -parallaxY * maxShift
        val fgShiftX = parallaxX * maxShift * 1.35f
        val fgShiftY = parallaxY * maxShift * 1.35f

        // Layer 1: Background
        canvas.drawBitmap(source, bgShiftX, bgShiftY, null)

        // Layer 2: Clock between background and foreground
        if (clock.enabled) {
            val now = Date(nowMillis)
            val pattern = if (clock.is24Hour) "HH:mm" else "hh:mm"
            val timeStr = SimpleDateFormat(pattern, Locale.getDefault()).format(now)
            val dateStr = SimpleDateFormat(clock.dateFormat, Locale.getDefault()).format(now).uppercase(Locale.getDefault())

            val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = clock.clockColorHex.toInt()
                textSize = (w * 0.30f * clock.clockScale).coerceIn(48f, w * 0.45f)
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                letterSpacing = -0.04f
            }
            val cx = w * clock.positionX
            val cy = h * clock.positionY
            canvas.drawText(timeStr, cx, cy, timePaint)

            if (clock.showDate) {
                val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(220, 248, 250, 252)
                    textSize = (w * 0.05f * clock.clockScale).coerceIn(16f, 44f)
                    textAlign = Paint.Align.CENTER
                    letterSpacing = 0.14f
                }
                canvas.drawText(dateStr, cx, cy - timePaint.textSize * 0.92f, datePaint)
            }
        }

        // Layer 3: Masked Foreground Cutout
        val fgCutout = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val fgCanvas = Canvas(fgCutout)
        fgCanvas.drawBitmap(source, 0f, 0f, null)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        fgCanvas.drawBitmap(mask, 0f, 0f, maskPaint)

        canvas.drawBitmap(fgCutout, fgShiftX, fgShiftY, null)
        fgCutout.recycle()
        return out
    }
}
