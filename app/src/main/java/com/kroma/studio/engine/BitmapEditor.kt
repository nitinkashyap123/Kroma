package com.kroma.studio.engine

import android.content.Context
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
import com.kroma.studio.data.FontLibrary
import com.kroma.studio.model.BUILT_IN_FILTERS
import com.kroma.studio.model.BgMode
import com.kroma.studio.model.DrawStroke
import com.kroma.studio.model.FrameStyle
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

                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            totalScale, 0f, 0f, 0f, rOff,
                            0f, totalScale, 0f, 0f, gOff,
                            0f, 0f, totalScale, 0f, bOff,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            if (adj.saturation != 0f) {
                cm.postConcat(ColorMatrix().apply { setSaturation((1f + adj.saturation / 100f).coerceIn(0f, 3f)) })
            }
            if (kotlin.math.abs(adj.hue) > 0.5f) {
                val rad = Math.toRadians(adj.hue.toDouble())
                val cs = cos(rad).toFloat()
                val sn = sin(rad).toFloat()
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            0.213f + cs * 0.787f - sn * 0.213f, 0.715f - cs * 0.715f - sn * 0.715f, 0.072f - cs * 0.072f + sn * 0.928f, 0f, 0f,
                            0.213f - cs * 0.213f + sn * 0.143f, 0.715f + cs * 0.285f + sn * 0.14f, 0.072f - cs * 0.072f - sn * 0.283f, 0f, 0f,
                            0.213f - cs * 0.213f - sn * 0.787f, 0.715f - cs * 0.715f + sn * 0.715f, 0.072f + cs * 0.928f + sn * 0.072f, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }

            Canvas(work).drawBitmap(
                source, 0f, 0f,
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
                    colorFilter = ColorMatrixColorFilter(cm)
                }
            )

            if (adj.blur > 0.4f) {
                work = fastBoxBlur(work, adj.blur.toInt().coerceIn(1, 18))
            }

            val needsPixelPass = adj.highlights != 0f || adj.shadows != 0f ||
                adj.vibrance != 0f || adj.sharpen > 1f || adj.grain > 0f

            if (needsPixelPass) {
                val pixels = IntArray(w * h)
                work.getPixels(pixels, 0, w, 0, 0, w, h)
                val hi = adj.highlights / 100f
                val sh = adj.shadows / 100f
                val vib = adj.vibrance / 100f
                val grainAmt = (adj.grain / 100f).coerceIn(0f, 1f) * 30f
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
                        val d = hi * 65f * (lum * lum) + sh * 65f * ((1f - lum) * (1f - lum))
                        r += d; g += d; b += d
                    }
                    if (vib != 0f) {
                        val gray = 0.299f * r + 0.587f * g + 0.114f * b
                        val maxC = max(r, max(g, b))
                        val minC = min(r, min(g, b))
                        val curSat = if (maxC > 0f) (maxC - minC) / 255f else 0f
                        val s = max(0f, 1f + vib * (1f - curSat))
                        r = gray + (r - gray) * s; g = gray + (g - gray) * s; b = gray + (b - gray) * s
                    }
                    if (grainAmt > 0f) {
                        val n = (rng.nextFloat() - 0.5f) * grainAmt
                        r += n; g += n; b += n
                    }
                    pixels[i] = (a shl 24) or (r.toInt().coerceIn(0, 255) shl 16) or
                        (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
                }

                if (adj.sharpen > 1f) {
                    val amount = (adj.sharpen / 100f) * 1.2f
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
                            pixels[idx] = (a shl 24) or
                                ((cr + (cr - br) * amount).toInt().coerceIn(0, 255) shl 16) or
                                ((cg + (cg - bg) * amount).toInt().coerceIn(0, 255) shl 8) or
                                (cb + (cb - bb) * amount).toInt().coerceIn(0, 255)
                        }
                    }
                }
                work.setPixels(pixels, 0, w, 0, 0, w, h)
            }

            if (adj.vignette > 0f) {
                val canvas = Canvas(work)
                val cx = w / 2f; val cy = h / 2f
                val radius = hypot(cx.toDouble(), cy.toDouble()).toFloat()
                val k = (adj.vignette / 100f).coerceIn(0f, 1f)
                canvas.drawRect(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            cx, cy, radius,
                            intArrayOf(Color.TRANSPARENT, Color.argb((k * 205).toInt(), 0, 0, 0)),
                            floatArrayOf(0.35f, 1f), Shader.TileMode.CLAMP
                        )
                    }
                )
            }
            work
        }

    fun fastBoxBlur(src: Bitmap, radius: Int): Bitmap {
        if (radius <= 0) return src
        val scale = if (radius >= 8) 0.35f else 0.5f
        val sw = max(8, (src.width * scale).toInt())
        val sh = max(8, (src.height * scale).toInt())
        val small = Bitmap.createScaledBitmap(src, sw, sh, true)
        val r = (radius * scale).toInt().coerceIn(1, 10)
        val pix = IntArray(sw * sh)
        val tmp = IntArray(sw * sh)
        small.getPixels(pix, 0, sw, 0, 0, sw, sh)
        for (y in 0 until sh) {
            val row = y * sw
            for (x in 0 until sw) {
                var aS = 0; var rS = 0; var gS = 0; var bS = 0; var cnt = 0
                for (dx in -r..r) {
                    val px = pix[row + (x + dx).coerceIn(0, sw - 1)]
                    aS += (px ushr 24) and 0xFF; rS += (px shr 16) and 0xFF
                    gS += (px shr 8) and 0xFF; bS += px and 0xFF; cnt++
                }
                tmp[row + x] = ((aS / cnt) shl 24) or ((rS / cnt) shl 16) or ((gS / cnt) shl 8) or (bS / cnt)
            }
        }
        for (x in 0 until sw) {
            for (y in 0 until sh) {
                var aS = 0; var rS = 0; var gS = 0; var bS = 0; var cnt = 0
                for (dy in -r..r) {
                    val px = tmp[(y + dy).coerceIn(0, sh - 1) * sw + x]
                    aS += (px ushr 24) and 0xFF; rS += (px shr 16) and 0xFF
                    gS += (px shr 8) and 0xFF; bS += px and 0xFF; cnt++
                }
                pix[y * sw + x] = ((aS / cnt) shl 24) or ((rS / cnt) shl 16) or ((gS / cnt) shl 8) or (bS / cnt)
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
     * Ultra-fast hardware Canvas Erase / Restore brush — ZERO pixel loop lag, 100% accurate coordinates!
     */
    fun applyMaskBrushSegment(
        target: Bitmap,
        original: Bitmap,
        x0Norm: Float,
        y0Norm: Float,
        x1Norm: Float,
        y1Norm: Float,
        radiusNorm: Float,
        restore: Boolean
    ): Bitmap {
        val out = target.copy(Bitmap.Config.ARGB_8888, true)
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val cx0 = x0Norm * w
        val cy0 = y0Norm * h
        val cx1 = x1Norm * w
        val cy1 = y1Norm * h
        val radPx = max(8f, radiusNorm * min(w, h))

        val c = Canvas(out)
        if (!restore) {
            val erasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.TRANSPARENT
                strokeWidth = radPx * 2f
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            }
            c.drawLine(cx0, cy0, cx1, cy1, erasePaint)
            c.drawCircle(cx1, cy1, radPx, erasePaint.apply { style = Paint.Style.FILL })
        } else {
            // Paint original pixels back inside a clipped round brush path!
            val maskPath = Path().apply {
                addCircle(cx1, cy1, radPx, Path.Direction.CW)
                if (hypot((cx1 - cx0).toDouble(), (cy1 - cy0).toDouble()) > 1.5) {
                    val steps = max(2, (hypot((cx1 - cx0).toDouble(), (cy1 - cy0).toDouble()) / (radPx * 0.4f)).toInt())
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps
                        addCircle(cx0 + (cx1 - cx0) * t, cy0 + (cy1 - cy0) * t, radPx, Path.Direction.CW)
                    }
                }
            }
            c.save()
            c.clipPath(maskPath)
            val srcFitted = if (original.width == out.width && original.height == out.height) {
                original
            } else {
                Bitmap.createScaledBitmap(original, out.width, out.height, true)
            }
            c.drawBitmap(srcFitted, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
            c.restore()
        }
        return out
    }

    suspend fun applyRetouchBrush(
        src: Bitmap,
        normX: Float,
        normY: Float,
        radiusNorm: Float = 0.08f,
        softenStrength: Float = 0.65f,
        brighten: Float = 0f
    ): Bitmap = withContext(Dispatchers.Default) {
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val w = src.width
        val h = src.height
        val cx = normX * w
        val cy = normY * h
        val rad = max(16f, radiusNorm * min(w, h))
        val minX = (cx - rad).toInt().coerceIn(0, w - 1)
        val maxX = (cx + rad).toInt().coerceIn(0, w - 1)
        val minY = (cy - rad).toInt().coerceIn(0, h - 1)
        val maxY = (cy + rad).toInt().coerceIn(0, h - 1)

        val roiW = (maxX - minX + 1).coerceAtLeast(1)
        val roiH = (maxY - minY + 1).coerceAtLeast(1)
        val roi = Bitmap.createBitmap(src, minX, minY, roiW, roiH)
        val blurredRoi = fastBoxBlur(roi, 7)

        val radSq = rad * rad
        for (dy in 0 until roiH) {
            val y = minY + dy
            for (dx in 0 until roiW) {
                val x = minX + dx
                val dSq = (x - cx) * (x - cx) + (y - cy) * (y - cy)
                if (dSq > radSq) continue
                val falloff = 1f - (dSq / radSq)
                val k = (falloff * softenStrength).coerceIn(0f, 1f)
                val op = roi.getPixel(dx, dy)
                val bp = blurredRoi.getPixel(dx, dy)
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
     * HD Final Composite: Background + Subject + Shape Mask / Frame + Freehand Strokes + 118-font Text & Stickers.
     */
    fun compositeFinalBitmap(
        context: Context?,
        foreground: Bitmap,
        originalForBlur: Bitmap?,
        bgMode: BgMode,
        bgColor: Int,
        bgGrad: Pair<Int, Int>,
        bgImage: Bitmap?,
        frameStyle: FrameStyle,
        strokes: List<DrawStroke>,
        overlays: List<OverlayItem>,
        includeStrokes: Boolean = true,
        drawTransparentIfEmpty: Boolean = true
    ): Bitmap {
        val w = foreground.width
        val h = foreground.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val crispPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)

        // Optional Shape Mask clip on photo+background
        val isMask = frameStyle in listOf(
            FrameStyle.CIRCLE_MASK, FrameStyle.HEART_MASK, FrameStyle.STAR_MASK, FrameStyle.DIAMOND_MASK
        )
        if (isMask) {
            val maskPath = Path()
            val cx = w / 2f; val cy = h / 2f
            val r = min(w, h) * 0.46f
            when (frameStyle) {
                FrameStyle.CIRCLE_MASK -> maskPath.addCircle(cx, cy, r, Path.Direction.CW)
                FrameStyle.DIAMOND_MASK -> {
                    maskPath.moveTo(cx, cy - r); maskPath.lineTo(cx + r, cy); maskPath.lineTo(cx, cy + r); maskPath.lineTo(cx - r, cy); maskPath.close()
                }
                FrameStyle.STAR_MASK -> {
                    for (i in 0 until 10) {
                        val rr = if (i % 2 == 0) r else r * 0.46f
                        val ang = Math.toRadians((i * 36 - 90).toDouble())
                        val x = cx + (cos(ang) * rr).toFloat()
                        val y = cy + (sin(ang) * rr).toFloat()
                        if (i == 0) maskPath.moveTo(x, y) else maskPath.lineTo(x, y)
                    }
                    maskPath.close()
                }
                FrameStyle.HEART_MASK -> {
                    maskPath.moveTo(cx, cy + r * 0.85f)
                    maskPath.cubicTo(cx - r * 1.15f, cy + r * 0.2f, cx - r * 1.05f, cy - r * 0.85f, cx, cy - r * 0.28f)
                    maskPath.cubicTo(cx + r * 1.05f, cy - r * 0.85f, cx + r * 1.15f, cy + r * 0.2f, cx, cy + r * 0.85f)
                    maskPath.close()
                }
                else -> Unit
            }
            canvas.save()
            canvas.clipPath(maskPath)
        } else if (frameStyle == FrameStyle.ROUNDED) {
            val p = Path().apply {
                addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), min(w, h) * 0.08f, min(w, h) * 0.08f, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(p)
        }

        // 1. Background Layer
        when (bgMode) {
            BgMode.NONE, BgMode.TRANSPARENT -> if (!drawTransparentIfEmpty) canvas.drawColor(Color.WHITE)
            BgMode.COLOR -> canvas.drawColor(bgColor)
            BgMode.GRADIENT -> {
                canvas.drawRect(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    Paint().apply {
                        shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), bgGrad.first, bgGrad.second, Shader.TileMode.CLAMP)
                    }
                )
            }
            BgMode.BLUR -> {
                val base = originalForBlur ?: foreground
                val blurred = fastBoxBlur(base, 14)
                canvas.drawBitmap(Bitmap.createScaledBitmap(blurred, w, h, true), 0f, 0f, crispPaint)
            }
            BgMode.IMAGE -> {
                if (bgImage != null) drawBitmapCover(canvas, bgImage, RectF(0f, 0f, w.toFloat(), h.toFloat()))
                else canvas.drawColor(bgColor)
            }
        }

        // 2. Foreground photo / cutout
        canvas.drawBitmap(foreground, 0f, 0f, crispPaint)

        if (isMask || frameStyle == FrameStyle.ROUNDED) canvas.restore()

        // Optional Border Frames
        when (frameStyle) {
            FrameStyle.WHITE -> {
                val bw = min(w, h) * 0.045f
                canvas.drawRect(bw / 2f, bw / 2f, w - bw / 2f, h - bw / 2f, Paint().apply {
                    color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = bw
                })
            }
            FrameStyle.BLACK -> {
                val bw = min(w, h) * 0.045f
                canvas.drawRect(bw / 2f, bw / 2f, w - bw / 2f, h - bw / 2f, Paint().apply {
                    color = Color.parseColor("#111827"); style = Paint.Style.STROKE; strokeWidth = bw
                })
            }
            FrameStyle.POLAROID -> {
                val side = min(w, h) * 0.045f
                val bottom = min(w, h) * 0.14f
                val fp = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
                canvas.drawRect(0f, 0f, w.toFloat(), side, fp)
                canvas.drawRect(0f, 0f, side, h.toFloat(), fp)
                canvas.drawRect(w - side, 0f, w.toFloat(), h.toFloat(), fp)
                canvas.drawRect(0f, h - bottom, w.toFloat(), h.toFloat(), fp)
            }
            FrameStyle.GRADIENT -> {
                val bw = min(w, h) * 0.048f
                canvas.drawRect(bw / 2f, bw / 2f, w - bw / 2f, h - bw / 2f, Paint().apply {
                    style = Paint.Style.STROKE
                    strokeWidth = bw
                    shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFFFF7A59.toInt(), 0xFF6DD5FA.toInt(), Shader.TileMode.CLAMP)
                })
            }
            else -> Unit
        }

        // 3. Freehand Strokes (baked when exporting or needed)
        if (includeStrokes && strokes.isNotEmpty()) {
            val layerId = canvas.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), null)
            for (s in strokes) {
                if (s.points.size < 2) continue
                val path = Path().apply {
                    moveTo(s.points[0].first * w, s.points[0].second * h)
                    for (i in 1 until s.points.size) lineTo(s.points[i].first * w, s.points[i].second * h)
                }
                val strokePx = max(2f, s.widthPxNorm * min(w, h))
                if (s.isNeon) {
                    canvas.drawPath(
                        path,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = s.color; alpha = 110; style = Paint.Style.STROKE
                            strokeWidth = strokePx * 2.5f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
                        }
                    )
                }
                canvas.drawPath(
                    path,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (s.isEraser) Color.TRANSPARENT else s.color
                        alpha = (s.alpha * 255).toInt().coerceIn(0, 255)
                        style = Paint.Style.STROKE
                        strokeWidth = strokePx
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        if (s.isEraser) xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                    }
                )
            }
            canvas.restoreToCount(layerId)
        }

        // 4. Text (118 Fonts + Full Styling!) & Vector Sticker Overlays
        for (item in overlays) {
            if (!item.visible) continue
            canvas.save()
            canvas.translate(item.xFraction * w, item.yFraction * h)
            canvas.rotate(item.rotation)
            canvas.scale(item.scale, item.scale)
            val baseSize = min(w, h) * 0.14f

            if (item.isText) {
                val fontMeta = FontLibrary.findById(item.fontId)
                val displayTxt = if (item.uppercase) item.text.uppercase() else item.text
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                    textSize = baseSize * 0.65f
                    typeface = FontLibrary.getTypeface(context, item.fontId, item.bold, item.italic)
                    letterSpacing = item.letterSpacing + fontMeta.letterSpacingBias
                    textScaleX = fontMeta.scaleXBias
                    isUnderlineText = item.underline
                    textAlign = when (item.align) {
                        0 -> Paint.Align.LEFT
                        2 -> Paint.Align.RIGHT
                        else -> Paint.Align.CENTER
                    }
                }
                val lines = displayTxt.split("\n")
                val lineH = paint.fontSpacing * item.lineHeight
                val totalH = lines.size * lineH
                val maxLineW = lines.maxOfOrNull { paint.measureText(it) } ?: 60f
                val anchorX = when (item.align) {
                    0 -> -maxLineW / 2f
                    2 -> maxLineW / 2f
                    else -> 0f
                }

                if (Color.alpha(item.bgColor) > 0 && kotlin.math.abs(item.curve) < 3f) {
                    canvas.drawRoundRect(
                        RectF(-maxLineW / 2f - 30f, -totalH / 2f - 18f, maxLineW / 2f + 30f, totalH / 2f + 18f),
                        item.bgRadius, item.bgRadius,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = item.bgColor
                            alpha = (Color.alpha(item.bgColor) * item.opacity).toInt()
                        }
                    )
                }

                val fillShader = if (item.useGradient) {
                    LinearGradient(
                        -maxLineW / 2f, -totalH / 2f, maxLineW / 2f, totalH / 2f,
                        item.color, item.color2, Shader.TileMode.CLAMP
                    )
                } else null

                if (kotlin.math.abs(item.curve) >= 3f) {
                    // Curved / Arched text (iconic Picsart feature!)
                    val single = displayTxt.replace("\n", " ")
                    val radius = (maxLineW * 2.2f) * (100f / max(15f, kotlin.math.abs(item.curve)))
                    val arcPath = Path()
                    val oval = RectF(-radius, -radius, radius, radius)
                    if (item.curve > 0) {
                        arcPath.addArc(oval, 180f, 180f)
                        canvas.translate(0f, radius * 0.45f)
                    } else {
                        arcPath.addArc(oval, 180f, -180f)
                        canvas.translate(0f, -radius * 0.45f)
                    }
                    paint.textAlign = Paint.Align.CENTER
                    if (item.strokeWidth > 0f) {
                        paint.shader = null
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = item.strokeWidth * 3f
                        paint.color = item.strokeColor
                        paint.alpha = (255 * item.opacity).toInt()
                        canvas.drawTextOnPath(single, arcPath, 0f, 0f, paint)
                    }
                    paint.style = Paint.Style.FILL
                    paint.shader = fillShader
                    paint.color = item.color
                    paint.alpha = (Color.alpha(item.color) * item.opacity).toInt()
                    if (item.shadowBlur > 0f) paint.setShadowLayer(item.shadowBlur, 0f, 4f, Color.argb(140, 0, 0, 0))
                    canvas.drawTextOnPath(single, arcPath, 0f, 0f, paint)
                } else {
                    lines.forEachIndexed { i, line ->
                        val y = -totalH / 2f + lineH * (i + 0.72f)
                        if (item.strokeWidth > 0f) {
                            paint.shader = null
                            paint.style = Paint.Style.STROKE
                            paint.strokeWidth = item.strokeWidth * 3f
                            paint.color = item.strokeColor
                            paint.alpha = (255 * item.opacity).toInt()
                            canvas.drawText(line, anchorX, y, paint)
                        }
                        paint.style = Paint.Style.FILL
                        paint.shader = fillShader
                        paint.color = item.color
                        paint.alpha = (Color.alpha(item.color) * item.opacity).toInt()
                        if (item.shadowBlur > 0f) {
                            paint.setShadowLayer(item.shadowBlur, 0f, 4f, Color.argb(140, 0, 0, 0))
                        } else {
                            paint.clearShadowLayer()
                        }
                        canvas.drawText(line, anchorX, y, paint)
                    }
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
                    val x = (cos(ang) * rr).toFloat(); val y = (sin(ang) * rr).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close(); canvas.drawPath(path, paint)
            }
            "sparkle" -> {
                path.moveTo(0f, -r); path.lineTo(r * 0.22f, -r * 0.22f); path.lineTo(r, 0f)
                path.lineTo(r * 0.22f, r * 0.22f); path.lineTo(0f, r); path.lineTo(-r * 0.22f, r * 0.22f)
                path.lineTo(-r, 0f); path.lineTo(-r * 0.22f, -r * 0.22f); path.close()
                canvas.drawPath(path, paint)
            }
            "badge" -> {
                for (i in 0 until 24) {
                    val rr = if (i % 2 == 0) r else r * 0.82f
                    val ang = Math.toRadians((i * 15 - 90).toDouble())
                    val x = (cos(ang) * rr).toFloat(); val y = (sin(ang) * rr).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close(); canvas.drawPath(path, paint)
            }
            "heart" -> {
                path.moveTo(0f, r * 0.88f)
                path.cubicTo(-r * 1.15f, r * 0.2f, -r * 1.05f, -r * 0.85f, 0f, -r * 0.28f)
                path.cubicTo(r * 1.05f, -r * 0.85f, r * 1.15f, r * 0.2f, 0f, r * 0.88f)
                path.close(); canvas.drawPath(path, paint)
            }
            "arrow" -> {
                path.moveTo(-r, -r * 0.35f); path.lineTo(r * 0.2f, -r * 0.35f); path.lineTo(r * 0.2f, -r * 0.82f)
                path.lineTo(r, 0f); path.lineTo(r * 0.2f, r * 0.82f); path.lineTo(r * 0.2f, r * 0.35f)
                path.lineTo(-r, r * 0.35f); path.close(); canvas.drawPath(path, paint)
            }
            "crown" -> {
                path.moveTo(-r, r * 0.65f); path.lineTo(-r * 0.8f, -r * 0.45f); path.lineTo(-r * 0.35f, r * 0.08f)
                path.lineTo(0f, -r * 0.72f); path.lineTo(r * 0.35f, r * 0.08f); path.lineTo(r * 0.8f, -r * 0.45f)
                path.lineTo(r, r * 0.65f); path.close(); canvas.drawPath(path, paint)
            }
            "flame" -> {
                path.moveTo(0f, -r); path.cubicTo(r * 0.7f, -r * 0.3f, r * 0.9f, r * 0.5f, 0f, r)
                path.cubicTo(-r * 0.9f, r * 0.5f, -r * 0.7f, -r * 0.3f, 0f, -r); path.close()
                canvas.drawPath(path, paint)
            }
            "bubble" -> {
                canvas.drawRoundRect(-r, -r * 0.8f, r, r * 0.45f, r * 0.3f, r * 0.3f, paint)
                path.moveTo(-r * 0.35f, r * 0.4f); path.lineTo(-r * 0.55f, r * 0.92f); path.lineTo(0f, r * 0.4f)
                path.close(); canvas.drawPath(path, paint)
            }
            else -> {
                canvas.drawRoundRect(-r * 1.15f, -r * 0.48f, r * 1.15f, r * 0.48f, r * 0.48f, r * 0.48f, paint)
                canvas.drawText("LOCAL", 0f, r * 0.18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.BLACK; textSize = r * 0.52f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
                })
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
        canvas.drawBitmap(bitmap, srcRect, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    fun createSampleArtwork(width: Int = 1080, height: Int = 1350): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(0xFF1A1438.toInt(), 0xFF7B335E.toInt(), 0xFFFF7A59.toInt(), 0xFFFFD07B.toInt()),
                floatArrayOf(0f, 0.36f, 0.72f, 1f), Shader.TileMode.CLAMP
            )
        })
        c.drawCircle(width * 0.52f, height * 0.56f, width * 0.36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.52f, height * 0.56f, width * 0.36f,
                intArrayOf(0xFFFFF8D6.toInt(), 0xFFFFC15E.toInt(), 0x00FF7A59),
                floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP
            )
        })
        fun ridge(baseY: Float, color: Int, amp: Float, phase: Double) {
            val p = Path().apply { moveTo(0f, height.toFloat()) }
            var x = 0f
            while (x <= width) {
                p.lineTo(x, baseY - (kotlin.math.abs(sin(x * 0.004 + phase)) * amp).toFloat())
                x += 24f
            }
            p.lineTo(width.toFloat(), height.toFloat()); p.close()
            c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        }
        ridge(height * 0.72f, 0xFF43214D.toInt(), 150f, 0.8)
        ridge(height * 0.82f, 0xFF211432.toInt(), 120f, 2.5)
        return bmp
    }
}
