package com.prismstudio.personalization.core.common

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

object ImageSampling {

    fun calculateInSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        reqWidth: Int,
        reqHeight: Int,
    ): Int {
        if (rawWidth <= 0 || rawHeight <= 0 || reqWidth <= 0 || reqHeight <= 0) {
            return 1
        }
        var inSampleSize = 1
        while ((rawWidth / inSampleSize) > reqWidth || (rawHeight / inSampleSize) > reqHeight) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    fun decodeSampledBitmap(
        resolver: ContentResolver,
        uri: Uri,
        maxWidth: Int = 2160,
        maxHeight: Int = 3840,
    ): Bitmap {
        val orientation = readExifOrientation {
            resolver.openInputStream(uri)
        }
        return decodeWithStreams(
            orientation = orientation,
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            openStream = {
                resolver.openInputStream(uri)
                    ?: throw IllegalArgumentException("Unable to open InputStream for URI: $uri")
            },
        )
    }

    fun decodeSampledBitmap(
        file: File,
        maxWidth: Int = 2160,
        maxHeight: Int = 3840,
    ): Bitmap {
        require(file.exists()) { "Image file does not exist: ${file.absolutePath}" }
        val orientation = readExifOrientation {
            FileInputStream(file)
        }
        return decodeWithStreams(
            orientation = orientation,
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            openStream = { FileInputStream(file) },
        )
    }

    fun decodeSampledBitmap(
        bytes: ByteArray,
        maxWidth: Int = 2160,
        maxHeight: Int = 3840,
    ): Bitmap {
        val orientation = readExifOrientation {
            ByteArrayInputStream(bytes)
        }
        return decodeWithStreams(
            orientation = orientation,
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            openStream = { ByteArrayInputStream(bytes) },
        )
    }

    fun copyUriToAppStorage(
        context: Context,
        uri: Uri,
        subDir: String,
        fileName: String,
    ): File {
        val targetDir = File(context.filesDir, subDir).apply { mkdirs() }
        val targetFile = File(targetDir, fileName)
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Unable to open InputStream for URI: $uri")
        input.use { src ->
            targetFile.outputStream().use { dst ->
                src.copyTo(dst)
            }
        }
        return targetFile
    }

    private inline fun decodeWithStreams(
        orientation: Int,
        maxWidth: Int,
        maxHeight: Int,
        openStream: () -> InputStream,
    ): Bitmap {
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        openStream().use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "Failed to decode image bounds (${bounds.outWidth}x${bounds.outHeight})"
        }

        val swapsAxes = orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
            orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
            orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
            orientation == ExifInterface.ORIENTATION_TRANSVERSE

        val effMaxW = if (swapsAxes) maxHeight else maxWidth
        val effMaxH = if (swapsAxes) maxWidth else maxHeight
        val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, effMaxW, effMaxH)

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = openStream().use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: throw IllegalStateException("BitmapFactory.decodeStream returned null")

        val oriented = applyExifOrientation(decoded, orientation)
        return clampToBounds(oriented, maxWidth, maxHeight)
    }

    private inline fun readExifOrientation(openStream: () -> InputStream?): Int {
        return runCatching {
            openStream()?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    }

    internal fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed !== bitmap) {
            bitmap.recycle()
        }
        return transformed
    }

    private fun clampToBounds(bitmap: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
        if (maxWidth <= 0 || maxHeight <= 0) return bitmap
        if (bitmap.width <= maxWidth && bitmap.height <= maxHeight) return bitmap
        val scale = minOf(
            maxWidth.toFloat() / bitmap.width.toFloat(),
            maxHeight.toFloat() / bitmap.height.toFloat(),
        )
        val targetW = (bitmap.width * scale).toInt().coerceIn(1, maxWidth)
        val targetH = (bitmap.height * scale).toInt().coerceIn(1, maxHeight)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled !== bitmap) {
            bitmap.recycle()
        }
        return scaled
    }
}
