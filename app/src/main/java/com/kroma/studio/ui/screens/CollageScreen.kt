package com.kroma.studio.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kroma.studio.data.MediaStorage
import com.kroma.studio.engine.BackgroundRemover
import com.kroma.studio.engine.BitmapEditor
import com.kroma.studio.model.PRESET_BG_COLORS
import com.kroma.studio.ui.theme.KromaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class CollageLayout(val label: String) {
    SIDE_2("2 Side"),
    STACK_2("2 Stack"),
    SPLIT_3("3 Split"),
    GRID_4("2×2 Grid"),
    HERO_5("5 Hero"),
    GRID_6("3×2 Grid")
}

private val COLLAGE_RATIOS = listOf(
    "1:1" to 1f,
    "4:5" to 0.8f,
    "9:16" to 9f / 16f,
    "16:9" to 16f / 9f
)

@Composable
fun CollageScreen(
    initialUris: List<Uri>,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    BackHandler { onBack() }

    var bitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var layout by remember { mutableStateOf(CollageLayout.GRID_4) }
    var spacing by remember { mutableFloatStateOf(16f) }
    var cornerRadius by remember { mutableFloatStateOf(22f) }
    var ratioIdx by remember { mutableIntStateOf(0) }
    var bgColor by remember { mutableIntStateOf(android.graphics.Color.WHITE) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var saving by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(6)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val loaded = uris.mapNotNull { BackgroundRemover.loadBitmapFromUri(context, it, 1080) }
                if (loaded.isNotEmpty()) {
                    bitmaps = loaded
                    layout = when (loaded.size) {
                        2 -> CollageLayout.SIDE_2
                        3 -> CollageLayout.SPLIT_3
                        4 -> CollageLayout.GRID_4
                        5 -> CollageLayout.HERO_5
                        else -> CollageLayout.GRID_6
                    }
                }
            }
        }
    }

    LaunchedEffect(initialUris) {
        if (initialUris.isNotEmpty()) {
            val loaded = initialUris.mapNotNull { BackgroundRemover.loadBitmapFromUri(context, it, 1080) }
            bitmaps = loaded
            layout = when (loaded.size) {
                2 -> CollageLayout.SIDE_2
                3 -> CollageLayout.SPLIT_3
                4 -> CollageLayout.GRID_4
                5 -> CollageLayout.HERO_5
                else -> CollageLayout.GRID_6
            }
        }
    }

    // Re-render collage preview whenever options change
    LaunchedEffect(bitmaps, layout, spacing, cornerRadius, ratioIdx, bgColor) {
        if (bitmaps.isEmpty()) {
            previewBmp = null
            return@LaunchedEffect
        }
        val aspect = COLLAGE_RATIOS[ratioIdx].second
        val w = if (aspect >= 1f) 1080 else (1080 * aspect).toInt()
        val h = if (aspect >= 1f) (1080 / aspect).toInt() else 1080
        previewBmp = withContext(Dispatchers.Default) {
            renderCollageBitmap(bitmaps, layout, w, h, spacing, cornerRadius, bgColor)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KromaColors.EditorBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(KromaColors.EditorBar)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                }
                Text("Collage Maker", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
            Row {
                IconButton(onClick = {
                    if (bitmaps.size > 1) bitmaps = bitmaps.shuffled()
                }) {
                    Icon(Icons.Default.Shuffle, "Shuffle", tint = Color.White)
                }
                IconButton(onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    Icon(Icons.Default.AddPhotoAlternate, "Pick photos", tint = Color.White)
                }
                Button(
                    onClick = {
                        val bmp = previewBmp ?: return@Button
                        saving = true
                        scope.launch {
                            val uri = MediaStorage.saveBitmapToGallery(
                                context, bmp, Bitmap.CompressFormat.JPEG, 94, "Kroma_Collage"
                            )
                            saving = false
                            if (uri != null) {
                                Toast.makeText(context, "Saved collage to Gallery!", Toast.LENGTH_SHORT).show()
                                onSaved()
                            } else {
                                Toast.makeText(context, "Could not save collage", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    enabled = previewBmp != null && !saving,
                    colors = ButtonDefaults.buttonColors(containerColor = KromaColors.Accent),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (saving) "..." else "Save", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Preview Stage
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (previewBmp != null) {
                Image(
                    bitmap = previewBmp!!.asImageBitmap(),
                    contentDescription = "Collage preview",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Fit
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Pick 2 to 6 photos to build a collage", color = KromaColors.Muted, fontSize = 14.sp)
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        colors = ButtonDefaults.buttonColors(containerColor = KromaColors.CardCollage),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Choose Photos", color = KromaColors.Ink, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Bottom Controls
        Surface(
            color = KromaColors.EditorBar,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Layouts
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CollageLayout.entries) { l ->
                        val active = l == layout
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) KromaColors.Accent else KromaColors.EditorCard)
                                .clickable { layout = l }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                l.label,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Aspect ratio
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    COLLAGE_RATIOS.forEachIndexed { idx, (label, _) ->
                        val active = idx == ratioIdx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) KromaColors.CardCollage else KromaColors.EditorCard)
                                .clickable { ratioIdx = idx }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                color = if (active) KromaColors.Ink else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Spacing & Corner Radius
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Border: ${spacing.toInt()}px", color = KromaColors.Muted, fontSize = 11.sp)
                        Slider(
                            value = spacing,
                            onValueChange = { spacing = it },
                            valueRange = 0f..56f,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Corners: ${cornerRadius.toInt()}px", color = KromaColors.Muted, fontSize = 11.sp)
                        Slider(
                            value = cornerRadius,
                            onValueChange = { cornerRadius = it },
                            valueRange = 0f..80f,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.Accent)
                        )
                    }
                }

                // BG colors
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PRESET_BG_COLORS) { c ->
                        val argb = c.toArgb()
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (bgColor == argb) 2.5.dp else 1.dp,
                                    color = if (bgColor == argb) KromaColors.Accent else Color.White.copy(alpha = 0.2f),
                                    shape = CircleShape
                                )
                                .clickable { bgColor = argb }
                        )
                    }
                }
            }
        }
    }
}

