package com.kroma.studio.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.kroma.studio.model.BUILT_IN_FILTERS
import com.kroma.studio.model.BgMode
import com.kroma.studio.model.DrawStroke
import com.kroma.studio.model.OverlayItem
import com.kroma.studio.model.PhotoAdjustments
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

object BitmapEditor {

    fun mergeFilter(adj: PhotoAdjustments): PhotoAdjustments {
        if (adj.filterId == "none" || adj.filterIntensity <= 0f) return adj
        val preset = BUILT_IN_FILTERS.find { it.id == adj.filterId } ?: return adj
        val f = preset.adjustments
        val k = adj.filterIntensity / 100f
        return adj.copy(
            brightness = adj.brightness + f.brightness * k,
            contrast = adj.contrast + f.contrast * k,
            saturation = adj.saturation + f.saturation * k,
            exposure = adj.exposure + f.exposure * k,
            highlights = adj.highlights + f.highlights * k,
            shadows = adj.shadows + f.shadows * k,
            hue = adj.hue + f.hue * k,
            warmth = adj.warmth + f.warmth * k,
            tint = adj.tint + f.tint * k,
            vibrance = adj.vibrance + f.vibrance * k,
            sharpen = adj.sharpen + f.sharpen * k,
            blur = adj.blur + f.blur * k,
            fade = adj.fade + f.fade * k,
            vignette = adj.vignette + f.vignette * k,
            grain = adj.grain + f.grain * k
        )
    }

    fun isNeutral(raw: PhotoAdjustments): Boolean {
        val a = mergeFilter(raw)
        return a.brightness == 0f && a.contrast == 0f && a.saturation == 0f &&
            a.exposure == 0f && a.highlights == 0f && a.shadows == 0f &&
            a.hue == 0f && a.warmth == 0f && a.tint == 0f &&
            a.vibrance == 0f && a.sharpen == 0f && a.blur == 0f &&
            a.fade == 0f && a.vignette == 0f && a.grain == 0f
    }

    suspend fun applyAdjustments(source: Bitmap, rawAdj: PhotoAdjustments): Bitmap =
        withContext(Dispatchers.Default) {
            if (isNeutral(rawAdj)) return@withContext source
            val adj = mergeFilter(rawAdj)
            val w = source.width
            val h = source.height
            var work = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)

            // FAST PATH: Hardware-friendly ColorMatrix pass for Brightness, Exposure, Contrast,
            // Saturation, Warmth, Tint, Hue, and Fade (instant even on large photos!)
            val cm = ColorMatrix()

