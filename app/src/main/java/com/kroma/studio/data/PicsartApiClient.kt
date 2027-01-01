package com.kroma.studio.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Lightweight native Kotlin client matching the official PicsArt Creative APIs REST spec
 * from https://github.com/PicsArt/picsart-creative-apis-java-sdk (MIT License).
 *
 * Uses the user's OWN optional API key stored locally in SharedPreferences (never hardcoded).
 * When no API key is set, all core editing & ML Kit offline background removal still work 100% locally.
 */
object PicsartApiClient {
    private const val IMAGE_BASE = "https://api.picsart.io/tools/1.0"
    private const val GENAI_BASE = "https://genai-api.picsart.io/v1"
    private const val PREFS = "kroma_picsart_api"
    private const val KEY_API = "api_key"

    fun getApiKey(context: Context): String {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_API, "")?.trim().orEmpty()
    }

    fun setApiKey(context: Context, key: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_API, key.trim())
            .apply()
    }

    fun hasApiKey(context: Context): Boolean = getApiKey(context).isNotEmpty()

    suspend fun getBalance(apiKey: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL("$IMAGE_BASE/balance").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("X-Picsart-API-Key", apiKey)
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            if (code !in 200..299) error("API HTTP $code: ${text.take(120)}")
            JSONObject(text).optInt("credits", 0)
        }
    }

    suspend fun removeBackground(apiKey: String, bitmap: Bitmap): Result<Bitmap> =
        postImageTool(
            apiKey = apiKey,
            endpoint = "$IMAGE_BASE/removebg",
            bitmap = bitmap,
            fields = mapOf("output_type" to "cutout", "format" to "PNG")
        )

    suspend fun upscale(apiKey: String, bitmap: Bitmap, factor: Int = 2): Result<Bitmap> =
        postImageTool(
            apiKey = apiKey,
            endpoint = "$IMAGE_BASE/upscale",
            bitmap = bitmap,
            fields = mapOf("upscale_factor" to factor.coerceIn(2, 4).toString(), "format" to "PNG")
        )

    suspend fun enhanceFace(apiKey: String, bitmap: Bitmap): Result<Bitmap> =
        postImageTool(
            apiKey = apiKey,
            endpoint = "$IMAGE_BASE/enhance/face",
            bitmap = bitmap,
            fields = mapOf("format" to "PNG")
        )

    suspend fun applyEffect(apiKey: String, bitmap: Bitmap, effectName: String): Result<Bitmap> =
        postImageTool(
            apiKey = apiKey,
            endpoint = "$IMAGE_BASE/effects",
            bitmap = bitmap,
            fields = mapOf("effect_name" to effectName, "format" to "PNG")
        )

    suspend fun textToImage(apiKey: String, prompt: String, width: Int = 1024, height: Int = 1024): Result<Bitmap> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("prompt", prompt)
                    put("width", width)
                    put("height", height)
                    put("count", 1)
                }.toString()
                val conn = (URL("$GENAI_BASE/text2image").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 15_000
                    readTimeout = 60_000
                    setRequestProperty("X-Picsart-API-Key", apiKey)
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                }
                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                conn.disconnect()
                if (code !in 200..299) error("GenAI HTTP $code: ${text.take(140)}")

                val root = JSONObject(text)
                val imgUrl = root.optJSONArray("data")?.optJSONObject(0)?.optString("url")
                    ?: error("No image URL returned")
                downloadBitmap(imgUrl)
            }
        }

    private suspend fun postImageTool(
        apiKey: String,
        endpoint: String,
        bitmap: Bitmap,
        fields: Map<String, String>
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val boundary = "----KromaBoundary${UUID.randomUUID()}"
            val imgBytes = ByteArrayOutputStream().use { bos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, bos)
                bos.toByteArray()
            }

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 60_000
                setRequestProperty("X-Picsart-API-Key", apiKey)
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }

            DataOutputStream(conn.outputStream).use { out ->
                fields.forEach { (k, v) ->
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"$k\"\r\n\r\n")
                    out.writeBytes("$v\r\n")
                }
                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"image\"; filename=\"image.png\"\r\n")
                out.writeBytes("Content-Type: image/png\r\n\r\n")
                out.write(imgBytes)
                out.writeBytes("\r\n--$boundary--\r\n")
                out.flush()
            }

            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            if (code !in 200..299) error("Picsart API HTTP $code: ${text.take(160)}")

            val root = JSONObject(text)
            val dataObj = root.optJSONObject("data") ?: error("Missing data object in response")
            val resultUrl = dataObj.optString("url", "")
            if (resultUrl.isEmpty()) error("Missing result image URL")
            downloadBitmap(resultUrl)
        }
    }

    private fun downloadBitmap(urlStr: String): Bitmap {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 45_000
        }
        try {
            return conn.inputStream.use {
                BitmapFactory.decodeStream(it) ?: error("Could not decode returned image")
            }
        } finally {
            conn.disconnect()
        }
    }
}