private fun renderCollageBitmap(
    bitmaps: List<Bitmap>,
    layout: CollageLayout,
    w: Int,
    h: Int,
    gap: Float,
    radius: Float,
    bgColor: Int
): Bitmap {
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    c.drawColor(bgColor)
    val wf = w.toFloat()
    val hf = h.toFloat()

    val slots: List<RectF> = when (layout) {
        CollageLayout.SIDE_2 -> listOf(
            RectF(gap, gap, wf / 2f - gap / 2f, hf - gap),
            RectF(wf / 2f + gap / 2f, gap, wf - gap, hf - gap)
        )
        CollageLayout.STACK_2 -> listOf(
            RectF(gap, gap, wf - gap, hf / 2f - gap / 2f),
            RectF(gap, hf / 2f + gap / 2f, wf - gap, hf - gap)
        )
        CollageLayout.SPLIT_3 -> listOf(
            RectF(gap, gap, wf / 2f - gap / 2f, hf - gap),
            RectF(wf / 2f + gap / 2f, gap, wf - gap, hf / 2f - gap / 2f),
            RectF(wf / 2f + gap / 2f, hf / 2f + gap / 2f, wf - gap, hf - gap)
        )
        CollageLayout.GRID_4 -> listOf(
            RectF(gap, gap, wf / 2f - gap / 2f, hf / 2f - gap / 2f),
            RectF(wf / 2f + gap / 2f, gap, wf - gap, hf / 2f - gap / 2f),
            RectF(gap, hf / 2f + gap / 2f, wf / 2f - gap / 2f, hf - gap),
            RectF(wf / 2f + gap / 2f, hf / 2f + gap / 2f, wf - gap, hf - gap)
        )
        CollageLayout.HERO_5 -> listOf(
            RectF(gap, gap, wf - gap, hf * 0.56f - gap / 2f),
            RectF(gap, hf * 0.56f + gap / 2f, wf / 2f - gap / 2f, hf * 0.78f - gap / 2f),
            RectF(wf / 2f + gap / 2f, hf * 0.56f + gap / 2f, wf - gap, hf * 0.78f - gap / 2f),
            RectF(gap, hf * 0.78f + gap / 2f, wf / 2f - gap / 2f, hf - gap),
            RectF(wf / 2f + gap / 2f, hf * 0.78f + gap / 2f, wf - gap, hf - gap)
        )
        CollageLayout.GRID_6 -> {
            val cw = (wf - gap * 4f) / 3f
            val ch = (hf - gap * 3f) / 2f
            (0 until 6).map { i ->
                val col = i % 3
                val row = i / 3
                val l = gap + col * (cw + gap)
                val t = gap + row * (ch + gap)
                RectF(l, t, l + cw, t + ch)
            }
        }
    }

    slots.forEachIndexed { idx, rect ->
        val bmp = bitmaps[idx % bitmaps.size]
        val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        c.save()
        c.clipPath(path)
        BitmapEditor.drawBitmapCover(c, bmp, rect)
        c.restore()
    }
    return out
}