            if (adj.exposure != 0f || adj.brightness != 0f || adj.contrast != 0f || adj.warmth != 0f || adj.tint != 0f || adj.fade != 0f) {
                val expMul = 2.0.pow((adj.exposure / 55.0)).toFloat()
                val cVal = adj.contrast.coerceIn(-100f, 100f)
                val cScale = (259f * (cVal * 1.15f + 255f)) / (255f * (259f - cVal * 1.15f))
                val fadeAmt = (adj.fade / 100f).coerceIn(0f, 1f)
                val fScale = 1f - fadeAmt * 0.24f
                val fOffset = fadeAmt * 40f

                val totalScale = expMul * cScale * fScale
                val brightOff = (adj.brightness * 1.45f) + (128f * (1f - cScale)) * fScale + fOffset
                val rOff = brightOff + adj.warmth * 0.65f + adj.tint * 0.3f
                val gOff = brightOff - adj.tint * 0.5f
                val bOff = brightOff - adj.warmth * 0.65f + adj.tint * 0.3f

                val m = ColorMatrix(
                    floatArrayOf(
                        totalScale, 0f, 0f, 0f, rOff,
                        0f, totalScale, 0f, 0f, gOff,
                        0f, 0f, totalScale, 0f, bOff,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(m)
            }

            if (adj.saturation != 0f) {
                val sat = (1f + adj.saturation / 100f).coerceIn(0f, 3f)
                val sm = ColorMatrix().apply { setSaturation(sat) }
                cm.postConcat(sm)
            }

            if (kotlin.math.abs(adj.hue) > 0.5f) {
                val rad = Math.toRadians(adj.hue.toDouble())
                val cs = cos(rad).toFloat()
                val sn = sin(rad).toFloat()
                val hm = ColorMatrix(
                    floatArrayOf(
                        0.213f + cs * 0.787f - sn * 0.213f, 0.715f - cs * 0.715f - sn * 0.715f, 0.072f - cs * 0.072f + sn * 0.928f, 0f, 0f,
                        0.213f - cs * 0.213f + sn * 0.143f, 0.715f + cs * 0.285f + sn * 0.14f, 0.072f - cs * 0.072f - sn * 0.283f, 0f, 0f,
                        0.213f - cs * 0.213f - sn * 0.787f, 0.715f - cs * 0.715f + sn * 0.715f, 0.072f + cs * 0.928f + sn * 0.072f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(hm)
            }

            Canvas(work).drawBitmap(
                source, 0f, 0f,
                Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(cm) }
            )

            if (adj.blur > 0.4f) {
                work = fastBoxBlur(work, adj.blur.toInt().coerceIn(1, 18))
            }

            // HEAVY PER-PIXEL PASS: only executed when strictly needed!
            val needsPixelPass = adj.highlights != 0f || adj.shadows != 0f ||
                adj.vibrance != 0f || adj.sharpen > 1f || adj.grain > 0f

            if (needsPixelPass) {
                val pixels = IntArray(w * h)
                work.getPixels(pixels, 0, w, 0, 0, w, h)
                val hi = adj.highlights / 100f
                val sh = adj.shadows / 100f
                val vib = adj.vibrance / 100f
                val grainAmt = (adj.grain / 100f).coerceIn(0f, 1f) * 32f
                val rng = Random(42)

                for (i in pixels.indices) {
                    val px = pixels[i]
                    val a = (px ushr 24) and 0xFF
                    if (a == 0) continue
                    var r = ((px shr 16) and 0xFF).toFloat()
                    var g = ((px shr 8) and 0xFF).toFloat()
                    var b = (px and 0xFF).toFloat()

                    if (hi != 0f || sh != 0f) {
                        val lum = ((0.299f * r + 0.587f * g + 0.114f * b) / 255f).coerceIn(0f, 1f)
                        val delta = hi * 68f * (lum * lum) + sh * 68f * ((1f - lum) * (1f - lum))
                        r += delta; g += delta; b += delta
                    }

                    if (vib != 0f) {
                        val gray = 0.299f * r + 0.587f * g + 0.114f * b
                        val maxC = max(r, max(g, b))
                        val minC = min(r, min(g, b))
                        val curSat = if (maxC > 0f) (maxC - minC) / 255f else 0f
                        val s = max(0f, 1f + vib * (1f - curSat))
                        r = gray + (r - gray) * s
                        g = gray + (g - gray) * s
                        b = gray + (b - gray) * s
                    }

                    if (grainAmt > 0f) {
                        val n = (rng.nextFloat() - 0.5f) * grainAmt
                        r += n; g += n; b += n
                    }

                    pixels[i] = (a shl 24) or
                        (r.toInt().coerceIn(0, 255) shl 16) or
                        (g.toInt().coerceIn(0, 255) shl 8) or
                        b.toInt().coerceIn(0, 255)
                }

                if (adj.sharpen > 1f) {
                    val amount = (adj.sharpen / 100f) * 1.35f
                    val copy = pixels.copyOf()
                    for (y in 1 until h - 1) {
                        val row = y * w
                        for (x in 1 until w - 1) {
                            val idx = row + x
                            val c = copy[idx]
                            val a = (c ushr 24) and 0xFF
                            if (a == 0) continue
                            val cr = (c shr 16) and 0xFF; val cg = (c shr 8) and 0xFF; val cb = c and 0xFF
                            val l = copy[idx - 1]; val r = copy[idx + 1]
                            val u = copy[idx - w]; val d = copy[idx + w]
                            val br = (((l shr 16) and 0xFF) + ((r shr 16) and 0xFF) + ((u shr 16) and 0xFF) + ((d shr 16) and 0xFF)) * 0.25f
                            val bg = (((l shr 8) and 0xFF) + ((r shr 8) and 0xFF) + ((u shr 8) and 0xFF) + ((d shr 8) and 0xFF)) * 0.25f
                            val bb = ((l and 0xFF) + (r and 0xFF) + (u and 0xFF) + (d and 0xFF)) * 0.25f
                            val nr = (cr + (cr - br) * amount).toInt().coerceIn(0, 255)
                            val ng = (cg + (cg - bg) * amount).toInt().coerceIn(0, 255)
                            val nb = (cb + (cb - bb) * amount).toInt().coerceIn(0, 255)
                            pixels[idx] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
                        }
                    }
                }
                work.setPixels(pixels, 0, w, 0, 0, w, h)
            }

            if (adj.vignette > 0f) {
                val canvas = Canvas(work)
                val cx = w / 2f
                val cy = h / 2f
                val radius = hypot(cx.toDouble(), cy.toDouble()).toFloat()
                val k = (adj.vignette / 100f).coerceIn(0f, 1f)
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx, cy, radius,
                        intArrayOf(Color.TRANSPARENT, Color.argb((k * 205).toInt(), 0, 0, 0)),
                        floatArrayOf(0.35f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            }

            work
        }

    fun fastBoxBlur(src: Bitmap, radius: Int): Bitmap {
        if (radius <= 0) return src
        val scale = if (radius >= 8) 0.25f else 0.5f
        val sw = max(4, (src.width * scale).toInt())
        val sh = max(4, (src.height * scale).toInt())
        val small = Bitmap.createScaledBitmap(src, sw, sh, true)
        val r = (radius * scale).toInt().coerceIn(1, 10)
        val pix = IntArray(sw * sh)
        val tmp = IntArray(sw * sh)
        small.getPixels(pix, 0, sw, 0, 0, sw, sh)

        // Horizontal pass
        for (y in 0 until sh) {
            val row = y * sw
            for (x in 0 until sw) {
                var aSum = 0; var rSum = 0; var gSum = 0; var bSum = 0; var cnt = 0
                for (dx in -r..r) {
                    val nx = (x + dx).coerceIn(0, sw - 1)
                    val px = pix[row + nx]
                    aSum += (px ushr 24) and 0xFF
                    rSum += (px shr 16) and 0xFF
                    gSum += (px shr 8) and 0xFF
                    bSum += px and 0xFF
                    cnt++
                }
                tmp[row + x] = ((aSum / cnt) shl 24) or ((rSum / cnt) shl 16) or ((gSum / cnt) shl 8) or (bSum / cnt)
            }
        }
        // Vertical pass
        for (x in 0 until sw) {
            for (y in 0 until sh) {
                var aSum = 0; var rSum = 0; var gSum = 0; var bSum = 0; var cnt = 0
                for (dy in -r..r) {
                    val ny = (y + dy).coerceIn(0, sh - 1)
                    val px = tmp[ny * sw + x]
                    aSum += (px ushr 24) and 0xFF
                    rSum += (px shr 16) and 0xFF
                    gSum += (px shr 8) and 0xFF
                    bSum += px and 0xFF
                    cnt++
                }
                pix[y * sw + x] = ((aSum / cnt) shl 24) or ((rSum / cnt) shl 16) or ((gSum / cnt) shl 8) or (bSum / cnt)
            }
        }
        small.setPixels(pix, 0, sw, 0, 0, sw, sh)
        return Bitmap.createScaledBitmap(small, src.width, src.height, true)
    }

    fun rotateAndFlip(src: Bitmap, degrees: Float, flipH: Boolean, flipV: Boolean): Bitmap {
        val m = Matrix().apply {
            postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
            postRotate(degrees)
        }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    fun cropBitmap(src: Bitmap, rectNorm: RectF): Bitmap {
        val left = (rectNorm.left * src.width).toInt().coerceIn(0, src.width - 10)
        val top = (rectNorm.top * src.height).toInt().coerceIn(0, src.height - 10)
        val right = (rectNorm.right * src.width).toInt().coerceIn(left + 10, src.width)
        val bottom = (rectNorm.bottom * src.height).toInt().coerceIn(top + 10, src.height)
        return Bitmap.createBitmap(src, left, top, right - left, bottom - top)
    }

    /**
     * Soften / Retouch skin area smoothly around a normalized touch point (or entire portrait).
     */
    suspend fun applyRetouchBrush(
        src: Bitmap,
        normX: Float,
        normY: Float,
        radiusNorm: Float = 0.08f,
        softenStrength: Float = 0.65f,
        brighten: Float = 0f
    ): Bitmap = withContext(Dispatchers.Default) {
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val blurred = fastBoxBlur(src, 7)
        val w = src.width
        val h = src.height
        val cx = normX * w
        val cy = normY * h
        val rad = max(12f, radiusNorm * min(w, h))
        val radSq = rad * rad

        val minX = (cx - rad).toInt().coerceIn(0, w - 1)
        val maxX = (cx + rad).toInt().coerceIn(0, w - 1)
        val minY = (cy - rad).toInt().coerceIn(0, h - 1)
        val maxY = (cy + rad).toInt().coerceIn(0, h - 1)

        for (y in minY..maxY) {
            for (x in minX..maxX) {
                val dSq = (x - cx) * (x - cx) + (y - cy) * (y - cy)
                if (dSq > radSq) continue
                val falloff = 1f - (dSq / radSq)
                val k = (falloff * softenStrength).coerceIn(0f, 1f)
                val op = out.getPixel(x, y)
                val bp = blurred.getPixel(x, y)
                val a = (op ushr 24) and 0xFF
                val r = (((op shr 16) and 0xFF) * (1 - k) + ((bp shr 16) and 0xFF) * k + brighten * falloff).toInt().coerceIn(0, 255)
                val g = (((op shr 8) and 0xFF) * (1 - k) + ((bp shr 8) and 0xFF) * k + brighten * falloff).toInt().coerceIn(0, 255)
                val b = ((op and 0xFF) * (1 - k) + (bp and 0xFF) * k + brighten * falloff).toInt().coerceIn(0, 255)
                out.setPixel(x, y, (a shl 24) or (r shl 16) or (g shl 8) or b)
            }
        }
        out
    }

    /**
     * Manual Cutout Erase/Restore brush between original bitmap and edited cutout bitmap.
     */
    fun applyMaskBrush(
        target: Bitmap,
        original: Bitmap,
        normX: Float,
        normY: Float,
        radiusNorm: Float,
        restore: Boolean
    ): Bitmap {
        val out = target.copy(Bitmap.Config.ARGB_8888, true)
        val w = out.width
        val h = out.height
        val cx = normX * w
        val cy = normY * h
        val rad = max(10f, radiusNorm * min(w, h))
        val radSq = rad * rad
        val minX = (cx - rad).toInt().coerceIn(0, w - 1)
        val maxX = (cx + rad).toInt().coerceIn(0, w - 1)
        val minY = (cy - rad).toInt().coerceIn(0, h - 1)
        val maxY = (cy + rad).toInt().coerceIn(0, h - 1)
        val sameSize = original.width == w && original.height == h

        for (y in minY..maxY) {
            for (x in minX..maxX) {
                val dSq = (x - cx) * (x - cx) + (y - cy) * (y - cy)
                if (dSq > radSq) continue
                val falloff = ((1f - dSq / radSq) * 2.2f).coerceIn(0f, 1f)
                if (restore && sameSize) {
                    val origPx = original.getPixel(x, y)
                    val curPx = out.getPixel(x, y)
                    val curA = (curPx ushr 24) and 0xFF
                    val newA = (curA + (255 - curA) * falloff).toInt().coerceIn(0, 255)
                    out.setPixel(x, y, (newA shl 24) or (origPx and 0x00FFFFFF))
                } else if (!restore) {
                    val curPx = out.getPixel(x, y)
                    val curA = (curPx ushr 24) and 0xFF
                    val newA = (curA * (1f - falloff)).toInt().coerceIn(0, 255)
                    out.setPixel(x, y, (newA shl 24) or (curPx and 0x00FFFFFF))
                }
            }
        }
        return out
    }

    /**
     * Composites full final image: Background + Subject/Photo + Strokes + Stickers/Text overlays.
     */
    fun compositeFinalBitmap(
        foreground: Bitmap,
        originalForBlur: Bitmap?,
        bgMode: BgMode,
        bgColor: Int,
        bgGrad: Pair<Int, Int>,
        bgImage: Bitmap?,
        strokes: List<DrawStroke>,
        overlays: List<OverlayItem>,
        drawTransparentIfEmpty: Boolean = true
    ): Bitmap {
        val w = foreground.width
        val h = foreground.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // 1. Background layer
        when (bgMode) {
            BgMode.NONE, BgMode.TRANSPARENT -> {
                if (!drawTransparentIfEmpty) {
                    canvas.drawColor(Color.WHITE)
                }
            }
            BgMode.COLOR -> canvas.drawColor(bgColor)
            BgMode.GRADIENT -> {
                val p = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, w.toFloat(), h.toFloat(),
                        bgGrad.first, bgGrad.second, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            }
            BgMode.BLUR -> {
                val base = originalForBlur ?: foreground
                val blurred = fastBoxBlur(base, 14)
                val scaled = Bitmap.createScaledBitmap(blurred, w, h, true)
                canvas.drawBitmap(scaled, 0f, 0f, null)
            }
            BgMode.IMAGE -> {
                if (bgImage != null) {
                    drawBitmapCover(canvas, bgImage, RectF(0f, 0f, w.toFloat(), h.toFloat()))
                } else {
                    canvas.drawColor(bgColor)
                }
            }
        }

        // 2. Foreground photo / cutout
        canvas.drawBitmap(foreground, 0f, 0f, null)

        // 3. Freehand strokes
        if (strokes.isNotEmpty()) {
            val layerId = canvas.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), null)
            for (s in strokes) {
                if (s.points.size < 2) continue
                val path = Path().apply {
                    moveTo(s.points[0].first * w, s.points[0].second * h)
                    for (i in 1 until s.points.size) {
                        lineTo(s.points[i].first * w, s.points[i].second * h)
                    }
                }
                val strokePx = (s.widthDp / 360f) * min(w, h)
                if (s.isNeon) {
                    val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = s.color
                        alpha = 110
                        style = Paint.Style.STROKE
                        strokeWidth = strokePx * 2.5f
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                    canvas.drawPath(path, glow)
                }
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (s.isEraser) Color.TRANSPARENT else s.color
                    alpha = (s.alpha * 255).toInt().coerceIn(0, 255)
                    style = Paint.Style.STROKE
                    strokeWidth = strokePx
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    if (s.isEraser) {
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                    }
                }
                canvas.drawPath(path, paint)
            }
            canvas.restoreToCount(layerId)
        }

        // 4. Text & Vector Sticker overlays
        for (item in overlays) {
            if (!item.visible) continue
            canvas.save()
            canvas.translate(item.xFraction * w, item.yFraction * h)
            canvas.rotate(item.rotation)
            canvas.scale(item.scale, item.scale)
            val baseSize = min(w, h) * 0.14f

            if (item.isText) {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = baseSize * 0.65f
                    textAlign = Paint.Align.CENTER
                    typeface = when {
                        item.bold && item.italic -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
                        item.bold -> Typeface.DEFAULT_BOLD
                        item.italic -> Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                        else -> Typeface.DEFAULT
                    }
                }
                val lines = item.text.split("\n")
                val lineH = paint.fontSpacing
                val totalH = lines.size * lineH
                val maxLineW = lines.maxOfOrNull { paint.measureText(it) } ?: 60f

                if (Color.alpha(item.bgColor) > 0) {
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = item.bgColor
                        alpha = (Color.alpha(item.bgColor) * item.opacity).toInt()
                    }
                    val rect = RectF(
                        -maxLineW / 2f - 28f,
                        -totalH / 2f - 16f,
                        maxLineW / 2f + 28f,
                        totalH / 2f + 16f
                    )
                    canvas.drawRoundRect(rect, 22f, 22f, bgPaint)
                }

                lines.forEachIndexed { i, line ->
                    val y = -totalH / 2f + lineH * (i + 0.72f)
                    if (item.strokeWidth > 0f) {
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = item.strokeWidth * 3f
                        paint.color = item.strokeColor
                        paint.alpha = (255 * item.opacity).toInt()
                        canvas.drawText(line, 0f, y, paint)
                    }
                    paint.style = Paint.Style.FILL
                    paint.color = item.color
                    paint.alpha = (Color.alpha(item.color) * item.opacity).toInt()
                    paint.setShadowLayer(8f, 0f, 3f, Color.argb(120, 0, 0, 0))
                    canvas.drawText(line, 0f, y, paint)
                }
            } else {
                drawStickerShape(canvas, item.stickerKind, baseSize * 1.15f, item.color, item.opacity)
            }
            canvas.restore()
        }

