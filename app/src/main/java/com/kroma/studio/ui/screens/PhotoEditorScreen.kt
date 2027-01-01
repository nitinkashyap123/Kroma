package com.kroma.studio.ui.screens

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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Rotate90DegreesCcw
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kroma.studio.data.MediaStorage
import com.kroma.studio.data.PicsartApiClient
import com.kroma.studio.engine.BackgroundRemover
import com.kroma.studio.engine.BitmapEditor
import com.kroma.studio.model.BUILT_IN_FILTERS
import com.kroma.studio.model.BgMode
import com.kroma.studio.model.DrawStroke
import com.kroma.studio.model.EditorTab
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
import java.util.UUID
import kotlin.math.min

private val ADJUST_ITEMS = listOf(
    "brightness" to "Bright",
    "contrast" to "Contrast",
    "saturation" to "Sat",
    "exposure" to "Exposure",
    "highlights" to "Highlights",
    "shadows" to "Shadows",
    "warmth" to "Warmth",
    "tint" to "Tint",
    "vibrance" to "Vibrance",
    "hue" to "Hue",
    "sharpen" to "Sharpen",
    "blur" to "Blur",
    "fade" to "Fade",
    "vignette" to "Vignette",
    "grain" to "Grain"
)

private val COLOR_SWATCHES = listOf(
    Color.White,
    Color(0xFF111827),
    Color(0xFFFF7A59),
    Color(0xFFFFCC5C),
    Color(0xFF9BE587),
    Color(0xFF6DD5FA),
    Color(0xFF92A8FF),
    Color(0xFFF472B6),
    Color(0xFFEF4444),
    Color(0xFF14B8A6)
)

