package com.ios.safari.ui.components

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.areStatusBarsVisible
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** Keeps the status bar away while [hide] is true; a swipe from the edge still shows it for a moment. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HideStatusBar(hide: Boolean) {
    val view = LocalView.current
    val window = (view.context as? Activity)?.window ?: return
    // Leaving full-screen video brings the bars back, so this looks again whenever they appear
    val visible = WindowInsets.areStatusBarsVisible
    LaunchedEffect(hide, visible) {
        if (!hide || !visible) return@LaunchedEffect
        val bars = WindowCompat.getInsetsController(window, view)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.statusBars())
    }
    // Put back only if this hid it. Full-screen video holds an orientation and looks after the bars itself.
    DisposableEffect(hide) {
        onDispose {
            val activity = view.context as? Activity
            if (hide && activity?.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
                WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.statusBars())
            }
        }
    }
}
