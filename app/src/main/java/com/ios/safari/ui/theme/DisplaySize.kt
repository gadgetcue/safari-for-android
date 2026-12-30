package com.ios.safari.ui.theme

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.view.ContextThemeWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import kotlin.math.roundToInt

/**
 * Settings' Display Size: the whole app drawn smaller or larger than the phone would, by giving the
 * activity its own screen density. Web pages follow with their text, see [DisplaySize.textZoom].
 */
object DisplaySize {
    const val MIN = 85
    const val MAX = 115
    const val STEP = 5
    const val DEFAULT = 100

    /** What the activities were last built with. */
    var applied = DEFAULT
        private set

    fun clean(percent: Int) = ((percent.coerceIn(MIN, MAX) - MIN + STEP / 2) / STEP) * STEP + MIN

    fun fromSlider(value: Float) = MIN + (value.coerceIn(0f, 1f) * ((MAX - MIN) / STEP)).roundToInt() * STEP

    fun toSlider(percent: Int) = (clean(percent) - MIN) / (MAX - MIN).toFloat()

    /**
     * The text zoom a web page is given for the person's [percent]. Android's web engine draws to the
     * screen's own density whatever the activity says, so Display Size reaches a page through its text.
     */
    fun textZoom(percent: Int) = (percent * applied / 100f).roundToInt()

    // Kept apart from the browser's state, which is too big to read before an activity starts
    private fun prefs(context: Context) = context.getSharedPreferences("display", Context.MODE_PRIVATE)

    fun save(context: Context, percent: Int) {
        prefs(context).edit().putInt("size", clean(percent)).apply()
    }

    /** Call from attachBaseContext, before the activity has asked for any resources. */
    fun apply(activity: ContextThemeWrapper, base: Context) {
        applied = clean(prefs(base).getInt("size", DEFAULT))
        if (applied == DEFAULT) return
        activity.applyOverrideConfiguration(Configuration().apply {
            // Zero leaves the person's own text size alone
            fontScale = 0f
            densityDpi = (Resources.getSystem().displayMetrics.densityDpi * applied / 100f).roundToInt()
        })
    }
}

/**
 * The configuration with its screen measured in the app's own dp. Android leaves those figures as
 * they were when only the density is overridden, so read screen sizes from here.
 */
@Composable
fun screenConfiguration(): Configuration {
    val real = LocalConfiguration.current
    val scale = DisplaySize.applied / 100f
    if (scale == 1f) return real
    return remember(real, scale) {
        Configuration(real).apply {
            screenWidthDp = (real.screenWidthDp / scale).roundToInt()
            screenHeightDp = (real.screenHeightDp / scale).roundToInt()
            smallestScreenWidthDp = (real.smallestScreenWidthDp / scale).roundToInt()
        }
    }
}
