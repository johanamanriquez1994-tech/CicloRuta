package com.cicloruta.app

import com.cicloruta.app.tracking.RideTracker
import com.cicloruta.app.util.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RideTrackerTest {

    @Test
    fun accumulatesDistanceCaloriesAndSpeed() {
        val tracker = RideTracker(75.0)
        tracker.start(0L)

        // ~6 m por segundo (21,6 km/h) durante 60 s
        var lat = 0.0001
        var crossed: Int? = null
        for (second in 1..60) {
            lat += 0.0000539
            crossed = tracker.onLocation(
                point = GeoPoint(lat, 0.0),
                accuracyMeters = 5f,
                timeMillis = second * 1000L,
                reportedSpeedMps = 6.0f
            ) ?: crossed
        }

        assertEquals(360.0, tracker.distanceMeters, 15.0)
        assertEquals(21.6, tracker.speedKmh, 0.5)
        // MET 10 * 75 kg * (60/3600 h) = 12,5 kcal
        assertEquals(12.5, tracker.calories, 0.6)
        assertEquals(60_000L, tracker.elapsedAt(60_000L))
        assertNull(crossed)
    }

    @Test
    fun firesMilestoneEveryFiveKilometers() {
        val tracker = RideTracker(80.0)
        tracker.start(0L)
        tracker.onLocation(GeoPoint(0.0, 0.0), 4f, 500L, 5f)

        val first = tracker.onLocation(GeoPoint(0.045, 0.0), 4f, 1000L, 5f)
        assertEquals(1, first)

        val second = tracker.onLocation(GeoPoint(0.090, 0.0), 4f, 2000L, 5f)
        assertEquals(2, second)

        val sameBracket = tracker.onLocation(GeoPoint(0.095, 0.0), 4f, 3000L, 5f)
        assertNull(sameBracket)
    }

    @Test
    fun fallsBackToComputedSpeedWhenGpsDoesNotReportIt() {
        val tracker = RideTracker(70.0)
        tracker.start(0L)
        tracker.onLocation(GeoPoint(0.0, 0.0), 5f, 1000L, null)
        tracker.onLocation(GeoPoint(0.0001, 0.0), 5f, 2000L, null)
        // 11,1 m en 1 s = 40 km/h
        assertEquals(40.0, tracker.speedKmh, 2.0)
    }
}
