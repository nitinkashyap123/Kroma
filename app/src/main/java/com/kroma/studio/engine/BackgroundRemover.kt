package com.kroma.studio.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object BackgroundRemover {

    /**
     * Real on-device, 100% offline AI background removal using Google ML Kit Selfie Segmentation.
     * The TFLite model is bundled inside the APK — no internet connection required.
     * Returns an ARGB_8888 Bitmap with transparent background and smoothly feathered edges.
     */
    suspend fun removeBackgroundML(source: Bitmap): Bitmap = withContext(Dispatchers.Default) {
        val safeSrc = if (source.config != Bitmap.Config.ARGB_8888) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else source

        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .enableRawSizeMask()
            .build()

        val segmenter = Segmentation.getClient(options)
        val inputImage = InputImage.fromBitmap(safeSrc, 0)

        val maskResult = suspendCancellableCoroutine { cont ->
            segmenter.process(inputImage)
                .addOnSuccessListener { mask ->
                    val w = mask.width
                    val h = mask.height
                    val buf = mask.buffer
                    buf.order(ByteOrder.nativeOrder())
                    buf.rewind()
                    val floats = FloatArray(w * h)
                    var i = 0
                    while (buf.hasRemaining() && i < floats.size) {
                        floats[i++] = buf.float
                    }
                    cont.resume(Triple(w, h, floats))
                }
                .addOnFailureListener {
                    cont.resume(null)
                }
        }
        segmenter.close()

        if (maskResult == null) {
            // Fallback to edge-color smart cutout if ML model fails on unusual image
            return@withContext removeBackgroundByColorCorners(safeSrc, 42)
        }

        val (mw, mh, maskData) = maskResult
        val w = safeSrc.width
        val h = safeSrc.height
        val pixels = IntArray(w * h)
        safeSrc.getPixels(pixels, 0, w, 0, 0, w, h)

        val scaleX = mw.toFloat() / w.toFloat()
        val scaleY = mh.toFloat() / h.toFloat()

        for (y in 0 until h) {
            val my = (y * scaleY).coerceIn(0f, (mh - 1).toFloat())
            val y0 = my.toInt()
            val y1 = min(y0 + 1, mh - 1)
            val fy = my - y0

            for (x in 0 until w) {
                val mx = (x * scaleX).coerceIn(0f, (mw - 1).toFloat())
                val x0 = mx.toInt()
                val x1 = min(x0 + 1, mw - 1)
                val fx = mx - x0

                val v00 = maskData[y0 * mw + x0]
                val v10 = maskData[y0 * mw + x1]
                val v01 = maskData[y1 * mw + x0]
                val v11 = maskData[y1 * mw + x1]
                val top = v00 + (v10 - v00) * fx
                val bot = v01 + (v11 - v01) * fx
                val conf = top + (bot - top) * fy

                // Smooth edge feathering between 0.35 and 0.72
                val alphaFactor = ((conf - 0.35f) / 0.37f).coerceIn(0f, 1f)
                val idx = y * w + x
                val px = pixels[idx]
                val origA = (px ushr 24) and 0xFF
                val newA = (origA * alphaFactor).toInt().coerceIn(0, 255)
                pixels[idx] = (newA shl 24) or (px and 0x00FFFFFF)
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        out
    }

    /**
     * Magic Color Eraser: Removes pixels similar to the tapped color (great for logos, products, solid skies).
     */
    suspend fun removeColorAt(
        source: Bitmap,
        normX: Float,
        normY: Float,
        tolerance: Int = 38
    ): Bitmap = withContext(Dispatchers.Default) {
        val w = source.width
        val h = source.height
        val tx = (normX * w).toInt().coerceIn(0, w - 1)
        val ty = (normY * h).toInt().coerceIn(0, h - 1)
        val target = source.getPixel(tx, ty)
        val tr = (target shr 16) and 0xFF
        val tg = (target shr 8) and 0xFF
        val tb = target and 0xFF

        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val tol = tolerance.coerceIn(5, 140).toFloat()
        val feather = tol * 0.35f

        for (i in pixels.indices) {
            val px = pixels[i]
            val a = (px ushr 24) and 0xFF
            if (a == 0) continue
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            val dist = sqrt(((r - tr) * (r - tr) + (g - tg) * (g - tg) + (b - tb) * (b - tb)).toDouble()).toFloat()
            if (dist < tol) {
                pixels[i] = px and 0x00FFFFFF
            } else if (dist < tol + feather) {
                val factor = (dist - tol) / max(1f, feather)
                val newA = (a * factor).toInt().coerceIn(0, 255)
                pixels[i] = (newA shl 24) or (px and 0x00FFFFFF)
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        out
    }

    /**
     * Automatic edge-flood color cutout fallback for non-portrait objects/products.
     */
    suspend fun removeBackgroundByColorCorners(
        source: Bitmap,
        tolerance: Int = 40
    ): Bitmap = withContext(Dispatchers.Default) {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val c1 = pixels[0]
        val c2 = pixels[w - 1]
        val c3 = pixels[(h - 1) * w]
        val c4 = pixels[w * h - 1]
        val avgR = (((c1 shr 16) and 0xFF) + ((c2 shr 16) and 0xFF) + ((c3 shr 16) and 0xFF) + ((c4 shr 16) and 0xFF)) / 4
        val avgG = (((c1 shr 8) and 0xFF) + ((c2 shr 8) and 0xFF) + ((c3 shr 8) and 0xFF) + ((c4 shr 8) and 0xFF)) / 4
        val avgB = ((c1 and 0xFF) + (c2 and 0xFF) + (c3 and 0xFF) + (c4 and 0xFF)) / 4

        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0
        val tolSq = tolerance * tolerance * 3

        fun matches(idx: Int): Boolean {
            val px = pixels[idx]
            val dr = ((px shr 16) and 0xFF) - avgR
            val dg = ((px shr 8) and 0xFF) - avgG
            val db = (px and 0xFF) - avgB
            return (dr * dr + dg * dg + db * db) <= tolSq
        }

        fun enqueue(x: Int, y: Int) {
            if (x < 0 || x >= w || y < 0 || y >= h) return
            val idx = y * w + x
            if (!visited[idx] && matches(idx)) {
                visited[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until w) {
            enqueue(x, 0)
            enqueue(x, h - 1)
        }
        for (y in 0 until h) {
            enqueue(0, y)
            enqueue(w - 1, y)
        }

        while (head < tail) {
            val idx = queue[head++]
            pixels[idx] = pixels[idx] and 0x00FFFFFF
            val x = idx % w
            val y = idx / w
            enqueue(x + 1, y)
            enqueue(x - 1, y)
            enqueue(x, y + 1)
            enqueue(x, y - 1)
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        out
    }

    /**
     * Load a Bitmap cleanly from a content Uri with EXIF orientation fix & safe downsampling.
     */
    suspend fun loadBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1440
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val rawW = bounds.outWidth
            val rawH = bounds.outHeight
            if (rawW <= 0 || rawH <= 0) return@withContext null

            var sample = 1
            while (max(rawW, rawH) / sample > maxDimension) {
                sample *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@withContext null

            val rotation = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            } catch (_: Exception) {
                0f
            }

            val oriented = if (abs(rotation) > 0.1f) {
                val m = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
            } else decoded

            if (oriented.config != Bitmap.Config.ARGB_8888) {
                oriented.copy(Bitmap.Config.ARGB_8888, false)
            } else oriented
        } catch (_: Exception) {
            null
        }
    }
}
