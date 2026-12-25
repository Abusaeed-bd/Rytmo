package com.abusaeed.rytmo.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import com.abusaeed.rytmo.domain.Forecast
import com.abusaeed.rytmo.domain.HourForecast
import com.abusaeed.rytmo.domain.Weather
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDateTime
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

data class Outside(val forecast: Forecast, val airIndex: Int?, val fetchedAt: Long)

data class City(val name: String, val latitude: Double, val longitude: Double)

/**
 * The only part of the app that talks to the internet. It sends a coarse position, or the name of a
 * typed city, to Open-Meteo, and nothing about the person or their health.
 */
class WeatherSource(private val context: Context) {
    // The answer names the area, so it is kept where Android's backup never looks.
    private val saved = File(context.noBackupFilesDir, "weather.json")

    /** What was last fetched, if anything. */
    fun cached(): Outside? = runCatching {
        if (!saved.exists()) return null
        val root = JSONObject(saved.readText())
        Outside(parse(root.getJSONObject("forecast")), root.optInt("aqi", -1).takeIf { it >= 0 }, root.getLong("at"))
    }.getOrNull()

    fun forget() {
        saved.delete()
    }

    /** [latitude] and [longitude] are made coarse here, whatever is handed in. */
    suspend fun fetch(latitude: Double, longitude: Double): Outside = withContext(Dispatchers.IO) {
        val place = "latitude=${Weather.coarse(latitude)}&longitude=${Weather.coarse(longitude)}"
        val text = get(
            "https://api.open-meteo.com/v1/forecast?$place" +
                "&current=temperature_2m,apparent_temperature,relative_humidity_2m,is_day,weather_code" +
                "&hourly=temperature_2m,weather_code,precipitation_probability,uv_index,is_day" +
                "&forecast_days=2&timezone=auto",
        )
        val forecast = parse(JSONObject(text))
        // The air index comes from a second service; the weather still shows without it.
        val air = runCatching {
            val current = JSONObject(get("https://air-quality-api.open-meteo.com/v1/air-quality?$place&current=us_aqi"))
                .getJSONObject("current")
            if (current.isNull("us_aqi")) null else current.getInt("us_aqi")
        }.getOrNull()
        val now = System.currentTimeMillis()
        runCatching {
            saved.writeText(JSONObject().put("forecast", JSONObject(text)).put("aqi", air ?: -1).put("at", now).toString())
        }
        Outside(forecast, air, now)
    }

    /** The first place of this name, or null. */
    suspend fun find(name: String): City? = withContext(Dispatchers.IO) {
        val asked = URLEncoder.encode(name.trim(), "UTF-8")
        val results = JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?name=$asked&count=1&language=en"))
            .optJSONArray("results")
        val first = results?.optJSONObject(0) ?: return@withContext null
        City(first.getString("name"), Weather.coarse(first.getDouble("latitude")), Weather.coarse(first.getDouble("longitude")))
    }

    private fun get(address: String): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(root: JSONObject): Forecast {
        val current = root.getJSONObject("current")
        val hourly = root.getJSONObject("hourly")
        val times = hourly.getJSONArray("time")
        fun number(array: JSONArray?, i: Int): Double? =
            if (array == null || array.isNull(i)) null else array.getDouble(i)
        val temps = hourly.optJSONArray("temperature_2m")
        val codes = hourly.optJSONArray("weather_code")
        val rain = hourly.optJSONArray("precipitation_probability")
        val uv = hourly.optJSONArray("uv_index")
        val day = hourly.optJSONArray("is_day")
        val hours = (0 until times.length()).mapNotNull { i ->
            val temp = number(temps, i) ?: return@mapNotNull null
            HourForecast(
                LocalDateTime.parse(times.getString(i)),
                temp,
                number(codes, i)?.toInt() ?: 3,
                number(day, i) != 0.0,
                number(rain, i)?.toInt(),
                number(uv, i),
            )
        }
        return Forecast(
            temp = current.getDouble("temperature_2m"),
            feels = current.optDouble("apparent_temperature", current.getDouble("temperature_2m")),
            humidity = if (current.isNull("relative_humidity_2m")) null else current.getInt("relative_humidity_2m"),
            code = current.getInt("weather_code"),
            isDay = current.optInt("is_day", 1) == 1,
            hours = hours,
        )
    }

    fun locationAllowed() =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** A rough position. Null if it is not allowed, or location is switched off. */
    @SuppressLint("MissingPermission")
    suspend fun here(): Location? {
        if (!locationAllowed()) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val last = runCatching {
            manager.getProviders(true).mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }
        }.getOrNull()
        if (last != null && System.currentTimeMillis() - last.time < FRESH_MS) return last
        val provider = runCatching {
            listOf("fused", LocationManager.NETWORK_PROVIDER).firstOrNull { manager.isProviderEnabled(it) }
        }.getOrNull() ?: return last
        val fresh = withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine<Location?> { waiting ->
                runCatching {
                    if (Build.VERSION.SDK_INT >= 30) {
                        val cancel = CancellationSignal()
                        waiting.invokeOnCancellation { cancel.cancel() }
                        manager.getCurrentLocation(provider, cancel, context.mainExecutor) { waiting.resume(it) }
                    } else {
                        // Before Android 11 every method of the listener has to be there.
                        val listener = object : LocationListener {
                            override fun onLocationChanged(location: Location) {
                                if (waiting.isActive) waiting.resume(location)
                            }
                            @Deprecated("Deprecated in Java")
                            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                            override fun onProviderEnabled(provider: String) = Unit
                            override fun onProviderDisabled(provider: String) = Unit
                        }
                        waiting.invokeOnCancellation { manager.removeUpdates(listener) }
                        @Suppress("DEPRECATION")
                        manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                    }
                }.onFailure { if (waiting.isActive) waiting.resume(null) }
            }
        }
        return fresh ?: last
    }

    private companion object {
        const val FRESH_MS = 30 * 60_000L
    }
}
