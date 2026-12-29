package com.ios.safari.input

import android.app.Activity
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.webkit.WebView
import com.ios.safari.VideoHost
import com.ios.safari.data.BookmarkItem
import com.ios.safari.engine.SafariController
import com.ios.safari.engine.SafariSheet

/** Keyboard, mouse and TV remote for the browser window. */
class BrowserInput(
    private val activity: Activity,
    private val controller: SafariController,
    private val video: VideoHost
) {
    private val remoteFirst = InputDevices.isRemoteFirst(activity)
    private val pointer = RemotePointer(activity)

    /** On a TV the remote drives a pointer. The Menu key swaps it for moving the focus highlight. */
    private var pointing = remoteFirst

    /** True if the key was used here and must go no further. */
    fun onKey(event: KeyEvent): Boolean {
        if (mediaKey(event)) return true
        if (remoteFirst && InputDevices.fromRemote(event) && remoteKey(event)) return true
        if (event.action != KeyEvent.ACTION_DOWN) return false
        if (event.keyCode == KeyEvent.KEYCODE_ESCAPE && event.repeatCount == 0 && escape()) return true
        if (controller.isFindingOnPage && controller.findQuery.isNotEmpty() &&
            (event.keyCode == KeyEvent.KEYCODE_ENTER || event.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)
        ) {
            controller.findNextMatch(!event.isShiftPressed)
            return true
        }
        val command = BrowserCommand.from(
            event.keyCode, event.isCtrlPressed || event.isMetaPressed, event.isShiftPressed, event.isAltPressed
        ) ?: return false
        // A held key zooms or steps through tabs; it does not open twenty of them
        if (event.repeatCount == 0 || command is BrowserCommand.Zoom || command is BrowserCommand.StepTab) run(command)
        return true
    }

    private fun remoteKey(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_MENU) {
            if (event.action == KeyEvent.ACTION_UP) {
                pointing = !pointing
                pointer.dismiss()
                controller.showToast(if (pointing) "Pointer on" else "Highlight on")
            }
            return true
        }
        if (video.isFullscreen) return videoKey(event)
        return pointing && pointer.onKey(event)
    }

    /** With a video full screen: OK plays and pauses, left and right skip ten seconds. */
    private fun videoKey(event: KeyEvent): Boolean {
        val action = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A -> PLAY_PAUSE
            KeyEvent.KEYCODE_DPAD_LEFT -> "v.currentTime-=10;"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "v.currentTime+=10;"
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> null
            else -> return false
        }
        // Up and down bring up the player's controls, where the pointer reaches the rest
        if (!pointing) return false
        // Once the pointer has faded, OK and the arrows work the video again
        if (!pointer.shown) video.controlsInUse = false
        if (action == null || video.controlsInUse) {
            video.controlsInUse = true
            return pointer.onKey(event)
        }
        if (event.action == KeyEvent.ACTION_DOWN) video.command(action)
        return true
    }

    private fun mediaKey(event: KeyEvent): Boolean {
        val action = when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> PLAY_PAUSE
            KeyEvent.KEYCODE_MEDIA_PLAY -> "v.play();"
            KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_STOP -> "v.pause();"
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> "v.currentTime+=10;"
            KeyEvent.KEYCODE_MEDIA_REWIND -> "v.currentTime-=10;"
            else -> return false
        }
        if (controller.activeTab.isStartPage) return false
        if (event.action == KeyEvent.ACTION_DOWN) video.command(action)
        return true
    }

    /** Escape puts away whatever is on top, else stops a loading page. A page gets it otherwise. */
    private fun escape(): Boolean {
        val somethingOpen = video.isFullscreen || controller.activeSheet != SafariSheet.NONE ||
            controller.contextMenuTarget != null || controller.jsDialog != null || controller.isEditingAddress ||
            controller.isFindingOnPage || controller.isDistractionMode || controller.showTabOverview ||
            controller.readerArticle != null
        if (somethingOpen) {
            (activity as androidx.activity.ComponentActivity).onBackPressedDispatcher.onBackPressed()
            return true
        }
        if (controller.webViewManager.liveStates[controller.activeTab.id]?.isLoading == true) {
            controller.reloadOrStop()
            return true
        }
        return false
    }

    fun run(command: BrowserCommand) {
        // A locked private tab takes nothing until it is unlocked
        if (controller.isPrivateLocked) return
        val tab = controller.activeTab
        val onPage = !tab.isStartPage
        fun sheet(which: SafariSheet) {
            controller.isEditingAddress = false
            controller.activeSheet = which
        }
        fun library(segment: Int) {
            controller.bookmarksInitialSegment = segment
            sheet(SafariSheet.BOOKMARKS)
        }
        fun leaveOverlays() {
            controller.isEditingAddress = false
            controller.activeSheet = SafariSheet.NONE
            controller.showTabOverview = false
        }
        when (command) {
            BrowserCommand.NewTab -> { leaveOverlays(); controller.openNewTab(); editAddress() }
            BrowserCommand.NewPrivateTab -> { leaveOverlays(); controller.openNewTab(isPrivate = true) }
            BrowserCommand.CloseTab -> controller.closeTab(tab.id)
            BrowserCommand.ReopenTab -> if (controller.lastClosedTab != null) controller.undoCloseTab()
                else controller.persistedState.closedTabs.firstOrNull()?.let { controller.restoreClosedTab(it) }
            is BrowserCommand.StepTab -> stepTab(command.forward)
            is BrowserCommand.SelectTab -> {
                val tabs = controller.visibleTabs
                val wanted = if (command.number == 9) tabs.lastOrNull() else tabs.getOrNull(command.number - 1)
                wanted?.let { leaveOverlays(); controller.selectTab(it.id) }
            }
            BrowserCommand.TabOverview -> {
                if (!controller.showTabOverview && onPage) controller.webViewManager.captureThumbnail(tab.id)
                controller.isEditingAddress = false
                controller.activeSheet = SafariSheet.NONE
                controller.showTabOverview = !controller.showTabOverview
            }
            BrowserCommand.Address -> { leaveOverlays(); editAddress() }
            BrowserCommand.Reload -> if (onPage) controller.reloadOrStop()
            BrowserCommand.Back -> if (onPage) controller.goBack()
            BrowserCommand.Forward -> controller.goForward()
            BrowserCommand.Find -> { controller.isEditingAddress = false; controller.startFindOnPage() }
            is BrowserCommand.FindNext -> if (controller.isFindingOnPage) controller.findNextMatch(command.forward)
            BrowserCommand.Bookmark -> if (onPage) {
                controller.editingBookmark = BookmarkItem(title = tab.title, url = tab.url, isFavorite = false)
                sheet(SafariSheet.ADD_BOOKMARK)
            }
            BrowserCommand.Bookmarks -> library(0)
            BrowserCommand.History -> library(2)
            BrowserCommand.Downloads -> sheet(SafariSheet.DOWNLOADS)
            BrowserCommand.Settings -> sheet(SafariSheet.SETTINGS)
            BrowserCommand.Print -> if (onPage) controller.printCurrentPage()
            is BrowserCommand.Zoom -> if (onPage) controller.adjustCurrentSiteZoom(command.step)
            BrowserCommand.ZoomReset -> if (onPage) {
                controller.adjustCurrentSiteZoom(controller.settings.defaultZoomPercent - controller.currentZoomPercent())
            }
        }
    }

    private fun editAddress() {
        val tab = controller.activeTab
        controller.addressDraft = if (tab.isStartPage) "" else tab.url
        controller.isEditingAddress = true
    }

    private fun stepTab(forward: Boolean) {
        val tabs = controller.visibleTabs
        if (tabs.size < 2) return
        val at = tabs.indexOfFirst { it.id == controller.activeTab.id }
        // Round from the last to the first, as desktop browsers do
        controller.selectTab(tabs[(at + if (forward) 1 else -1).mod(tabs.size)].id)
    }

    private var rightPress = false

    /**
     * A right click is a long press, so every menu a finger reaches by holding opens for a mouse too.
     * A middle click on a link opens it in a tab behind. True if the event was used here.
     */
    fun onTouch(event: MotionEvent): Boolean {
        if (!event.isFromSource(InputDevice.SOURCE_MOUSE)) return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            if (event.buttonState and MotionEvent.BUTTON_TERTIARY != 0) {
                rightPress = true
                openBehind(event.rawX, event.rawY)
                return true
            }
            if (event.buttonState and MotionEvent.BUTTON_SECONDARY != 0) {
                rightPress = true
                longPress(event.x, event.y)
                return true
            }
            rightPress = false
        }
        // The rest of that click belongs to what was done for it
        return rightPress
    }

    private fun longPress(x: Float, y: Float) {
        val downAt = SystemClock.uptimeMillis()
        fun send(action: Int) {
            val press = MotionEvent.obtain(downAt, SystemClock.uptimeMillis(), action, x, y, 0)
            press.source = InputDevice.SOURCE_TOUCHSCREEN
            activity.dispatchTouchEvent(press)
            press.recycle()
        }
        send(MotionEvent.ACTION_DOWN)
        activity.window.decorView.postDelayed({ send(MotionEvent.ACTION_UP) }, ViewConfiguration.getLongPressTimeout() + 120L)
    }

    private fun openBehind(screenX: Float, screenY: Float) {
        if (controller.activeSheet != SafariSheet.NONE || controller.showTabOverview || controller.isEditingAddress) return
        val tab = controller.activeTab
        val web = controller.webViewManager.getExistingWebView(tab.id)?.takeIf { !tab.isStartPage } ?: return
        val corner = IntArray(2)
        web.getLocationOnScreen(corner)
        @Suppress("DEPRECATION")
        val scale = web.scale
        val x = (screenX - corner[0]) / scale
        val y = (screenY - corner[1]) / scale
        if (x < 0 || y < 0) return
        web.evaluateJavascript(
            "(function(){var e=document.elementFromPoint($x,$y);var a=e&&e.closest&&e.closest('a[href]');return a?a.href:''})()"
        ) { result ->
            val link = result?.trim('"').orEmpty()
            if (link.startsWith("http")) {
                controller.openNewTab(link, tab.isPrivate, selectImmediately = false)
                controller.showToast("Opened in a new tab")
            }
        }
    }

    /** Ctrl and the wheel zooms the page. */
    fun onGenericMotion(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_SCROLL && event.metaState and KeyEvent.META_CTRL_ON != 0) {
            val turn = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
            if (turn != 0f) run(BrowserCommand.Zoom(if (turn > 0) 10 else -10))
            return true
        }
        // The secondary button's own events would ask for a second menu
        return (event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS || event.actionMasked == MotionEvent.ACTION_BUTTON_RELEASE) &&
            (event.actionButton == MotionEvent.BUTTON_SECONDARY || event.actionButton == MotionEvent.BUTTON_TERTIARY)
    }

    private companion object {
        const val PLAY_PAUSE = "if(v.paused)v.play();else v.pause();"
    }
}
