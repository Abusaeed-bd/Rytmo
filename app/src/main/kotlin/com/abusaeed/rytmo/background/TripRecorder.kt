package com.abusaeed.rytmo.background

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.abusaeed.rytmo.data.Settings
import com.abusaeed.rytmo.domain.Moving
import com.abusaeed.rytmo.domain.TripKind
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity

/** Asks the phone to say when the person starts walking, riding or stops, and passes it on. */
object TripRecorder {
    private fun granted(context: Context, permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    /** What has to be asked for before a trip can be recorded by hand. */
    fun forRecording(): Array<String> = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )

    /** Recording on its own also needs to know what the person is doing. */
    fun forDetecting(): Array<String> = forRecording() +
        if (Build.VERSION.SDK_INT >= 29) arrayOf(Manifest.permission.ACTIVITY_RECOGNITION) else emptyArray()

    fun canRecord(context: Context) = granted(context, Manifest.permission.ACCESS_FINE_LOCATION)

    fun canDetect(context: Context) = canRecord(context) &&
        (Build.VERSION.SDK_INT < 29 || granted(context, Manifest.permission.ACTIVITY_RECOGNITION))

    /** Without "all the time", a trip cannot begin while the app is closed. Android asks for it on its own. */
    fun allTheTime(context: Context) = Build.VERSION.SDK_INT < 29 ||
        granted(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION)

    private fun report(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        1,
        Intent(context, TripReceiver::class.java),
        // Play services writes what happened into it, so it may not be immutable.
        PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0,
    )

    /** Puts the request back, as it is forgotten when the phone restarts or the app is updated. */
    fun sync(context: Context) {
        if (Settings(context).autoTrips && canDetect(context) && allTheTime(context)) register(context)
    }

    @SuppressLint("MissingPermission")
    private fun register(context: Context) {
        val starts = listOf(
            DetectedActivity.WALKING, DetectedActivity.RUNNING, DetectedActivity.ON_BICYCLE,
            DetectedActivity.IN_VEHICLE, DetectedActivity.STILL,
        ).map {
            ActivityTransition.Builder()
                .setActivityType(it)
                .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER)
                .build()
        }
        try {
            ActivityRecognition.getClient(context)
                .requestActivityTransitionUpdates(ActivityTransitionRequest(starts), report(context))
                .addOnFailureListener { Log.w("Rytmo", "Trip detection refused: ${it.javaClass.simpleName}") }
        } catch (e: SecurityException) {
            Log.w("Rytmo", "Trip detection not allowed")
        }
    }

    @SuppressLint("MissingPermission")
    fun unregister(context: Context) {
        try {
            ActivityRecognition.getClient(context).removeActivityTransitionUpdates(report(context))
        } catch (e: SecurityException) {
            Log.w("Rytmo", "Trip detection could not be removed")
        }
    }

    /** A trip left open because the app was stopped is taken up again, or closed. */
    fun recover(context: Context) {
        if (Settings(context).tripKind.isNotEmpty() && TripService.live.value == null) {
            send(context, Intent(context, TripService::class.java))
        }
    }

    fun record(context: Context, kind: TripKind) =
        send(context, Intent(context, TripService::class.java).setAction(TripService.RECORD).putExtra(TripService.WHAT, kind.name))

    fun stop(context: Context) = send(context, Intent(context, TripService::class.java).setAction(TripService.STOP))

    /** Throws away a trip under way, for when everything is being deleted. */
    fun discard(context: Context) {
        if (Settings(context).tripKind.isNotEmpty()) {
            send(context, Intent(context, TripService::class.java).setAction(TripService.DISCARD))
        }
    }

    internal fun send(context: Context, intent: Intent) {
        // A location service may not start without the permission, and Android ends an app that tries.
        if (!canRecord(context)) return
        try {
            context.startForegroundService(intent)
        } catch (e: Exception) {
            // Android refuses when it does not count this as a moment the app may start.
            Log.w("Rytmo", "Trip service not started: ${e.javaClass.simpleName}")
        }
    }

    internal fun moving(context: Context, event: Int) {
        val moving = when (event) {
            DetectedActivity.WALKING -> Moving.WALK
            DetectedActivity.RUNNING -> Moving.RUN
            DetectedActivity.ON_BICYCLE -> Moving.CYCLE
            DetectedActivity.IN_VEHICLE -> Moving.VEHICLE
            DetectedActivity.STILL -> Moving.STILL
            else -> return
        }
        // Standing still means nothing unless a trip is under way.
        if (moving == Moving.STILL && Settings(context).tripKind.isEmpty()) return
        send(context, Intent(context, TripService::class.java).setAction(TripService.MOVING).putExtra(TripService.WHAT, moving.name))
    }
}

class TripReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!Settings(context).autoTrips || !ActivityTransitionResult.hasResult(intent)) return
        val event = ActivityTransitionResult.extractResult(intent)?.transitionEvents?.lastOrNull() ?: return
        // News of something long past is no reason to start recording.
        if (SystemClock.elapsedRealtimeNanos() - event.elapsedRealTimeNanos > 120_000_000_000L) return
        TripRecorder.moving(context, event.activityType)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            TripRecorder.sync(context)
        }
    }
}
