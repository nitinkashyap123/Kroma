package com.kroma.studio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kroma.studio.data.AppUpdateInfo
import com.kroma.studio.data.MediaStorage
import com.kroma.studio.data.UpdateChecker
import com.kroma.studio.engine.BackgroundRemover
import com.kroma.studio.engine.BitmapEditor
import com.kroma.studio.model.AppScreen
import com.kroma.studio.model.EditorTab
import com.kroma.studio.model.SavedProject
import com.kroma.studio.ui.screens.CollageScreen
import com.kroma.studio.ui.screens.HomeScreen
import com.kroma.studio.ui.screens.PhotoEditorScreen
import com.kroma.studio.ui.screens.VideoEditorScreen
import com.kroma.studio.ui.theme.KromaColors
import com.kroma.studio.ui.theme.KromaTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KromaTheme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()

                var screen by remember { mutableStateOf(AppScreen.HOME) }
                var initialTab by remember { mutableStateOf(EditorTab.ADJUST) }
                var activeBitmap by remember { mutableStateOf<Bitmap?>(null) }
                var pendingTab by remember { mutableStateOf(EditorTab.ADJUST) }
                var videoUri by remember { mutableStateOf<Uri?>(null) }
                var collageUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
                var recentProjects by remember { mutableStateOf<List<SavedProject>>(emptyList()) }
                var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
                var showUpdateDialog by remember { mutableStateOf(false) }

                fun refreshRecent() {
                    recentProjects = MediaStorage.listRecentProjects(context)
                }

                LaunchedEffect(Unit) {
                    refreshRecent()
                    // Quietly check GitHub Releases for a newer APK (fails silently when offline)
                    val info = UpdateChecker.checkForUpdate(context, BuildConfig.VERSION_NAME)
                    if (info != null) {
                        availableUpdate = info
                        showUpdateDialog = true
                    }
                }

                val photoPicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        scope.launch {
                            val bmp = BackgroundRemover.loadBitmapFromUri(context, uri, 1440)
                            if (bmp != null) {
                                activeBitmap = bmp
                                initialTab = pendingTab
                                screen = AppScreen.PHOTO_EDITOR
                            }
                        }
                    }
                }

                val videoPicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        videoUri = uri
                        screen = AppScreen.VIDEO_EDITOR
                    }
                }

                val collagePicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.PickMultipleVisualMedia(6)
                ) { uris ->
                    if (uris.isNotEmpty()) {
                        collageUris = uris
                        screen = AppScreen.COLLAGE_MAKER
                    }
                }

                when (screen) {
                    AppScreen.HOME -> HomeScreen(
                        recentProjects = recentProjects,
                        availableUpdate = availableUpdate,
                        currentVersion = BuildConfig.VERSION_NAME,
                        onUpdateClick = {
                            availableUpdate = it
                            showUpdateDialog = true
                        },
                        onCheckForUpdate = {
                            Toast.makeText(context, "Checking for updates...", Toast.LENGTH_SHORT).show()
                            scope.launch {
                                val info = UpdateChecker.checkForUpdate(
                                    context, BuildConfig.VERSION_NAME, ignoreDismissed = true
                                )
                                if (info != null) {
                                    availableUpdate = info
                                    showUpdateDialog = true
                                } else {
                                    Toast.makeText(context, "You're on the latest version (v${BuildConfig.VERSION_NAME})", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onEditPhoto = {
                            pendingTab = EditorTab.ADJUST
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onEditVideo = {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        onMakeCollage = {
                            collagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onBackgrounds = {
                            pendingTab = EditorTab.REMOVE_BG
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onApplyEffects = {
                            pendingTab = EditorTab.FILTERS
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onRetouch = {
                            pendingTab = EditorTab.RETOUCH
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onOpenSamplePhoto = {
                            activeBitmap = BitmapEditor.createSampleArtwork()
                            initialTab = EditorTab.FILTERS
                            screen = AppScreen.PHOTO_EDITOR
                        },
                        onOpenRecent = { proj ->
                            val bmp = BitmapFactory.decodeFile(proj.filePath)
                            if (bmp != null) {
                                activeBitmap = bmp.copy(Bitmap.Config.ARGB_8888, false)
                                initialTab = EditorTab.ADJUST
                                screen = AppScreen.PHOTO_EDITOR
                            }
                        },
                        onDeleteRecent = { proj ->
                            MediaStorage.deleteProject(proj.filePath)
                            refreshRecent()
                        }
                    )

                    AppScreen.PHOTO_EDITOR -> {
                        val bmp = activeBitmap
                        if (bmp != null) {
                            PhotoEditorScreen(
                                initialBitmap = bmp,
                                initialTab = initialTab,
                                onBack = {
                                    refreshRecent()
                                    screen = AppScreen.HOME
                                },
                                onSaved = { refreshRecent() }
                            )
                        } else {
                            screen = AppScreen.HOME
                        }
                    }

                    AppScreen.VIDEO_EDITOR -> VideoEditorScreen(
                        initialUri = videoUri,
                        onBack = { screen = AppScreen.HOME }
                    )

                    AppScreen.COLLAGE_MAKER -> CollageScreen(
                        initialUris = collageUris,
                        onBack = {
                            refreshRecent()
                            screen = AppScreen.HOME
                        },
                        onSaved = { refreshRecent() }
                    )
                }

                // In-App Update Notification Dialog
                val upd = availableUpdate
                if (showUpdateDialog && upd != null) {
                    AlertDialog(
                        onDismissRequest = { showUpdateDialog = false },
                        containerColor = Color.White,
                        title = {
                            Text(
                                "New Update Available (${upd.tagName})",
                                fontWeight = FontWeight.Bold,
                                color = KromaColors.Ink
                            )
                        },
                        text = {
                            Column {
                                Text(
                                    "You are running v${BuildConfig.VERSION_NAME}. A newer version of Kroma is ready to install.",
                                    color = Color(0xFF374151),
                                    fontSize = 13.sp
                                )
                                if (upd.releaseNotes.isNotBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        upd.releaseNotes.replace("#", "").trim().take(260),
                                        color = Color(0xFF6B7280),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showUpdateDialog = false
                                    UpdateChecker.openDownload(context, upd.apkDownloadUrl)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = KromaColors.Accent)
                            ) {
                                Text("Download APK", fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    UpdateChecker.dismissVersion(context, upd.tagName)
                                    showUpdateDialog = false
                                }
                            ) {
                                Text("Later", color = Color(0xFF6B7280))
                            }
                        }
                    )
                }
            }
        }
    }
}
