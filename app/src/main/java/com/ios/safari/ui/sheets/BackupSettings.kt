package com.ios.safari.ui.sheets

import com.ios.safari.BuildConfig
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ios.safari.data.Backup
import com.ios.safari.data.BackupFile
import com.ios.safari.data.BackupWebApp
import com.ios.safari.data.WebAppIcon
import com.ios.safari.engine.BackupManager
import com.ios.safari.engine.SafariController
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.ui.components.IosInsetGroup
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The Backup & Restore group in Settings. */
@Composable
fun BackupSettingsGroup(
    controller: SafariController,
    onAddToHomeScreen: (title: String, url: String, icon: Bitmap, asWebApp: Boolean) -> Unit
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val colors = SafariTheme.colors

    var backingUp by rememberSaveable { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    // A sealed file waiting for its password, and an opened backup waiting for a yes
    var sealed by remember { mutableStateOf<ByteArray?>(null) }
    var opened by remember { mutableStateOf<Backup?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose {}
    }
    val webApps = remember(resumes) { BackupManager.webAppsToAdd(context) }

    fun forget() {
        backingUp = false
        password = ""
        repeat = ""
        sealed = null
        opened = null
    }

    fun open(bytes: ByteArray, with: String) {
        working = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { BackupFile.read(bytes, with) } }
            working = false
            result.onSuccess {
                forget()
                message = null
                opened = it
            }.onFailure {
                message = when (it) {
                    is BackupFile.WrongPassword -> "Wrong password, or the file is damaged."
                    is BackupFile.TooNew -> "This backup is from a newer ${BuildConfig.APP_NAME}. Update the app first."
                    else -> "That isn't a ${BuildConfig.APP_NAME} backup."
                }
            }
        }
    }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val secret = password
        val state = controller.persistedState
        forget()
        working = true
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = BackupFile.write(BackupManager.collect(context, state), secret)
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                }.isSuccess
            }
            working = false
            message = if (saved) "Backup saved." else "The backup couldn't be saved."
        }
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        forget()
        message = null
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { BackupFile.readUpTo(it) } }.getOrNull()
            }
            when {
                bytes == null -> message = "That file couldn't be read."
                BackupFile.isSealed(bytes) -> sealed = bytes
                else -> open(bytes, "")
            }
        }
    }

    fun chooseFile() {
        val name = "${BuildConfig.APP_NAME}-backup-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + "." + BackupFile.EXTENSION
        // Passwords go into the file only after the screen lock, as for viewing them
        if (password.isEmpty()) save.launch(name)
        else controller.confirmIdentity { if (it) save.launch(name) }
    }

    IosInsetGroup(
        header = "Backup & Restore",
        footer = "Site sign-ins and downloads are left out."
    ) {
        IosRow(title = "Back Up", showChevron = !backingUp, onClick = {
            val show = !backingUp
            forget()
            message = null
            backingUp = show
        })
        if (backingUp) {
            IosDivider()
            SecretField(password, "Password (optional)") { password = it }
            if (password.isNotEmpty()) {
                IosDivider()
                SecretField(repeat, "Repeat password") { repeat = it }
            }
            if (repeat.isNotEmpty() && password != repeat) {
                Text(
                    "The passwords don't match.",
                    style = SafariTypography.footnote,
                    color = colors.destructive,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            IosDivider()
            val ready = password.isEmpty() || password == repeat
            IosRow(
                title = "Save Backup File",
                titleColor = if (ready) colors.accent else colors.tertiaryLabel,
                onClick = { if (ready && !working) chooseFile() }
            )
        }
        IosDivider()
        IosRow(title = "Restore from Backup", showChevron = true, onClick = {
            if (!working) pick.launch(arrayOf("*/*"))
        })
        sealed?.let { bytes ->
            IosDivider()
            SecretField(password, "Backup password") { password = it }
            IosDivider()
            IosRow(title = "Open Backup", titleColor = colors.accent, onClick = {
                if (password.isNotEmpty() && !working) open(bytes, password)
            })
        }
        opened?.let { backup ->
            val data = backup.data
            IosDivider()
            IosRow(
                title = "Backup of " + DateFormat.getDateInstance().format(Date(data.createdAt)),
                subtitle = "${data.state.tabs.size} tabs, ${data.state.bookmarks.size} bookmarks, " +
                    "${data.webApps.size} web apps, ${data.passwords?.passwords?.size ?: 0} passwords"
            )
            IosDivider()
            Text(
                "Replaces this phone's data and reopens.",
                style = SafariTypography.footnote,
                color = colors.secondaryLabel,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
            IosDivider()
            IosRow(title = "Replace and Restore", titleColor = colors.destructive, onClick = {
                if (data.passwords?.passwords.isNullOrEmpty() && data.vpnConfig == null) controller.restoreBackup(backup)
                else controller.confirmIdentity { if (it) controller.restoreBackup(backup) }
            })
            IosDivider()
            IosRow(title = "Cancel", titleColor = colors.accent, onClick = { forget() })
        }
        val note = if (working) "Working…" else message
        if (note != null) {
            IosDivider()
            Text(
                note,
                style = SafariTypography.footnote,
                color = colors.secondaryLabel,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }

    if (webApps.isNotEmpty()) {
        IosInsetGroup(
            modifier = Modifier.padding(top = 20.dp),
            header = "Web Apps to Add Back",
            footer = "Android asks you to confirm each icon."
        ) {
            webApps.forEachIndexed { index, app: BackupWebApp ->
                if (index > 0) IosDivider()
                IosRow(title = app.title, subtitle = app.url, value = "Add", onClick = {
                    scope.launch {
                        val icon = WebAppIcon.tile(WebAppIcon.fetch(app.url), app.title)
                        onAddToHomeScreen(app.title, app.url, icon, app.asWebApp)
                    }
                })
            }
        }
    }
}

@Composable
private fun SecretField(value: String, placeholder: String, onChange: (String) -> Unit) {
    val colors = SafariTheme.colors
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        textStyle = SafariTypography.body.copy(color = colors.label),
        cursorBrush = SolidColor(colors.accent),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        decorationBox = { inner ->
            if (value.isEmpty()) Text(placeholder, style = SafariTypography.body, color = colors.tertiaryLabel)
            inner()
        }
    )
}
