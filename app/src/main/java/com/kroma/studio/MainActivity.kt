package com.kroma.studio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.kroma.studio.data.MediaStorage
import com.kroma.studio.engine.BackgroundRemover
import com.kroma.studio.engine.BitmapEditor
import com.kroma.studio.model.AppScreen
import com.kroma.studio.model.EditorTab
import com.kroma.studio.model.SavedProject
import com.kroma.studio.ui.screens.CollageScreen
import com.kroma.studio.ui.screens.HomeScreen
import com.kroma.studio.ui.screens.PhotoEditorScreen
import com.kroma.studio.ui.screens.VideoEditorScreen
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

                fun refreshRecent() {
                    recentProjects = MediaStorage.listRecentProjects(context)
                }

                LaunchedEffect(Unit) { refreshRecent() }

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
            }
        }
    }
}
