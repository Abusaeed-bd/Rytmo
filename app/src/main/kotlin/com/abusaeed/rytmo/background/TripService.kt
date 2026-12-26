package com.abusaeed.rytmo.background

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.abusaeed.rytmo.Language
import com.abusaeed.rytmo.MainActivity
import com.abusaeed.rytmo.R
import com.abusaeed.rytmo.data.RytmoDatabase
import com.abusaeed.rytmo.data.Settings
import com.abusaeed.rytmo.data.TripEntity
import com.abusaeed.rytmo.data.TripStore
import com.abusaeed.rytmo.domain.DistanceUnit
import com.abusaeed.rytmo.domain.Moving
import com.abusaeed.rytmo.domain.TripKind
import com.abusaeed.rytmo.domain.TripPoint
import com.abusaeed.rytmo.domain.TripStep
import com.abusaeed.rytmo.domain.Trips
import com.abusaeed.rytmo.domain.Units
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The trip under way, for the screens to show. */
data class LiveTrip(val kind: TripKind, val start: Long, val metres: Double, val byHand: Boolean)

/** Follows the phone's position while a trip lasts. Android shows a notice the whole time. */
class TripService : Service() {
    private var kind: TripKind? = null
    private var start = 0L
    private var byHand = false
    private val points = mutableListOf<TripPoint>()
    private var metres = 0.0

