package com.abusaeed.rytmo.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** The kinds of trip. The phone can tell the first four apart; the rest the person picks. */
enum class TripKind {
    WALK, RUN, CYCLE, VEHICLE, MOTORBIKE, CNG, CAR, BUS, RICKSHAW;

    val onFoot get() = this == WALK || this == RUN

    /** Carried by an engine, or by someone else pedalling. */
    val ride get() = this == VEHICLE || this == MOTORBIKE || this == CNG || this == CAR || this == BUS || this == RICKSHAW
}

/** What the phone says the person has just started doing. */
enum class Moving { WALK, RUN, CYCLE, VEHICLE, STILL }

sealed interface TripStep {
    data object Ignore : TripStep

    /** Nothing moves for now. The trip ends if this lasts. */
    data object Rest : TripStep

    data class Start(val kind: TripKind) : TripStep

    /** The same trip goes on, possibly under a better name. */
    data class Carry(val kind: TripKind) : TripStep

    /** One trip ends and another begins. */
    data class Switch(val kind: TripKind) : TripStep
}

data class TripPoint(val time: Long, val lat: Double, val lon: Double, val accuracy: Float)

object Trips {
    /** A fix less certain than this many metres is not used. */
    const val WORST_ACCURACY = 50f
    private const val LEAST_STEP = 6.0
    private const val RUNNING_SPEED = 2.3
    private const val MOVING_SPEED = 0.5

    private fun kindOf(moving: Moving) = when (moving) {
        Moving.WALK -> TripKind.WALK
        Moving.RUN -> TripKind.RUN
        Moving.CYCLE -> TripKind.CYCLE
        else -> TripKind.VEHICLE
    }

    fun next(current: TripKind?, moving: Moving): TripStep {
        if (moving == Moving.STILL) return if (current == null) TripStep.Ignore else TripStep.Rest
        val kind = kindOf(moving)
        return when {
            current == null -> TripStep.Start(kind)
            // Walking breaks in a run, and short runs in a walk, are one outing. The speed names it at the end.
            current.onFoot && kind.onFoot -> TripStep.Carry(current)
            // A motorbike is often mistaken for a bicycle for a moment.
            current.ride && (kind == TripKind.VEHICLE || kind == TripKind.CYCLE) -> TripStep.Carry(current)
            current == TripKind.CYCLE && kind == TripKind.CYCLE -> TripStep.Carry(current)
            current == TripKind.CYCLE && kind == TripKind.VEHICLE -> TripStep.Carry(TripKind.VEHICLE)
            else -> TripStep.Switch(kind)
        }
    }

    /** How long without movement ends a trip. A traffic jam must not cut a ride in two. */
    fun restMinutes(kind: TripKind): Int = if (kind.ride) 8 else 3

    fun metres(a: TripPoint, b: TripPoint): Double {
        val radians = Math.PI / 180
        val lat = sin((b.lat - a.lat) * radians / 2)
        val lon = sin((b.lon - a.lon) * radians / 2)
        val h = lat * lat + cos(a.lat * radians) * cos(b.lat * radians) * lon * lon
        return 2 * 6_371_000 * asin(min(1.0, sqrt(h)))
    }

    /** Whether a new fix adds to the path: certain enough, far enough to be real, and not impossibly fast. */
    fun accepts(kind: TripKind, last: TripPoint?, next: TripPoint): Boolean {
        if (next.accuracy > WORST_ACCURACY) return false
        if (last == null) return true
        val seconds = (next.time - last.time) / 1000.0
        if (seconds <= 0) return false
        val distance = metres(last, next)
        if (distance < max(LEAST_STEP, next.accuracy / 2.0)) return false
        val fastest = when {
            kind.onFoot -> 8.0
            kind == TripKind.CYCLE -> 17.0
            else -> 45.0
        }
        return distance / seconds <= fastest
    }

    fun length(points: List<TripPoint>): Double = points.zipWithNext { a, b -> metres(a, b) }.sum()

    /** Time spent actually moving, so standing at a crossing is not counted. */
    fun movingSeconds(points: List<TripPoint>): Long = points.zipWithNext().sumOf { (a, b) ->
        val seconds = (b.time - a.time) / 1000.0
        if (seconds > 0 && metres(a, b) / seconds >= MOVING_SPEED) seconds else 0.0
    }.toLong()

    /** Metres a second around one point, over its two neighbours. */
    fun speedAt(points: List<TripPoint>, index: Int): Double {
        if (points.size < 2) return 0.0
        val from = (index - 1).coerceAtLeast(0)
        val to = (index + 1).coerceAtMost(points.lastIndex)
        val seconds = (points[to].time - points[from].time) / 1000.0
        return if (seconds <= 0) 0.0 else length(points.subList(from, to + 1)) / seconds
    }

