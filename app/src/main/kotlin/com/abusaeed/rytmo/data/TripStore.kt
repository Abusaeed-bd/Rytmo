package com.abusaeed.rytmo.data

import android.content.Context
import com.abusaeed.rytmo.domain.TripPoint
import com.abusaeed.rytmo.domain.Trips
import java.io.File

/**
 * The paths of trips, one small file each. They sit in the folder Android leaves out of every backup,
 * so where someone has been stays on the phone.
 */
object TripStore {
    private fun folder(context: Context) = File(context.noBackupFilesDir, "routes").apply { mkdirs() }

    /** The path being walked or ridden right now. */
    fun current(context: Context) = File(folder(context), "current")

    private fun saved(context: Context, startTime: Long) = File(folder(context), startTime.toString())

    fun route(context: Context, startTime: Long): List<TripPoint> = read(saved(context, startTime))

    fun read(file: File): List<TripPoint> = runCatching { Trips.decode(file.readText()) }.getOrDefault(emptyList())

    fun keep(context: Context, startTime: Long) {
        current(context).renameTo(saved(context, startTime))
    }

    fun remove(context: Context, startTime: Long) {
        saved(context, startTime).delete()
    }

    fun deleteAll(context: Context) {
        folder(context).listFiles()?.forEach { it.delete() }
    }
}