    // On the clock that keeps running while the phone sleeps.
    private var stillSince = 0L
    private var lastMoved = 0L
    private var anchor: TripPoint? = null

    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            if (endIfStopped()) return
            handler.postDelayed(this, 30_000)
        }
    }
    private val location by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private val listener = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) = result.locations.forEach(::take)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Every start has to show the notice at once, whatever it is for.
        if (!show()) {
            if (kind == null) resume(follow = false)
            finish()
            quit()
            return START_NOT_STICKY
        }
        if (kind == null) resume(follow = true)
        val what = intent?.getStringExtra(WHAT)
        when (intent?.action) {
            MOVING -> what?.let { on(Moving.valueOf(it)) }
            RECORD -> what?.let {
                finish()
                begin(TripKind.valueOf(it), hand = true)
            }
            STOP -> finish()
            DISCARD -> discard()
        }
        if (kind == null) {
            quit()
            return START_NOT_STICKY
        }
        show()
        return START_STICKY
    }

    private fun on(moving: Moving) {
        // A trip the person started is theirs to end.
        if (byHand && kind != null) return
        when (val step = Trips.next(kind, moving)) {
            TripStep.Ignore -> Unit
            TripStep.Rest -> if (stillSince == 0L) {
                stillSince = SystemClock.elapsedRealtime()
                anchor = points.lastOrNull()
            }
            is TripStep.Start -> begin(step.kind, hand = false)
            is TripStep.Carry -> {
                stillSince = 0
                if (step.kind != kind) {
                    kind = step.kind
                    Settings(this).tripKind = step.kind.name
                    follow()
                }
            }
            is TripStep.Switch -> {
                finish()
                begin(step.kind, hand = false)
            }
        }
    }

    private fun begin(new: TripKind, hand: Boolean) {
        kind = new
        byHand = hand
        start = System.currentTimeMillis()
        points.clear()
        metres = 0.0
        stillSince = 0
        lastMoved = SystemClock.elapsedRealtime()
        anchor = null
        TripStore.current(this).delete()
        Settings(this).let {
            it.tripKind = new.name
            it.tripStart = start
            it.tripByHand = hand
        }
        publish()
        follow()
    }

    /** Picks up a trip that was under way when Android stopped the app. */
    private fun resume(follow: Boolean) {
        val settings = Settings(this)
        val saved = TripKind.entries.firstOrNull { it.name == settings.tripKind } ?: return
        kind = saved
        byHand = settings.tripByHand
        start = settings.tripStart
        points.clear()
        points.addAll(TripStore.read(TripStore.current(this)))
        metres = Trips.length(points)
        anchor = points.lastOrNull()
        stillSince = 0
        val quiet = System.currentTimeMillis() - (points.lastOrNull()?.time ?: start)
        lastMoved = SystemClock.elapsedRealtime() - quiet
        if (quiet > idleLimit(saved)) {
            finish()
        } else {
            publish()
            if (follow) follow()
        }
    }

    @SuppressLint("MissingPermission")
    private fun follow() {
        val now = kind ?: return
        location.removeLocationUpdates(listener)
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, 30_000)
        if (!TripRecorder.canRecord(this)) return
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, if (now.ride) 6_000L else 4_000L)
            .setMinUpdateIntervalMillis(2_000)
            .build()
        try {
            location.requestLocationUpdates(request, listener, Looper.getMainLooper())
        } catch (e: SecurityException) {
            Log.w("Rytmo", "Location not allowed")
        }
    }

    private fun take(found: Location) {
        val now = kind ?: return
        val point = TripPoint(found.time, found.latitude, found.longitude, if (found.hasAccuracy()) found.accuracy else 999f)
        val last = points.lastOrNull()
        if (Trips.accepts(now, last, point)) {
            if (last != null) metres += Trips.metres(last, point)
            points.add(point)
            TripStore.current(this).appendText(Trips.encode(point))
            // Small steps back and forth are the position wandering, not the person travelling.
            val from = anchor
            if (from == null || Trips.metres(from, point) > 40) {
                anchor = point
                lastMoved = SystemClock.elapsedRealtime()
                stillSince = 0
            }
            publish()
            show()
        }
        endIfStopped()
    }

    private fun idleLimit(kind: TripKind) =
        if (byHand) 30 * 60_000L else Trips.restMinutes(kind) * 2 * 60_000L

    private fun endIfStopped(): Boolean {
        val now = kind ?: return true
        val clock = SystemClock.elapsedRealtime()
        val rested = !byHand && stillSince != 0L && clock - stillSince >= Trips.restMinutes(now) * 60_000L
        if (!rested && clock - lastMoved < idleLimit(now)) return false
        finish()
        quit()
        return true
    }

    private fun finish() {
        val done = kind ?: return
        val path = points.toList()
        val name = if (!byHand && done.onFoot) Trips.footKind(path) else done
        val end = path.lastOrNull()?.time ?: start
        val length = Trips.length(path)
        val worth = if (byHand) {
            path.size >= 2 && length >= 20
        } else {
            Trips.worthKeeping(name, (end - start) / 1000, path)
        }
        if (worth) {
            val row = TripEntity(
                startTime = start, endTime = end, kind = name.name, metres = length,
                movingSec = Trips.movingSeconds(path), topSpeed = Trips.topSpeed(path),
            )
            TripStore.keep(this, start)
            val database = RytmoDatabase.get(this)
            saving.launch { database.trips().add(row) }
        }
        discard()
    }

    private fun discard() {
        kind = null
        byHand = false
        points.clear()
        metres = 0.0
        stillSince = 0
        handler.removeCallbacks(tick)
        location.removeLocationUpdates(listener)
        TripStore.current(this).delete()
        Settings(this).tripKind = ""
        current.value = null
    }

    private fun publish() {
        current.value = kind?.let { LiveTrip(it, start, metres, byHand) }
    }

    private fun quit() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        location.removeLocationUpdates(listener)
        current.value = null
        super.onDestroy()
    }

    private fun show(): Boolean = try {
        val notice = notice()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTICE, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTICE, notice)
        }
        true
    } catch (e: Exception) {
        Log.w("Rytmo", "Trip notice refused: ${e.javaClass.simpleName}")
        false
    }

    private fun notice(): Notification {
        val words = Language.wrap(this)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, words.getString(R.string.trip_channel), NotificationManager.IMPORTANCE_LOW),
        )
        val unit = Settings(this).distanceUnit
        val far = String.format(
            Locale.US, "%.2f %s", Units.distance(metres, unit), if (unit == DistanceUnit.KM) "km" else "mi",
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val end = PendingIntent.getService(
            this, 2, Intent(this, TripService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_mark)
            .setContentTitle(
                // Just after a restart the trip is not loaded yet.
                (kind ?: TripKind.entries.firstOrNull { it.name == Settings(this).tripKind })
                    ?.let { words.getString(R.string.trip_recording, words.getString(label(it))) }
                    ?: words.getString(R.string.trip_channel),
            )
            .setContentText(far)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, words.getString(R.string.trip_stop), end).build())
            .build()
    }

    private fun label(kind: TripKind) = when (kind) {
        TripKind.WALK -> R.string.trip_walk
        TripKind.RUN -> R.string.trip_run
        TripKind.CYCLE -> R.string.trip_cycle
        TripKind.MOTORBIKE -> R.string.trip_motorbike
        TripKind.CNG -> R.string.trip_cng
        TripKind.CAR -> R.string.trip_car
        TripKind.BUS -> R.string.trip_bus
        TripKind.RICKSHAW -> R.string.trip_rickshaw
        TripKind.VEHICLE -> R.string.trip_vehicle
    }

    companion object {
        const val MOVING = "com.abusaeed.rytmo.trip.MOVING"
        const val RECORD = "com.abusaeed.rytmo.trip.RECORD"
        const val STOP = "com.abusaeed.rytmo.trip.STOP"
        const val DISCARD = "com.abusaeed.rytmo.trip.DISCARD"
        const val WHAT = "what"
        private const val CHANNEL = "trips"
        private const val NOTICE = 7

        private val current = MutableStateFlow<LiveTrip?>(null)
        val live = current.asStateFlow()

        // Outlives the service, which may stop while a trip is still being written.
        private val saving = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
