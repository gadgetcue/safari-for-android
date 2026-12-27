package com.ios.safari

import com.ios.safari.engine.PullToRefresh.Companion.rubberBand
import com.ios.safari.engine.PullToRefresh.Companion.rubberBandTravel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PullToRefreshTests {
    @Test
    fun thePageLagsFurtherBehindTheFingerTheFurtherItIsPulled() {
        val first = rubberBand(100f, 800f)
        val second = rubberBand(200f, 800f) - first
        assertTrue(first < 100f && second < first)
        assertEquals(0f, rubberBand(-50f, 800f), 0f)
    }

    @Test
    fun aPageCaughtPartWayBackStaysUnderTheFinger() {
        assertEquals(400f, rubberBandTravel(rubberBand(400f, 800f), 800f), 0.5f)
    }
}
