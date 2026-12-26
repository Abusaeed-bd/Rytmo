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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.abusaeed.rytmo.domain.DaySummary
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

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
    val load: Double?,
)

fun DaySummary.toEntity() = DayEntity(
    date.toString(), asleepMin, inBedMin, awakeMin, deepMin, remMin, lightMin,
    bedTime?.toEpochMilli(), wakeTime?.toEpochMilli(), hrvMs, sleepHr, spo2, steps,
    activeKcal, sleepSource, stepsSource, load,
)

fun DayEntity.toDomain() = DaySummary(
    LocalDate.parse(date), asleepMin, inBedMin, awakeMin, deepMin, remMin, lightMin,
    bedTime?.let(Instant::ofEpochMilli), wakeTime?.let(Instant::ofEpochMilli), hrvMs, sleepHr,
    spo2, steps, activeKcal, sleepSource, stepsSource, load,
)

/** One day of readings, compressed. */
@Entity(tableName = "raw_day")
class RawEntity(@PrimaryKey val date: String, val data: ByteArray)

/** A habit ticked for a day. */
@Entity(tableName = "journal", primaryKeys = ["date", "tag"])
data class JournalEntity(val date: String, val tag: String)

/** Something written in by hand: food, water, weight, glucose, period. */
@Entity(tableName = "logs")
data class LogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val type: String,
    val value: Double,
    val note: String,
)

/** Whether a piece of advice helped. */
@Entity(tableName = "feedback", primaryKeys = ["date", "advice"])
data class FeedbackEntity(val date: String, val advice: String, val helpful: Boolean)

/** A walk or a ride, in figures. The path itself is kept in a file that never leaves the phone. */
@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTime: Long,
    val endTime: Long,
    val kind: String,
    val metres: Double,
    val movingSec: Long,
    val topSpeed: Double,
)

@Dao
interface TripDao {
    @Query("SELECT * FROM trips ORDER BY startTime DESC")
    fun watch(): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips ORDER BY startTime DESC")
    suspend fun all(): List<TripEntity>

    @Insert
    suspend fun add(row: TripEntity)

    @Query("UPDATE trips SET kind = :kind WHERE id = :id")
    suspend fun rename(id: Long, kind: String)

    @Query("DELETE FROM trips WHERE id = :id")
    suspend fun remove(id: Long)
}

@Dao
interface DayDao {
    @Query("SELECT * FROM daily ORDER BY date")
    suspend fun all(): List<DayEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rows: List<DayEntity>)

    @Query("SELECT * FROM raw_day ORDER BY date")
    suspend fun raw(): List<RawEntity>

    @Query("SELECT * FROM raw_day WHERE date = :date")
    suspend fun raw(date: String): RawEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRaw(row: RawEntity)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM journal")
    suspend fun journal(): List<JournalEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun tick(row: JournalEntity)

    @Query("DELETE FROM journal WHERE date = :date AND tag = :tag")
    suspend fun untick(date: String, tag: String)

    @Query("SELECT * FROM logs ORDER BY time DESC")
    suspend fun logs(): List<LogEntity>

    @Insert
    suspend fun add(row: LogEntity)

    @Query("DELETE FROM logs WHERE id = :id")
    suspend fun remove(id: Long)

    @Query("SELECT * FROM feedback")
    suspend fun feedback(): List<FeedbackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun rate(row: FeedbackEntity)
}

@Database(
    entities = [DayEntity::class, RawEntity::class, JournalEntity::class, LogEntity::class, FeedbackEntity::class, TripEntity::class],
    version = 4,
    exportSchema = false,
)
abstract class RytmoDatabase : RoomDatabase() {
    abstract fun days(): DayDao

    abstract fun notes(): NoteDao

    abstract fun trips(): TripDao

    companion object {
        @Volatile private var instance: RytmoDatabase? = null

        /** Saved history must survive every update, so each schema change gets a migration. */
        private val FROM_2_TO_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `daily` ADD COLUMN `load` REAL")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `raw_day` (`date` TEXT NOT NULL, `data` BLOB NOT NULL, PRIMARY KEY(`date`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `journal` (`date` TEXT NOT NULL, `tag` TEXT NOT NULL, PRIMARY KEY(`date`, `tag`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`time` INTEGER NOT NULL, `type` TEXT NOT NULL, `value` REAL NOT NULL, `note` TEXT NOT NULL)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `feedback` (`date` TEXT NOT NULL, `advice` TEXT NOT NULL, " +
                        "`helpful` INTEGER NOT NULL, PRIMARY KEY(`date`, `advice`))",
                )
            }
        }

        private val FROM_3_TO_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `trips` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`startTime` INTEGER NOT NULL, `endTime` INTEGER NOT NULL, `kind` TEXT NOT NULL, " +
                        "`metres` REAL NOT NULL, `movingSec` INTEGER NOT NULL, `topSpeed` REAL NOT NULL)",
                )
            }
        }

        fun get(context: Context): RytmoDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, RytmoDatabase::class.java, "rytmo.db")
                .addMigrations(FROM_2_TO_3, FROM_3_TO_4)
                // Only the very first test build used version 1.
                .fallbackToDestructiveMigrationFrom(true, 1)
                .build()
                .also { instance = it }
        }
    }
}
