package com.kroma.studio.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.CropOriginal
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Rotate90DegreesCcw
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.kroma.studio.data.FontCategory
import com.kroma.studio.data.FontLibrary
import com.kroma.studio.data.MediaStorage
import com.kroma.studio.data.PicsartApiClient
import com.kroma.studio.engine.BackgroundRemover
import com.kroma.studio.engine.BitmapEditor
import com.kroma.studio.model.BUILT_IN_FILTERS
import com.kroma.studio.model.BgMode
import com.kroma.studio.model.DrawStroke
import com.kroma.studio.model.EditorTab
import com.kroma.studio.model.FrameStyle
import com.kroma.studio.model.OverlayItem
import com.kroma.studio.model.PRESET_BG_COLORS
import com.kroma.studio.model.PRESET_GRADIENTS
import com.kroma.studio.model.PhotoAdjustments
import com.kroma.studio.model.STICKER_KINDS
import com.kroma.studio.ui.theme.KromaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.min

private val ADJUST_ITEMS = listOf(
    "brightness" to "Bright", "contrast" to "Contrast", "saturation" to "Sat",
    "exposure" to "Exposure", "highlights" to "Highlights", "shadows" to "Shadows",
    "warmth" to "Warmth", "tint" to "Tint", "vibrance" to "Vibrance",
    "hue" to "Hue", "sharpen" to "Sharpen", "blur" to "Blur",
    "fade" to "Fade", "vignette" to "Vignette", "grain" to "Grain"
)

private val COLOR_SWATCHES = PRESET_BG_COLORS

