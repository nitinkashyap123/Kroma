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
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class CutoutResult(
    val bitmap: Bitmap,
    val method: String
)

object BackgroundRemover {

    /**
     * Multi-engine pro Background Remover:
     * 1) Primary: Google ML Kit Subject Segmentation (removes ANY foreground subject —
     *    people, pets, cars, shoes, food, bottles, flowers, objects — just like Picsart!)
     * 2) Fallback: Bundled offline ML Kit Selfie Segmentation (works 100% offline immediately!)
     * 3) Final fallback: Smart corner-seeded flood fill for solid-color studio/product photos.
     */
    suspend fun removeBackgroundSmart(source: Bitmap): CutoutResult = withContext(Dispatchers.Default) {
        val safeSrc = if (source.config != Bitmap.Config.ARGB_8888) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else source

        // 1. Try ML Kit Subject Segmentation (supports ANY object & person!)
        trySubjectSegmentation(safeSrc)?.let {
            return@withContext CutoutResult(it, "AI Subject Cutout")
        }

        // 2. Fallback to bundled offline ML Kit Selfie Segmentation
        trySelfieSegmentation(safeSrc)?.let {
            return@withContext CutoutResult(it, "AI Person Cutout (Offline)")
        }

        // 3. Final fallback: Edge-seeded flood fill
        val fallback = removeBackgroundByColorCorners(safeSrc, 42)
        CutoutResult(fallback, "Smart Edge Cutout")
    }

    private suspend fun trySubjectSegmentation(source: Bitmap): Bitmap? {
        return try {
            val options = SubjectSegmenterOptions.Builder()
                .enableForegroundBitmap()
                .build()
            val segmenter = SubjectSegmentation.getClient(options)
            val input = InputImage.fromBitmap(source, 0)
            val resultBmp = suspendCancellableCoroutine<Bitmap?> { cont ->
                segmenter.process(input)
                    .addOnSuccessListener { result ->
                        cont.resume(result.foregroundBitmap)
                    }
                    .addOnFailureListener {
                        cont.resume(null)
                    }
            }
            try { segmenter.close() } catch (_: Exception) { }

            if (resultBmp != null) {
                val out = if (resultBmp.config != Bitmap.Config.ARGB_8888) {
                    resultBmp.copy(Bitmap.Config.ARGB_8888, true)
                } else resultBmp
                // Sanity check: make sure it actually removed some background and kept subject
                if (hasValidCutout(out)) out else null
            } else null
        } catch (_: Exception) {
            null
        }
    }

    private fun hasValidCutout(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        var opaque = 0
        var transparent = 0
        val stepX = max(1, w / 32)
        val stepY = max(1, h / 32)
        var total = 0
        for (y in 0 until h step stepY) {
            for (x in 0 until w step stepX) {
                val a = (bmp.getPixel(x, y) ushr 24) and 0xFF
                if (a > 128) opaque++ else if (a < 40) transparent++
                total++
            }
        }
        val opRatio = opaque.toFloat() / max(1, total)
        val trRatio = transparent.toFloat() / max(1, total)
        return opRatio > 0.04f && trRatio > 0.04f
    }

    private suspend fun trySelfieSegmentation(source: Bitmap): Bitmap? {
        return try {
            val options = SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build()
            val segmenter = Segmentation.getClient(options)
            val inputImage = InputImage.fromBitmap(source, 0)

            val maskResult = suspendCancellableCoroutine<Triple<Int, Int, FloatArray>?> { cont ->
                segmenter.process(inputImage)
                    .addOnSuccessListener { mask ->
                        val mw = mask.width
                        val mh = mask.height
                        val buf = mask.buffer
                        buf.rewind()
                        val floatCount = buf.remaining() / 4
                        val floats = FloatArray(min(mw * mh, floatCount))
                        if (buf.order() == ByteOrder.nativeOrder()) {
                            buf.asFloatBuffer().get(floats, 0, floats.size)
                        } else {
                            for (i in floats.indices) floats[i] = buf.float
                        }
                        cont.resume(Triple(mw, mh, floats))
                    }
                    .addOnFailureListener {
                        cont.resume(null)
                    }
            }
            try { segmenter.close() } catch (_: Exception) { }

            if (maskResult == null) return null
            val (mw, mh, maskData) = maskResult
            val w = source.width
            val h = source.height
            val pixels = IntArray(w * h)
            source.getPixels(pixels, 0, w, 0, 0, w, h)

            val scaleX = mw.toFloat() / w.toFloat()
            val scaleY = mh.toFloat() / h.toFloat()
            val alphaMap = IntArray(w * h)
            var fgCount = 0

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
                    val conf = ((v00 + (v10 - v00) * fx) * (1 - fy) + (v01 + (v11 - v01) * fx) * fy).coerceIn(0f, 1f)
                    val t = ((conf - 0.48f) / (0.78f - 0.48f)).coerceIn(0f, 1f)
                    val smooth = t * t * (3f - 2f * t)
                    val a = (smooth * 255f).toInt().coerceIn(0, 255)
                    alphaMap[y * w + x] = a
                    if (a > 128) fgCount++
                }
            }

