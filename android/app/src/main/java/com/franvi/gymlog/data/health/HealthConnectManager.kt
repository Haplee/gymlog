package com.franvi.gymlog.data.health

import android.content.Context
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.franvi.gymlog.data.local.WearableDailyEntity
import com.franvi.gymlog.domain.DateUtil
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

enum class HealthConnectStatus {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

class HealthConnectManager(private val context: Context) {

    val readPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class)
    )

    fun getStatus(): HealthConnectStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return HealthConnectStatus.UNAVAILABLE
        return when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectStatus.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectStatus.UPDATE_REQUIRED
            else -> HealthConnectStatus.UNAVAILABLE
        }
    }

    private fun clientOrNull(): HealthConnectClient? =
        if (getStatus() == HealthConnectStatus.AVAILABLE) {
            runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
        } else {
            null
        }

    suspend fun hasAllPermissions(): Boolean {
        val client = clientOrNull() ?: return false
        return runCatching {
            client.permissionController.getGrantedPermissions().containsAll(readPermissions)
        }.getOrDefault(false)
    }

    suspend fun readDailySummary(daysAgo: Int = 0): Result<WearableDailyEntity> {
        val client = clientOrNull()
            ?: return Result.failure(IllegalStateException("Health Connect unavailable"))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return Result.failure(IllegalStateException("Android 8+ required"))
        }
        return runCatching {
            val granted = client.permissionController.getGrantedPermissions()
            if (!granted.containsAll(readPermissions)) {
                throw SecurityException("Missing Health Connect read permissions")
            }
            val zone = ZoneId.systemDefault()
            val targetDate = LocalDate.now(zone).minusDays(daysAgo.toLong())
            val startOfDay: Instant = targetDate.atStartOfDay(zone).toInstant()
            val endOfDay: Instant = targetDate.plusDays(1).atStartOfDay(zone).toInstant()
            val filter = TimeRangeFilter.between(startOfDay, endOfDay)

            val agg = client.aggregate(
                AggregateRequest(
                    metrics = setOf(
                        StepsRecord.COUNT_TOTAL,
                        DistanceRecord.DISTANCE_TOTAL,
                        TotalCaloriesBurnedRecord.ENERGY_TOTAL
                    ),
                    timeRangeFilter = filter
                )
            )
            val steps = agg[StepsRecord.COUNT_TOTAL] ?: 0L
            val distanceMeters = agg[DistanceRecord.DISTANCE_TOTAL]?.inMeters ?: 0.0
            val caloriesKcal = agg[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories ?: 0.0

            val hrResponse = client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateRecord::class,
                    timeRangeFilter = filter
                )
            )
            val samples = hrResponse.records.flatMap { it.samples }.map { it.beatsPerMinute }
            val avgHr = if (samples.isNotEmpty()) samples.average().roundToInt() else null
            val restingHr = samples.minOrNull()?.toInt()

            val sleepStart = startOfDay.minus(Duration.ofHours(12))
            val sleepResponse = client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(sleepStart, endOfDay)
                )
            )
            val sleepMinutes = sleepResponse.records.sumOf {
                Duration.between(it.startTime, it.endTime).toMinutes()
            }.toInt().takeIf { it > 0 }

            val dateIso = DateUtil.isoForDaysAgo(daysAgo)
            WearableDailyEntity(
                dateIso = dateIso,
                provider = "health_connect",
                steps = steps,
                distanceMeters = distanceMeters,
                caloriesKcal = caloriesKcal,
                avgHr = avgHr,
                restingHr = restingHr,
                sleepMinutes = sleepMinutes,
                syncedAtMs = System.currentTimeMillis()
            )
        }
    }
}

