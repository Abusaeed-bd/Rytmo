package com.abusaeed.rytmo.background

import android.content.Context
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.abusaeed.rytmo.data.BandReader
import com.abusaeed.rytmo.data.HealthSource
import com.abusaeed.rytmo.data.Repository
import com.abusaeed.rytmo.data.RytmoDatabase
import com.abusaeed.rytmo.data.Settings
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

/** Runs about every half hour while something that needs it is switched on. */
object Background {
    private const val NAME = "tick"

    fun schedule(context: Context) {
        val settings = Settings(context)
        val work = WorkManager.getInstance(context)
        if (settings.bandBackground || settings.morningNotice || settings.bedNotice || settings.weighNotice) {
            work.enqueueUniquePeriodicWork(
                NAME, ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<TickWorker>(30, TimeUnit.MINUTES).build(),
            )
        } else {
            work.cancelUniqueWork(NAME)
        }
    }
}

class TickWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val settings = Settings(context)
        // Each step stands alone: a band out of reach must not stop a reminder.
        step("band") { if (settings.bandBackground) BandReader.readAndSave(context) }
        step("sync") {
            val health = HealthSource(context)
            if (health.sdkStatus() == HealthConnectClient.SDK_AVAILABLE) {
                val granted = health.granted()
                // Without this permission Android refuses a read while the app is closed.
                if (health.canReadInBackground(granted) && health.hasAnyData(granted)) {
                    Repository(health, RytmoDatabase.get(context).days(), settings).sync(granted)
                }
            }
        }
        step("notices") { Notices.check(context) }
        step("widget") { SummaryWidget.refresh(context) }
        return Result.success()
    }

    private suspend fun step(name: String, work: suspend () -> Unit) {
        try {
            work()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // No health values are logged, only the kind of error.
            Log.w("Rytmo", "Background $name failed: ${e.javaClass.simpleName}")
        }
    }
}
