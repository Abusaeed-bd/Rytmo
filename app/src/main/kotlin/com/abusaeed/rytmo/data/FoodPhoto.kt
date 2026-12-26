package com.abusaeed.rytmo.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class FoodItem(val name: String, val portion: String, val kcal: Int)

sealed interface FoodResult {
    data class Found(val items: List<FoodItem>) : FoodResult

    enum class Failed : FoodResult { NOT_FOOD, KEY, LIMIT, NETWORK, OTHER }
}

/**
 * Asks Google's Gemini what is on a plate. Only a shrunken copy of the chosen photo and a short
 * instruction are sent, with the person's own key. The copy carries none of the photo's details,
 * such as where it was taken.
 */
object FoodPhoto {
    private const val MODEL = "gemini-3.8-flash"
    private const val ADDRESS = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"
    private const val LONGEST = 1024

    // Kept where Android's backup does not look, so the key stays on this phone.
    private fun keyFile(context: Context) = File(context.noBackupFilesDir, "gemini.key")

    fun key(context: Context): String = runCatching { keyFile(context).readText().trim() }.getOrDefault("")

    fun saveKey(context: Context, key: String) {
        if (key.isBlank()) keyFile(context).delete() else keyFile(context).writeText(key.trim())
    }

    /** Where the camera is asked to write its photo. */
    fun cameraFile(context: Context) = File(File(context.cacheDir, "food").apply { mkdirs() }, "photo.jpg")

    suspend fun look(context: Context, photo: Uri, bangla: Boolean): FoodResult = withContext(Dispatchers.IO) {
        try {
            ask(key(context), shrink(context, photo), bangla)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            FoodResult.Failed.NETWORK
        } catch (e: Exception) {
            FoodResult.Failed.OTHER
        } finally {
            cameraFile(context).delete()
        }
    }

    private fun shrink(context: Context, photo: Uri): ByteArray {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, photo)) { decoder, info, _ ->
            val longest = max(info.size.width, info.size.height)
            if (longest > LONGEST) {
                decoder.setTargetSize(info.size.width * LONGEST / longest, info.size.height * LONGEST / longest)
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
    }

    private fun ask(key: String, picture: ByteArray, bangla: Boolean): FoodResult {
        val instruction = "Name the food and drink in this photo and estimate the calories of the portion shown. " +
            "The food is often Bangladeshi. Write names and portions in ${if (bangla) "Bangla" else "English"}. " +
            "Reply with JSON only: {\"items\":[{\"name\":\"\",\"portion\":\"\",\"kcal\":0}]}. " +
            "If there is no food or drink, reply {\"items\":[]}."
        val parts = JSONArray()
            .put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().put("mime_type", "image/jpeg").put("data", Base64.encodeToString(picture, Base64.NO_WRAP)),
                ),
            )
            .put(JSONObject().put("text", instruction))
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            .put("generationConfig", JSONObject().put("responseMimeType", "application/json"))

        val connection = URL(ADDRESS).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20_000
            connection.readTimeout = 60_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("x-goog-api-key", key)
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            return when (val code = connection.responseCode) {
                200 -> read(connection.inputStream.bufferedReader().use { it.readText() })
                429 -> FoodResult.Failed.LIMIT
                401, 403 -> FoodResult.Failed.KEY
                else -> {
                    val said = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (code == 400 && "API key" in said) FoodResult.Failed.KEY else FoodResult.Failed.OTHER
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun read(reply: String): FoodResult {
        val parts = JSONObject(reply).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
        val text = (0 until parts.length()).map { parts.getJSONObject(it) }
            .filterNot { it.optBoolean("thought") }
            .joinToString("") { it.optString("text") }
        // The JSON is taken from the first brace to the last, in case anything is written around it.
        val list = JSONObject(text.substring(text.indexOf('{'), text.lastIndexOf('}') + 1)).getJSONArray("items")
        val items = (0 until list.length()).map { list.getJSONObject(it) }.mapNotNull {
            val kcal = it.optDouble("kcal", Double.NaN)
            val name = it.optString("name").trim()
            if (name.isEmpty() || kcal.isNaN() || kcal < 0) null else FoodItem(name, it.optString("portion"), kcal.roundToInt())
        }
        return if (items.isEmpty()) FoodResult.Failed.NOT_FOOD else FoodResult.Found(items)
    }
}
