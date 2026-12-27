package com.ios.safari.ui.sheets

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.ui.components.IosInsetGroup
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.widget.SafariWidgets
import com.ios.safari.widget.WidgetGlass
import com.ios.safari.widget.WidgetWallpaper

/** The Widgets group in Settings: the picture the widgets' glass blurs and bends. */
@Composable
fun WidgetSettingsGroup() {
    if (!WidgetGlass.supported || Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current.applicationContext
    var changes by remember { mutableIntStateOf(0) }
    val chosen = remember(changes) { WidgetWallpaper.exists(context) }
    fun changed() {
        changes++
        SafariWidgets.refresh(context)
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && Build.VERSION.SDK_INT >= 28 && WidgetWallpaper.save(context, uri)) changed()
    }

    IosInsetGroup(
        header = "Widgets",
        footer = "Android does not show a widget what is behind it. Choose the same picture as your wallpaper " +
            "and the widget glass will blur and bend it. Set where each widget sits so the right part shows."
    ) {
        val frosted = remember(changes) { WidgetWallpaper.frosted(context) }
        IosRow(title = "Widget Glass", subtitle = if (frosted) "Frosted" else "Clear", onClick = {
            WidgetWallpaper.setFrosted(context, !frosted)
            changed()
        })
        IosDivider()
        IosRow(
            title = if (chosen) "Change Wallpaper Picture" else "Choose Wallpaper Picture",
            showChevron = true,
            onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        )
        if (chosen) {
            listOf(
                "SearchWidget" to "Search", "FavoritesWidget" to "Favorites",
                "ReadingListWidget" to "Reading List", "PrivacyWidget" to "Privacy Report"
            ).forEach { (widget, name) ->
                IosDivider()
                val spot = remember(changes) { WidgetWallpaper.spot(context, widget) }
                IosRow(title = "$name Sits At", subtitle = spot.label, onClick = {
                    WidgetWallpaper.setSpot(context, widget, spot.next())
                    changed()
                })
            }
            IosDivider()
            IosRow(title = "Remove Picture", titleColor = SafariTheme.colors.destructive, onClick = {
                WidgetWallpaper.remove(context)
                changed()
            })
        }
    }
}