        return out
    }

    fun drawStickerShape(canvas: Canvas, kind: String, size: Float, color: Int, opacity: Float) {
        val r = size / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            alpha = (Color.alpha(color) * opacity).toInt().coerceIn(0, 255)
            style = Paint.Style.FILL
            setShadowLayer(10f, 0f, 4f, Color.argb(80, 0, 0, 0))
        }
        val path = Path()
        when (kind) {
            "circle" -> canvas.drawCircle(0f, 0f, r, paint)
            "rounded" -> canvas.drawRoundRect(-r, -r, r, r, r * 0.35f, r * 0.35f, paint)
            "diamond" -> {
                path.moveTo(0f, -r); path.lineTo(r, 0f); path.lineTo(0f, r); path.lineTo(-r, 0f); path.close()
                canvas.drawPath(path, paint)
            }
            "star" -> {
                for (i in 0 until 10) {
                    val rr = if (i % 2 == 0) r else r * 0.45f
                    val ang = Math.toRadians((i * 36 - 90).toDouble())
                    val x = (cos(ang) * rr).toFloat()
                    val y = (sin(ang) * rr).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                canvas.drawPath(path, paint)
            }
            "sparkle" -> {
                path.moveTo(0f, -r)
                path.lineTo(r * 0.22f, -r * 0.22f)
                path.lineTo(r, 0f)
                path.lineTo(r * 0.22f, r * 0.22f)
                path.lineTo(0f, r)
                path.lineTo(-r * 0.22f, r * 0.22f)
                path.lineTo(-r, 0f)
                path.lineTo(-r * 0.22f, -r * 0.22f)
                path.close()
                canvas.drawPath(path, paint)
            }
            "badge" -> {
                for (i in 0 until 24) {
                    val rr = if (i % 2 == 0) r else r * 0.82f
                    val ang = Math.toRadians((i * 15 - 90).toDouble())
                    val x = (cos(ang) * rr).toFloat()
                    val y = (sin(ang) * rr).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                canvas.drawPath(path, paint)
            }
            "heart" -> {
                path.moveTo(0f, r * 0.88f)
                path.cubicTo(-r * 1.15f, r * 0.2f, -r * 1.05f, -r * 0.85f, 0f, -r * 0.28f)
                path.cubicTo(r * 1.05f, -r * 0.85f, r * 1.15f, r * 0.2f, 0f, r * 0.88f)
                path.close()
                canvas.drawPath(path, paint)
            }
            "arrow" -> {
                path.moveTo(-r, -r * 0.35f)
                path.lineTo(r * 0.2f, -r * 0.35f)
                path.lineTo(r * 0.2f, -r * 0.82f)
                path.lineTo(r, 0f)
                path.lineTo(r * 0.2f, r * 0.82f)
                path.lineTo(r * 0.2f, r * 0.35f)
                path.lineTo(-r, r * 0.35f)
                path.close()
                canvas.drawPath(path, paint)
            }
            "crown" -> {
                path.moveTo(-r, r * 0.65f)
                path.lineTo(-r * 0.8f, -r * 0.45f)
                path.lineTo(-r * 0.35f, r * 0.08f)
                path.lineTo(0f, -r * 0.72f)
                path.lineTo(r * 0.35f, r * 0.08f)
                path.lineTo(r * 0.8f, -r * 0.45f)
                path.lineTo(r, r * 0.65f)
                path.close()
                canvas.drawPath(path, paint)
            }
            "flame" -> {
                path.moveTo(0f, -r)
                path.cubicTo(r * 0.7f, -r * 0.3f, r * 0.9f, r * 0.5f, 0f, r)
                path.cubicTo(-r * 0.9f, r * 0.5f, -r * 0.7f, -r * 0.3f, 0f, -r)
                path.close()
                canvas.drawPath(path, paint)
            }
            "bubble" -> {
                canvas.drawRoundRect(-r, -r * 0.8f, r, r * 0.45f, r * 0.3f, r * 0.3f, paint)
                path.moveTo(-r * 0.35f, r * 0.4f)
                path.lineTo(-r * 0.55f, r * 0.92f)
                path.lineTo(0f, r * 0.4f)
                path.close()
                canvas.drawPath(path, paint)
            }
            else -> {
                canvas.drawRoundRect(-r * 1.15f, -r * 0.48f, r * 1.15f, r * 0.48f, r * 0.48f, r * 0.48f, paint)
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.BLACK
                    textSize = r * 0.52f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("LOCAL", 0f, r * 0.18f, tp)
            }
        }
    }

    fun drawBitmapCover(canvas: Canvas, bitmap: Bitmap, dst: RectF) {
        val br = bitmap.width.toFloat() / max(1, bitmap.height)
        val dr = dst.width() / max(1f, dst.height())
        val srcRect = if (br > dr) {
            val newW = (bitmap.height * dr).toInt()
            val x = (bitmap.width - newW) / 2
            android.graphics.Rect(x, 0, x + newW, bitmap.height)
        } else {
            val newH = (bitmap.width / dr).toInt()
            val y = (bitmap.height - newH) / 2
            android.graphics.Rect(0, y, bitmap.width, y + newH)
        }
        canvas.drawBitmap(bitmap, srcRect, dst, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    /**
     * Generates a rich offline sample portrait/art canvas if the user taps Edit without picking a photo yet.
     */
    fun createSampleArtwork(width: Int = 1080, height: Int = 1350): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val sky = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(0xFF1A1438.toInt(), 0xFF7B335E.toInt(), 0xFFFF7A59.toInt(), 0xFFFFD07B.toInt()),
                floatArrayOf(0f, 0.36f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), sky)
        val sun = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.52f, height * 0.56f, width * 0.36f,
                intArrayOf(0xFFFFF8D6.toInt(), 0xFFFFC15E.toInt(), 0x00FF7A59),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(width * 0.52f, height * 0.56f, width * 0.36f, sun)

        fun ridge(baseY: Float, color: Int, amp: Float, phase: Double) {
            val p = Path().apply { moveTo(0f, height.toFloat()) }
            var x = 0f
            while (x <= width) {
                val y = baseY - (kotlin.math.abs(sin(x * 0.004 + phase)) * amp).toFloat()
                p.lineTo(x, y)
                x += 24f
            }
            p.lineTo(width.toFloat(), height.toFloat())
            p.close()
            c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        }
        ridge(height * 0.72f, 0xFF43214D.toInt(), 150f, 0.8)
        ridge(height * 0.82f, 0xFF211432.toInt(), 120f, 2.5)
        return bmp
    }
}
