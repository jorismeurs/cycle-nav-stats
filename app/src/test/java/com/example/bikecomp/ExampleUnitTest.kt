package com.example.bikecomp

import org.junit.Test

import org.junit.Assert.*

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
}