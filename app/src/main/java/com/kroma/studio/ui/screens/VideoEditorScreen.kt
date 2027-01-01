package com.kroma.studio.ui.screens

import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import com.kroma.studio.ui.theme.KromaColors
import kotlinx.coroutines.delay
import java.io.File

private val VIDEO_FILTER_MODES = listOf(
    "Original",
    "Grayscale",
    "Inverted"
)

private val SPEED_OPTIONS = listOf(0.5f, 1f, 1.5f, 2f)

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(
    initialUri: Uri?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    BackHandler { onBack() }

    var videoUri by remember { mutableStateOf(initialUri) }
    var durationMs by remember { mutableLongStateOf(10_000L) }
    var trimRange by remember { mutableStateOf(0f..1f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var filterIdx by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var exporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableIntStateOf(0) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            videoUri = uri
            trimRange = 0f..1f
        }
    }

    val player = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = ExoPlayer.REPEAT_MODE_ALL
        }
    }

    DisposableEffect(Unit) {
        onDispose { player.release() }
    }

    LaunchedEffect(videoUri) {
        videoUri?.let { uri ->
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.playWhenReady = true
            isPlaying = true
        }
    }

    LaunchedEffect(speed) {
        player.playbackParameters = PlaybackParameters(speed)
    }

    // Smooth duration & trim loop guard (does NOT stutter normal playback)
    LaunchedEffect(videoUri, trimRange) {
        while (true) {
            val d = player.duration
            if (d > 0L) {
                durationMs = d
                if (player.isPlaying) {
                    val startMs = (trimRange.start * d).toLong()
                    val endMs = (trimRange.endInclusive * d).toLong()
                    if (endMs > startMs + 500L && (player.currentPosition > endMs || player.currentPosition < startMs - 600L)) {
                        player.seekTo(startMs)
                    }
                }
            }
            delay(350)
        }
    }

    fun startNativeExport() {
        val uri = videoUri ?: return
        exporting = true
        exportProgress = 0
        val outFile = File(context.cacheDir, "kroma_export_${System.currentTimeMillis()}.mp4")
        val startMs = (trimRange.start * durationMs).toLong().coerceAtLeast(0L)
        val endMs = (trimRange.endInclusive * durationMs).toLong().coerceAtLeast(startMs + 400L)

        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs)
                    .setEndPositionMs(endMs)
                    .build()
            )
            .build()

        val videoEffects = mutableListOf<androidx.media3.common.Effect>()
        if (rotationDeg != 0f) {
            videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(rotationDeg)
                    .build()
            )
        }
        when (VIDEO_FILTER_MODES[filterIdx]) {
            "Grayscale" -> videoEffects.add(RgbFilter.createGrayscaleFilter())
            "Inverted" -> videoEffects.add(RgbFilter.createInvertedFilter())
        }

        val edited = EditedMediaItem.Builder(mediaItem)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        val transformer = Transformer.Builder(context)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    exporting = false
                    exportProgress = 100
                    // Copy finished MP4 into public Movies/Kroma Gallery folder
                    try {
                        val name = "Kroma_${System.currentTimeMillis()}.mp4"
                        val values = ContentValues().apply {
                            put(MediaStore.Video.Media.DISPLAY_NAME, name)
                            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Kroma")
                            }
                        }
                        val destUri = context.contentResolver.insert(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values
                        )
                        if (destUri != null) {
                            context.contentResolver.openOutputStream(destUri)?.use { out ->
                                outFile.inputStream().use { inp -> inp.copyTo(out) }
                            }
                            outFile.delete()
                            Toast.makeText(context, "Saved MP4 to Movies/Kroma!", Toast.LENGTH_LONG).show()
                        }
                    } catch (e: Exception) {
                        Toast.makeText(context, "Exported: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    exporting = false
                    Toast.makeText(context, "Export error: ${exportException.message}", Toast.LENGTH_LONG).show()
                }
            })
            .build()

        transformer.start(edited, outFile.absolutePath)

        // Simple progress polling
        val holder = ProgressHolder()
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val poll = object : Runnable {
            override fun run() {
                if (!exporting) return
                val state = transformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    exportProgress = holder.progress
                }
                handler.postDelayed(this, 250)
            }
        }
        handler.postDelayed(poll, 250)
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
                Text("Video Editor", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
            Row {
                IconButton(onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                }) {
                    Icon(Icons.Default.VideoLibrary, "Pick Video", tint = Color.White)
                }
                Button(
                    onClick = { startNativeExport() },
                    enabled = videoUri != null && !exporting,
                    colors = ButtonDefaults.buttonColors(containerColor = KromaColors.Accent),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (exporting) "$exportProgress%" else "Export", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Video Preview
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (videoUri != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            this.player = player
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                )
                IconButton(
                    onClick = {
                        if (player.isPlaying) {
                            player.pause()
                            isPlaying = false
                        } else {
                            player.play()
                            isPlaying = true
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp)
                        .size(48.dp)
                        .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                ) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else {
                Button(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                    colors = ButtonDefaults.buttonColors(containerColor = KromaColors.CardVideo),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Choose Video from Gallery", color = KromaColors.Ink, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (exporting) {
            LinearProgressIndicator(
                progress = { (exportProgress / 100f).coerceIn(0f, 1f) },
                color = KromaColors.AccentAlt,
                trackColor = KromaColors.EditorCard,
                modifier = Modifier.fillMaxWidth().height(4.dp)
            )
        }

        // Controls Panel
        Surface(
            color = KromaColors.EditorBar,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val sSec = (trimRange.start * durationMs / 1000f)
                val eSec = (trimRange.endInclusive * durationMs / 1000f)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Trim Range", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("${"%.1f".format(sSec)}s – ${"%.1f".format(eSec)}s", color = KromaColors.AccentAlt, fontSize = 12.sp)
                }
                RangeSlider(
                    value = trimRange,
                    onValueChange = { trimRange = it },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = KromaColors.CardVideo)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Speed", color = KromaColors.Muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SPEED_OPTIONS.forEach { spd ->
                            val active = spd == speed
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) KromaColors.CardVideo else KromaColors.EditorCard)
                                    .clickable { speed = spd }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    "${spd}×",
                                    color = if (active) KromaColors.Ink else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    IconButton(onClick = { rotationDeg = (rotationDeg + 90f) % 360f }) {
                        Icon(Icons.Default.RotateRight, "Rotate", tint = Color.White)
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VIDEO_FILTER_MODES.indices.toList()) { idx ->
                        val active = idx == filterIdx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) KromaColors.Accent else KromaColors.EditorCard)
                                .clickable { filterIdx = idx }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                VIDEO_FILTER_MODES[idx],
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
