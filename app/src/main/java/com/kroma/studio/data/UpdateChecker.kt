package com.kroma.studio.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val latestVersion: String,
    val tagName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val releasePageUrl: String
)

object UpdateChecker {
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/nitinkashyap123/Kroma/releases/latest"
    private const val PREFS_NAME = "kroma_updates"
    private const val KEY_DISMISSED_TAG = "dismissed_tag"

    suspend fun checkForUpdate(
        context: Context,
        currentVersion: String,
        ignoreDismissed: Boolean = false
    ): AppUpdateInfo? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(LATEST_RELEASE_API)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Kroma-Android/$currentVersion")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").trim()
            if (tag.isEmpty()) return@withContext null

            val latestClean = tag.removePrefix("v").removePrefix("V")
            if (!isNewerVersion(latestClean, currentVersion)) return@withContext null

            if (!ignoreDismissed) {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                if (prefs.getString(KEY_DISMISSED_TAG, null) == tag) {
                    return@withContext null
                }
            }

            val htmlUrl = json.optString("html_url", "https://github.com/nitinkashyap123/Kroma/releases/latest")
            val notes = json.optString("body", "Bug fixes and improvements.").take(600)
            var apkUrl = htmlUrl
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    val name = a.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = a.optString("browser_download_url", htmlUrl)
                        break
                    }
                }
            }

            AppUpdateInfo(
                latestVersion = latestClean,
                tagName = tag,
                releaseNotes = notes,
                apkDownloadUrl = apkUrl,
                releasePageUrl = htmlUrl
            )
        } catch (_: Exception) {
            // Silently ignore when offline or unreachable
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun dismissVersion(context: Context, tagName: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISMISSED_TAG, tagName)
            .apply()
    }

    fun openDownload(context: Context, url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) { }
    }

    fun isNewerVersion(latest: String, current: String): Boolean {
        val lParts = latest.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val cParts = current.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val maxLen = maxOf(lParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val lv = lParts.getOrElse(i) { 0 }
            val cv = cParts.getOrElse(i) { 0 }
            if (lv > cv) return true
            if (lv < cv) return false
        }
        return false
    }
}
