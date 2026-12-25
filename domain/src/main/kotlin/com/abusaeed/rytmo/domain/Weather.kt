package com.abusaeed.rytmo.domain

import java.time.LocalDateTime
import kotlin.math.round

enum class Sky { CLEAR, PARTLY, CLOUDY, FOG, RAIN, STORM, SNOW }

/** The bands of the United States air quality index. */
enum class AirLevel { GOOD, MODERATE, SENSITIVE, UNHEALTHY, VERY_UNHEALTHY, HAZARDOUS }

/** Things about the day outside that matter to someone who moves about. */
enum class WeatherTip { HEAT, BAD_AIR, STRONG_SUN, RAIN }

data class HourForecast(
    val time: LocalDateTime,
    val temp: Double,
    val code: Int,
    val isDay: Boolean,
    val rainChance: Int?,
    val uv: Double?,
)

data class Forecast(
    val temp: Double,
    val feels: Double,
    val humidity: Int?,
    val code: Int,
    val isDay: Boolean,
    val hours: List<HourForecast>,
) {
    /** The hour that [now] falls in, and the ones after it. */
    fun from(now: LocalDateTime, count: Int): List<HourForecast> =
        hours.filter { it.time.plusHours(1).isAfter(now) }.take(count)
}

object Weather {
    /** WMO weather codes, as the forecast service uses them. */
    fun sky(code: Int): Sky = when (code) {
        0 -> Sky.CLEAR
        1, 2 -> Sky.PARTLY
        3 -> Sky.CLOUDY
        45, 48 -> Sky.FOG
        in 51..67, in 80..82 -> Sky.RAIN
        in 71..77, 85, 86 -> Sky.SNOW
        in 95..99 -> Sky.STORM
        else -> Sky.CLOUDY
    }

    /** A position is cut to one decimal, about 10 km, before it leaves the phone. */
    fun coarse(degrees: Double): Double = round(degrees * 10) / 10

    fun air(usAqi: Int): AirLevel = when {
        usAqi <= 50 -> AirLevel.GOOD
        usAqi <= 100 -> AirLevel.MODERATE
        usAqi <= 150 -> AirLevel.SENSITIVE
        usAqi <= 200 -> AirLevel.UNHEALTHY
        usAqi <= 300 -> AirLevel.VERY_UNHEALTHY
        else -> AirLevel.HAZARDOUS
    }

    fun tips(feels: Double, usAqi: Int?, uv: Double?, rainChance: Int?): List<WeatherTip> = buildList {
        if (feels >= 38) add(WeatherTip.HEAT)
        if (usAqi != null && usAqi > 100) add(WeatherTip.BAD_AIR)
        if (uv != null && uv >= 8) add(WeatherTip.STRONG_SUN)
        if (rainChance != null && rainChance >= 60) add(WeatherTip.RAIN)
    }
}
