package com.abusaeed.rytmo.domain

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherTest {
    @Test
    fun codesMapToASky() {
        assertEquals(Sky.CLEAR, Weather.sky(0))
        assertEquals(Sky.PARTLY, Weather.sky(2))
        assertEquals(Sky.RAIN, Weather.sky(61))
        assertEquals(Sky.RAIN, Weather.sky(81))
        assertEquals(Sky.STORM, Weather.sky(95))
        assertEquals(Sky.CLOUDY, Weather.sky(1234))
    }

    @Test
    fun aPositionIsMadeCoarse() {
        assertEquals(23.8, Weather.coarse(23.8103), 1e-9)
        assertEquals(-90.4, Weather.coarse(-90.4125), 1e-9)
    }

    @Test
    fun airLevelsChangeAtTheirEdges() {
        assertEquals(AirLevel.GOOD, Weather.air(50))
        assertEquals(AirLevel.MODERATE, Weather.air(51))
        assertEquals(AirLevel.SENSITIVE, Weather.air(101))
        assertEquals(AirLevel.HAZARDOUS, Weather.air(301))
    }

    @Test
    fun tipsAppearOnlyWhenThereIsAReason() {
        assertEquals(emptyList<WeatherTip>(), Weather.tips(28.0, 80, 3.0, 20))
        assertEquals(listOf(WeatherTip.HEAT, WeatherTip.BAD_AIR), Weather.tips(41.0, 160, null, null))
    }

    @Test
    fun theForecastStartsWithTheCurrentHour() {
        val start = LocalDateTime.of(2026, 1, 1, 0, 0)
        val hours = (0..5).map { HourForecast(start.plusHours(it.toLong()), 20.0, 0, false, 0, 0.0) }
        val forecast = Forecast(20.0, 20.0, 50, 0, false, hours)
        assertEquals(listOf(2, 3), forecast.from(start.plusHours(2).plusMinutes(30), 2).map { it.time.hour })
    }
}
