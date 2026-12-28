package com.ios.safari.ui.sheets

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ios.safari.data.WebAppIcon
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.ui.components.IosInsetGroup
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.components.IosToggleSwitch
import com.ios.safari.ui.components.LiquidGlassSurface
import com.ios.safari.ui.components.liquidPopup
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

/** "Add to Home Screen": the icon, an editable name and "Open as Web App", as on iOS. */
@Composable
fun AddToHomeSheet(
    title: String,
    url: String,
    favicon: Bitmap?,
    onAdd: (name: String, icon: Bitmap, asWebApp: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    var name by remember(url) { mutableStateOf(title) }
    var asWebApp by remember(url) { mutableStateOf(true) }
    var found by remember(url) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(url) { found = WebAppIcon.fetch(url) }
    val tile = remember(found, favicon, name.take(1)) { WebAppIcon.tile(found ?: favicon, name) }

    BackHandler(onBack = onDismiss)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x55000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
    ) {
        // A sheet with text to read is frosted and nearly solid, not a lens
        LiquidGlassSurface(
            shape = RoundedCornerShape(34.dp),
            elevation = 20.dp,
            tintColor = colors.groupedBackground,
            enableLiveBlur = false,
            popupBlur = true,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(10.dp)
                .liquidPopup()
                .fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SheetHeader(
                    title = "Add to Home Screen",
                    leadingText = "Cancel",
                    onLeadingClick = onDismiss,
                    inset = 0.dp,
                    trailingText = "Add",
                    onTrailingClick = {
                        onAdd(name.ifBlank { title }, tile, asWebApp)
                        onDismiss()
                    }
                )
                IosInsetGroup {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Only the middle of an adaptive icon shows on the Home Screen
                        Box(Modifier.size(60.dp).clip(RoundedCornerShape(14.dp))) {
                            Image(
                                tile.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f }
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            BasicTextField(
                                value = name,
                                onValueChange = { name = it },
                                singleLine = true,
                                textStyle = SafariTypography.body.copy(color = colors.label),
                                cursorBrush = SolidColor(colors.accent)
                            )
                            IosDivider()
                            Text(url, style = SafariTypography.caption, color = colors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                IosInsetGroup {
                    IosRow("Open as Web App", trailing = { IosToggleSwitch(asWebApp, { asWebApp = it }) })
                }
            }
        }
    }
}