@Composable
fun PhotoEditorScreen(
    initialBitmap: Bitmap,
    initialTab: EditorTab,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Base editable bitmap (tracks crops, rotations, AI cutouts, retouch)
    var baseBitmap by remember { mutableStateOf(initialBitmap) }
    var untouchedOriginal by remember { mutableStateOf(initialBitmap) }
    val undoStack = remember { mutableStateListOf<Bitmap>() }
    val redoStack = remember { mutableStateListOf<Bitmap>() }

    var activeTab by remember { mutableStateOf(initialTab) }
    var adjustments by remember { mutableStateOf(PhotoAdjustments()) }
    var activeAdjustKey by remember { mutableStateOf("brightness") }

    // Background removal & replacement
    var bgMode by remember { mutableStateOf(BgMode.NONE) }
    var bgColor by remember { mutableIntStateOf(android.graphics.Color.WHITE) }
    var bgGrad by remember { mutableStateOf(PRESET_GRADIENTS[0]) }
    var bgImage by remember { mutableStateOf<Bitmap?>(null) }
    var cutoutTool by remember { mutableStateOf("ai") } // ai | wand | wand-global | erase | restore
    var wandTolerance by remember { mutableFloatStateOf(38f) }
    var cutoutBrushSize by remember { mutableFloatStateOf(0.08f) }

    // Canvas pinch-zoom & pan state
    var canvasZoom by remember { mutableFloatStateOf(1f) }
    var canvasPanX by remember { mutableFloatStateOf(0f) }
    var canvasPanY by remember { mutableFloatStateOf(0f) }

    // Retouch
    var retouchMode by remember { mutableStateOf("smooth") } // smooth | brighten
    var retouchStrength by remember { mutableFloatStateOf(0.65f) }

    // Crop
    var cropMode by remember { mutableStateOf(false) }
    var cropRect by remember { mutableStateOf(android.graphics.RectF(0.08f, 0.08f, 0.92f, 0.92f)) }

    // Draw
    val strokes = remember { mutableStateListOf<DrawStroke>() }
    var drawColor by remember { mutableIntStateOf(Color(0xFFFF7A59).toArgb()) }
    var drawWidth by remember { mutableFloatStateOf(10f) }
    var drawMode by remember { mutableStateOf("pen") } // pen | neon | highlight | eraser

    // Overlays (Text & Stickers)
    val overlays = remember { mutableStateListOf<OverlayItem>() }
    var selectedOverlayId by remember { mutableStateOf<String?>(null) }
    var textDraft by remember { mutableStateOf("Kroma Studio") }

    // UI state
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(initialBitmap) }
    var showOriginal by remember { mutableStateOf(false) }
    var busyMessage by remember { mutableStateOf<String?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var canvasBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var filterThumbs by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }

    // System back button returns to Home (instead of closing the whole app!)
    BackHandler {
        when {
            showExportDialog -> showExportDialog = false
            cropMode -> cropMode = false
            canvasZoom > 1.05f -> {
                canvasZoom = 1f; canvasPanX = 0f; canvasPanY = 0f
            }
            else -> onBack()
        }
    }

    val bgImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = BackgroundRemover.loadBitmapFromUri(context, uri, 1080)
                if (bmp != null) {
                    bgImage = bmp
                    bgMode = BgMode.IMAGE
                }
            }
        }
    }

    fun pushUndo(snapshot: Bitmap) {
        undoStack.add(snapshot)
        // Keep max 6 full-res undo snapshots to avoid OOM on mid-range Android devices
        if (undoStack.size > 6) undoStack.removeAt(0)
        redoStack.clear()
    }

    var isRetouchBusy by remember { mutableStateOf(false) }

    // Generate small filter preview thumbnails once per baseBitmap
    LaunchedEffect(baseBitmap) {
        val thumb = withContext(Dispatchers.Default) {
            val scale = 110f / maxOf(baseBitmap.width, baseBitmap.height)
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

    // Debounced composite rendering
    LaunchedEffect(
        baseBitmap, adjustments, bgMode, bgColor, bgGrad, bgImage,
        strokes.size, overlays.toList()
    ) {
        delay(24)
        val adjBmp = BitmapEditor.applyAdjustments(baseBitmap, adjustments)
        val comp = withContext(Dispatchers.Default) {
            BitmapEditor.compositeFinalBitmap(
                foreground = adjBmp,
                originalForBlur = untouchedOriginal,
                bgMode = bgMode,
                bgColor = bgColor,
                bgGrad = bgGrad,
                bgImage = bgImage,
                strokes = strokes.toList(),
                overlays = overlays.toList(),
                drawTransparentIfEmpty = true
            )
        }
        renderedBitmap = comp
    }

    // Map canvas box touch coordinate (accounting for active Zoom & Pan!) into normalized image coordinate (0..1)
    fun mapTouchToImageNorm(offset: Offset, bmpW: Int, bmpH: Int): Pair<Float, Float>? {
        val cw = canvasBoxSize.width.toFloat()
        val ch = canvasBoxSize.height.toFloat()
        if (cw <= 0f || ch <= 0f || bmpW <= 0 || bmpH <= 0) return null
        // Undo graphicsLayer transform (centered pivot)
        val cx = cw / 2f
        val cy = ch / 2f
        val unX = (offset.x - cx - canvasPanX) / canvasZoom + cx
        val unY = (offset.y - cy - canvasPanY) / canvasZoom + cy
        val scale = min(cw / bmpW, ch / bmpH)
        val dispW = bmpW * scale
        val dispH = bmpH * scale
        val left = (cw - dispW) / 2f
        val top = (ch - dispH) / 2f
        val nx = ((unX - left) / dispW).coerceIn(0f, 1f)
        val ny = ((unY - top) / dispH).coerceIn(0f, 1f)
        return nx to ny
    }

    fun runExport(format: Bitmap.CompressFormat, quality: Int) {
        showExportDialog = false
        busyMessage = "Saving to Gallery..."
        scope.launch {
            val adjBmp = BitmapEditor.applyAdjustments(baseBitmap, adjustments)
            val finalBmp = withContext(Dispatchers.Default) {
                BitmapEditor.compositeFinalBitmap(
                    foreground = adjBmp,
                    originalForBlur = untouchedOriginal,
                    bgMode = bgMode,
                    bgColor = bgColor,
                    bgGrad = bgGrad,
                    bgImage = bgImage,
                    strokes = strokes.toList(),
                    overlays = overlays.toList(),
                    drawTransparentIfEmpty = (format == Bitmap.CompressFormat.PNG)
                )
            }
            val uri = MediaStorage.saveBitmapToGallery(context, finalBmp, format, quality, "Kroma")
            busyMessage = null
            if (uri != null) {
                Toast.makeText(context, "Saved to Pictures/Kroma!", Toast.LENGTH_SHORT).show()
                onSaved()
            } else {
                Toast.makeText(context, "Failed to save image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KromaColors.EditorBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Editor Bar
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
                        if (undoStack.isNotEmpty()) {
                            redoStack.add(baseBitmap)
                            baseBitmap = undoStack.removeAt(undoStack.lastIndex)
                        } else if (strokes.isNotEmpty()) {
                            strokes.removeAt(strokes.lastIndex)
                        }
                    },
                    enabled = undoStack.isNotEmpty() || strokes.isNotEmpty()
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        "Undo",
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
                        Icons.AutoMirrored.Filled.Redo,
                        "Redo",
                        tint = if (redoStack.isNotEmpty()) Color.White else Color.Gray
                    )
                }
                IconButton(onClick = { showOriginal = !showOriginal }) {
                    Icon(
                        Icons.Outlined.Compare,
                        "Compare Before/After",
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

        // Center Interactive Photo Canvas (supports 2-finger pinch zoom & pan in EVERY mode!)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(8.dp)
                .clipToBounds()
                .onSizeChanged { canvasBoxSize = it }
                .pointerInput(activeTab, cutoutTool) {
                    // Always allow 2-finger pinch-to-zoom & pan in every tab!
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pointerCount = event.changes.count { it.pressed }
                            val isViewTab = activeTab == EditorTab.TOOLS ||
                                activeTab == EditorTab.ADJUST ||
                                activeTab == EditorTab.FILTERS ||
                                activeTab == EditorTab.BACKGROUND ||
                                activeTab == EditorTab.LAYERS ||
                                (activeTab == EditorTab.REMOVE_BG && cutoutTool == "ai")

                            if (pointerCount >= 2 || (isViewTab && canvasZoom > 1.02f)) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (zoomChange != 1f || (pointerCount >= 2 && (panChange.x != 0f || panChange.y != 0f)) || (isViewTab && canvasZoom > 1.02f)) {
                                    val newZoom = (canvasZoom * zoomChange).coerceIn(1f, 5f)
                                    val maxPanX = (size.width * (newZoom - 1f)) / 2f
                                    val maxPanY = (size.height * (newZoom - 1f)) / 2f
                                    canvasZoom = newZoom
                                    canvasPanX = (canvasPanX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                    canvasPanY = (canvasPanY + panChange.y).coerceIn(-maxPanY, maxPanY)
                                    if (pointerCount >= 2 || isViewTab) {
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val dispBmp = if (showOriginal) untouchedOriginal else renderedBitmap

            // Transparency checkerboard background (visible for PNG cutouts)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cell = 14.dp.toPx()
                val cols = (size.width / cell).toInt() + 1
                val rows = (size.height / cell).toInt() + 1
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val dark = (r + c) % 2 == 0
                        drawRect(
                            color = if (dark) Color(0xFF1A1F2B) else Color(0xFF232938),
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell, cell)
                        )
                    }
                }
            }

            if (dispBmp != null) {
                val activeGestureModifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = canvasZoom
                        scaleY = canvasZoom
                        translationX = canvasPanX
                        translationY = canvasPanY
                    }
                    .pointerInput(activeTab, cutoutTool, wandTolerance, cutoutBrushSize, retouchMode, retouchStrength, drawMode, drawColor, drawWidth, selectedOverlayId, baseBitmap, canvasZoom, canvasPanX, canvasPanY) {
                        if (activeTab == EditorTab.REMOVE_BG && (cutoutTool == "wand" || cutoutTool == "wand-global")) {
                            detectTapGestures { offset ->
                                val pt = mapTouchToImageNorm(offset, baseBitmap.width, baseBitmap.height)
                                    ?: return@detectTapGestures
                                busyMessage = "Removing tapped color..."
                                scope.launch {
                                    pushUndo(baseBitmap)
                                    baseBitmap = if (cutoutTool == "wand") {
                                        BackgroundRemover.removeColorConnectedAt(
                                            baseBitmap, pt.first, pt.second, wandTolerance.toInt()
                                        )
                                    } else {
                                        BackgroundRemover.removeColorGlobalAt(
                                            baseBitmap, pt.first, pt.second, wandTolerance.toInt()
                                        )
                                    }
                                    if (bgMode == BgMode.NONE) bgMode = BgMode.TRANSPARENT
                                    busyMessage = null
                                }
                            }
                        } else if (activeTab == EditorTab.REMOVE_BG && (cutoutTool == "erase" || cutoutTool == "restore")) {
                            detectDragGestures(
                                onDragStart = { pushUndo(baseBitmap) },
                                onDrag = { change, _ ->
                                    if (canvasZoom > 1.01f && !change.pressed) return@detectDragGestures
                                    change.consume()
                                    val pt = mapTouchToImageNorm(change.position, baseBitmap.width, baseBitmap.height)
                                        ?: return@detectDragGestures
                                    baseBitmap = BitmapEditor.applyMaskBrush(
                                        target = baseBitmap,
                                        original = untouchedOriginal,
                                        normX = pt.first,
                                        normY = pt.second,
                                        radiusNorm = cutoutBrushSize / canvasZoom,
                                        restore = (cutoutTool == "restore")
                                    )
                                    if (bgMode == BgMode.NONE && cutoutTool == "erase") {
                                        bgMode = BgMode.TRANSPARENT
                                    }
                                }
                            )
                        } else if (activeTab == EditorTab.RETOUCH) {
                            detectDragGestures(
                                onDragStart = { pushUndo(baseBitmap) },
                                onDragEnd = {},
                                onDrag = { change, _ ->
                                    change.consume()
                                    if (isRetouchBusy) return@detectDragGestures
                                    val pt = mapTouchToImageNorm(change.position, baseBitmap.width, baseBitmap.height)
                                        ?: return@detectDragGestures
                                    isRetouchBusy = true
                                    scope.launch {
                                        try {
                                            baseBitmap = BitmapEditor.applyRetouchBrush(
                                                src = baseBitmap,
                                                normX = pt.first,
                                                normY = pt.second,
                                                radiusNorm = 0.085f / canvasZoom,
                                                softenStrength = if (retouchMode == "smooth") retouchStrength else 0.25f,
                                                brighten = if (retouchMode == "brighten") 28f * retouchStrength else 0f
                                            )
                                        } finally {
                                            isRetouchBusy = false
                                        }
                                    }
                                }
                            )
                        } else if (activeTab == EditorTab.DRAW) {
                            val currentPts = mutableListOf<Pair<Float, Float>>()
                            detectDragGestures(
                                onDragStart = { start ->
                                    mapTouchToImageNorm(start, baseBitmap.width, baseBitmap.height)?.let {
                                        currentPts.add(it)
                                        strokes.add(
                                            DrawStroke(
                                                points = currentPts.toList(),
                                                color = drawColor,
                                                widthDp = drawWidth / canvasZoom,
                                                alpha = if (drawMode == "highlight") 0.42f else 1f,
                                                isNeon = drawMode == "neon",
                                                isEraser = drawMode == "eraser"
                                            )
                                        )
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    mapTouchToImageNorm(change.position, baseBitmap.width, baseBitmap.height)?.let {
                                        currentPts.add(it)
                                        if (strokes.isNotEmpty()) {
                                            strokes[strokes.lastIndex] = strokes.last().copy(points = currentPts.toList())
                                        }
                                    }
                                }
                            )
                        } else if ((activeTab == EditorTab.TEXT || activeTab == EditorTab.STICKERS) && selectedOverlayId != null) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val idx = overlays.indexOfFirst { it.id == selectedOverlayId }
                                if (idx >= 0) {
                                    val it = overlays[idx]
                                    val dx = dragAmount.x / (maxOf(1f, canvasBoxSize.width.toFloat()) * canvasZoom)
                                    val dy = dragAmount.y / (maxOf(1f, canvasBoxSize.height.toFloat()) * canvasZoom)
                                    overlays[idx] = it.copy(
                                        xFraction = (it.xFraction + dx).coerceIn(0.05f, 0.95f),
                                        yFraction = (it.yFraction + dy).coerceIn(0.05f, 0.95f)
                                    )
                                }
                            }
                        }
                    }

                Image(
                    bitmap = dispBmp.asImageBitmap(),
                    contentDescription = "Canvas",
                    contentScale = ContentScale.Fit,
                    modifier = activeGestureModifier
                )
            }

            // Crop preview box overlay
            if (activeTab == EditorTab.TOOLS && cropMode) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bmp = renderedBitmap ?: return@Canvas
                    val scale = min(size.width / bmp.width, size.height / bmp.height)
                    val dispW = bmp.width * scale
                    val dispH = bmp.height * scale
                    val ox = (size.width - dispW) / 2f
                    val oy = (size.height - dispH) / 2f
                    val left = ox + cropRect.left * dispW
                    val top = oy + cropRect.top * dispH
                    val right = ox + cropRect.right * dispW
                    val bottom = oy + cropRect.bottom * dispH
                    drawRect(
                        color = Color.White,
                        topLeft = Offset(left, top),
                        size = Size(right - left, bottom - top),
                        style = Stroke(width = 3.dp.toPx())
                    )
                    // Rule of thirds lines
                    val tw = (right - left) / 3f
                    val th = (bottom - top) / 3f
                    for (i in 1..2) {
                        drawLine(Color.White.copy(alpha = 0.55f), Offset(left + tw * i, top), Offset(left + tw * i, bottom), 1.dp.toPx())
                        drawLine(Color.White.copy(alpha = 0.55f), Offset(left, top + th * i), Offset(right, top + th * i), 1.dp.toPx())
                    }
                }
            }

            // Zoom indicator & quick reset pill (top right of canvas)
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canvasZoom > 1.05f) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.clickable {
                            canvasZoom = 1f; canvasPanX = 0f; canvasPanY = 0f
                        }
                    ) {
                        Text(
                            "${"%.1f".format(canvasZoom)}×  Reset",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.clickable {
                        if (canvasZoom < 2.2f) {
                            canvasZoom = 2.5f
                        } else {
                            canvasZoom = 1f; canvasPanX = 0f; canvasPanY = 0f
                        }
                    }
                ) {
                    Text(
                        if (canvasZoom < 2.2f) "Zoom +" else "1×",
                        color = KromaColors.AccentAlt,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // "BEFORE" badge while comparing
            if (showOriginal) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Text(
                        "ORIGINAL",
                        color = KromaColors.AccentAlt,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            // Processing overlay
            if (busyMessage != null) {
                Surface(
                    color = Color.Black.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = KromaColors.AccentAlt,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(busyMessage!!, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // Active Tool Panel (compact touch-friendly bottom sheet)
        Surface(
            color = KromaColors.EditorBar,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (activeTab) {
                    // === TOOLS: Crop, Rotate, Flip, Resize ===
                    EditorTab.TOOLS -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            MiniActionBtn(Icons.Outlined.Crop, "Crop") { cropMode = !cropMode }
                            MiniActionBtn(Icons.Outlined.Rotate90DegreesCcw, "-90°") {
                                pushUndo(baseBitmap)
                                baseBitmap = BitmapEditor.rotateAndFlip(baseBitmap, -90f, false, false)
                            }
                            MiniActionBtn(Icons.Outlined.Rotate90DegreesCw, "+90°") {
                                pushUndo(baseBitmap)
                                baseBitmap = BitmapEditor.rotateAndFlip(baseBitmap, 90f, false, false)
                            }
                            MiniActionBtn(Icons.Outlined.Flip, "Flip H") {
                                pushUndo(baseBitmap)
                                baseBitmap = BitmapEditor.rotateAndFlip(baseBitmap, 0f, true, false)
                            }
                            MiniActionBtn(Icons.Outlined.Flip, "Flip V") {
                                pushUndo(baseBitmap)
                                baseBitmap = BitmapEditor.rotateAndFlip(baseBitmap, 0f, false, true)
                            }
                        }
                        if (cropMode) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val ratios = listOf("1:1" to 1f, "4:5" to 0.8f, "16:9" to 16f / 9f, "9:16" to 9f / 16f, "4:3" to 4f / 3f, "3:2" to 1.5f)
                                items(ratios) { (label, r) ->
                                    FilterChipBox(label, false) {
                                        val imgRatio = baseBitmap.width.toFloat() / maxOf(1, baseBitmap.height)
                                        var nw = 0.88f
                                        var nh = nw * (imgRatio / r)
                                        if (nh > 0.9f) {
                                            nh = 0.9f
                                            nw = nh * (r / imgRatio)
                                        }
                                        val l = (1f - nw) / 2f
                                        val t = (1f - nh) / 2f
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
                                    Toast.makeText(context, "Cropped to ${baseBitmap.width}×${baseBitmap.height}", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = KromaColors.Accent),
                                modifier = Modifier.fillMaxWidth().height(38.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Apply Crop", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("1080×1080" to (1080 to 1080), "1080×1350" to (1080 to 1350), "720p" to (1280 to 720)).forEach { (label, dims) ->
                                    OutlinedButton(
                                        onClick = {
                                            pushUndo(baseBitmap)
                                            baseBitmap = Bitmap.createScaledBitmap(baseBitmap, dims.first, dims.second, true)
                                            Toast.makeText(context, "Resized to $label", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f).height(34.dp),
                                        contentPadding = PaddingValues(0.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(label, color = Color.White, fontSize = 11.sp)
                                    }
                                }
                            }
                            if (PicsartApiClient.hasApiKey(context)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val key = PicsartApiClient.getApiKey(context)
                                            busyMessage = "Picsart AI Upscaling 2×..."
                                            scope.launch {
                                                val res = PicsartApiClient.upscale(key, baseBitmap, 2)
                                                busyMessage = null
                                                res.onSuccess { bmp ->
                                                    pushUndo(baseBitmap)
                                                    baseBitmap = bmp
                                                    Toast.makeText(context, "Upscaled to ${bmp.width}×${bmp.height}!", Toast.LENGTH_SHORT).show()
                                                }.onFailure { Toast.makeText(context, it.message ?: "Upscale error", Toast.LENGTH_LONG).show() }
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(34.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("AI Upscale 2×", color = KromaColors.CardEffects, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val key = PicsartApiClient.getApiKey(context)
                                            busyMessage = "Picsart Face Enhancing..."
                                            scope.launch {
                                                val res = PicsartApiClient.enhanceFace(key, baseBitmap)
                                                busyMessage = null
                                                res.onSuccess { bmp ->
                                                    pushUndo(baseBitmap)
                                                    baseBitmap = bmp
                                                    Toast.makeText(context, "Face enhanced!", Toast.LENGTH_SHORT).show()
                                                }.onFailure { Toast.makeText(context, it.message ?: "Enhance error", Toast.LENGTH_LONG).show() }
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(34.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Face Enhance", color = KromaColors.CardRetouch, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // === ADJUST ===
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${ADJUST_ITEMS.find { it.first == activeAdjustKey }?.second}: ${value.toInt()}",
                                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Reset All",
                                color = KromaColors.Accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { adjustments = PhotoAdjustments() }
                            )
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
                            items(ADJUST_ITEMS) { (key, label) ->
                                FilterChipBox(label, activeAdjustKey == key) { activeAdjustKey = key }
                            }
                        }
                    }

                    // === FX FILTERS ===
                    EditorTab.FILTERS -> {
                        if (adjustments.filterId != "none") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Strength", color = KromaColors.Muted, fontSize = 11.sp)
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
                                val thumb = filterThumbs[preset.id]
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        adjustments = adjustments.copy(filterId = preset.id, filterIntensity = 100f)
                                    }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(62.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(
                                                width = if (active) 2.5.dp else 1.dp,
                                                color = if (active) KromaColors.CardEffects else KromaColors.EditorBorder,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .background(KromaColors.EditorCard)
                                    ) {
                                        if (thumb != null) {
                                            Image(
                                                bitmap = thumb.asImageBitmap(),
                                                contentDescription = preset.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        preset.name,
                                        color = if (active) KromaColors.CardEffects else Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // === BACKGROUND REMOVER (ML KIT OFFLINE + MAGIC WAND + MANUAL BRUSH) ===
                    EditorTab.REMOVE_BG -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    busyMessage = "AI Removing Background..."
                                    scope.launch {
                                        pushUndo(baseBitmap)
                                        val result = BackgroundRemover.removeBackgroundSmart(baseBitmap)
                                        baseBitmap = result.bitmap
                                        bgMode = BgMode.TRANSPARENT
                                        busyMessage = null
                                        Toast.makeText(context, "${result.method} applied!", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = KromaColors.CardBackgrounds),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Text("AI Remove BG", color = KromaColors.Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    busyMessage = "Auto-removing edges..."
                                    scope.launch {
                                        pushUndo(baseBitmap)
                                        baseBitmap = BackgroundRemover.removeBackgroundByColorCorners(baseBitmap, wandTolerance.toInt())
                                        bgMode = BgMode.TRANSPARENT
                                        busyMessage = null
                                        Toast.makeText(context, "Removed edge background!", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Text("Auto Color", color = Color.White, fontSize = 12.sp)
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (PicsartApiClient.hasApiKey(context)) {
                                item {
                                    FilterChipBox("Picsart Cloud BG", false) {
                                        val key = PicsartApiClient.getApiKey(context)
                                        busyMessage = "Picsart API Removing BG..."
                                        scope.launch {
                                            val res = PicsartApiClient.removeBackground(key, baseBitmap)
                                            busyMessage = null
                                            res.onSuccess { bmp ->
                                                pushUndo(baseBitmap)
                                                baseBitmap = bmp
                                                bgMode = BgMode.TRANSPARENT
                                                Toast.makeText(context, "Picsart Cloud Cutout done!", Toast.LENGTH_SHORT).show()
                                            }.onFailure { err ->
                                                Toast.makeText(context, err.message ?: "API error", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                }
                            }
                            item { FilterChipBox("Magic Tap", cutoutTool == "wand") { cutoutTool = "wand" } }
                            item { FilterChipBox("Color All", cutoutTool == "wand-global") { cutoutTool = "wand-global" } }
                            item { FilterChipBox("Erase Brush", cutoutTool == "erase") { cutoutTool = "erase" } }
                            item { FilterChipBox("Restore", cutoutTool == "restore") { cutoutTool = "restore" } }
                            item {
                                FilterChipBox("Reset", false) {
                                    pushUndo(baseBitmap)
                                    baseBitmap = untouchedOriginal
                                    bgMode = BgMode.NONE
                                }
                            }
                        }
                        if (cutoutTool == "wand" || cutoutTool == "wand-global") {
                            Text(
                                if (cutoutTool == "wand")
                                    "Tap background region to erase (connected) • Tolerance: ${wandTolerance.toInt()}"
                                else
                                    "Tap any color to remove everywhere • Tolerance: ${wandTolerance.toInt()}",
                                color = KromaColors.Muted,
                                fontSize = 11.sp
                            )
                            Slider(
                                value = wandTolerance,
                                onValueChange = { wandTolerance = it },
                                valueRange = 8f..110f,
                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.CardBackgrounds)
                            )
                        } else if (cutoutTool == "erase" || cutoutTool == "restore") {
                            Text("Pinch to zoom in • Drag finger to ${cutoutTool}", color = KromaColors.Muted, fontSize = 11.sp)
                            Slider(
                                value = cutoutBrushSize,
                                onValueChange = { cutoutBrushSize = it },
                                valueRange = 0.03f..0.18f,
                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.CardBackgrounds)
                            )
                        }
                    }

                    // === RETOUCH STUDIO ===
                    EditorTab.RETOUCH -> {
                        Text("Drag finger over skin/face to retouch locally, or tap a preset:", color = KromaColors.Muted, fontSize = 11.sp)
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
                            item {
                                FilterChipBox("Soft Portrait", false) {
                                    adjustments = adjustments.copy(brightness = 8f, highlights = -8f, shadows = 18f, fade = 12f, blur = 1f)
                                }
                            }
                            item {
                                FilterChipBox("Warm Glow", false) {
                                    adjustments = adjustments.copy(warmth = 20f, brightness = 10f, vibrance = 18f, vignette = 14f)
                                }
                            }
                            item {
                                FilterChipBox("Crisp Eyes", false) {
                                    adjustments = adjustments.copy(sharpen = 55f, contrast = 18f, highlights = 10f)
                                }
                            }
                            item {
                                FilterChipBox("Radiant Skin", false) {
                                    adjustments = adjustments.copy(exposure = 12f, warmth = 10f, shadows = 20f, contrast = 6f)
                                }
                            }
                        }
                    }

                    // === BACKGROUNDS ===
                    EditorTab.BACKGROUND -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { FilterChipBox("Transparent", bgMode == BgMode.TRANSPARENT) { bgMode = BgMode.TRANSPARENT } }
                            item { FilterChipBox("Blur Bokeh", bgMode == BgMode.BLUR) { bgMode = BgMode.BLUR } }
                            item {
                                FilterChipBox("Custom Photo", bgMode == BgMode.IMAGE) {
                                    bgImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PRESET_BG_COLORS) { c ->
                                val argb = c.toArgb()
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .border(
                                            if (bgMode == BgMode.COLOR && bgColor == argb) 2.5.dp else 1.dp,
                                            if (bgMode == BgMode.COLOR && bgColor == argb) KromaColors.Accent else Color.White.copy(alpha = 0.25f),
                                            CircleShape
                                        )
                                        .clickable {
                                            bgColor = argb
                                            bgMode = BgMode.COLOR
                                        }
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PRESET_GRADIENTS) { g ->
                                Box(
                                    modifier = Modifier
                                        .width(58.dp)
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            androidx.compose.ui.graphics.Brush.linearGradient(
                                                listOf(Color(g.first), Color(g.second))
                                            )
                                        )
                                        .border(
                                            if (bgMode == BgMode.GRADIENT && bgGrad == g) 2.dp else 1.dp,
                                            if (bgMode == BgMode.GRADIENT && bgGrad == g) Color.White else Color.Transparent,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            bgGrad = g
                                            bgMode = BgMode.GRADIENT
                                        }
                                )
                            }
                        }
                    }

                    // === TEXT ===
                    EditorTab.TEXT -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = textDraft,
                                onValueChange = { txt ->
                                    textDraft = txt
                                    val idx = overlays.indexOfFirst { it.id == selectedOverlayId && it.isText }
                                    if (idx >= 0) overlays[idx] = overlays[idx].copy(text = txt)
                                },
                                singleLine = true,
                                placeholder = { Text("Enter text", color = KromaColors.Muted) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = KromaColors.Accent,
                                    unfocusedBorderColor = KromaColors.EditorBorder
                                ),
                                modifier = Modifier.weight(1f).height(50.dp)
                            )
                            Button(
                                onClick = {
                                    val id = UUID.randomUUID().toString()
                                    overlays.add(
                                        OverlayItem(
                                            id = id,
                                            isText = true,
                                            name = textDraft.take(14).ifBlank { "Text" },
                                            text = textDraft.ifBlank { "Kroma" },
                                            color = android.graphics.Color.WHITE,
                                            bgColor = android.graphics.Color.TRANSPARENT,
                                            strokeWidth = 0f
                                        )
                                    )
                                    selectedOverlayId = id
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = KromaColors.Accent),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Add", fontWeight = FontWeight.Bold)
                            }
                        }
                        val selIdx = overlays.indexOfFirst { it.id == selectedOverlayId && it.isText }
                        if (selIdx >= 0) {
                            val sel = overlays[selIdx]
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(COLOR_SWATCHES) { c ->
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .clickable { overlays[selIdx] = sel.copy(color = c.toArgb()) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChipBox("Bold", sel.bold) { overlays[selIdx] = sel.copy(bold = !sel.bold) }
                                FilterChipBox("Italic", sel.italic) { overlays[selIdx] = sel.copy(italic = !sel.italic) }
                                FilterChipBox("Outline", sel.strokeWidth > 0f) {
                                    overlays[selIdx] = sel.copy(strokeWidth = if (sel.strokeWidth > 0f) 0f else 4f)
                                }
                                FilterChipBox("Pill BG", android.graphics.Color.alpha(sel.bgColor) > 0) {
                                    overlays[selIdx] = sel.copy(
                                        bgColor = if (android.graphics.Color.alpha(sel.bgColor) > 0) android.graphics.Color.TRANSPARENT else 0xCC111827.toInt()
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Size", color = KromaColors.Muted, fontSize = 11.sp)
                                Slider(
                                    value = sel.scale,
                                    onValueChange = { overlays[selIdx] = sel.copy(scale = it) },
                                    valueRange = 0.4f..2.6f,
                                    modifier = Modifier.weight(1f),
                                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent)
                                )
                                Text("Rotate", color = KromaColors.Muted, fontSize = 11.sp)
                                Slider(
                                    value = sel.rotation,
                                    onValueChange = { overlays[selIdx] = sel.copy(rotation = it) },
                                    valueRange = -180f..180f,
                                    modifier = Modifier.weight(1f),
                                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent)
                                )
                            }
                        }
                    }

                    // === STICKERS ===
                    EditorTab.STICKERS -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(STICKER_KINDS) { (kind, label) ->
                                FilterChipBox(label, false) {
                                    val id = UUID.randomUUID().toString()
                                    overlays.add(
                                        OverlayItem(
                                            id = id,
                                            isText = false,
                                            name = "$label Sticker",
                                            stickerKind = kind,
                                            color = Color(0xFFFF7A59).toArgb()
                                        )
                                    )
                                    selectedOverlayId = id
                                }
                            }
                        }
                        val selIdx = overlays.indexOfFirst { it.id == selectedOverlayId && !it.isText }
                        if (selIdx >= 0) {
                            val sel = overlays[selIdx]
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(COLOR_SWATCHES) { c ->
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .clickable { overlays[selIdx] = sel.copy(color = c.toArgb()) }
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Size", color = KromaColors.Muted, fontSize = 11.sp)
                                Slider(
                                    value = sel.scale,
                                    onValueChange = { overlays[selIdx] = sel.copy(scale = it) },
                                    valueRange = 0.4f..3f,
                                    modifier = Modifier.weight(1f),
                                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent)
                                )
                                Text("Rot", color = KromaColors.Muted, fontSize = 11.sp)
                                Slider(
                                    value = sel.rotation,
                                    onValueChange = { overlays[selIdx] = sel.copy(rotation = it) },
                                    valueRange = -180f..180f,
                                    modifier = Modifier.weight(1f),
                                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent)
                                )
                            }
                        }
                    }

                    // === DRAW ===
                    EditorTab.DRAW -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .border(
                                            if (drawColor == argb) 2.5.dp else 1.dp,
                                            if (drawColor == argb) Color.White else Color.Transparent,
                                            CircleShape
                                        )
                                        .clickable { drawColor = argb }
                                )
                            }
                        }
                        Slider(
                            value = drawWidth,
                            onValueChange = { drawWidth = it },
                            valueRange = 3f..36f,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent)
                        )
                    }

                    // === LAYERS ===
                    EditorTab.LAYERS -> {
                        if (overlays.isEmpty() && strokes.isEmpty()) {
                            Text("Add text, stickers, or drawings to manage layers.", color = KromaColors.Muted, fontSize = 12.sp)
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                overlays.toList().reversed().forEach { item ->
                                    val realIdx = overlays.indexOfFirst { it.id == item.id }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selectedOverlayId == item.id) KromaColors.Accent.copy(alpha = 0.2f) else KromaColors.EditorCard)
                                            .clickable { selectedOverlayId = item.id }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            item.name,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    if (realIdx >= 0) overlays[realIdx] = item.copy(visible = !item.visible)
                                                },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    if (item.visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                                    "Visibility",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (realIdx >= 0) overlays.removeAt(realIdx)
                                                    if (selectedOverlayId == item.id) selectedOverlayId = null
                                                },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    "Delete",
                                                    tint = Color(0xFFF87171),
                                                    modifier = Modifier.size(16.dp)
                                                )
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

        // Bottom Picsart-Style Horizontal Tool Rail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0D12))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val rail = listOf(
                Triple(EditorTab.TOOLS, Icons.Outlined.Crop, "Tools"),
                Triple(EditorTab.ADJUST, Icons.Outlined.Tune, "Adjust"),
                Triple(EditorTab.FILTERS, Icons.Outlined.AutoFixHigh, "FX"),
                Triple(EditorTab.REMOVE_BG, Icons.Outlined.ContentCut, "Cutout"),
                Triple(EditorTab.RETOUCH, Icons.Outlined.AutoAwesome, "Retouch"),
                Triple(EditorTab.BACKGROUND, Icons.Outlined.Wallpaper, "BG"),
                Triple(EditorTab.TEXT, Icons.Outlined.TextFields, "Text"),
                Triple(EditorTab.STICKERS, Icons.Outlined.EmojiEmotions, "Stickers"),
                Triple(EditorTab.DRAW, Icons.Outlined.Brush, "Draw"),
                Triple(EditorTab.LAYERS, Icons.Outlined.Layers, "Layers")
            )
            rail.forEach { (tab, icon, label) ->
                val active = activeTab == tab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(62.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) KromaColors.Accent.copy(alpha = 0.2f) else Color.Transparent)
                        .clickable {
                            activeTab = tab
                            if (tab != EditorTab.TOOLS) cropMode = false
                        }
                        .padding(vertical = 6.dp)
                ) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = if (active) KromaColors.Accent else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        label,
                        color = if (active) KromaColors.Accent else Color.White.copy(alpha = 0.78f),
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }

    // Export Format Picker Dialog
    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = KromaColors.EditorBar,
            title = { Text("Save to Gallery", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Saved locally to Pictures/Kroma", color = KromaColors.Muted, fontSize = 12.sp)
                    Button(
                        onClick = { runExport(Bitmap.CompressFormat.PNG, 100) },
                        colors = ButtonDefaults.buttonColors(containerColor = KromaColors.CardBackgrounds),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("PNG (Best Quality + Transparency)", color = KromaColors.Ink, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { runExport(Bitmap.CompressFormat.JPEG, 94) },
                        colors = ButtonDefaults.buttonColors(containerColor = KromaColors.Accent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("JPEG (Smaller File Size)", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            val fmt = if (android.os.Build.VERSION.SDK_INT >= 30) {
                                Bitmap.CompressFormat.WEBP_LOSSY
                            } else {
                                @Suppress("DEPRECATION")
                                Bitmap.CompressFormat.WEBP
                            }
                            runExport(fmt, 90)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("WebP (Modern Balanced)", color = Color.White)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text("Cancel", color = KromaColors.Muted)
                }
            }
        )
    }
}

@Composable
private fun FilterChipBox(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) KromaColors.Accent else KromaColors.EditorCard)
            .border(
                1.dp,
                if (active) KromaColors.Accent else KromaColors.EditorBorder,
                RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun MiniActionBtn(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = Color.White, fontSize = 10.sp)
    }
}
