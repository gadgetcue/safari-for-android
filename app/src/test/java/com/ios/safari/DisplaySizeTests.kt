package com.ios.safari

import com.ios.safari.ui.theme.DisplaySize
import org.junit.Assert.assertEquals
import org.junit.Test

class DisplaySizeTests {
    @Test fun sliderStopsAreFivePercentSteps() {
        assertEquals(85, DisplaySize.fromSlider(0f))
        assertEquals(100, DisplaySize.fromSlider(0.5f))
        assertEquals(115, DisplaySize.fromSlider(1f))
        for (size in 85..115 step 5) assertEquals(size, DisplaySize.fromSlider(DisplaySize.toSlider(size)))
    }

    @Test fun strayValuesAreBroughtIntoRange() {
        assertEquals(85, DisplaySize.clean(10))
        assertEquals(115, DisplaySize.clean(300))
        assertEquals(100, DisplaySize.clean(101))
        assertEquals(105, DisplaySize.clean(103))
    }
}
