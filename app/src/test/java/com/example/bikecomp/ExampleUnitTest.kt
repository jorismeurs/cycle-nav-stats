package com.example.bikecomp

import org.junit.Test

import org.junit.Assert.*
import org.osmdroid.util.GeoPoint

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun windDirectionUsesCompassPoints() {
        assertEquals("N", windDirectionName(0.0))
        assertEquals("NE", windDirectionName(45.0))
        assertEquals("S", windDirectionName(180.0))
        assertEquals("W", windDirectionName(270.0))
        assertEquals("N", windDirectionName(359.0))
    }

    @Test
    fun windDirectionRoundsToNearestCompassPoint() {
        assertEquals("N", windDirectionName(11.24))
        assertEquals("NNE", windDirectionName(11.25))
    }

    @Test
    fun averageSpeedUsesMovingTime() {
        assertEquals(18.0, averageSpeedKmh(5.0, 1000L), 0.001)
        assertEquals(0.0, averageSpeedKmh(0.0, 0L), 0.001)
    }

    @Test
    fun averageWattsUsesTelemetrySamples() {
        val samples = listOf(
            TelemetrySample(1L, 20f, 0f, 1L, 100, 80),
            TelemetrySample(2L, 20f, 0f, 2L, 200, 80)
        )
        assertEquals(150, averageWatts(samples))
    }

    @Test
    fun routeCompletionIsClampedToRouteLength() {
        val points = listOf(
            TrackPoint(GeoPoint(51.0, 5.0), 0.0, 0.0),
            TrackPoint(GeoPoint(51.1, 5.1), 0.0, 1000.0)
        )
        assertEquals(0.0, routeCompletionPercent(points, 0)!!, 0.001)
        assertEquals(100.0, routeCompletionPercent(points, 1)!!, 0.001)
    }
}