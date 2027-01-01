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

data class CutoutResult(
    val bitmap: Bitmap,
    val method: String
)

object BackgroundRemover {

    /**
     * Improved offline AI Background Remover using bundled Google ML Kit Selfie Segmentation.
     * - Full-resolution mask (no coarse enableRawSizeMask blur/halo)
     * - Proper byte-order safe float reading
     * - Sharp smoothstep edge ramp (eliminates hazy background ghosts)
     * - 1px edge choke / speckle cleanup
     * - Automatic fallback to connected edge flood-fill for non-person objects/products!
     */
    suspend fun removeBackgroundSmart(source: Bitmap): CutoutResult = withContext(Dispatchers.Default) {
        val safeSrc = if (source.config != Bitmap.Config.ARGB_8888) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else source

        // Run ML Kit on full resolution (capped internally for speed & clean edges)
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()

        val segmenter = Segmentation.getClient(options)
        val inputImage = InputImage.fromBitmap(safeSrc, 0)

        val maskResult = try {
            suspendCancellableCoroutine<Triple<Int, Int, FloatArray>?> { cont ->
                segmenter.process(inputImage)
                    .addOnSuccessListener { mask ->
                        val mw = mask.width
                        val mh = mask.height
                        val buf = mask.buffer
                        buf.rewind()
                        // Respect ML Kit's buffer byte order; fallback safely to native float view
                        val floatCount = buf.remaining() / 4
                        val floats = FloatArray(min(mw * mh, floatCount))
                        if (buf.order() == ByteOrder.nativeOrder()) {
                            val fb = buf.asFloatBuffer()
                            fb.get(floats, 0, floats.size)
                        } else {
                            for (i in floats.indices) {
                                floats[i] = buf.float
                            }
                        }
                        cont.resume(Triple(mw, mh, floats))
                    }
                    .addOnFailureListener {
                        cont.resume(null)
                    }
            }
        } catch (_: Exception) {
            null
        } finally {
            try {
                segmenter.close()
            } catch (_: Exception) { }
        }

        if (maskResult == null) {
            val fallback = removeBackgroundByColorCorners(safeSrc, 42)
            return@withContext CutoutResult(fallback, "Auto Edge Cutout")
        }

        val (mw, mh, maskData) = maskResult
        val w = safeSrc.width
        val h = safeSrc.height
        val pixels = IntArray(w * h)
        safeSrc.getPixels(pixels, 0, w, 0, 0, w, h)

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
                val top = v00 + (v10 - v00) * fx
                val bot = v01 + (v11 - v01) * fx
                val conf = (top + (bot - top) * fy).coerceIn(0f, 1f)

                // Crisp smoothstep threshold so background is cleanly 0 and foreground stays solid 255
                val t = ((conf - 0.44f) / (0.78f - 0.44f)).coerceIn(0f, 1f)
                val smooth = t * t * (3f - 2f * t)
                val a = (smooth * 255f).toInt().coerceIn(0, 255)
                alphaMap[y * w + x] = a
                if (a > 128) fgCount++
            }
        }

        val coverage = fgCount.toFloat() / (w * h).coerceAtLeast(1)
        // If no person/subject was detected (< 2% or > 98% solid), fall back to smart edge cutout for objects/products
        if (coverage < 0.02f || coverage > 0.98f) {
            val fallback = removeBackgroundByColorCorners(safeSrc, 44)
            return@withContext CutoutResult(fallback, "Smart Edge Cutout (No Person Found)")
        }

        // Apply crisp 1px edge erosion on low-alpha fringes to remove background halo
        val refined = alphaMap.copyOf()
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val a = alphaMap[idx]
                if (a in 1..210) {
                    val minN = min(
                        min(alphaMap[idx - 1], alphaMap[idx + 1]),
                        min(alphaMap[idx - w], alphaMap[idx + w])
                    )
                    if (minN == 0) {
                        refined[idx] = (a * 0.45f).toInt()
                    }
                }
            }
        }

        for (i in pixels.indices) {
            val px = pixels[i]
            val origA = (px ushr 24) and 0xFF
            val finalA = (origA * refined[i]) / 255
            pixels[i] = (finalA shl 24) or (px and 0x00FFFFFF)
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        CutoutResult(out, "AI Person Cutout")
    }

    /**
     * Connected BFS Magic Wand eraser: removes only the connected region matching the tapped color
     * (so tapping a white wall won't erase a white shirt separated by edges!).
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
            val a = (px ushr 24) and 0xFF
            if (a == 0) return false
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

        // Feather boundary 1px around erased region
        val outPixels = pixels.copyOf()
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val a = (pixels[idx] ushr 24) and 0xFF
                if (a > 0 && (visited[idx - 1] || visited[idx + 1] || visited[idx - w] || visited[idx + w])) {
                    val dr = ((pixels[idx] shr 16) and 0xFF) - tr
                    val dg = ((pixels[idx] shr 8) and 0xFF) - tg
                    val db = (pixels[idx] and 0xFF) - tb
                    val dist = sqrt((dr * dr + dg * dg + db * db).toDouble()).toFloat()
                    val softTol = tolerance * 2.2f
                    if (dist < softTol) {
                        val factor = (dist / max(1f, softTol)).coerceIn(0f, 1f)
                        val newA = (a * factor).toInt()
                        outPixels[idx] = (newA shl 24) or (pixels[idx] and 0x00FFFFFF)
                    }
                }
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPixels, 0, w, 0, 0, w, h)
        out
    }

    /**
     * Global color key remover (useful for removing all matching white/green screen pixels).
     */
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
                val newA = (a * factor).toInt().coerceIn(0, 255)
                pixels[i] = (newA shl 24) or (px and 0x00FFFFFF)
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        out
    }

    /**
     * Automatic edge-seeded flood fill using the 4 border edge colors (works on products, logos & solid backgrounds).
     */
    suspend fun removeBackgroundByColorCorners(
        source: Bitmap,
        tolerance: Int = 42
    ): Bitmap = withContext(Dispatchers.Default) {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        // Sample border ring average colors
        val seeds = mutableListOf<Int>()
        val stepX = max(1, w / 16)
        val stepY = max(1, h / 16)
        for (x in 0 until w step stepX) {
            seeds.add(pixels[x])
            seeds.add(pixels[(h - 1) * w + x])
        }
        for (y in 0 until h step stepY) {
            seeds.add(pixels[y * w])
            seeds.add(pixels[y * w + (w - 1)])
        }

        // Dominant border cluster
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
     * Load Bitmap from content Uri with EXIF orientation fix & safe downsampling.
     */
    suspend fun loadBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1120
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
            while (max(rawW, rawH) / sample > maxDimension * 2) {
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
                val r = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
                if (r != decoded) decoded.recycle()
                r
            } else decoded

            // Strictly cap final working bitmap dimensions to prevent OOM on 12MP–108MP phone cameras!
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
