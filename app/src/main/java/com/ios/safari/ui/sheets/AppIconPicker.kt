package com.ios.safari.ui.sheets

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.ios.safari.R
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

class AppIcon(val label: String, val alias: String, val background: Int, val foreground: Int) {
    fun component(context: Context) = ComponentName(context.packageName, "com.ios.safari.$alias")
}

/** iOS's four looks: Default, Dark and Clear, then Tinted in a choice of colours. */
val AppStyles = listOf(
    AppIcon("Default", "IconDefault", R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground),
    AppIcon("Dark", "IconDark", R.drawable.ic_background_dark, R.drawable.ic_launcher_foreground),
    AppIcon("Clear", "IconClear", R.drawable.ic_background_clear, R.drawable.ic_foreground_clear)
)
val AppTints = listOf(
    AppIcon("Blue", "IconBlue", R.drawable.ic_background_blue, R.drawable.ic_foreground_blue),
    AppIcon("Purple", "IconPurple", R.drawable.ic_background_purple, R.drawable.ic_foreground_purple),
    AppIcon("Pink", "IconPink", R.drawable.ic_background_pink, R.drawable.ic_foreground_pink),
    AppIcon("Red", "IconRed", R.drawable.ic_background_red, R.drawable.ic_foreground_red),
    AppIcon("Orange", "IconOrange", R.drawable.ic_background_orange, R.drawable.ic_foreground_orange),
    AppIcon("Green", "IconGreen", R.drawable.ic_background_green, R.drawable.ic_foreground_green),
    AppIcon("Graphite", "IconGraphite", R.drawable.ic_background_graphite, R.drawable.ic_foreground_graphite)
)

/** The icon chosen but not yet switched on. */
private var chosenIcon: AppIcon? = null

/**
 * Switching the launcher entry the app was opened from closes it, so the switch waits until the
 * person has left.
 */
fun applyChosenAppIcon(context: Context) {
    chosenIcon?.let { setAppIcon(context, it) }
    chosenIcon = null
}

fun currentAppIcon(context: Context): AppIcon {
    chosenIcon?.let { return it }
    val all = AppStyles + AppTints
    return all.firstOrNull {
        context.packageManager.getComponentEnabledSetting(it.component(context)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    } ?: all.first()
}

fun setAppIcon(context: Context, icon: AppIcon) {
    fun set(target: AppIcon, state: Int) =
        context.packageManager.setComponentEnabledSetting(target.component(context), state, PackageManager.DONT_KILL_APP)
    // The new one first, so the app always has a launcher entry
    set(icon, PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
    (AppStyles + AppTints).filter { it !== icon }.forEach { set(it, PackageManager.COMPONENT_ENABLED_STATE_DISABLED) }
}

@Composable
fun AppIconPicker() {
    val context = LocalContext.current
    val colors = SafariTheme.colors
    var chosen by remember { mutableStateOf(currentAppIcon(context)) }
    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("Style" to AppStyles, "Tinted" to AppTints).forEach { (title, icons) ->
            Text(title, style = SafariTypography.footnote, color = colors.secondaryLabel)
            icons.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { icon ->
                        Column(
                            Modifier.weight(1f).iosBounceClick {
                                chosen = icon
                                chosenIcon = icon
                            },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val selected = chosen === icon
                            Box(
                                Modifier.size(64.dp)
                                    .border(2.5.dp, if (selected) colors.accent else Color.Transparent, RoundedCornerShape(18.dp))
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            ) {
                                listOf(icon.background, icon.foreground).forEach { layer ->
                                    val picture = remember(layer) { ContextCompat.getDrawable(context, layer)!!.toBitmap(216, 216).asImageBitmap() }
                                    // An adaptive icon shows the middle two thirds of its layers
                                    Image(picture, contentDescription = null, modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f })
                                }
                            }
                            Text(icon.label, style = SafariTypography.caption, color = if (selected) colors.accent else colors.label)
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
