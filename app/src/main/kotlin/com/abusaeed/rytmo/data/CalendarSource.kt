package com.abusaeed.rytmo.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Instances
import android.util.Log

data class CalendarEntry(val begin: Long, val end: Long, val title: String)

/** Reads the phone's calendar to set beside the stress map. Nothing read here is saved or sent. */
object CalendarSource {
    fun allowed(context: Context) =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Timed events only: an all-day one would sit beside every hour and explain none. */
    fun between(context: Context, from: Long, to: Long): List<CalendarEntry> {
        if (!allowed(context)) return emptyList()
        val address = Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from)
            ContentUris.appendId(it, to)
        }.build()
        val wanted = arrayOf(Instances.BEGIN, Instances.END, Instances.TITLE, Instances.ALL_DAY, Instances.SELF_ATTENDEE_STATUS)
        return try {
            context.contentResolver.query(address, wanted, null, null, Instances.BEGIN)?.use { rows ->
                val found = mutableListOf<CalendarEntry>()
                while (rows.moveToNext()) {
                    if (rows.getInt(3) != 0 || rows.getInt(4) == Attendees.ATTENDEE_STATUS_DECLINED) continue
                    found += CalendarEntry(rows.getLong(0), rows.getLong(1), rows.getString(2).orEmpty())
                }
                found
            }.orEmpty()
        } catch (e: Exception) {
            Log.w("Rytmo", "Calendar not readable: ${e.javaClass.simpleName}")
            emptyList()
        }
    }
}
