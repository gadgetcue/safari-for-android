package com.ios.safari.ui.sheets

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ios.safari.data.PasswordRules
import com.ios.safari.data.SavedPassword
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.components.LiquidGlassSurface
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import com.ios.safari.ui.theme.popupTint

/** Copies without the password showing up in the clipboard preview. */
private fun copySecret(context: Context, text: String) {
    val clip = ClipData.newPlainText("password", text)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE", true)
        }
    }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}

@Composable
private fun TextAction(label: String, bold: Boolean = false, destructive: Boolean = false, onClick: () -> Unit) {
    val colors = SafariTheme.colors
    Text(
        label,
        color = if (destructive) colors.destructive else colors.accent,
        style = SafariTypography.body.copy(fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal),
        modifier = Modifier.iosBounceClick(onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp)
    )
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, hint: String) {
    val colors = SafariTheme.colors
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = SafariTypography.body.copy(color = colors.label),
        cursorBrush = SolidColor(colors.accent),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        decorationBox = { inner ->
            if (value.isEmpty()) Text(hint, color = colors.tertiaryLabel, style = SafariTypography.body)
            inner()
        }
    )
}

/** The list behind Settings, Passwords. Opened only after the phone's lock has been passed. */
@Composable
fun PasswordsSheetContent(
    passwords: List<SavedPassword>,
    onSave: (SavedPassword) -> Unit,
    onDelete: (String) -> Unit,
    onDone: () -> Unit
) {
    val colors = SafariTheme.colors
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var openId by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf<SavedPassword?>(null) }
    var revealed by remember(openId) { mutableStateOf(false) }
    val open = passwords.firstOrNull { it.id == openId }
    val card = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.cardBackground)

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            when {
                draft != null -> TextAction("Cancel") { draft = null }
                open != null -> TextAction("Back") { openId = null }
                else -> TextAction("Add") { draft = SavedPassword(host = "", username = "", password = "") }
            }
            Text(
                open?.host ?: if (draft != null) "Password" else "Passwords",
                style = SafariTypography.headline, color = colors.label, maxLines = 1,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
            val editing = draft
            if (editing != null) TextAction("Save", bold = true) {
                if (editing.host.isNotBlank() && editing.password.isNotEmpty()) {
                    onSave(editing.copy(host = PasswordRules.site(editing.host.trim().removePrefix("https://").substringBefore('/'))))
                    draft = null
                }
            } else TextAction("Done", bold = true, onClick = onDone)
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val editing = draft
            if (editing != null) {
                Column(card) {
                    Field(editing.host, { draft = editing.copy(host = it) }, "Website")
                    IosDivider()
                    Field(editing.username, { draft = editing.copy(username = it) }, "User Name")
                    IosDivider()
                    Field(editing.password, { draft = editing.copy(password = it) }, "Password")
                }
                Column(card) { IosRow("Use Strong Password", titleColor = colors.accent, onClick = { draft = editing.copy(password = PasswordRules.strongPassword()) }) }
            } else if (open != null) {
                Column(card) {
                    IosRow("User Name", value = open.username, onClick = { copySecret(context, open.username) })
                    IosDivider()
                    IosRow("Password", value = if (revealed) open.password else "••••••••", onClick = { revealed = !revealed })
                    IosDivider()
                    IosRow("Website", value = open.host)
                }
                Column(card) {
                    IosRow("Copy Password", titleColor = colors.accent, onClick = { copySecret(context, open.password) })
                    IosDivider()
                    IosRow("Edit", titleColor = colors.accent, onClick = { draft = open })
                    IosDivider()
                    IosRow("Delete Password", titleColor = colors.destructive, onClick = { onDelete(open.id); openId = null })
                }
            } else {
                Column(card) { Field(query, { query = it }, "Search") }
                val shown = passwords.filter { query.isBlank() || it.host.contains(query, true) || it.username.contains(query, true) }
                    .sortedBy { it.host }
                if (shown.isEmpty()) {
                    Text(
                        if (passwords.isEmpty()) "Passwords you save while signing in show up here. They are encrypted and stay on this phone." else "No results.",
                        style = SafariTypography.footnote, color = colors.secondaryLabel, modifier = Modifier.padding(horizontal = 12.dp)
                    )
                } else {
                    Column(card) {
                        shown.forEachIndexed { index, item ->
                            if (index > 0) IosDivider()
                            IosRow(item.host, subtitle = item.username, onClick = { openId = item.id })
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** The card over the toolbar that offers to fill in a sign-in, or to keep the one just typed. */
@Composable
fun PasswordCard(title: String, detail: String, actions: List<Pair<String, () -> Unit>>, modifier: Modifier = Modifier) {
    val colors = SafariTheme.colors
    LiquidGlassSurface(shape = RoundedCornerShape(28.dp), elevation = 18.dp, popupBlur = true, tintColor = colors.popupTint, modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
            Text(title, style = SafariTypography.headline, color = colors.label)
            Text(detail, style = SafariTypography.footnote, color = colors.secondaryLabel, maxLines = 2)
            Column(Modifier.padding(top = 4.dp)) {
                actions.forEach { (label, action) ->
                    Row(Modifier.fillMaxWidth()) { TextAction(label, onClick = action) }
                }
            }
            Spacer(Modifier.width(1.dp))
        }
    }
}
