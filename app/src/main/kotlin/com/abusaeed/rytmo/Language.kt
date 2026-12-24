package com.abusaeed.rytmo

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** English is the default whatever the phone language is; Bangla is one tap away. */
object Language {
    private const val PREFS = "settings"
    private const val KEY = "language"

    private fun current(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "en") ?: "en"

    fun toggle(context: Context) {
        val next = if (current(context) == "en") "bn" else "en"
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, next).apply()
    }

    fun wrap(base: Context): Context {
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(current(base)))
        return base.createConfigurationContext(configuration)
    }
}
