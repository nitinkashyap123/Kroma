package com.kroma.studio.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kroma.studio.data.AppUpdateInfo
import com.kroma.studio.model.SavedProject
import com.kroma.studio.ui.theme.KromaColors

@Composable
fun HomeScreen(
    recentProjects: List<SavedProject>,
    availableUpdate: AppUpdateInfo?,
    currentVersion: String,
    onUpdateClick: (AppUpdateInfo) -> Unit,
    onCheckForUpdate: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditPhoto: () -> Unit,
    onEditVideo: () -> Unit,
    onMakeCollage: () -> Unit,
    onBackgrounds: () -> Unit,
    onApplyEffects: () -> Unit,
    onRetouch: () -> Unit,
    onOpenSamplePhoto: () -> Unit,
    onOpenRecent: (SavedProject) -> Unit,
    onDeleteRecent: (SavedProject) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KromaColors.BgLight)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Show subtle update pill banner ONLY when a newer GitHub Release exists
        if (availableUpdate != null) {
            Surface(
                color = Color(0xFF111827),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpdateClick(availableUpdate) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Update available: ${availableUpdate.tagName}",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap to download the latest APK",
                            color = Color(0xFF9CA3AF),
                            fontSize = 11.sp
                        )
                    }
                    Surface(
                        color = KromaColors.CardBackgrounds,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "UPDATE",
                            color = KromaColors.Ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        } else {
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Exact clean headline matching the uploaded reference photo (+ subtle settings icon)
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "What would you like to create?",
                color = KromaColors.Ink,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                letterSpacing = (-0.3).sp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 36.dp)
            )
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Settings & Picsart API",
                    tint = Color(0xFF4B5563),
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        // 6 full-width rounded cards with fresh distinct colors
        CreateActionCard(
            title = "Edit a Photo",
            backgroundColor = KromaColors.CardPhoto,
            onClick = onEditPhoto,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Image,
                    contentDescription = "Edit a Photo",
                    tint = KromaColors.Ink,
                    modifier = Modifier.size(32.dp)
                )
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        CreateActionCard(
            title = "Edit a Video",
            backgroundColor = KromaColors.CardVideo,
            onClick = onEditVideo,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.MovieCreation,
                    contentDescription = "Edit a Video",
                    tint = KromaColors.Ink,
                    modifier = Modifier.size(32.dp)
                )
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        CreateActionCard(
            title = "Make a Collage",
            backgroundColor = KromaColors.CardCollage,
            onClick = onMakeCollage,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.GridView,
                    contentDescription = "Make a Collage",
                    tint = KromaColors.Ink,
                    modifier = Modifier.size(31.dp)
                )
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        CreateActionCard(
            title = "Backgrounds",
            backgroundColor = KromaColors.CardBackgrounds,
            onClick = onBackgrounds,
            icon = {
                BackgroundCutoutIcon(tint = KromaColors.Ink)
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        CreateActionCard(
            title = "Apply Effects",
            backgroundColor = KromaColors.CardEffects,
            onClick = onApplyEffects,
            icon = {
                Text(
                    text = "fx",
                    color = KromaColors.Ink,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Normal,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = (-1).sp
                )
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        CreateActionCard(
            title = "Retouch",
            backgroundColor = KromaColors.CardRetouch,
            onClick = onRetouch,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = "Retouch",
                    tint = KromaColors.Ink,
                    modifier = Modifier.size(31.dp)
                )
            }
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Subtle quick sample + offline badge
        Surface(
            color = KromaColors.SurfaceSoft,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenSamplePhoto)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Layers,
                        contentDescription = null,
                        tint = KromaColors.Ink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Try sample canvas offline",
                        color = KromaColors.Ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Text(
                    text = "OPEN",
                    color = KromaColors.Accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Recent projects section if any exist
        if (recentProjects.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Projects",
                    color = KromaColors.Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${recentProjects.size} saved",
                    color = Color(0xFF6B7280),
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(recentProjects, key = { it.id }) { proj ->
                    val bmp = remember(proj.filePath) {
                        BitmapFactory.decodeFile(proj.filePath)?.asImageBitmap()
                    }
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(KromaColors.SurfaceSoft)
                            .clickable { onOpenRecent(proj) }
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = proj.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        IconButton(
                            onClick = { onDeleteRecent(proj) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(26.dp)
                                .padding(2.dp)
                                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Kroma v$currentVersion • Tap to check for updates",
            color = Color(0xFF9CA3AF),
            fontSize = 11.sp,
            modifier = Modifier
                .clickable(onClick = onCheckForUpdate)
                .padding(vertical = 4.dp)
        )
    }
}

@Composable
private fun CreateActionCard(
    title: String,
    backgroundColor: Color,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(78.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            Box(
                modifier = Modifier.align(Alignment.CenterStart),
                contentAlignment = Alignment.Center
            ) {
                icon()
            }
            Text(
                text = title,
                color = KromaColors.Ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

/**
 * Custom outlined split-checkerboard icon matching the "Backgrounds" card in the reference screenshot.
 */
@Composable
private fun BackgroundCutoutIcon(tint: Color) {
    Canvas(modifier = Modifier.size(30.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(1f, 1f),
            size = Size(w - 2f, h - 2f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()),
            style = stroke
        )
        // Checkerboard squares on left half
        val cell = w / 6f
        for (row in 0 until 4) {
            for (col in 0 until 3) {
                if ((row + col) % 2 == 0) {
                    drawRect(
                        color = tint,
                        topLeft = Offset(col * cell + 3f, row * cell + 4f),
                        size = Size(cell, cell)
                    )
                }
            }
        }
        // Diagonal divider
        drawLine(
            color = tint,
            start = Offset(w * 0.62f, 2f),
            end = Offset(w * 0.36f, h - 2f),
            strokeWidth = 2.4.dp.toPx()
        )
        // Mountain peek on right
        val p = Path().apply {
            moveTo(w * 0.44f, h * 0.85f)
            lineTo(w * 0.7f, h * 0.56f)
            lineTo(w * 0.9f, h * 0.85f)
        }
        drawPath(p, color = tint, style = stroke)
    }
}
