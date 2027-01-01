package com.kroma.studio.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.kroma.studio.model.SavedProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object MediaStorage {

    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG,
        quality: Int = 95,
        filePrefix: String = "Kroma"
    ): Uri? = withContext(Dispatchers.IO) {
        val ext = when (format) {
            Bitmap.CompressFormat.PNG -> "png"
            Bitmap.CompressFormat.JPEG -> "jpg"
            else -> "webp"
        }
        val mime = when (format) {
            Bitmap.CompressFormat.PNG -> "image/png"
            Bitmap.CompressFormat.JPEG -> "image/jpeg"
            else -> "image/webp"
        }
        val fileName = "${filePrefix}_${System.currentTimeMillis()}.$ext"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Kroma")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
        try {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(format, quality, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            // Also save a recent project snapshot internally
            saveRecentProject(context, bitmap, fileName)
            uri
        } catch (_: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }

    fun saveRecentProject(context: Context, bitmap: Bitmap, title: String) {
        try {
            val dir = File(context.filesDir, "projects").apply { mkdirs() }
            val file = File(dir, "proj_${System.currentTimeMillis()}.jpg")
            val scale = minOf(1f, 720f / maxOf(bitmap.width, bitmap.height))
            val thumb = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else bitmap
            FileOutputStream(file).use { out ->
                thumb.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            // Keep max 16 recent projects
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(16)?.forEach { it.delete() }
        } catch (_: Exception) { }
    }

    fun listRecentProjects(context: Context): List<SavedProject> {
        val dir = File(context.filesDir, "projects")
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".jpg") || it.name.endsWith(".png")) }
            ?.sortedByDescending { it.lastModified() }
            ?.map {
                SavedProject(
                    id = it.nameWithoutExtension,
                    title = it.nameWithoutExtension.removePrefix("proj_"),
                    filePath = it.absolutePath,
                    timestamp = it.lastModified()
                )
            } ?: emptyList()
    }

    fun deleteProject(path: String) {
        try {
            File(path).delete()
        } catch (_: Exception) { }
    }
}
