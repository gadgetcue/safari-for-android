package com.ios.safari

import android.view.KeyEvent
import com.ios.safari.input.BrowserCommand
import com.ios.safari.input.PointerMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InputTest {
    private fun key(code: Int, command: Boolean = false, shift: Boolean = false, alt: Boolean = false) =
        BrowserCommand.from(code, command, shift, alt)

    @Test fun shortcutsFollowDesktopSafari() {
        assertEquals(BrowserCommand.NewTab, key(KeyEvent.KEYCODE_T, command = true))
        assertEquals(BrowserCommand.ReopenTab, key(KeyEvent.KEYCODE_T, command = true, shift = true))
        assertEquals(BrowserCommand.StepTab(false), key(KeyEvent.KEYCODE_TAB, command = true, shift = true))
        assertEquals(BrowserCommand.SelectTab(3), key(KeyEvent.KEYCODE_3, command = true))
        assertEquals(BrowserCommand.ZoomReset, key(KeyEvent.KEYCODE_0, command = true))
        assertEquals(BrowserCommand.Back, key(KeyEvent.KEYCODE_DPAD_LEFT, alt = true))
        assertEquals(BrowserCommand.Reload, key(KeyEvent.KEYCODE_F5))
    }

    @Test fun typingAndEditingKeysStayWithThePage() {
        for (code in listOf(KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_V, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_Z)) {
            assertNull(key(code, command = true))
        }
        assertNull(key(KeyEvent.KEYCODE_T))
        assertNull(key(KeyEvent.KEYCODE_DPAD_LEFT))
        assertNull(key(KeyEvent.KEYCODE_DPAD_LEFT, command = true))
        // AltGr is Ctrl and Alt together, and types letters on many keyboards
        assertNull(key(KeyEvent.KEYCODE_D, command = true, alt = true))
    }

    @Test fun pointerStaysOnScreenAndScrollsPastAnEdge() {
        val inside = PointerMotion.move(100f, 100f, 1, 0, 14f, 960f, 540f)
        assertEquals(114f, inside.x, 0f)
        assertEquals(0, inside.scrollX)
        val below = PointerMotion.move(100f, 535f, 0, 1, 14f, 960f, 540f)
        assertEquals(539f, below.y, 0f)
        assertEquals(1, below.scrollY)
        val above = PointerMotion.move(100f, 3f, 0, -1, 14f, 960f, 540f)
        assertEquals(0f, above.y, 0f)
        assertEquals(-1, above.scrollY)
        assertEquals(64f, PointerMotion.stepDp(100), 0f)
    }
}
