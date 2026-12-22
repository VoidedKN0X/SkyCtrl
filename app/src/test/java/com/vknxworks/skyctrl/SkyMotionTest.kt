package com.vknxworks.skyctrl

import com.vknxworks.skyctrl.ui.weather.SkyMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SkyMotionTest {
    @Test fun softStartAndStop() {
        assertEquals(0f, SkyMotion.speed(0, SkyMotion.MOVE_MS), 0f)
        assertEquals(1f, SkyMotion.speed(3_000, 5_000), 0f)
        assertEquals(0.5f, SkyMotion.speed(7_000, SkyMotion.SLOW_MS / 2), 0.001f)
        assertEquals(0f, SkyMotion.speed(8_000, 0), 0f)
        assertEquals(0f, SkyMotion.speed(9_000, -500), 0f)
    }

    @Test fun neverFasterTowardsTheEnd() {
        var last = 1f
        for (left in SkyMotion.SLOW_MS downTo 0L step 50) SkyMotion.speed(6_000, left).let { assertTrue(it <= last); last = it }
    }
}
