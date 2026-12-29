package com.ios.safari.ui.sheets

import com.ios.safari.BuildConfig
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.ios.safari.data.UserScript
import com.ios.safari.engine.ExtensionWriter
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.ui.components.IosInsetGroup
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.components.IosToggleSwitch
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun Field(value: String, onChange: (String) -> Unit, hint: String, code: Boolean = false, secret: Boolean = false) {
    val colors = SafariTheme.colors
    BasicTextField(
        value = value,
        onValueChange = onChange,
        textStyle = SafariTypography.subheadline.copy(color = colors.label, fontFamily = if (code) FontFamily.Monospace else null),
        cursorBrush = SolidColor(colors.accent),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        singleLine = secret,
        minLines = if (code) 3 else 1,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.cardBackground).padding(14.dp),
        decorationBox = { inner ->
            if (value.isEmpty()) Text(hint, style = SafariTypography.subheadline, color = colors.tertiaryLabel)
            inner()
        }
    )
}

@Composable
private fun Action(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = SafariTheme.colors
    Text(
        label,
        style = SafariTypography.headline,
        color = if (enabled) colors.accent else colors.tertiaryLabel,
        modifier = Modifier.iosBounceClick(enabled = enabled, onClick = onClick).padding(vertical = 8.dp, horizontal = 4.dp)
    )
}

@Composable
fun ExtensionsSheetContent(
    scripts: List<UserScript>,
    pageHost: String,
    onSave: (UserScript) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var description by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var hasKey by remember { mutableStateOf(ExtensionWriter.apiKey(context).isNotBlank()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf<UserScript?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Extensions", style = SafariTypography.title2, color = colors.label)
            Action("Done", onClick = onDismiss)
        }

        val editing = draft
        if (editing != null) {
            Text("Read the code before you turn it on. It runs inside the pages you visit.", style = SafariTypography.footnote, color = colors.secondaryLabel)
            Field(editing.name, { draft = editing.copy(name = it) }, "Name")
            Field(editing.match, { draft = editing.copy(match = it) }, "Site, or * for all sites")
            Field(editing.js, { draft = editing.copy(js = it) }, "JavaScript", code = true)
            Field(editing.css, { draft = editing.copy(css = it) }, "CSS", code = true)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Action("Save and Turn On", editing.js.isNotBlank() || editing.css.isNotBlank()) {
                    onSave(editing.copy(name = editing.name.ifBlank { "Extension" }, match = editing.match.ifBlank { "*" }, enabled = true))
                    draft = null
                    description = ""
                }
                Action("Cancel") { draft = null }
            }
        } else {
            // The AI writer is left out of the Play build
            if (!BuildConfig.PLAY) {
                Text("Describe Extension", style = SafariTypography.headline, color = colors.label)
                if (!hasKey) {
                    Text(
                        "Claude writes the extension. This needs your own API key from platform.claude.com, and each request is billed to it. The key stays on this phone.",
                        style = SafariTypography.footnote, color = colors.secondaryLabel
                    )
                    Field(key, { key = it }, "API key", secret = true)
                    Action("Save Key", key.isNotBlank()) { ExtensionWriter.setApiKey(context, key); key = ""; hasKey = true }
                } else {
                    Field(description, { description = it }, "What should it do? For example, hide comments on this site")
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Action(if (busy) "Writing..." else "Create", !busy && description.isNotBlank()) {
                            busy = true
                            error = ""
                            scope.launch {
                                val result = withContext(Dispatchers.IO) { runCatching { ExtensionWriter.write(context, description, pageHost) } }
                                busy = false
                                result.onSuccess { draft = it }.onFailure { error = it.message ?: "Something went wrong" }
                            }
                        }
                        Action("Remove Key") { ExtensionWriter.setApiKey(context, ""); hasKey = false }
                    }
                }
                if (error.isNotBlank()) Text(error, style = SafariTypography.footnote, color = colors.destructive)
            }
            Action("Write One Yourself") { draft = UserScript(name = "", match = pageHost.ifBlank { "*" }) }

            if (scripts.isNotEmpty()) {
                IosInsetGroup(header = "Installed") {
                    scripts.forEachIndexed { index, script ->
                        IosRow(
                            title = script.name,
                            subtitle = if (script.match == "*") "All sites" else script.match,
                            onClick = { draft = script },
                            trailing = { IosToggleSwitch(script.enabled, { on -> onSave(script.copy(enabled = on)) }) }
                        )
                        Action("   Remove") { onDelete(script.id) }
                        if (index < scripts.lastIndex) IosDivider()
                    }
                }
            }
        }
    }
}

@Composable
fun SummarySheetContent(title: String, points: List<String>?, onDismiss: () -> Unit) {
    val colors = SafariTheme.colors
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Highlights", style = SafariTypography.title2, color = colors.label)
            Action("Done", onClick = onDismiss)
        }
        Text(title, style = SafariTypography.headline, color = colors.label)
        when {
            points == null -> Text("Reading the page...", style = SafariTypography.body, color = colors.secondaryLabel)
            points.isEmpty() -> Text("There isn't enough text here to summarize.", style = SafariTypography.body, color = colors.secondaryLabel)
            else -> {
                points.forEach { Text("•  $it", style = SafariTypography.body, color = colors.label) }
                Text("Key sentences picked on this phone.", style = SafariTypography.footnote, color = colors.secondaryLabel)
            }
        }
    }
}
