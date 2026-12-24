package com.abusaeed.rytmo.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.abusaeed.rytmo.domain.RawData
import com.abusaeed.rytmo.domain.Sample
import com.abusaeed.rytmo.domain.SleepSession
import com.abusaeed.rytmo.domain.StageSpan
import com.abusaeed.rytmo.domain.StageType
import java.time.Instant
import kotlin.reflect.KClass

/** Read-only access to Health Connect. Rytmo never writes or deletes records. */
class HealthSource(private val context: Context) {
    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    private val dataPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(OxygenSaturationRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
    )

    /** History lets the first import go back further than 30 days. */
    val requestedPermissions: Set<String> =
        dataPermissions + HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY

    fun sdkStatus(): Int = HealthConnectClient.getSdkStatus(context)

    suspend fun granted(): Set<String> = client.permissionController.getGrantedPermissions()

    fun hasAnyData(granted: Set<String>) = granted.any { it in dataPermissions }

    fun hasAllData(granted: Set<String>) = granted.containsAll(dataPermissions)

    fun hasHistory(granted: Set<String>) =
        HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in granted

    suspend fun read(granted: Set<String>, from: Instant, to: Instant): RawData = RawData(
        hrv = readIfGranted(granted, HeartRateVariabilityRmssdRecord::class, from, to).map {
            Sample(it.time, it.heartRateVariabilityMillis, it.metadata.dataOrigin.packageName)
        },
        restingHr = readIfGranted(granted, RestingHeartRateRecord::class, from, to).map {
            Sample(it.time, it.beatsPerMinute.toDouble(), it.metadata.dataOrigin.packageName)
        },
        spo2 = readIfGranted(granted, OxygenSaturationRecord::class, from, to).map {
            Sample(it.time, it.percentage.value, it.metadata.dataOrigin.packageName)
        },
        steps = readIfGranted(granted, StepsRecord::class, from, to).map {
            Sample(it.startTime, it.count.toDouble(), it.metadata.dataOrigin.packageName)
        },
        activeKcal = readIfGranted(granted, ActiveCaloriesBurnedRecord::class, from, to).map {
            Sample(it.startTime, it.energy.inKilocalories, it.metadata.dataOrigin.packageName)
        },
        sleep = readIfGranted(granted, SleepSessionRecord::class, from, to).map { record ->
            SleepSession(
                start = record.startTime,
                end = record.endTime,
                stages = record.stages.map { StageSpan(it.startTime, it.endTime, stageType(it.stage)) },
                source = record.metadata.dataOrigin.packageName,
            )
        },
    )

    suspend fun heartRate(granted: Set<String>, from: Instant, to: Instant): List<Sample> =
        readIfGranted(granted, HeartRateRecord::class, from, to).flatMap { record ->
            record.samples.map {
                Sample(it.time, it.beatsPerMinute.toDouble(), record.metadata.dataOrigin.packageName)
            }
        }

    private suspend fun <T : Record> readIfGranted(
        granted: Set<String>,
        type: KClass<T>,
        from: Instant,
        to: Instant,
    ): List<T> {
        if (HealthPermission.getReadPermission(type) !in granted) return emptyList()
        val result = mutableListOf<T>()
        var token: String? = null
        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = type,
                    timeRangeFilter = TimeRangeFilter.between(from, to),
                    pageSize = 1000,
                    pageToken = token,
                ),
            )
            result.addAll(response.records)
            token = response.pageToken
        } while (!token.isNullOrEmpty())
        return result
    }

    private fun stageType(stage: Int): StageType = when (stage) {
        SleepSessionRecord.STAGE_TYPE_AWAKE,
        SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
        SleepSessionRecord.STAGE_TYPE_OUT_OF_BED,
        -> StageType.AWAKE
        SleepSessionRecord.STAGE_TYPE_LIGHT -> StageType.LIGHT
        SleepSessionRecord.STAGE_TYPE_DEEP -> StageType.DEEP
        SleepSessionRecord.STAGE_TYPE_REM -> StageType.REM
        SleepSessionRecord.STAGE_TYPE_SLEEPING -> StageType.ASLEEP
        else -> StageType.UNKNOWN
    }
}
