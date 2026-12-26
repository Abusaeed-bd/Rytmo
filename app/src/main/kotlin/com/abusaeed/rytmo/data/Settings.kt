package com.abusaeed.rytmo.data

import android.content.Context
import com.abusaeed.rytmo.domain.Experiment
import com.abusaeed.rytmo.domain.DistanceUnit
import com.abusaeed.rytmo.domain.EnergyUnit
import com.abusaeed.rytmo.domain.HeightUnit
import com.abusaeed.rytmo.domain.Sex
import com.abusaeed.rytmo.domain.Units
import com.abusaeed.rytmo.domain.WeightUnit
import java.time.DayOfWeek
import java.time.LocalDate

enum class ThemeChoice { DARK, LIGHT, SYSTEM }

/** The colour the app is dressed in. */
enum class Accent { GREEN, OCEAN, PLUM, SUNSET, ROSE, GRAPHITE }

/** What is painted behind the glass. */
enum class Leafing { LEAVES, WAVES, ORBS }

/** Choices the user makes. Kept in the same file as the language. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var name: String
        get() = prefs.getString("name", "").orEmpty()
        set(value) = prefs.edit().putString("name", value).apply()

    var birthDate: LocalDate?
        get() = prefs.getString("birthDate", null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        set(value) = prefs.edit().putString("birthDate", value?.toString()).apply()

    /** From the date of birth. Falls back to the age typed into an earlier version. 0 means not given. */
    val age: Int
        get() = birthDate?.let { Units.age(it, LocalDate.now()) } ?: prefs.getInt("age", 0)

    var typedAge: Int
        get() = prefs.getInt("age", 0)
        set(value) = prefs.edit().putInt("age", value).apply()

    /** 0 means not given. */
    var heightCm: Float
        get() = prefs.getFloat("heightCm", 0f)
        set(value) = prefs.edit().putFloat("heightCm", value).apply()

    var stepGoal: Int
        get() = prefs.getInt("stepGoal", 8000)
        set(value) = prefs.edit().putInt("stepGoal", value).apply()

    var heightUnit: HeightUnit
        get() = choice("heightUnit", HeightUnit.FEET)
        set(value) = prefs.edit().putString("heightUnit", value.name).apply()

    var weightUnit: WeightUnit
        get() = choice("weightUnit", WeightUnit.KG)
        set(value) = prefs.edit().putString("weightUnit", value.name).apply()

    var distanceUnit: DistanceUnit
        get() = choice("distanceUnit", DistanceUnit.KM)
        set(value) = prefs.edit().putString("distanceUnit", value.name).apply()

    var energyUnit: EnergyUnit
        get() = choice("energyUnit", EnergyUnit.KCAL)
        set(value) = prefs.edit().putString("energyUnit", value.name).apply()

    /** Whether walks and rides are recorded on their own. Off until the person switches it on. */
    var autoTrips: Boolean
        get() = prefs.getBoolean("autoTrips", false)
        set(value) = prefs.edit().putBoolean("autoTrips", value).apply()

    // The trip under way, so that it survives the app being stopped. An empty kind means none.
    var tripKind: String
        get() = prefs.getString("tripKind", "").orEmpty()
        set(value) = prefs.edit().putString("tripKind", value).apply()

    var tripStart: Long
        get() = prefs.getLong("tripStart", 0)
        set(value) = prefs.edit().putLong("tripStart", value).apply()

    var tripByHand: Boolean
        get() = prefs.getBoolean("tripByHand", false)
        set(value) = prefs.edit().putBoolean("tripByHand", value).apply()

    /** Whether calendar events are shown beside the stress map. */
    var stressCalendar: Boolean
        get() = prefs.getBoolean("stressCalendar", false)
        set(value) = prefs.edit().putBoolean("stressCalendar", value).apply()

    /** Whether the person has been told what sending a food photo means, and agreed. */
    var foodPhotoAgreed: Boolean
        get() = prefs.getBoolean("foodPhotoAgreed", false)
        set(value) = prefs.edit().putBoolean("foodPhotoAgreed", value).apply()

    var accent: Accent
        get() = choice("accent", Accent.GREEN)
        set(value) = prefs.edit().putString("accent", value.name).apply()

    var theme: ThemeChoice
        get() = choice("theme", ThemeChoice.DARK)
        set(value) = prefs.edit().putString("theme", value.name).apply()

    var weekStart: DayOfWeek
        get() = choice("weekStart", DayOfWeek.SATURDAY)
        set(value) = prefs.edit().putString("weekStart", value.name).apply()

    // Who signed in with Google. Only shown on this phone.
    var googleName: String
        get() = prefs.getString("googleName", "").orEmpty()
        set(value) = prefs.edit().putString("googleName", value).apply()

    var googleEmail: String
        get() = prefs.getString("googleEmail", "").orEmpty()
        set(value) = prefs.edit().putString("googleEmail", value).apply()

    private inline fun <reified T : Enum<T>> choice(key: String, fallback: T): T =
        prefs.getString(key, null)?.let { saved -> enumValues<T>().firstOrNull { it.name == saved } } ?: fallback

    var sleepNeedMin: Int
        get() = prefs.getInt("sleepNeed", 480)
        set(value) = prefs.edit().putInt("sleepNeed", value).apply()

    /** Minute of the day. */
    var wakeAt: Int
        get() = prefs.getInt("wakeAt", 7 * 60)
        set(value) = prefs.edit().putInt("wakeAt", value).apply()

    var trackCycle: Boolean
        get() = prefs.getBoolean("cycle", false)
        set(value) = prefs.edit().putBoolean("cycle", value).apply()

    // Privacy and backup. Everything is off until the user switches it on.
    var cloudBackup: Boolean
        get() = prefs.getBoolean("cloudBackup", false)
        set(value) = prefs.edit().putBoolean("cloudBackup", value).apply()

    /** When Android last took a backup, or 0. */
    var lastBackup: Long
        get() = prefs.getLong("lastBackup", 0)
        set(value) = prefs.edit().putLong("lastBackup", value).apply()

    /** When the user was last asked about backup and said not now. */
    var backupAskedAt: Long
        get() = prefs.getLong("backupAskedAt", 0)
        set(value) = prefs.edit().putLong("backupAskedAt", value).apply()

    var appLock: Boolean
        get() = prefs.getBoolean("appLock", false)
        set(value) = prefs.edit().putBoolean("appLock", value).apply()

    var hideScreen: Boolean
        get() = prefs.getBoolean("hideScreen", false)
        set(value) = prefs.edit().putBoolean("hideScreen", value).apply()

    /** The band chosen for direct reading. Empty until one is chosen. */
    var bandAddress: String
        get() = prefs.getString("bandAddress", "").orEmpty()
        set(value) = prefs.edit().putString("bandAddress", value).apply()

    var bandAuto: Boolean
        get() = prefs.getBoolean("bandAuto", false)
        set(value) = prefs.edit().putBoolean("bandAuto", value).apply()

    // Things done without being asked each time. All off until switched on.
    var bandBackground: Boolean
        get() = prefs.getBoolean("bandBackground", false)
        set(value) = prefs.edit().putBoolean("bandBackground", value).apply()

    var morningNotice: Boolean
        get() = prefs.getBoolean("morningNotice", false)
        set(value) = prefs.edit().putBoolean("morningNotice", value).apply()

    var bedNotice: Boolean
        get() = prefs.getBoolean("bedNotice", false)
        set(value) = prefs.edit().putBoolean("bedNotice", value).apply()

    /** The day the last morning summary was for. */
    var morningSent: String
        get() = prefs.getString("morningSent", "").orEmpty()
        set(value) = prefs.edit().putString("morningSent", value).apply()

    var bedSent: String
        get() = prefs.getString("bedSent", "").orEmpty()
        set(value) = prefs.edit().putString("bedSent", value).apply()

    /** "" is off, "here" uses the phone's rough location, "city" a place that was typed. */
    var weatherMode: String
        get() = prefs.getString("weatherMode", "").orEmpty()
        set(value) = prefs.edit().putString("weatherMode", value).apply()

    var weatherCity: String
        get() = prefs.getString("weatherCity", "").orEmpty()
        set(value) = prefs.edit().putString("weatherCity", value).apply()

    /** The typed city's position, already coarse. */
    var weatherPlace: Pair<Double, Double>?
        get() = if (prefs.contains("weatherLat")) {
            prefs.getFloat("weatherLat", 0f).toDouble() to prefs.getFloat("weatherLon", 0f).toDouble()
        } else null
        set(value) {
            val edit = prefs.edit()
            if (value == null) edit.remove("weatherLat").remove("weatherLon")
            else edit.putFloat("weatherLat", value.first.toFloat()).putFloat("weatherLon", value.second.toFloat())
            edit.apply()
        }

    /** The one self-experiment that is set up, if any. */
    var experiment: Experiment?
        get() {
            val habit = prefs.getString("experimentHabit", null) ?: return null
            val start = runCatching { LocalDate.parse(prefs.getString("experimentStart", "")) }.getOrNull() ?: return null
            return Experiment(habit, prefs.getBoolean("experimentWanted", false), start, prefs.getInt("experimentDays", 7))
        }
        set(value) {
            val edit = prefs.edit()
            if (value == null) {
                edit.remove("experimentHabit").remove("experimentStart").remove("experimentWanted").remove("experimentDays")
            } else {
                edit.putString("experimentHabit", value.habit).putString("experimentStart", value.start.toString())
                    .putBoolean("experimentWanted", value.wanted).putInt("experimentDays", value.days)
            }
            edit.apply()
        }

    /** Android's own number for the download of the AI coach's model, or 0. */
    var coachDownload: Long
        get() = prefs.getLong("coachDownload", 0)
        set(value) = prefs.edit().putLong("coachDownload", value).apply()

    /**
     * Set while the graphics chip is being tried for the AI coach. If it is still set the next time,
     * the app closed in the middle, so the processor is used instead. Written at once, for that reason.
     */
    var coachGpuTrying: Boolean
        get() = prefs.getBoolean("coachGpuTrying", false)
        set(value) { prefs.edit().putBoolean("coachGpuTrying", value).commit() }

    /** A goal weight in kg, or 0. */
    var goalKg: Float
        get() = prefs.getFloat("goalKg", 0f)
        set(value) = prefs.edit().putFloat("goalKg", value).apply()

    /** Only asked for the resting energy estimate, and may be left empty. */
    var sex: Sex?
        get() = prefs.getString("sex", null)?.let { saved -> Sex.entries.firstOrNull { it.name == saved } }
        set(value) = prefs.edit().putString("sex", value?.name).apply()

    var weighNotice: Boolean
        get() = prefs.getBoolean("weighNotice", false)
        set(value) = prefs.edit().putBoolean("weighNotice", value).apply()

    /** The day of the last weighing reminder, counted from 1970, or -1. */
    var weighSent: Long
        get() = prefs.getLong("weighSent", -1)
        set(value) = prefs.edit().putLong("weighSent", value).apply()

    /** Set when Android refused the last backup because there was more than it takes. */
    var backupOverQuota: Boolean
        get() = prefs.getBoolean("backupOverQuota", false)
        set(value) = prefs.edit().putBoolean("backupOverQuota", value).apply()

    var lastBackupBefore: Long
        get() = prefs.getLong("lastBackupBefore", 0)
        set(value) = prefs.edit().putLong("lastBackupBefore", value).apply()

    fun clear() {
        val language = prefs.getString("language", "en")
        prefs.edit().clear().putString("language", language).apply()
    }
}
