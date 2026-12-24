package com.abusaeed.rytmo.data

import android.content.Context

/** Choices the user makes. Kept in the same file as the language. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** 0 means not given. */
    var age: Int
        get() = prefs.getInt("age", 0)
        set(value) = prefs.edit().putInt("age", value).apply()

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

    fun clear() {
        val language = prefs.getString("language", "en")
        prefs.edit().clear().putString("language", language).apply()
    }
}