@Composable
fun PhotoEditorScreen(
    initialBitmap: Bitmap,
    initialTab: EditorTab,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var baseBitmap by remember { mutableStateOf(initialBitmap) }
    var untouchedOriginal by remember { mutableStateOf(initialBitmap) }
    val undoStack = remember { mutableStateListOf<Bitmap>() }
    val redoStack = remember { mutableStateListOf<Bitmap>() }

    var activeTab by remember { mutableStateOf(initialTab) }
    var adjustments by remember { mutableStateOf(PhotoAdjustments()) }
    var activeAdjustKey by remember { mutableStateOf("brightness") }
    var frameStyle by remember { mutableStateOf(FrameStyle.NONE) }

    // Background removal & replacement
    var bgMode by remember { mutableStateOf(BgMode.NONE) }
    var bgColor by remember { mutableIntStateOf(android.graphics.Color.WHITE) }
    var bgGrad by remember { mutableStateOf(PRESET_GRADIENTS[0]) }
    var bgImage by remember { mutableStateOf<Bitmap?>(null) }
    var cutoutTool by remember { mutableStateOf("ai") } // ai | wand | wand-global | erase | restore
    var wandTolerance by remember { mutableFloatStateOf(38f) }
    var cutoutBrushSize by remember { mutableFloatStateOf(0.065f) }

    // Retouch
    var retouchMode by remember { mutableStateOf("smooth") }
    var retouchStrength by remember { mutableFloatStateOf(0.65f) }
    var isRetouchBusy by remember { mutableStateOf(false) }

    // Crop
    var cropMode by remember { mutableStateOf(false) }
    var cropRect by remember { mutableStateOf(android.graphics.RectF(0.08f, 0.08f, 0.92f, 0.92f)) }

    // Smooth real-time Draw layer (rendered on Compose Canvas overlay at 60fps!)
    val strokes = remember { mutableStateListOf<DrawStroke>() }
    var activeStrokePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var drawColor by remember { mutableIntStateOf(Color(0xFFFF7A59).toArgb()) }
    var drawWidthNorm by remember { mutableFloatStateOf(0.018f) }
    var drawMode by remember { mutableStateOf("pen") } // pen | neon | highlight | eraser

    // Text & Sticker Overlays
    val overlays = remember { mutableStateListOf<OverlayItem>() }
    var selectedOverlayId by remember { mutableStateOf<String?>(null) }
    var textSubTab by remember { mutableStateOf("style") } // style | color | spacing | curve
    var showTextInputDialog by remember { mutableStateOf(false) }
    var isCreatingNewText by remember { mutableStateOf(true) }
    var editingTextValue by remember { mutableStateOf("Kroma Studio") }
    var showFontPickerDialog by remember { mutableStateOf(false) }
    var fontSearch by remember { mutableStateOf("") }
    var fontCategory by remember { mutableStateOf(FontCategory.ALL) }
    var fontRefreshTick by remember { mutableIntStateOf(0) }

    // Canvas Zoom & Pan (single-source-of-truth transform on parent Box!)
    var canvasZoom by remember { mutableFloatStateOf(1f) }
    var canvasPanX by remember { mutableFloatStateOf(0f) }
    var canvasPanY by remember { mutableFloatStateOf(0f) }
    var brushCursorNorm by remember { mutableStateOf<Pair<Float, Float>?>(null) }

    // Preview & UI state
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(initialBitmap) }
    var showOriginal by remember { mutableStateOf(false) }
    var busyMessage by remember { mutableStateOf<String?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var canvasBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var filterThumbs by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }

    val bgImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = BackgroundRemover.loadBitmapFromUri(context, uri, 1600)
                if (bmp != null) {
                    bgImage = bmp
                    bgMode = BgMode.IMAGE
                }
            }
        }
    }

    // Back button exits dialogs/crop/zoom cleanly, then goes back to Home
    BackHandler {
        when {
            showFontPickerDialog -> showFontPickerDialog = false
            showTextInputDialog -> showTextInputDialog = false
            showExportDialog -> showExportDialog = false
            cropMode -> cropMode = false
            canvasZoom > 1.05f -> { canvasZoom = 1f; canvasPanX = 0f; canvasPanY = 0f }
            else -> onBack()
        }
    }

    fun pushUndo(snapshot: Bitmap) {
        undoStack.add(snapshot)
        if (undoStack.size > 6) undoStack.removeAt(0)
        redoStack.clear()
    }

    /**
     * Exact UNTRANSFORMED screen touch -> normalized image pixel (0..1, 0..1).
     * Returns NULL if touch lands outside the actual displayed photo bounds (prevents random edge lines!).
     */
    fun boxTouchToImageNorm(pos: Offset, bmpW: Int, bmpH: Int): Pair<Float, Float>? {
        val cw = canvasBoxSize.width.toFloat()
        val ch = canvasBoxSize.height.toFloat()
        if (cw <= 0f || ch <= 0f || bmpW <= 0 || bmpH <= 0) return null
        // 1. Invert graphicsLayer(scaleX/Y = canvasZoom, translationX/Y = canvasPanX/Y) centered on Box
        val cx = cw / 2f
        val cy = ch / 2f
        val localX = (pos.x - cx - canvasPanX) / canvasZoom + cx
        val localY = (pos.y - cy - canvasPanY) / canvasZoom + cy
        // 2. Compute ContentScale.Fit displayed image rect inside Box
        val fitScale = min(cw / bmpW, ch / bmpH)
        val dispW = bmpW * fitScale
        val dispH = bmpH * fitScale
        val left = (cw - dispW) / 2f
        val top = (ch - dispH) / 2f
        // 3. Reject touches outside the photo!
        if (localX < left || localX > left + dispW || localY < top || localY > top + dispH) return null
        return ((localX - left) / dispW) to ((localY - top) / dispH)
    }

    // Generate crisp filter preview thumbnails
    LaunchedEffect(baseBitmap) {
        val thumb = withContext(Dispatchers.Default) {
            val scale = 128f / maxOf(baseBitmap.width, baseBitmap.height)
            Bitmap.createScaledBitmap(
                baseBitmap,
                (baseBitmap.width * scale).toInt().coerceAtLeast(32),
                (baseBitmap.height * scale).toInt().coerceAtLeast(32),
                true
            )
        }
        val map = mutableMapOf<String, Bitmap>()
        for (preset in BUILT_IN_FILTERS) {
            map[preset.id] = BitmapEditor.applyAdjustments(
                thumb,
                PhotoAdjustments(filterId = preset.id, filterIntensity = 100f)
            )
        }
        filterThumbs = map
    }

    // Composite HD preview (freehand strokes are rendered LIVE in Compose Canvas above for 60fps!)
    LaunchedEffect(
        baseBitmap, adjustments, bgMode, bgColor, bgGrad, bgImage,
        frameStyle, overlays.toList(), fontRefreshTick
    ) {
        delay(16)
        val adjBmp = BitmapEditor.applyAdjustments(baseBitmap, adjustments)
        val comp = withContext(Dispatchers.Default) {
            BitmapEditor.compositeFinalBitmap(
                context = context,
                foreground = adjBmp,
                originalForBlur = untouchedOriginal,
                bgMode = bgMode,
                bgColor = bgColor,
                bgGrad = bgGrad,
                bgImage = bgImage,
                frameStyle = frameStyle,
                strokes = emptyList(),
                overlays = overlays.toList(),
                includeStrokes = false,
                drawTransparentIfEmpty = true
            )
        }
        renderedBitmap = comp
    }

    suspend fun buildFinalExportBitmap(isPng: Boolean): Bitmap {
        val adjBmp = BitmapEditor.applyAdjustments(baseBitmap, adjustments)
        return withContext(Dispatchers.Default) {
            BitmapEditor.compositeFinalBitmap(
                context = context,
                foreground = adjBmp,
                originalForBlur = untouchedOriginal,
                bgMode = bgMode,
                bgColor = bgColor,
                bgGrad = bgGrad,
                bgImage = bgImage,
                frameStyle = frameStyle,
                strokes = strokes.toList(),
                overlays = overlays.toList(),
                includeStrokes = true,
                drawTransparentIfEmpty = isPng
            )
        }
    }

    fun runExport(format: Bitmap.CompressFormat, quality: Int) {
        showExportDialog = false
        busyMessage = "Saving HD image..."
        scope.launch {
            val finalBmp = buildFinalExportBitmap(format == Bitmap.CompressFormat.PNG)
            val uri = MediaStorage.saveBitmapToGallery(context, finalBmp, format, quality, "Kroma")
            busyMessage = null
            if (uri != null) {
                Toast.makeText(
                    context,
                    "Saved HD ${finalBmp.width}×${finalBmp.height} to Pictures/Kroma!",
                    Toast.LENGTH_SHORT
                ).show()
                onSaved()
            } else {
                Toast.makeText(context, "Failed to save image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun runShare() {
        showExportDialog = false
        busyMessage = "Preparing share..."
        scope.launch {
            val finalBmp = buildFinalExportBitmap(false)
            val ok = withContext(Dispatchers.IO) {
                try {
                    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                    val file = File(dir, "kroma_share_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(file).use { out ->
                        finalBmp.compress(Bitmap.CompressFormat.JPEG, 96, out)
                    }
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/jpeg"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Kroma Creation"))
                    true
                } catch (_: Exception) {
                    false
                }
            }
            busyMessage = null
            if (!ok) Toast.makeText(context, "Could not open share sheet", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KromaColors.EditorBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(KromaColors.EditorBar)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (activeTab == EditorTab.DRAW && strokes.isNotEmpty()) {
                            strokes.removeAt(strokes.lastIndex)
                        } else if (undoStack.isNotEmpty()) {
                            redoStack.add(baseBitmap)
                            baseBitmap = undoStack.removeAt(undoStack.lastIndex)
                        } else if (strokes.isNotEmpty()) {
                            strokes.removeAt(strokes.lastIndex)
                        }
                    },
                    enabled = undoStack.isNotEmpty() || strokes.isNotEmpty()
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo, "Undo",
                        tint = if (undoStack.isNotEmpty() || strokes.isNotEmpty()) Color.White else Color.Gray
                    )
                }
                IconButton(
                    onClick = {
                        if (redoStack.isNotEmpty()) {
                            undoStack.add(baseBitmap)
                            baseBitmap = redoStack.removeAt(redoStack.lastIndex)
                        }
                    },
                    enabled = redoStack.isNotEmpty()
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo, "Redo",
                        tint = if (redoStack.isNotEmpty()) Color.White else Color.Gray
                    )
                }
                IconButton(onClick = { showOriginal = !showOriginal }) {
                    Icon(
                        Icons.Outlined.Compare, "Before / After",
                        tint = if (showOriginal) KromaColors.AccentAlt else Color.White
                    )
                }
            }
            Button(
                onClick = { showExportDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = KromaColors.Accent),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.height(36.dp)
            ) {
                Icon(Icons.Outlined.Download, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        // === CENTER INTERACTIVE STAGE (single untransformed pointerInput!) ===
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(6.dp)
                .clipToBounds()
                .onSizeChanged { canvasBoxSize = it }
                .pointerInput(
                    activeTab, cutoutTool, wandTolerance, cutoutBrushSize,
                    retouchMode, retouchStrength, drawMode, drawColor, drawWidthNorm,
                    selectedOverlayId, baseBitmap, canvasZoom, canvasPanX, canvasPanY
                ) {
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        val startNorm = boxTouchToImageNorm(firstDown.position, baseBitmap.width, baseBitmap.height)
                        var lastNorm = startNorm
                        var lastPos = firstDown.position
                        var isMultiTouch = false
                        var didPushUndo = false
                        var movedDistance = 0f
                        val strokePts = mutableListOf<Pair<Float, Float>>()

                        if (activeTab == EditorTab.DRAW && startNorm != null) {
                            strokePts.add(startNorm)
                            activeStrokePoints = strokePts.toList()
                        }
                        if ((activeTab == EditorTab.REMOVE_BG && (cutoutTool == "erase" || cutoutTool == "restore")) || activeTab == EditorTab.RETOUCH) {
                            brushCursorNorm = startNorm
                        }

                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            // 2+ FINGERS: ALWAYS smoothly pinch-zoom & pan in ANY mode!
                            if (pressed.size >= 2) {
                                isMultiTouch = true
                                activeStrokePoints = emptyList()
                                brushCursorNorm = null
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val newZoom = (canvasZoom * zoomChange).coerceIn(1f, 5f)
                                val maxPanX = (size.width * (newZoom - 1f)) / 2f
                                val maxPanY = (size.height * (newZoom - 1f)) / 2f
                                canvasZoom = newZoom
                                canvasPanX = (canvasPanX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                canvasPanY = (canvasPanY + panChange.y).coerceIn(-maxPanY, maxPanY)
                                event.changes.forEach { it.consume() }
                                continue
                            }

                            if (isMultiTouch) continue

                            val cur = pressed[0]
                            val delta = cur.position - lastPos
                            movedDistance += delta.getDistance()
                            val curNorm = boxTouchToImageNorm(cur.position, baseBitmap.width, baseBitmap.height)

                            when {
                                // === DRAW ===
                                activeTab == EditorTab.DRAW && curNorm != null -> {
                                    if (strokePts.isEmpty() ||
                                        kotlin.math.hypot((curNorm.first - strokePts.last().first).toDouble(), (curNorm.second - strokePts.last().second).toDouble()) > 0.002
                                    ) {
                                        strokePts.add(curNorm)
                                        activeStrokePoints = strokePts.toList()
                                    }
                                    cur.consume()
                                }

                                // === ERASE / RESTORE BRUSH ===
                                activeTab == EditorTab.REMOVE_BG && (cutoutTool == "erase" || cutoutTool == "restore") && curNorm != null -> {
                                    brushCursorNorm = curNorm
                                    if (!didPushUndo) { pushUndo(baseBitmap); didPushUndo = true }
                                    val prevN = lastNorm ?: curNorm
                                    baseBitmap = BitmapEditor.applyMaskBrushSegment(
                                        target = baseBitmap,
                                        original = untouchedOriginal,
                                        x0Norm = prevN.first,
                                        y0Norm = prevN.second,
                                        x1Norm = curNorm.first,
                                        y1Norm = curNorm.second,
                                        radiusNorm = cutoutBrushSize,
                                        restore = (cutoutTool == "restore")
                                    )
                                    if (bgMode == BgMode.NONE && cutoutTool == "erase") bgMode = BgMode.TRANSPARENT
                                    cur.consume()
                                }

                                // === RETOUCH BRUSH ===
                                activeTab == EditorTab.RETOUCH && curNorm != null -> {
                                    brushCursorNorm = curNorm
                                    if (!isRetouchBusy && movedDistance > 4f) {
                                        if (!didPushUndo) { pushUndo(baseBitmap); didPushUndo = true }
                                        isRetouchBusy = true
                                        val pt = curNorm
                                        scope.launch {
                                            try {
                                                baseBitmap = BitmapEditor.applyRetouchBrush(
                                                    src = baseBitmap,
                                                    normX = pt.first,
                                                    normY = pt.second,
                                                    radiusNorm = 0.085f,
                                                    softenStrength = if (retouchMode == "smooth") retouchStrength else 0.25f,
                                                    brighten = if (retouchMode == "brighten") 28f * retouchStrength else 0f
                                                )
                                            } finally {
                                                isRetouchBusy = false
                                            }
                                        }
                                    }
                                    cur.consume()
                                }

                                // === TEXT / STICKER DRAG ===
                                (activeTab == EditorTab.TEXT || activeTab == EditorTab.STICKERS) && selectedOverlayId != null -> {
                                    val idx = overlays.indexOfFirst { it.id == selectedOverlayId }
                                    if (idx >= 0 && curNorm != null && lastNorm != null) {
                                        val item = overlays[idx]
                                        overlays[idx] = item.copy(
                                            xFraction = (item.xFraction + (curNorm.first - lastNorm.first)).coerceIn(0.04f, 0.96f),
                                            yFraction = (item.yFraction + (curNorm.second - lastNorm.second)).coerceIn(0.04f, 0.96f)
                                        )
                                        cur.consume()
                                    }
                                }

                                // === 1-FINGER PAN WHEN ZOOMED IN VIEW MODES ===
                                canvasZoom > 1.03f && !(activeTab == EditorTab.REMOVE_BG && (cutoutTool == "wand" || cutoutTool == "wand-global")) -> {
                                    val maxPanX = (size.width * (canvasZoom - 1f)) / 2f
                                    val maxPanY = (size.height * (canvasZoom - 1f)) / 2f
                                    canvasPanX = (canvasPanX + delta.x).coerceIn(-maxPanX, maxPanX)
                                    canvasPanY = (canvasPanY + delta.y).coerceIn(-maxPanY, maxPanY)
                                    cur.consume()
                                }
                            }

                            lastPos = cur.position
                            lastNorm = curNorm
                        } while (true)

                        brushCursorNorm = null

                        // Finish Draw stroke cleanly
                        if (activeTab == EditorTab.DRAW && !isMultiTouch && strokePts.size >= 2) {
                            strokes.add(
                                DrawStroke(
                                    points = strokePts.toList(),
                                    color = drawColor,
                                    widthPxNorm = drawWidthNorm,
                                    alpha = if (drawMode == "highlight") 0.42f else 1f,
                                    isNeon = drawMode == "neon",
                                    isEraser = drawMode == "eraser"
                                )
                            )
                        }
                        activeStrokePoints = emptyList()

                        // Handle clean single-tap for Magic Wand color remover
                        if (!isMultiTouch && movedDistance < 14f && startNorm != null &&
                            activeTab == EditorTab.REMOVE_BG && (cutoutTool == "wand" || cutoutTool == "wand-global")
                        ) {
                            busyMessage = "Removing tapped color..."
                            scope.launch {
                                pushUndo(baseBitmap)
                                baseBitmap = if (cutoutTool == "wand") {
                                    BackgroundRemover.removeColorConnectedAt(
                                        baseBitmap, startNorm.first, startNorm.second, wandTolerance.toInt()
                                    )
                                } else {
                                    BackgroundRemover.removeColorGlobalAt(
                                        baseBitmap, startNorm.first, startNorm.second, wandTolerance.toInt()
                                    )
                                }
                                bgMode = BgMode.TRANSPARENT
                                busyMessage = null
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val dispBmp = if (showOriginal) untouchedOriginal else renderedBitmap

            // Transparency checkerboard
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cell = 14.dp.toPx()
                val cols = (size.width / cell).toInt() + 1
                val rows = (size.height / cell).toInt() + 1
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        drawRect(
                            color = if ((r + c) % 2 == 0) Color(0xFF1A1F2B) else Color(0xFF232938),
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell, cell)
                        )
                    }
                }
            }

            // Transformed photo + LIVE 60fps strokes + live brush ring!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = canvasZoom
                        scaleY = canvasZoom
                        translationX = canvasPanX
                        translationY = canvasPanY
                    },
                contentAlignment = Alignment.Center
            ) {
                if (dispBmp != null) {
                    Image(
                        bitmap = dispBmp.asImageBitmap(),
                        contentDescription = "Canvas",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Live Compose Canvas for committed + in-progress Draw strokes & brush cursor ring
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bmp = dispBmp ?: return@Canvas
                    val fitScale = min(size.width / bmp.width, size.height / bmp.height)
                    val dw = bmp.width * fitScale
                    val dh = bmp.height * fitScale
                    val ox = (size.width - dw) / 2f
                    val oy = (size.height - dh) / 2f

                    if (!showOriginal) {
                        // Draw committed strokes
                        for (s in strokes) {
                            if (s.points.size < 2) continue
                            val path = Path().apply {
                                moveTo(ox + s.points[0].first * dw, oy + s.points[0].second * dh)
                                for (i in 1 until s.points.size) {
                                    lineTo(ox + s.points[i].first * dw, oy + s.points[i].second * dh)
                                }
                            }
                            val pxW = (s.widthPxNorm * min(dw, dh)).coerceAtLeast(2f)
                            if (s.isNeon) {
                                drawPath(
                                    path,
                                    color = Color(s.color).copy(alpha = 0.42f),
                                    style = Stroke(width = pxW * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                            drawPath(
                                path,
                                color = (if (s.isEraser) Color(0xFF1A1F2B) else Color(s.color)).copy(alpha = s.alpha),
                                style = Stroke(width = pxW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        // Draw active in-progress stroke instantly at 60fps
                        if (activeStrokePoints.size >= 2) {
                            val path = Path().apply {
                                moveTo(ox + activeStrokePoints[0].first * dw, oy + activeStrokePoints[0].second * dh)
                                for (i in 1 until activeStrokePoints.size) {
                                    lineTo(ox + activeStrokePoints[i].first * dw, oy + activeStrokePoints[i].second * dh)
                                }
                            }
                            val pxW = (drawWidthNorm * min(dw, dh)).coerceAtLeast(2f)
                            if (drawMode == "neon") {
                                drawPath(
                                    path,
                                    color = Color(drawColor).copy(alpha = 0.42f),
                                    style = Stroke(width = pxW * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                            drawPath(
                                path,
                                color = (if (drawMode == "eraser") Color(0xFF1A1F2B) else Color(drawColor))
                                    .copy(alpha = if (drawMode == "highlight") 0.42f else 1f),
                                style = Stroke(width = pxW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }

                    // Live Brush Cursor Circle so you ALWAYS see exact erase/restore/retouch spot!
                    brushCursorNorm?.let { (nx, ny) ->
                        val rNorm = if (activeTab == EditorTab.RETOUCH) 0.085f else cutoutBrushSize
                        val rPx = rNorm * min(dw, dh)
                        drawCircle(
                            color = if (activeTab == EditorTab.REMOVE_BG && cutoutTool == "restore") KromaColors.CardBackgrounds else Color.White,
                            radius = rPx,
                            center = Offset(ox + nx * dw, oy + ny * dh),
                            style = Stroke(width = (2.dp.toPx() / canvasZoom).coerceAtLeast(1f))
                        )
                    }

                    // Crop box
                    if (activeTab == EditorTab.TOOLS && cropMode) {
                        val l = ox + cropRect.left * dw
                        val t = oy + cropRect.top * dh
                        val r = ox + cropRect.right * dw
                        val b = oy + cropRect.bottom * dh
                        drawRect(Color.White, Offset(l, t), Size(r - l, b - t), style = Stroke(3.dp.toPx() / canvasZoom))
                        val tw = (r - l) / 3f; val th = (b - t) / 3f
                        for (i in 1..2) {
                            drawLine(Color.White.copy(alpha = 0.55f), Offset(l + tw * i, t), Offset(l + tw * i, b), 1.dp.toPx() / canvasZoom)
                            drawLine(Color.White.copy(alpha = 0.55f), Offset(l, t + th * i), Offset(r, t + th * i), 1.dp.toPx() / canvasZoom)
                        }
                    }
                }
            }

            // Floating Zoom Controls (top right)
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (canvasZoom > 1.05f) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.clickable { canvasZoom = 1f; canvasPanX = 0f; canvasPanY = 0f }
                    ) {
                        Text(
                            "${"%.1f".format(canvasZoom)}× Reset",
                            color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.clickable {
                        if (canvasZoom < 2.5f) canvasZoom = (canvasZoom + 1f).coerceAtMost(5f)
                        else { canvasZoom = 1f; canvasPanX = 0f; canvasPanY = 0f }
                    }
                ) {
                    Text(
                        if (canvasZoom < 2.5f) "Zoom +" else "1×",
                        color = KromaColors.AccentAlt, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Live HD dimensions badge
            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
            ) {
                Text(
                    if (showOriginal) "ORIGINAL" else "${baseBitmap.width}×${baseBitmap.height}",
                    color = if (showOriginal) KromaColors.AccentAlt else Color.White.copy(alpha = 0.85f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }

            // Busy indicator
            if (busyMessage != null) {
                Surface(color = Color.Black.copy(alpha = 0.8f), shape = RoundedCornerShape(16.dp)) {
                    Row(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = KromaColors.AccentAlt, modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(busyMessage!!, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // === BOTTOM TOOL SHEET ===
        Surface(
            color = KromaColors.EditorBar,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (activeTab) {
                    // TOOLS: Auto Enhance, Crop, Rotate, Flip, Resize, Optional Picsart Cloud Upscale/Face Enhance
                    EditorTab.TOOLS -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            MiniActionBtn(Icons.Outlined.AutoAwesome, "Auto Fix") {
                                adjustments = adjustments.copy(contrast = 14f, vibrance = 20f, shadows = 16f, highlights = -10f, sharpen = 22f)
                                Toast.makeText(context, "Auto-Enhanced!", Toast.LENGTH_SHORT).show()
                            }
                            MiniActionBtn(Icons.Outlined.Crop, "Crop") { cropMode = !cropMode }
                            MiniActionBtn(Icons.Outlined.Rotate90DegreesCcw, "-90°") {
                                pushUndo(baseBitmap); baseBitmap = BitmapEditor.rotateAndFlip(baseBitmap, -90f, false, false)
                            }
                            MiniActionBtn(Icons.Outlined.Rotate90DegreesCw, "+90°") {
                                pushUndo(baseBitmap); baseBitmap = BitmapEditor.rotateAndFlip(baseBitmap, 90f, false, false)
                            }
                            MiniActionBtn(Icons.Outlined.Flip, "Flip H") {
                                pushUndo(baseBitmap); baseBitmap = BitmapEditor.rotateAndFlip(baseBitmap, 0f, true, false)
                            }
                            MiniActionBtn(Icons.Outlined.Flip, "Flip V") {
                                pushUndo(baseBitmap); baseBitmap = BitmapEditor.rotateAndFlip(baseBitmap, 0f, false, true)
                            }
                        }
                        if (cropMode) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf("1:1" to 1f, "4:5" to 0.8f, "16:9" to 16f / 9f, "9:16" to 9f / 16f, "4:3" to 4f / 3f, "3:2" to 1.5f)) { (label, r) ->
                                    FilterChipBox(label, false) {
                                        val imgR = baseBitmap.width.toFloat() / maxOf(1, baseBitmap.height)
                                        var nw = 0.88f; var nh = nw * (imgR / r)
                                        if (nh > 0.9f) { nh = 0.9f; nw = nh * (r / imgR) }
                                        val l = (1f - nw) / 2f; val t = (1f - nh) / 2f
                                        cropRect = android.graphics.RectF(l, t, l + nw, t + nh)
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    pushUndo(baseBitmap)
                                    baseBitmap = BitmapEditor.cropBitmap(baseBitmap, cropRect)
                                    untouchedOriginal = baseBitmap
                                    cropMode = false
                                    Toast.makeText(context, "Cropped ${baseBitmap.width}×${baseBitmap.height}", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = KromaColors.Accent),
                                modifier = Modifier.fillMaxWidth().height(36.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) { Text("Apply Crop", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                        } else if (PicsartApiClient.hasApiKey(context)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        busyMessage = "Picsart Upscaling 2×..."
                                        scope.launch {
                                            val res = PicsartApiClient.upscale(PicsartApiClient.getApiKey(context), baseBitmap, 2)
                                            busyMessage = null
                                            res.onSuccess { pushUndo(baseBitmap); baseBitmap = it }
                                                .onFailure { Toast.makeText(context, it.message ?: "Error", Toast.LENGTH_SHORT).show() }
                                        }
                                    },
                                    modifier = Modifier.weight(1f).height(34.dp), shape = RoundedCornerShape(8.dp)
                                ) { Text("AI Upscale 2×", color = KromaColors.CardEffects, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                OutlinedButton(
                                    onClick = {
                                        busyMessage = "Picsart Face Enhance..."
                                        scope.launch {
                                            val res = PicsartApiClient.enhanceFace(PicsartApiClient.getApiKey(context), baseBitmap)
                                            busyMessage = null
                                            res.onSuccess { pushUndo(baseBitmap); baseBitmap = it }
                                                .onFailure { Toast.makeText(context, it.message ?: "Error", Toast.LENGTH_SHORT).show() }
                                        }
                                    },
                                    modifier = Modifier.weight(1f).height(34.dp), shape = RoundedCornerShape(8.dp)
                                ) { Text("Face Enhance", color = KromaColors.CardRetouch, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }

                    // ADJUST
                    EditorTab.ADJUST -> {
                        val (value, range) = when (activeAdjustKey) {
                            "brightness" -> adjustments.brightness to (-100f..100f)
                            "contrast" -> adjustments.contrast to (-100f..100f)
                            "saturation" -> adjustments.saturation to (-100f..100f)
                            "exposure" -> adjustments.exposure to (-100f..100f)
                            "highlights" -> adjustments.highlights to (-100f..100f)
                            "shadows" -> adjustments.shadows to (-100f..100f)
                            "warmth" -> adjustments.warmth to (-100f..100f)
                            "tint" -> adjustments.tint to (-100f..100f)
                            "vibrance" -> adjustments.vibrance to (-100f..100f)
                            "hue" -> adjustments.hue to (-180f..180f)
                            "sharpen" -> adjustments.sharpen to (0f..100f)
                            "blur" -> adjustments.blur to (0f..20f)
                            "fade" -> adjustments.fade to (0f..100f)
                            "vignette" -> adjustments.vignette to (0f..100f)
                            else -> adjustments.grain to (0f..100f)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${ADJUST_ITEMS.find { it.first == activeAdjustKey }?.second}: ${value.toInt()}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Reset", color = KromaColors.Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { adjustments = PhotoAdjustments() })
                        }
                        Slider(
                            value = value,
                            onValueChange = { v ->
                                adjustments = when (activeAdjustKey) {
                                    "brightness" -> adjustments.copy(brightness = v)
                                    "contrast" -> adjustments.copy(contrast = v)
                                    "saturation" -> adjustments.copy(saturation = v)
                                    "exposure" -> adjustments.copy(exposure = v)
                                    "highlights" -> adjustments.copy(highlights = v)
                                    "shadows" -> adjustments.copy(shadows = v)
                                    "warmth" -> adjustments.copy(warmth = v)
                                    "tint" -> adjustments.copy(tint = v)
                                    "vibrance" -> adjustments.copy(vibrance = v)
                                    "hue" -> adjustments.copy(hue = v)
                                    "sharpen" -> adjustments.copy(sharpen = v)
                                    "blur" -> adjustments.copy(blur = v)
                                    "fade" -> adjustments.copy(fade = v)
                                    "vignette" -> adjustments.copy(vignette = v)
                                    else -> adjustments.copy(grain = v)
                                }
                            },
                            valueRange = range,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ADJUST_ITEMS) { (key, label) -> FilterChipBox(label, activeAdjustKey == key) { activeAdjustKey = key } }
                        }
                    }

                    // FX FILTERS
                    EditorTab.FILTERS -> {
                        if (adjustments.filterId != "none") {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Intensity", color = KromaColors.Muted, fontSize = 11.sp)
                                Slider(
                                    value = adjustments.filterIntensity,
                                    onValueChange = { adjustments = adjustments.copy(filterIntensity = it) },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.CardEffects)
                                )
                                Text("${adjustments.filterIntensity.toInt()}%", color = Color.White, fontSize = 11.sp)
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(BUILT_IN_FILTERS) { preset ->
                                val active = adjustments.filterId == preset.id
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        adjustments = adjustments.copy(filterId = preset.id, filterIntensity = 100f)
                                    }
                                ) {
                                    Box(
                                        modifier = Modifier.size(62.dp).clip(RoundedCornerShape(10.dp))
                                            .border(if (active) 2.5.dp else 1.dp, if (active) KromaColors.CardEffects else KromaColors.EditorBorder, RoundedCornerShape(10.dp))
                                            .background(KromaColors.EditorCard)
                                    ) {
                                        filterThumbs[preset.id]?.let {
                                            Image(it.asImageBitmap(), preset.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        }
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(preset.name, color = if (active) KromaColors.CardEffects else Color.White, fontSize = 10.sp)
                                }
                            }
                        }
                    }

                    // CUTOUT / AI BACKGROUND REMOVER (Subject Segmentation + Selfie + Edge + Exact Brush!)
                    EditorTab.REMOVE_BG -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    busyMessage = "AI Removing Background..."
                                    scope.launch {
                                        pushUndo(baseBitmap)
                                        val res = BackgroundRemover.removeBackgroundSmart(baseBitmap)
                                        baseBitmap = res.bitmap
                                        bgMode = BgMode.TRANSPARENT
                                        busyMessage = null
                                        Toast.makeText(context, "${res.method} complete!", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = KromaColors.CardBackgrounds),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(38.dp)
                            ) {
                                Text("AI Remove BG", color = KromaColors.Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    busyMessage = "Auto edge removing..."
                                    scope.launch {
                                        pushUndo(baseBitmap)
                                        baseBitmap = BackgroundRemover.removeBackgroundByColorCorners(baseBitmap, wandTolerance.toInt())
                                        bgMode = BgMode.TRANSPARENT
                                        busyMessage = null
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(38.dp)
                            ) { Text("Auto Color", color = Color.White, fontSize = 12.sp) }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (PicsartApiClient.hasApiKey(context)) {
                                item {
                                    FilterChipBox("Picsart Cloud", false) {
                                        busyMessage = "Picsart API Cutout..."
                                        scope.launch {
                                            val r = PicsartApiClient.removeBackground(PicsartApiClient.getApiKey(context), baseBitmap)
                                            busyMessage = null
                                            r.onSuccess { pushUndo(baseBitmap); baseBitmap = it; bgMode = BgMode.TRANSPARENT }
                                                .onFailure { Toast.makeText(context, it.message ?: "API error", Toast.LENGTH_LONG).show() }
                                        }
                                    }
                                }
                            }
                            item { FilterChipBox("Erase", cutoutTool == "erase") { cutoutTool = "erase" } }
                            item { FilterChipBox("Restore", cutoutTool == "restore") { cutoutTool = "restore" } }
                            item { FilterChipBox("Magic Tap", cutoutTool == "wand") { cutoutTool = "wand" } }
                            item { FilterChipBox("Color All", cutoutTool == "wand-global") { cutoutTool = "wand-global" } }
                            item {
                                FilterChipBox("Reset", false) {
                                    pushUndo(baseBitmap); baseBitmap = untouchedOriginal; bgMode = BgMode.NONE
                                }
                            }
                        }
                        if (cutoutTool == "erase" || cutoutTool == "restore") {
                            Text("Slide on photo to $cutoutTool • Pinch 2 fingers to zoom", color = KromaColors.Muted, fontSize = 11.sp)
                            Slider(
                                value = cutoutBrushSize,
                                onValueChange = { cutoutBrushSize = it },
                                valueRange = 0.02f..0.16f,
                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.CardBackgrounds)
                            )
                        } else if (cutoutTool == "wand" || cutoutTool == "wand-global") {
                            Text("Tap the color to remove • Tolerance: ${wandTolerance.toInt()}", color = KromaColors.Muted, fontSize = 11.sp)
                            Slider(
                                value = wandTolerance,
                                onValueChange = { wandTolerance = it },
                                valueRange = 8f..110f,
                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.CardBackgrounds)
                            )
                        }
                    }

                    // RETOUCH
                    EditorTab.RETOUCH -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChipBox("Smooth Brush", retouchMode == "smooth") { retouchMode = "smooth" }
                            FilterChipBox("Brighten Brush", retouchMode == "brighten") { retouchMode = "brighten" }
                        }
                        Slider(
                            value = retouchStrength,
                            onValueChange = { retouchStrength = it },
                            valueRange = 0.2f..1f,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.CardRetouch)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { FilterChipBox("Soft Portrait", false) { adjustments = adjustments.copy(brightness = 8f, highlights = -8f, shadows = 18f, fade = 12f, blur = 1f) } }
                            item { FilterChipBox("Warm Glow", false) { adjustments = adjustments.copy(warmth = 20f, brightness = 10f, vibrance = 18f, vignette = 14f) } }
                            item { FilterChipBox("Crisp Eyes", false) { adjustments = adjustments.copy(sharpen = 50f, contrast = 18f, highlights = 10f) } }
                            item { FilterChipBox("Radiant Skin", false) { adjustments = adjustments.copy(exposure = 12f, warmth = 10f, shadows = 20f, contrast = 6f) } }
                        }
                    }

                    // BACKGROUNDS
                    EditorTab.BACKGROUND -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { FilterChipBox("Transparent", bgMode == BgMode.TRANSPARENT) { bgMode = BgMode.TRANSPARENT } }
                            item { FilterChipBox("Bokeh Blur", bgMode == BgMode.BLUR) { bgMode = BgMode.BLUR } }
                            item {
                                FilterChipBox("Gallery Photo", bgMode == BgMode.IMAGE) {
                                    bgImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PRESET_BG_COLORS) { c ->
                                val argb = c.toArgb()
                                Box(
                                    modifier = Modifier.size(32.dp).clip(CircleShape).background(c)
                                        .border(if (bgMode == BgMode.COLOR && bgColor == argb) 2.5.dp else 1.dp, if (bgMode == BgMode.COLOR && bgColor == argb) KromaColors.Accent else Color.White.copy(alpha = 0.25f), CircleShape)
                                        .clickable { bgColor = argb; bgMode = BgMode.COLOR }
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PRESET_GRADIENTS) { g ->
                                Box(
                                    modifier = Modifier.width(56.dp).height(28.dp).clip(RoundedCornerShape(8.dp))
                                        .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(g.first), Color(g.second))))
                                        .clickable { bgGrad = g; bgMode = BgMode.GRADIENT }
                                )
                            }
                        }
                    }

                    // FRAMES & SHAPE MASKS (NEW!)
                    EditorTab.FRAMES -> {
                        Text("Borders & Shape Masks", color = KromaColors.Muted, fontSize = 11.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(FrameStyle.entries) { fs ->
                                FilterChipBox(fs.label, frameStyle == fs) { frameStyle = fs }
                            }
                        }
                    }

                    // TEXT (118+ FONTS + KEYBOARD-SAFE MODAL EDITOR + ALL FONT EDIT FEATURES!)
                    EditorTab.TEXT -> {
                        val selIdx = overlays.indexOfFirst { it.id == selectedOverlayId && it.isText }
                        val sel = if (selIdx >= 0) overlays[selIdx] else null

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    isCreatingNewText = true
                                    editingTextValue = ""
                                    showTextInputDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = KromaColors.Accent),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(38.dp)
                            ) { Text("+ Add Text", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                            if (sel != null) {
                                OutlinedButton(
                                    onClick = {
                                        isCreatingNewText = false
                                        editingTextValue = sel.text
                                        showTextInputDialog = true
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).height(38.dp)
                                ) {
                                    Icon(Icons.Outlined.Edit, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit Text", color = Color.White, fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { showFontPickerDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1.1f).height(38.dp)
                                ) {
                                    Text(
                                        FontLibrary.findById(sel.fontId).name,
                                        color = KromaColors.CardEffects,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (sel != null) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item { FilterChipBox("Style", textSubTab == "style") { textSubTab = "style" } }
                                item { FilterChipBox("Color", textSubTab == "color") { textSubTab = "color" } }
                                item { FilterChipBox("Spacing", textSubTab == "spacing") { textSubTab = "spacing" } }
                                item { FilterChipBox("Curve", textSubTab == "curve") { textSubTab = "curve" } }
                            }

                            when (textSubTab) {
                                "style" -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChipBox("B", sel.bold) { overlays[selIdx] = sel.copy(bold = !sel.bold) }
                                        FilterChipBox("I", sel.italic) { overlays[selIdx] = sel.copy(italic = !sel.italic) }
                                        FilterChipBox("U", sel.underline) { overlays[selIdx] = sel.copy(underline = !sel.underline) }
                                        FilterChipBox("AA", sel.uppercase) { overlays[selIdx] = sel.copy(uppercase = !sel.uppercase) }
                                        FilterChipBox("Stroke", sel.strokeWidth > 0f) { overlays[selIdx] = sel.copy(strokeWidth = if (sel.strokeWidth > 0f) 0f else 4f) }
                                        FilterChipBox("Pill", android.graphics.Color.alpha(sel.bgColor) > 0) {
                                            overlays[selIdx] = sel.copy(bgColor = if (android.graphics.Color.alpha(sel.bgColor) > 0) android.graphics.Color.TRANSPARENT else 0xCC111827.toInt())
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Size", color = KromaColors.Muted, fontSize = 11.sp)
                                        Slider(value = sel.scale, onValueChange = { overlays[selIdx] = sel.copy(scale = it) }, valueRange = 0.3f..3f, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent))
                                        Text("Rot", color = KromaColors.Muted, fontSize = 11.sp)
                                        Slider(value = sel.rotation, onValueChange = { overlays[selIdx] = sel.copy(rotation = it) }, valueRange = -180f..180f, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent))
                                    }
                                }
                                "color" -> {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(COLOR_SWATCHES) { c ->
                                            Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(c).clickable { overlays[selIdx] = sel.copy(color = c.toArgb()) })
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        FilterChipBox("Gradient", sel.useGradient) { overlays[selIdx] = sel.copy(useGradient = !sel.useGradient) }
                                        Text("Opacity ${(sel.opacity * 100).toInt()}%", color = KromaColors.Muted, fontSize = 11.sp)
                                        Slider(value = sel.opacity, onValueChange = { overlays[selIdx] = sel.copy(opacity = it) }, valueRange = 0.1f..1f, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent))
                                    }
                                }
                                "spacing" -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChipBox("Left", sel.align == 0) { overlays[selIdx] = sel.copy(align = 0) }
                                        FilterChipBox("Center", sel.align == 1) { overlays[selIdx] = sel.copy(align = 1) }
                                        FilterChipBox("Right", sel.align == 2) { overlays[selIdx] = sel.copy(align = 2) }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Track", color = KromaColors.Muted, fontSize = 11.sp)
                                        Slider(value = sel.letterSpacing, onValueChange = { overlays[selIdx] = sel.copy(letterSpacing = it) }, valueRange = -0.1f..0.6f, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent))
                                        Text("Shadow", color = KromaColors.Muted, fontSize = 11.sp)
                                        Slider(value = sel.shadowBlur, onValueChange = { overlays[selIdx] = sel.copy(shadowBlur = it) }, valueRange = 0f..28f, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent))
                                    }
                                }
                                "curve" -> {
                                    Text("Curve / Arch Bend: ${sel.curve.toInt()}", color = Color.White, fontSize = 11.sp)
                                    Slider(value = sel.curve, onValueChange = { overlays[selIdx] = sel.copy(curve = it) }, valueRange = -100f..100f, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.AccentAlt))
                                    Text("Stroke Width: ${sel.strokeWidth.toInt()}", color = KromaColors.Muted, fontSize = 11.sp)
                                    Slider(value = sel.strokeWidth, onValueChange = { overlays[selIdx] = sel.copy(strokeWidth = it) }, valueRange = 0f..10f, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent))
                                }
                            }
                        } else {
                            Text("Tap '+ Add Text' to write with 118+ fonts, curves, shadows & gradients.", color = KromaColors.Muted, fontSize = 11.sp)
                        }
                    }

                    // STICKERS
                    EditorTab.STICKERS -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(STICKER_KINDS) { (kind, label) ->
                                FilterChipBox(label, false) {
                                    val id = UUID.randomUUID().toString()
                                    overlays.add(OverlayItem(id = id, isText = false, name = "$label Sticker", stickerKind = kind, color = Color(0xFFFF7A59).toArgb()))
                                    selectedOverlayId = id
                                }
                            }
                        }
                        val selIdx = overlays.indexOfFirst { it.id == selectedOverlayId && !it.isText }
                        if (selIdx >= 0) {
                            val sel = overlays[selIdx]
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(COLOR_SWATCHES) { c ->
                                    Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(c).clickable { overlays[selIdx] = sel.copy(color = c.toArgb()) })
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Size", color = KromaColors.Muted, fontSize = 11.sp)
                                Slider(value = sel.scale, onValueChange = { overlays[selIdx] = sel.copy(scale = it) }, valueRange = 0.4f..3f, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent))
                                Text("Rot", color = KromaColors.Muted, fontSize = 11.sp)
                                Slider(value = sel.rotation, onValueChange = { overlays[selIdx] = sel.copy(rotation = it) }, valueRange = -180f..180f, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent))
                            }
                        }
                    }

                    // DRAW (60fps LIVE!)
                    EditorTab.DRAW -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChipBox("Pen", drawMode == "pen") { drawMode = "pen" }
                            FilterChipBox("Neon", drawMode == "neon") { drawMode = "neon" }
                            FilterChipBox("Marker", drawMode == "highlight") { drawMode = "highlight" }
                            FilterChipBox("Eraser", drawMode == "eraser") { drawMode = "eraser" }
                            if (strokes.isNotEmpty()) {
                                FilterChipBox("Clear", false) { strokes.clear() }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(COLOR_SWATCHES) { c ->
                                val argb = c.toArgb()
                                Box(
                                    modifier = Modifier.size(28.dp).clip(CircleShape).background(c)
                                        .border(if (drawColor == argb) 2.5.dp else 1.dp, if (drawColor == argb) Color.White else Color.Transparent, CircleShape)
                                        .clickable { drawColor = argb }
                                )
                            }
                        }
                        Slider(
                            value = drawWidthNorm,
                            onValueChange = { drawWidthNorm = it },
                            valueRange = 0.005f..0.065f,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent)
                        )
                    }

                    // LAYERS
                    EditorTab.LAYERS -> {
                        if (overlays.isEmpty() && strokes.isEmpty()) {
                            Text("Add text, stickers, or drawings to manage layers.", color = KromaColors.Muted, fontSize = 12.sp)
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth().height(120.dp).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (strokes.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(KromaColors.EditorCard).padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Drawing Layer (${strokes.size} strokes)", color = Color.White, fontSize = 12.sp)
                                        IconButton(onClick = { strokes.clear() }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Outlined.DeleteOutline, "Clear", tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                                overlays.toList().reversed().forEach { item ->
                                    val realIdx = overlays.indexOfFirst { it.id == item.id }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                            .background(if (selectedOverlayId == item.id) KromaColors.Accent.copy(alpha = 0.2f) else KromaColors.EditorCard)
                                            .clickable { selectedOverlayId = item.id; activeTab = if (item.isText) EditorTab.TEXT else EditorTab.STICKERS }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(item.name, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        Row {
                                            IconButton(onClick = { if (realIdx >= 0) overlays[realIdx] = item.copy(visible = !item.visible) }, modifier = Modifier.size(28.dp)) {
                                                Icon(if (item.visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff, "Vis", tint = Color.White, modifier = Modifier.size(16.dp))
                                            }
                                            IconButton(onClick = { if (realIdx >= 0) overlays.removeAt(realIdx); if (selectedOverlayId == item.id) selectedOverlayId = null }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Outlined.DeleteOutline, "Del", tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Scrollable Tool Rail
        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF0A0D12))
                .horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            listOf(
                Triple(EditorTab.TOOLS, Icons.Outlined.Crop, "Tools"),
                Triple(EditorTab.ADJUST, Icons.Outlined.Tune, "Adjust"),
                Triple(EditorTab.FILTERS, Icons.Outlined.AutoFixHigh, "FX"),
                Triple(EditorTab.REMOVE_BG, Icons.Outlined.ContentCut, "Cutout"),
                Triple(EditorTab.RETOUCH, Icons.Outlined.AutoAwesome, "Retouch"),
                Triple(EditorTab.BACKGROUND, Icons.Outlined.Wallpaper, "BG"),
                Triple(EditorTab.FRAMES, Icons.Outlined.CropOriginal, "Frames"),
                Triple(EditorTab.TEXT, Icons.Outlined.TextFields, "Text"),
                Triple(EditorTab.STICKERS, Icons.Outlined.EmojiEmotions, "Stickers"),
                Triple(EditorTab.DRAW, Icons.Outlined.Brush, "Draw"),
                Triple(EditorTab.LAYERS, Icons.Outlined.Layers, "Layers")
            ).forEach { (tab, icon, label) ->
                val active = activeTab == tab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(58.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (active) KromaColors.Accent.copy(alpha = 0.2f) else Color.Transparent)
                        .clickable { activeTab = tab; if (tab != EditorTab.TOOLS) cropMode = false }
                        .padding(vertical = 6.dp)
                ) {
                    Icon(icon, label, tint = if (active) KromaColors.Accent else Color.White.copy(alpha = 0.78f), modifier = Modifier.size(21.dp))
                    Spacer(Modifier.height(2.dp))
                    Text(label, color = if (active) KromaColors.Accent else Color.White.copy(alpha = 0.78f), fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }

    // === KEYBOARD-SAFE TEXT INPUT DIALOG (sits clearly ABOVE keyboard!) ===
    if (showTextInputDialog) {
        Dialog(
            onDismissRequest = { showTextInputDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = KromaColors.EditorBar,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .imePadding()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Write Your Text", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = editingTextValue,
                        onValueChange = { editingTextValue = it },
                        placeholder = { Text("Type here...", color = KromaColors.Muted) },
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = KromaColors.Accent,
                            unfocusedBorderColor = KromaColors.EditorBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { showTextInputDialog = false }, modifier = Modifier.weight(1f)) {
                            Text("Cancel", color = Color.White)
                        }
                        Button(
                            onClick = {
                                val txt = editingTextValue.trim().ifEmpty { "Kroma" }
                                val existingIdx = overlays.indexOfFirst { it.id == selectedOverlayId && it.isText }
                                if (!isCreatingNewText && existingIdx >= 0) {
                                    overlays[existingIdx] = overlays[existingIdx].copy(text = txt, name = txt.take(16))
                                } else {
                                    val id = UUID.randomUUID().toString()
                                    overlays.add(OverlayItem(id = id, isText = true, name = txt.take(16), text = txt, fontId = "montserrat"))
                                    selectedOverlayId = id
                                }
                                showTextInputDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = KromaColors.Accent),
                            modifier = Modifier.weight(1f)
                        ) { Text("Done", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }

    // === 118+ FONT PICKER SHEET ===
    if (showFontPickerDialog) {
        val selIdx = overlays.indexOfFirst { it.id == selectedOverlayId && it.isText }
        val filteredFonts = FontLibrary.ALL_FONTS.filter { f ->
            (fontCategory == FontCategory.ALL || f.category == fontCategory) &&
                (fontSearch.isBlank() || f.name.contains(fontSearch, ignoreCase = true))
        }
        Dialog(
            onDismissRequest = { showFontPickerDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = KromaColors.EditorBar,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth().height(540.dp).padding(horizontal = 16.dp).imePadding()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Choose Font (${FontLibrary.ALL_FONTS.size}+)", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { showFontPickerDialog = false }) { Text("Close", color = KromaColors.Muted) }
                    }
                    OutlinedTextField(
                        value = fontSearch,
                        onValueChange = { fontSearch = it },
                        singleLine = true,
                        placeholder = { Text("Search fonts...", color = KromaColors.Muted, fontSize = 12.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                            focusedBorderColor = KromaColors.Accent, unfocusedBorderColor = KromaColors.EditorBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(FontCategory.entries) { cat ->
                            FilterChipBox(cat.label, fontCategory == cat) { fontCategory = cat }
                        }
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        items(filteredFonts, key = { it.id }) { font ->
                            val isSelected = selIdx >= 0 && overlays[selIdx].fontId == font.id
                            val composeFamily = remember(font.id, fontRefreshTick) {
                                FontFamily(FontLibrary.getTypeface(context, font.id, false, false))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) KromaColors.Accent.copy(alpha = 0.22f) else KromaColors.EditorCard)
                                    .clickable {
                                        if (selIdx >= 0) {
                                            overlays[selIdx] = overlays[selIdx].copy(fontId = font.id)
                                            scope.launch {
                                                val ok = FontLibrary.fetchFontIfNeeded(context, font.id)
                                                if (ok) fontRefreshTick++
                                            }
                                        }
                                        showFontPickerDialog = false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = font.name,
                                    color = if (isSelected) KromaColors.Accent else Color.White,
                                    fontFamily = composeFamily,
                                    fontSize = 17.sp
                                )
                                Text(font.category.label, color = KromaColors.Muted, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    // === HD EXPORT & SHARE DIALOG ===
    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = KromaColors.EditorBar,
            title = { Text("Save & Share HD", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(
                        "Output: ${baseBitmap.width} × ${baseBitmap.height} px • Pictures/Kroma",
                        color = KromaColors.AccentAlt, fontSize = 12.sp, fontWeight = FontWeight.Medium
                    )
                    Button(
                        onClick = { runExport(Bitmap.CompressFormat.PNG, 100) },
                        colors = ButtonDefaults.buttonColors(containerColor = KromaColors.CardBackgrounds),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("PNG (Lossless + Transparency)", color = KromaColors.Ink, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { runExport(Bitmap.CompressFormat.JPEG, 97) },
                        colors = ButtonDefaults.buttonColors(containerColor = KromaColors.Accent),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("JPEG HD (97% Quality)", color = Color.White, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = {
                            val fmt = if (android.os.Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY
                            else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
                            runExport(fmt, 95)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("WebP HD (95% Quality)", color = Color.White) }
                    OutlinedButton(onClick = { runShare() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Share, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Image Directly", color = Color.White)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Cancel", color = KromaColors.Muted) }
            }
        )
    }
}

@Composable
private fun FilterChipBox(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(10.dp))
            .background(if (active) KromaColors.Accent else KromaColors.EditorCard)
            .border(1.dp, if (active) KromaColors.Accent else KromaColors.EditorBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    ) {
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun MiniActionBtn(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = Color.White, fontSize = 9.sp)
    }
}
