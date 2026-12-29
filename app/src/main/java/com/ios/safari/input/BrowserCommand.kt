package com.ios.safari.input

import android.view.KeyEvent

/** What a key press on a keyboard or remote asks the browser to do. */
sealed interface BrowserCommand {
    data object NewTab : BrowserCommand
    data object NewPrivateTab : BrowserCommand
    data object CloseTab : BrowserCommand
    data object ReopenTab : BrowserCommand
    data class StepTab(val forward: Boolean) : BrowserCommand
    /** 1 to 8 are those tabs, 9 is the last one, as in every desktop browser. */
    data class SelectTab(val number: Int) : BrowserCommand
    data object TabOverview : BrowserCommand
    data object Address : BrowserCommand
    data object Reload : BrowserCommand
    data object Back : BrowserCommand
    data object Forward : BrowserCommand
    data object Find : BrowserCommand
    data class FindNext(val forward: Boolean) : BrowserCommand
    data object Bookmark : BrowserCommand
    data object Bookmarks : BrowserCommand
    data object History : BrowserCommand
    data object Downloads : BrowserCommand
    data object Settings : BrowserCommand
    data object Print : BrowserCommand
    data class Zoom(val step: Int) : BrowserCommand
    data object ZoomReset : BrowserCommand

    companion object {
        /**
         * The browser's shortcuts, as on Safari for Mac with Ctrl (or ⌘) for Command. Anything else,
         * copy and paste among them, is left to the page.
         */
        fun from(keyCode: Int, command: Boolean, shift: Boolean, alt: Boolean): BrowserCommand? {
            if (command && !alt) {
                when (keyCode) {
                    KeyEvent.KEYCODE_T -> return if (shift) ReopenTab else NewTab
                    KeyEvent.KEYCODE_N -> return if (shift) NewPrivateTab else NewTab
                    KeyEvent.KEYCODE_W -> return CloseTab
                    KeyEvent.KEYCODE_TAB -> return StepTab(!shift)
                    KeyEvent.KEYCODE_PAGE_DOWN -> return StepTab(true)
                    KeyEvent.KEYCODE_PAGE_UP -> return StepTab(false)
                    KeyEvent.KEYCODE_BACKSLASH -> return TabOverview
                    KeyEvent.KEYCODE_L, KeyEvent.KEYCODE_K -> return Address
                    KeyEvent.KEYCODE_R -> return Reload
                    KeyEvent.KEYCODE_LEFT_BRACKET -> return if (shift) StepTab(false) else Back
                    KeyEvent.KEYCODE_RIGHT_BRACKET -> return if (shift) StepTab(true) else Forward
                    KeyEvent.KEYCODE_F -> return Find
                    KeyEvent.KEYCODE_G -> return FindNext(!shift)
                    KeyEvent.KEYCODE_D -> return Bookmark
                    KeyEvent.KEYCODE_B -> return Bookmarks
                    KeyEvent.KEYCODE_H, KeyEvent.KEYCODE_Y -> return History
                    KeyEvent.KEYCODE_J -> return Downloads
                    KeyEvent.KEYCODE_COMMA -> return Settings
                    KeyEvent.KEYCODE_P -> return Print
                    KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_NUMPAD_ADD -> return Zoom(10)
                    KeyEvent.KEYCODE_MINUS, KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> return Zoom(-10)
                    KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0 -> return ZoomReset
                    in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> return SelectTab(keyCode - KeyEvent.KEYCODE_0)
                }
                return null
            }
            if (alt && !command) {
                return when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> Back
                    KeyEvent.KEYCODE_DPAD_RIGHT -> Forward
                    KeyEvent.KEYCODE_D -> Address
                    else -> null
                }
            }
            if (command) return null
            // Keys that need no modifier, several of them on TV remotes
            return when (keyCode) {
                KeyEvent.KEYCODE_F5, KeyEvent.KEYCODE_REFRESH -> Reload
                KeyEvent.KEYCODE_F6, KeyEvent.KEYCODE_SEARCH -> Address
                KeyEvent.KEYCODE_F3 -> FindNext(!shift)
                KeyEvent.KEYCODE_FORWARD -> Forward
                KeyEvent.KEYCODE_BOOKMARK -> Bookmarks
                KeyEvent.KEYCODE_CHANNEL_UP -> StepTab(true)
                KeyEvent.KEYCODE_CHANNEL_DOWN -> StepTab(false)
                else -> null
            }
        }
    }
}
