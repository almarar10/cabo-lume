package com.pixelweather.app.data

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceLocationTest {

    private val minute = 60_000_000_000L

    @Test
    fun aPlaceOfSomeMinutesAgoIsEnough() = runTest {
        assertEquals("Madrid", DeviceLocation.recentOrNew("Madrid", 9 * minute, listOf(1)) { error("Not needed") })
    }

    @Test
    fun anOldPlaceIsNeverTheAnswer() = runTest {
        val day = 24 * 60 * minute
        assertEquals("Barcelona", DeviceLocation.recentOrNew("Madrid", day, listOf(1, 2)) { if (it == 2) "Barcelona" else null })
        assertNull(DeviceLocation.recentOrNew("Madrid", day, listOf(1, 2)) { null })
        assertNull(DeviceLocation.recentOrNew("Madrid", day, listOf(1)) { awaitCancellation() })
    }

    @Test
    fun everyPlaceHasItsOwnNegativeId() {
        val corners = listOf(-9000 to -18000, -9000 to 18000, -8999 to -18000, 4042 to -370, 4042 to -369, 9000 to 18000)
        val ids = corners.map { (latitude, longitude) -> DeviceLocation.cityAt(latitude, longitude, "x", null, null).id }
        assertTrue(ids.all { it < 0 })
        assertEquals(corners.size, ids.distinct().size)
    }

    @Test
    fun theRegionIsNotRepeated() {
        val city = DeviceLocation.cityAt(4042, -370, "Madrid", "Madrid", "España")
        assertEquals(City(city.id, "Madrid", 40.42, -3.7, country = "España"), city)
    }
}
