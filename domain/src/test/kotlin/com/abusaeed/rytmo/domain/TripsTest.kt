package com.abusaeed.rytmo.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripsTest {
    // Made-up places near the equator, where a degree is about 111 km either way.
    private fun point(second: Int, north: Double, accuracy: Float = 5f) =
        TripPoint(second * 1000L, north / 111_195.0, 0.0, accuracy)

    @Test
    fun distanceAlongThePath() {
        val path = listOf(point(0, 0.0), point(10, 14.0), point(20, 28.0))
        assertEquals(28.0, Trips.length(path), 0.1)
        assertEquals(20, Trips.movingSeconds(path))
        assertEquals(1.4, Trips.topSpeed(path), 0.01)
    }

    @Test
    fun standingIsNotMovingTime() {
        val path = listOf(point(0, 0.0), point(10, 14.0), point(310, 21.0))
        assertEquals(10, Trips.movingSeconds(path))
    }

    @Test
    fun badFixesAreLeftOut() {
        val start = point(0, 0.0)
        assertTrue(Trips.accepts(TripKind.WALK, null, start))
        assertTrue(Trips.accepts(TripKind.WALK, start, point(5, 7.0)))
        // Too uncertain, too small a step, and faster than anyone walks.
        assertTrue(!Trips.accepts(TripKind.WALK, start, point(5, 7.0, 80f)))
        assertTrue(!Trips.accepts(TripKind.WALK, start, point(5, 3.0)))
        assertTrue(!Trips.accepts(TripKind.WALK, start, point(5, 300.0)))
        assertTrue(Trips.accepts(TripKind.VEHICLE, start, point(10, 300.0)))
    }

    @Test
    fun whatStartsAndEndsATrip() {
        assertEquals(TripStep.Ignore, Trips.next(null, Moving.STILL))
        assertEquals(TripStep.Start(TripKind.WALK), Trips.next(null, Moving.WALK))
        assertEquals(TripStep.Rest, Trips.next(TripKind.WALK, Moving.STILL))
        assertEquals(TripStep.Carry(TripKind.WALK), Trips.next(TripKind.WALK, Moving.RUN))
        assertEquals(TripStep.Switch(TripKind.VEHICLE), Trips.next(TripKind.WALK, Moving.VEHICLE))
        assertEquals(TripStep.Switch(TripKind.WALK), Trips.next(TripKind.VEHICLE, Moving.WALK))
        assertEquals(TripStep.Carry(TripKind.MOTORBIKE), Trips.next(TripKind.MOTORBIKE, Moving.CYCLE))
        assertEquals(TripStep.Carry(TripKind.VEHICLE), Trips.next(TripKind.CYCLE, Moving.VEHICLE))
    }

    @Test
    fun speedNamesAnOutingOnFoot() {
        val walk = (0..30).map { point(it * 5, it * 7.0) }
        val run = (0..30).map { point(it * 5, it * 15.0) }
        assertEquals(TripKind.WALK, Trips.footKind(walk))
        assertEquals(TripKind.RUN, Trips.footKind(run))
    }

    @Test
    fun scrapsAreNotKept() {
        val walk = listOf(point(0, 0.0), point(150, 200.0))
        val wandering = (0..40).map { point(it * 5, if (it % 2 == 0) 0.0 else 20.0) }
        assertTrue(!Trips.worthKeeping(TripKind.WALK, 60, walk))
        assertTrue(!Trips.worthKeeping(TripKind.VEHICLE, 300, walk))
        assertTrue(!Trips.worthKeeping(TripKind.WALK, 300, wandering))
        assertTrue(Trips.worthKeeping(TripKind.WALK, 300, walk))
    }

    @Test
    fun caloriesNeedAWeightAndOnesOwnEffort() {
        // An hour at 5 km/h for 70 kg.
        assertEquals(245.0, Trips.calories(TripKind.WALK, 3600, 5000.0, 70.0)!!, 0.1)
        assertNull(Trips.calories(TripKind.WALK, 3600, 5000.0, null))
        assertNull(Trips.calories(TripKind.CNG, 3600, 20000.0, 70.0))
    }

    @Test
    fun aCutOffLineIsSkipped() {
        val saved = Trips.encode(point(0, 0.0)) + Trips.encode(point(5, 7.0)) + "10000,0.0"
        assertEquals(listOf(point(0, 0.0), point(5, 7.0)), Trips.decode(saved))
    }

    @Test
    fun theOutlineFillsTheBoxNorthUp() {
        val line = Trips.outline(listOf(point(0, 0.0), point(10, 100.0)), 200f, 100f, 10f)
        assertEquals(100f, line[0].first, 0.01f)
        assertEquals(90f, line[0].second, 0.01f)
        assertEquals(10f, line[1].second, 0.01f)
    }
}
