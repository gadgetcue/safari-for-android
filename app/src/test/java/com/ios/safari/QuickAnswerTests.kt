package com.ios.safari

import com.ios.safari.util.QuickAnswer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickAnswerTests {
    @Test fun sums() {
        assertEquals("14", QuickAnswer.of("2+3*4"))
        assertEquals("96", QuickAnswer.of("12 x 8"))
        assertEquals("2.5", QuickAnswer.of("(2+3)/2"))
        assertEquals("20", QuickAnswer.of("10%*200"))
    }

    @Test fun conversions() {
        assertEquals("6.2137 miles", QuickAnswer.of("10 km in miles"))
        assertEquals("212 °F", QuickAnswer.of("100 c to f"))
    }

    @Test fun ordinarySearchesGetNoAnswer() {
        listOf("iphone 17", "2026-12-23", "-5", "1/2/2026", "c++", "10 km in kg", "1/0").forEach {
            assertNull(it, QuickAnswer.of(it))
        }
    }
}
