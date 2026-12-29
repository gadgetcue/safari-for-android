package com.ios.safari.input

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.view.InputDevice
import android.view.KeyEvent

object InputDevices {
    /** A television, or a box plugged into one: something worked from a remote with no touch screen. */
    fun isRemoteFirst(context: Context): Boolean {
        val mode = (context.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager).currentModeType
        val shown = context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        return mode == Configuration.UI_MODE_TYPE_TELEVISION || shown == Configuration.UI_MODE_TYPE_TELEVISION ||
            !context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    }

    /**
     * Whether the key came from a remote or game pad. A keyboard's arrows and Enter keep doing what
     * they do everywhere: moving the caret and the focus.
     */
    fun fromRemote(event: KeyEvent): Boolean = event.device?.keyboardType != InputDevice.KEYBOARD_TYPE_ALPHABETIC
}
