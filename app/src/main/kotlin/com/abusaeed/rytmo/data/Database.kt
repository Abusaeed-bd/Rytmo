package com.abusaeed.rytmo.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.abusaeed.rytmo.domain.DaySummary
import java.time.Instant
import java.time.LocalDate

@Entity(tableName = "daily")
data class DayEntity(
    @PrimaryKey val date: String,
    val asleepMin: Int?,
    val inBedMin: Int?,
    val awakeMin: Int?,
    val deepMin: Int?,
    val remMin: Int?,
    val lightMin: Int?,
    val bedTime: Long?,
    val wakeTime: Long?,
    val hrvMs: Double?,
    val sleepHr: Double?,
    val spo2: Double?,
    val steps: Long?,
    val activeKcal: Double?,
    val sleepSource: String?,
    val stepsSource: String?,
)

fun DaySummary.toEntity() = DayEntity(
    date.toString(), asleepMin, inBedMin, awakeMin, deepMin, remMin, lightMin,
    bedTime?.toEpochMilli(), wakeTime?.toEpochMilli(), hrvMs, sleepHr, spo2, steps,
    activeKcal, sleepSource, stepsSource,
)

fun DayEntity.toDomain() = DaySummary(
    LocalDate.parse(date), asleepMin, inBedMin, awakeMin, deepMin, remMin, lightMin,
    bedTime?.let(Instant::ofEpochMilli), wakeTime?.let(Instant::ofEpochMilli), hrvMs, sleepHr,
    spo2, steps, activeKcal, sleepSource, stepsSource,
)

@Dao
interface DayDao {
    @Query("SELECT * FROM daily ORDER BY date")
    suspend fun all(): List<DayEntity>

    @Query("DELETE FROM daily WHERE date >= :from")
    suspend fun deleteFrom(from: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rows: List<DayEntity>)

    @Transaction
    suspend fun replaceFrom(from: String, rows: List<DayEntity>) {
        deleteFrom(from)
        insert(rows)
    }
}

@Database(entities = [DayEntity::class], version = 2, exportSchema = false)
abstract class RytmoDatabase : RoomDatabase() {
    abstract fun days(): DayDao

    companion object {
        @Volatile private var instance: RytmoDatabase? = null

        fun get(context: Context): RytmoDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, RytmoDatabase::class.java, "rytmo.db")
                // Everything here can be read again from Health Connect.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                .also { instance = it }
        }
    }
}
