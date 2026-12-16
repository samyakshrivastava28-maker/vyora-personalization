package com.prismstudio.personalization.core.common

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class ImageSamplingTest {

    @Test
    fun `calculateInSampleSize computes exact power of two for large photos and guards invalid dimensions`() {
        assertEquals(4, ImageSampling.calculateInSampleSize(8000, 6000, 2048, 2048))
        assertEquals(1, ImageSampling.calculateInSampleSize(1000, 800, 2048, 2048))
        assertEquals(1, ImageSampling.calculateInSampleSize(0, 6000, 2048, 2048))
        assertEquals(1, ImageSampling.calculateInSampleSize(8000, 6000, 0, 2048))
    }

    @Test
    fun `decodeSampledBitmap decodes synthetic 8000x6000 PNG within 2048x2048 without OOM`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File.createTempFile("vyora_50mp_", ".png", context.cacheDir)
        try {
            writeMinimalGrayscalePng(tempFile, width = 8000, height = 6000)
            val bitmap = ImageSampling.decodeSampledBitmap(
                resolver = context.contentResolver,
                uri = Uri.fromFile(tempFile),
                maxWidth = 2048,
                maxHeight = 2048,
            )
            try {
                assertFalse(bitmap.isRecycled)
                assertTrue("Expected width <= 2048, was ${bitmap.width}", bitmap.width <= 2048)
                assertTrue("Expected height <= 2048, was ${bitmap.height}", bitmap.height <= 2048)
                assertTrue("Expected positive width, was ${bitmap.width}", bitmap.width > 0)
                assertTrue("Expected positive height, was ${bitmap.height}", bitmap.height > 0)
            } finally {
                bitmap.recycle()
            }
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `decodeSampledBitmap applies EXIF rotate 90 orientation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File.createTempFile("vyora_exif_", ".jpg", context.cacheDir)
        try {
            val source = Bitmap.createBitmap(160, 80, Bitmap.Config.ARGB_8888)
            tempFile.outputStream().use { out ->
                source.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            source.recycle()

            ExifInterface(tempFile).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                saveAttributes()
            }

            val decoded = ImageSampling.decodeSampledBitmap(
                resolver = context.contentResolver,
                uri = Uri.fromFile(tempFile),
                maxWidth = 512,
                maxHeight = 512,
            )
            try {
                assertEquals(80, decoded.width)
                assertEquals(160, decoded.height)
            } finally {
                decoded.recycle()
            }
        } finally {
            tempFile.delete()
        }
    }

    private fun writeMinimalGrayscalePng(target: File, width: Int, height: Int) {
        val idatBytes = ByteArrayOutputStream().use { compressed ->
            DeflaterOutputStream(compressed).use { deflater ->
                val rowBytes = 1 + ((width + 7) / 8)
                val row = ByteArray(rowBytes)
                repeat(height) {
                    deflater.write(row)
                }
            }
            compressed.toByteArray()
        }

        target.outputStream().buffered().use { out ->
            out.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
            val ihdr = ByteArrayOutputStream().apply {
                DataOutputStream(this).use { dos ->
                    dos.writeInt(width)
                    dos.writeInt(height)
                    dos.writeByte(1) // bit depth = 1
                    dos.writeByte(0) // color type = grayscale
                    dos.writeByte(0) // compression
                    dos.writeByte(0) // filter
                    dos.writeByte(0) // interlace
                }
            }.toByteArray()
            writePngChunk(out, "IHDR", ihdr)
            writePngChunk(out, "IDAT", idatBytes)
            writePngChunk(out, "IEND", ByteArray(0))
        }
    }

    private fun writePngChunk(out: java.io.OutputStream, type: String, data: ByteArray) {
        val typeBytes = type.toByteArray(Charsets.US_ASCII)
        val crc = CRC32().apply {
            update(typeBytes)
            update(data)
        }.value
        DataOutputStream(out).apply {
            writeInt(data.size)
            write(typeBytes)
            write(data)
            writeInt(crc.toInt())
        }
    }
}
