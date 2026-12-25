package com.abusaeed.rytmo.ui

import android.content.Context
import android.util.Log
import com.abusaeed.rytmo.data.Outside
import com.abusaeed.rytmo.data.Settings
import com.abusaeed.rytmo.data.WeatherSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WeatherProblem { NO_LOCATION, NO_CONNECTION, NO_CITY }

data class WeatherState(
    val mode: String = "",
    val city: String = "",
    val now: Outside? = null,
    val loading: Boolean = false,
    val problem: WeatherProblem? = null,
) {
    val on get() = mode.isNotEmpty()
}

/** Holds the weather for the screen. Nothing is sent anywhere until the person switches it on. */
class WeatherController(context: Context, private val scope: CoroutineScope) {
    private val source = WeatherSource(context)
    private val settings = Settings(context)
    private val mutable = MutableStateFlow(
        WeatherState(settings.weatherMode, settings.weatherCity, if (settings.weatherMode.isEmpty()) null else source.cached()),
    )
    val state = mutable.asStateFlow()
    private var job: Job? = null

    /** Fetches again if what is shown is older than half an hour, or when [force] is set. */
    fun refresh(force: Boolean = false) {
        val mode = settings.weatherMode
        if (mode.isEmpty() || job?.isActive == true) return
        val age = System.currentTimeMillis() - (mutable.value.now?.fetchedAt ?: 0)
        if (!force && age < STALE_MS) return
        job = scope.launch {
            mutable.update { it.copy(loading = true, problem = null) }
            val place = if (mode == "city") {
                settings.weatherPlace
            } else {
                source.here()?.let { it.latitude to it.longitude }
            }
            if (place == null) {
                mutable.update { it.copy(loading = false, problem = WeatherProblem.NO_LOCATION) }
                return@launch
            }
            try {
                val now = source.fetch(place.first, place.second)
                mutable.update { it.copy(now = now, loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Rytmo", "Weather failed: ${e.javaClass.simpleName}")
                mutable.update { it.copy(loading = false, problem = WeatherProblem.NO_CONNECTION) }
            }
        }
    }

    fun useLocation() {
        restart()
        settings.weatherMode = "here"
        settings.weatherCity = ""
        settings.weatherPlace = null
        mutable.value = WeatherState(mode = "here")
        refresh(force = true)
    }

    fun useCity(name: String) {
        restart()
        job = scope.launch {
            mutable.update { it.copy(loading = true, problem = null) }
            try {
                val city = source.find(name)
                if (city == null) {
                    mutable.update { it.copy(loading = false, problem = WeatherProblem.NO_CITY) }
                    return@launch
                }
                source.forget()
                settings.weatherMode = "city"
                settings.weatherCity = city.name
                settings.weatherPlace = city.latitude to city.longitude
                mutable.value = WeatherState(mode = "city", city = city.name, loading = true)
                val now = source.fetch(city.latitude, city.longitude)
                mutable.update { it.copy(now = now, loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Rytmo", "Weather failed: ${e.javaClass.simpleName}")
                mutable.update { it.copy(loading = false, problem = WeatherProblem.NO_CONNECTION) }
            }
        }
    }

    fun turnOff() {
        restart()
        settings.weatherMode = ""
        settings.weatherCity = ""
        settings.weatherPlace = null
        source.forget()
        mutable.value = WeatherState()
    }

    private fun restart() {
        job?.cancel()
        job = null
    }

    private companion object {
        const val STALE_MS = 30 * 60_000L
    }
}
