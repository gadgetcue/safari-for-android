package com.ios.safari.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ios.safari.ui.components.ReorderColumn
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

/** Everything that can sit in the page menu, under the headings Safari files it under. */
enum class MenuAction(val id: String, val label: String, val icon: SafariIcon, val section: String) {
    FIND("find", "Find on Page", SafariIcon.FindDoc, "Page"),
    ZOOM("zoom", "Page Zoom", SafariIcon.ZoomIn, "Page"),
    LISTEN("listen", "Listen to Page", SafariIcon.Waveform, "Page"),
    NOTIFY("notify", "Notify Me", SafariIcon.Bell, "Page"),
    HIDE("hide", "Hide Distracting Items", SafariIcon.EyeSlash, "Page"),
    PIP("pip", "Picture in Picture", SafariIcon.PictureInPicture, "Page"),
    MOVE("move", "Move to Tab Group", SafariIcon.ExternalLink, "Tab Actions"),
    PIN("pin", "Pin Tab", SafariIcon.Pin, "Tab Actions"),
    FAVORITE("favorite", "Add to Favorites", SafariIcon.Star, "Tab Actions"),
    READING("reading", "Add to Reading List", SafariIcon.Glasses, "Tab Actions"),
    REPORT("report", "Privacy Report", SafariIcon.ShieldHalf, "Privacy & Security"),
    CONNECTION("connection", "Connection Security Details", SafariIcon.Lock, "Privacy & Security"),
    REDUCE("reduce", "Reduce Privacy Protections", SafariIcon.ShieldBan, "Privacy & Security"),
    DESKTOP("desktop", "Request Desktop Website", SafariIcon.Desktop, "Website"),
    DARK("dark", "Adaptive Dark Mode", SafariIcon.HalfCircle, "Website"),
    TOOLBAR("toolbar", "Hide Toolbar", SafariIcon.Shrink, "Website"),
    READER("reader", "Show Reader", SafariIcon.Reader, "More"),
    TRANSLATE("translate", "Translate", SafariIcon.Translate, "More"),
    HIGHLIGHTS("highlights", "Highlights", SafariIcon.Sparkles, "More"),
    DOWNLOADS("downloads", "Downloads", SafariIcon.Download, "More"),
    HOME("home", "Add to Home Screen", SafariIcon.HomeAdd, "More"),
    PASSWORDS("passwords", "Passwords", SafariIcon.Key, "More"),
    PRINT("print", "Print", SafariIcon.Copy, "More"),
    SETTINGS("settings", "Settings", SafariIcon.Gear, "More");

    companion object {
        fun byId(id: String) = entries.firstOrNull { it.id == id }
    }
}

@Composable
fun CustomizeMenuSheetContent(favourites: List<String>, onChange: (List<String>) -> Unit, onDone: () -> Unit) {
    val colors = SafariTheme.colors
    val chosen = favourites.mapNotNull { MenuAction.byId(it) }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text("Customize Menu", style = SafariTypography.headline, color = colors.label, modifier = Modifier.align(Alignment.Center))
            Box(
                Modifier.align(Alignment.CenterEnd).size(40.dp).clip(CircleShape).background(colors.accent).iosBounceClick(onClick = onDone),
                contentAlignment = Alignment.Center
            ) { SafariGlyph(SafariIcon.Check, Color.White, size = 20.dp, strokeWidth = 2.4f) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            MenuCard("Favorites") {
                if (chosen.isEmpty()) {
                    Text("Add actions to keep them at the top of the menu.", color = colors.secondaryLabel, style = SafariTypography.footnote, modifier = Modifier.padding(16.dp))
                }
                ReorderColumn(chosen, 48.dp, onReorder = { list -> onChange(list.map { it.id }) }) { action, handle ->
                    MenuEditRow(action, added = true, onToggle = { onChange(favourites - action.id) }) {
                        Box(handle.size(40.dp), contentAlignment = Alignment.Center) {
                            SafariGlyph(SafariIcon.FilterLines, colors.tertiaryLabel, size = 18.dp)
                        }
                    }
                }
            }
            MenuAction.entries.filter { it !in chosen }.groupBy { it.section }.forEach { (section, actions) ->
                MenuCard(section) {
                    actions.forEachIndexed { index, action ->
                        if (index > 0) HorizontalDivider(Modifier.padding(start = 86.dp), color = colors.separator)
                        MenuEditRow(action, added = false, onToggle = { onChange(favourites + action.id) })
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MenuCard(title: String, content: @Composable () -> Unit) {
    val colors = SafariTheme.colors
    Text(
        title,
        style = SafariTypography.footnote.copy(fontWeight = FontWeight.SemiBold),
        color = colors.secondaryLabel,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp)
    )
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.cardBackground)) { content() }
}

@Composable
private fun MenuEditRow(action: MenuAction, added: Boolean, onToggle: () -> Unit, trailing: @Composable () -> Unit = {}) {
    val colors = SafariTheme.colors
    Row(
        Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            Modifier.size(22.dp).clip(CircleShape)
                .background(if (added) colors.destructive else Color(0xFF30D158))
                .iosBounceClick(onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.width(11.dp).height(2.dp).background(Color.White))
            if (!added) Box(Modifier.width(2.dp).height(11.dp).background(Color.White))
        }
        SafariGlyph(action.icon, colors.label, size = 18.dp)
        Text(action.label, color = colors.label, style = SafariTypography.body, maxLines = 1, modifier = Modifier.weight(1f))
        trailing()
    }
}
