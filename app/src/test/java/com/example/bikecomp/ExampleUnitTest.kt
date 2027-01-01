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
    fun relativeWindDirectionIsMeasuredFromRiderHeading() {
        assertEquals(0.0, relativeWindDirection(90.0, 90.0), 0.001)
        assertEquals(270.0, relativeWindDirection(0.0, 90.0), 0.001)
        assertEquals(10.0, relativeWindDirection(5.0, 355.0), 0.001)
    }

    @Test
    fun routeGradeUsesElevationChangeOverTrailingTenMeters() {
        val points = listOf(
            TrackPoint(GeoPoint(51.0, 5.0), 100.0, 0.0),
            TrackPoint(GeoPoint(51.0, 5.001), 101.0, 5.0),
            TrackPoint(GeoPoint(51.0, 5.002), 103.0, 15.0)
        )

        assertEquals(20.0, routeGradePercent(points, 2)!!, 0.001)
        assertNull(routeGradePercent(points, 1))
    }

    @Test
    fun routeSegmentGradeUsesDirectSegmentEndpoints() {
        val points = listOf(
            TrackPoint(GeoPoint(51.0, 5.0), 100.0, 0.0),
            TrackPoint(GeoPoint(51.0, 5.001), 101.0, 5.0),
            TrackPoint(GeoPoint(51.0, 5.002), 103.0, 15.0)
        )

        assertEquals(0.2, routeSegmentGrade(points, 0, 1), 0.001)
    }

    @Test
    fun routeProfileGradeMatchesTheSlopeOfTheRenderedSegment() {
        val points = listOf(
            TrackPoint(GeoPoint(51.0, 5.0), 100.0, 0.0),
            TrackPoint(GeoPoint(51.0, 5.001), 101.0, 5.0),
            TrackPoint(GeoPoint(51.0, 5.002), 100.0, 10.0)
        )

        assertEquals(0.2, routeProfileSegmentGrade(points, 0.0, 5.0), 0.001)
        assertEquals(-0.2, routeProfileSegmentGrade(points, 5.0, 10.0), 0.001)
    }

    @Test
    fun averageSpeedUsesMovingTime() {
        assertEquals(18.0, averageSpeedKmh(5.0, 1000L), 0.001)
        assertEquals(0.0, averageSpeedKmh(0.0, 0L), 0.001)
    }

    @Test
    fun averageWattsUsesRideWideTotals() {
        assertEquals(150, averageWatts(300L, 2L))
        assertEquals(0, averageWatts(0L, 0L))
    }

    @Test
    fun powerMeterMeasurementParsesSignedWattsFromCyclingPowerData() {
        assertEquals(1234, BlePowerMeterManager.parsePowerWatts(byteArrayOf(0, 0, 0xD2.toByte(), 0x04)))
        assertEquals(-10, BlePowerMeterManager.parsePowerWatts(byteArrayOf(0, 0, 0xF6.toByte(), 0xFF.toByte())))
        assertNull(BlePowerMeterManager.parsePowerWatts(byteArrayOf(0, 0, 1)))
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