            val cov = fgCount.toFloat() / max(1, w * h)
            if (cov < 0.03f || cov > 0.97f) return null

            for (i in pixels.indices) {
                val px = pixels[i]
                val finalA = (((px ushr 24) and 0xFF) * alphaMap[i]) / 255
                pixels[i] = (finalA shl 24) or (px and 0x00FFFFFF)
            }
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            out.setPixels(pixels, 0, w, 0, 0, w, h)
            out
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Connected BFS Magic Wand eraser — removes ONLY the connected region matching the tapped color.
     */
    suspend fun removeColorConnectedAt(
        source: Bitmap,
        normX: Float,
        normY: Float,
        tolerance: Int = 36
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
        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0
        val tolSq = tolerance.coerceIn(5, 140).let { it * it * 3 }

        fun matches(idx: Int): Boolean {
            val px = pixels[idx]
            if (((px ushr 24) and 0xFF) == 0) return false
            val dr = ((px shr 16) and 0xFF) - tr
            val dg = ((px shr 8) and 0xFF) - tg
            val db = (px and 0xFF) - tb
            return (dr * dr + dg * dg + db * db) <= tolSq
        }

        val startIdx = ty * w + tx
        visited[startIdx] = true
        queue[tail++] = startIdx

        while (head < tail) {
            val idx = queue[head++]
            pixels[idx] = pixels[idx] and 0x00FFFFFF
            val x = idx % w
            val y = idx / w
            if (x > 0 && !visited[idx - 1] && matches(idx - 1)) {
                visited[idx - 1] = true; queue[tail++] = idx - 1
            }
            if (x < w - 1 && !visited[idx + 1] && matches(idx + 1)) {
                visited[idx + 1] = true; queue[tail++] = idx + 1
            }
            if (y > 0 && !visited[idx - w] && matches(idx - w)) {
                visited[idx - w] = true; queue[tail++] = idx - w
            }
            if (y < h - 1 && !visited[idx + w] && matches(idx + w)) {
                visited[idx + w] = true; queue[tail++] = idx + w
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        out
    }

    suspend fun removeColorGlobalAt(
        source: Bitmap,
        normX: Float,
        normY: Float,
        tolerance: Int = 36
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
            val dr = ((px shr 16) and 0xFF) - tr
            val dg = ((px shr 8) and 0xFF) - tg
            val db = (px and 0xFF) - tb
            val dist = sqrt((dr * dr + dg * dg + db * db).toDouble()).toFloat()
            if (dist < tol) {
                pixels[i] = px and 0x00FFFFFF
            } else if (dist < tol + feather) {
                val factor = (dist - tol) / max(1f, feather)
                pixels[i] = (((a * factor).toInt().coerceIn(0, 255)) shl 24) or (px and 0x00FFFFFF)
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        out
    }

    suspend fun removeBackgroundByColorCorners(
        source: Bitmap,
        tolerance: Int = 42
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
        val tolSq = tolerance.coerceIn(10, 120).let { it * it * 3 }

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

        for (x in 0 until w) { enqueue(x, 0); enqueue(x, h - 1) }
        for (y in 0 until h) { enqueue(0, y); enqueue(w - 1, y) }

        while (head < tail) {
            val idx = queue[head++]
            pixels[idx] = pixels[idx] and 0x00FFFFFF
            val x = idx % w
            val y = idx / w
            enqueue(x + 1, y); enqueue(x - 1, y); enqueue(x, y + 1); enqueue(x, y - 1)
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        out
    }

    /**
     * Load CRISP HIGH-RESOLUTION Bitmap (up to 2048px!) with EXIF orientation fix.
     */
    suspend fun loadBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 2048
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
            while (max(rawW, rawH) / sample > maxDimension * 2) sample *= 2

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inDither = true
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
            } catch (_: Exception) { 0f }

            val oriented = if (abs(rotation) > 0.1f) {
                val m = Matrix().apply { postRotate(rotation) }
                val r = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
                if (r != decoded) decoded.recycle()
                r
            } else decoded

            val curMax = max(oriented.width, oriented.height)
            val sized = if (curMax > maxDimension) {
                val scale = maxDimension.toFloat() / curMax.toFloat()
                val nw = (oriented.width * scale).toInt().coerceAtLeast(1)
                val nh = (oriented.height * scale).toInt().coerceAtLeast(1)
                val sc = Bitmap.createScaledBitmap(oriented, nw, nh, true)
                if (sc != oriented) oriented.recycle()
                sc
            } else oriented

            if (sized.config != Bitmap.Config.ARGB_8888) {
                val c = sized.copy(Bitmap.Config.ARGB_8888, false)
                sized.recycle()
                c
            } else sized
        } catch (_: Exception) {
            null
        }
    }
}