    /** The fastest ten seconds or more, so one wild fix does not set it. */
    fun topSpeed(points: List<TripPoint>): Double {
        var best = 0.0
        var from = 0
        var covered = 0.0
        for (to in 1..points.lastIndex) {
            covered += metres(points[to - 1], points[to])
            // Keeps the shortest stretch that still lasts ten seconds.
            while (from + 1 < to && points[to].time - points[from + 1].time >= 10_000) {
                covered -= metres(points[from], points[from + 1])
                from++
            }
            val seconds = (points[to].time - points[from].time) / 1000.0
            if (seconds >= 10) best = max(best, covered / seconds)
        }
        return best
    }

    /** Walking or running, by how most of the moving time went. */
    fun footKind(points: List<TripPoint>): TripKind {
        var fast = 0L
        var moving = 0L
        points.zipWithNext().forEach { (a, b) ->
            val time = b.time - a.time
            if (time <= 0) return@forEach
            val speed = metres(a, b) / (time / 1000.0)
            if (speed >= MOVING_SPEED) moving += time
            if (speed >= RUNNING_SPEED) fast += time
        }
        return if (fast * 2 > moving) TripKind.RUN else TripKind.WALK
    }

    /**
     * Very short scraps are mostly the phone guessing wrong. Indoors the position wanders and adds
     * up to some distance, so the path must also have got somewhere away from where it began.
     */
    fun worthKeeping(kind: TripKind, seconds: Long, points: List<TripPoint>): Boolean {
        if (seconds < 120 || points.size < 2 || length(points) < if (kind.ride) 500 else 150) return false
        return points.maxOf { metres(points.first(), it) } >= if (kind.ride) 300 else 80
    }

    /**
     * A rough figure from the usual effort of each activity, for someone's weight.
     * Null when the weight is not known, or when being carried.
     */
    fun calories(kind: TripKind, movingSeconds: Long, metres: Double, weightKg: Double?): Double? {
        if (weightKg == null || kind.ride || movingSeconds <= 0) return null
        val kmh = metres / movingSeconds * 3.6
        val effort = when (kind) {
            TripKind.WALK -> when {
                kmh < 4 -> 2.8
                kmh < 5.5 -> 3.5
                kmh < 6.5 -> 4.3
                else -> 5.0
            }
            TripKind.RUN -> kmh.coerceIn(6.0, 16.0)
            else -> when {
                kmh < 16 -> 4.0
                kmh < 19 -> 6.8
                else -> 8.0
            }
        }
        return effort * weightKg * movingSeconds / 3600.0
    }

    fun encode(point: TripPoint): String = "${point.time},${point.lat},${point.lon},${point.accuracy}\n"

    /** A line cut short by the phone stopping is left out. */
    fun decode(text: String): List<TripPoint> = text.lineSequence().mapNotNull { line ->
        val parts = line.split(',')
        if (parts.size != 4) return@mapNotNull null
        TripPoint(
            parts[0].toLongOrNull() ?: return@mapNotNull null,
            parts[1].toDoubleOrNull() ?: return@mapNotNull null,
            parts[2].toDoubleOrNull() ?: return@mapNotNull null,
            parts[3].toFloatOrNull() ?: return@mapNotNull null,
        )
    }.toList()

    /** The path's shape fitted into a box, north up, without any map behind it. */
    fun outline(points: List<TripPoint>, width: Float, height: Float, edge: Float): List<Pair<Float, Float>> {
        if (points.isEmpty()) return emptyList()
        // A degree east is shorter than a degree north away from the equator.
        val shrink = cos(points.first().lat * Math.PI / 180)
        val xs = points.map { it.lon * shrink }
        val ys = points.map { it.lat }
        val left = xs.min()
        val bottom = ys.min()
        val wide = xs.max() - left
        val tall = ys.max() - bottom
        val room = width - 2 * edge
        val high = height - 2 * edge
        val scale = min(
            if (wide > 0) room / wide else Double.MAX_VALUE,
            if (tall > 0) high / tall else Double.MAX_VALUE,
        ).takeIf { it < Double.MAX_VALUE } ?: 0.0
        val padX = edge + (room - wide * scale) / 2
        val padY = edge + (high - tall * scale) / 2
        return points.indices.map {
            (padX + (xs[it] - left) * scale).toFloat() to (height - padY - (ys[it] - bottom) * scale).toFloat()
        }
    }
}
