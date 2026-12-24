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
}
