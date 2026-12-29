package com.ios.safari.input

import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo

/** The shortcuts worth learning, for Android's own shortcut helper. */
object ShortcutList {
    fun group(): KeyboardShortcutGroup {
        val ctrl = KeyEvent.META_CTRL_ON
        val shift = ctrl or KeyEvent.META_SHIFT_ON
        fun item(label: String, key: Int, meta: Int = ctrl) = KeyboardShortcutInfo(label, key, meta)
        return KeyboardShortcutGroup(
            "Safari",
            listOf(
                item("New Tab", KeyEvent.KEYCODE_T),
                item("New Private Tab", KeyEvent.KEYCODE_N, shift),
                item("Close Tab", KeyEvent.KEYCODE_W),
                item("Reopen Closed Tab", KeyEvent.KEYCODE_T, shift),
                item("Next Tab", KeyEvent.KEYCODE_TAB),
                item("All Tabs", KeyEvent.KEYCODE_BACKSLASH),
                item("Search or Enter Address", KeyEvent.KEYCODE_L),
                item("Reload", KeyEvent.KEYCODE_R),
                item("Back", KeyEvent.KEYCODE_LEFT_BRACKET),
                item("Forward", KeyEvent.KEYCODE_RIGHT_BRACKET),
                item("Find on Page", KeyEvent.KEYCODE_F),
                item("Add Bookmark", KeyEvent.KEYCODE_D),
                item("Bookmarks", KeyEvent.KEYCODE_B),
                item("History", KeyEvent.KEYCODE_H),
                item("Downloads", KeyEvent.KEYCODE_J),
                item("Settings", KeyEvent.KEYCODE_COMMA),
                item("Zoom In", KeyEvent.KEYCODE_EQUALS),
                item("Zoom Out", KeyEvent.KEYCODE_MINUS),
                item("Actual Size", KeyEvent.KEYCODE_0),
                item("Print", KeyEvent.KEYCODE_P)
            )
        )
    }
}
