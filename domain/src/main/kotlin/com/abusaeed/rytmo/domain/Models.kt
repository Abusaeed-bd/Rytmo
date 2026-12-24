package com.abusaeed.rytmo.domain

import java.time.Instant
import java.time.LocalDate

/** One reading from one source app. */
data class Sample(val time: Instant, val value: Double, val source: String)

enum class StageType { AWAKE, LIGHT, DEEP, REM, ASLEEP, UNKNOWN }

data class Span(val start: Instant, val end: Instant)

data class StageSpan(val start: Instant, val end: Instant, val type: StageType)

data class SleepSession(
    val start: Instant,
    val end: Instant,
    val stages: List<StageSpan>,
    val source: String,
)

/** Raw records as read from Health Connect. */
data class RawData(
    val heartRate: List<Sample> = emptyList(),
    val hrv: List<Sample> = emptyList(),
    val spo2: List<Sample> = emptyList(),
    val steps: List<Sample> = emptyList(),
    val activeKcal: List<Sample> = emptyList(),
    val sleep: List<SleepSession> = emptyList(),
)

/** One local day. A null field means "no data", never zero. */
data class DaySummary(
    val date: LocalDate,
    val asleepMin: Int? = null,
    val inBedMin: Int? = null,
    val awakeMin: Int? = null,
    val deepMin: Int? = null,
    val remMin: Int? = null,
    val lightMin: Int? = null,
    val bedTime: Instant? = null,
    val wakeTime: Instant? = null,
    val hrvMs: Double? = null,
    val sleepHr: Double? = null,
    val spo2: Double? = null,
    val steps: Long? = null,
    val activeKcal: Double? = null,
    val sleepSource: String? = null,
    val stepsSource: String? = null,
    /** 0..21, needs the age to be set. */
    val load: Double? = null,
) {
    val isEmpty: Boolean
        get() = asleepMin == null && hrvMs == null && sleepHr == null &&
            spo2 == null && steps == null && activeKcal == null
}
