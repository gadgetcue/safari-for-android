package com.ios.safari.engine

import android.content.Context
import android.content.Intent
import android.content.ComponentName
import androidx.core.content.pm.ShortcutManagerCompat
import com.ios.safari.BuildConfig
import com.ios.safari.MainActivity
import com.ios.safari.WebAppActivity
import com.ios.safari.data.Backup
import com.ios.safari.data.BackupData
import com.ios.safari.data.BackupFile
import com.ios.safari.data.BackupWebApp
import com.ios.safari.data.PasswordVault
import com.ios.safari.data.PersistedSafariState
import com.ios.safari.ui.components.PhotoWallpaper
import com.ios.safari.ui.sheets.AppStyles
import com.ios.safari.ui.sheets.AppTints
import com.ios.safari.ui.sheets.currentAppIcon
import com.ios.safari.ui.sheets.setAppIcon
import com.ios.safari.widget.WidgetWallpaper
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** Gathers what goes into a backup from this phone, and puts a backup back. */
object BackupManager {
    private fun prefs(context: Context) = context.getSharedPreferences("backup", Context.MODE_PRIVATE)
    private const val WEB_APPS = "web_apps"
    private const val OLD_WATCHES = "old_watches"
    private const val RESTORED = "restored"

    private fun pinned(context: Context): List<BackupWebApp> = runCatching {
        ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED).mapNotNull { shortcut ->
            val intent = shortcut.intent
            val url = intent.dataString ?: return@mapNotNull null
            BackupWebApp(
                title = intent.getStringExtra(WebAppActivity.EXTRA_NAME)?.ifBlank { null } ?: shortcut.shortLabel.toString(),
                url = url,
                asWebApp = intent.component?.className == WebAppActivity::class.java.name
            )
        }
    }.getOrDefault(emptyList())

    /** Web apps a restore brought back that are not on this Home Screen yet. */
    fun webAppsToAdd(context: Context): List<BackupWebApp> {
        val saved = prefs(context).getString(WEB_APPS, null) ?: return emptyList()
        val waiting = runCatching { Json.decodeFromString<List<BackupWebApp>>(saved) }.getOrDefault(emptyList())
        val here = pinned(context).map { it.url to it.asWebApp }.toSet()
        val left = waiting.filterNot { (it.url to it.asWebApp) in here }
        if (left.size != waiting.size) keepWebApps(context, left)
        return left
    }

    private fun keepWebApps(context: Context, apps: List<BackupWebApp>) {
        prefs(context).edit().putString(WEB_APPS, Json.encodeToString(apps)).commit()
    }

    /** Reads files, so call off the main thread. */
    fun collect(context: Context, state: PersistedSafariState): Backup {
        val pictures = HashMap<String, ByteArray>()
        val wallpaper = state.settings.startPage.wallpaperId
        val file = WebWallpapers.file(context, wallpaper)
            ?: PhotoWallpaper.file(context, wallpaper).takeIf { PhotoWallpaper.isPhoto(wallpaper) }
        if (file != null) {
            if (file.exists()) pictures[file.name] = file.readBytes()
        }
        WidgetWallpaper.picture(context).takeIf { it.exists() }?.let { pictures[BackupFile.WIDGET_PICTURE] = it.readBytes() }
        return Backup(
            BackupData(
                appVersion = BuildConfig.VERSION_NAME,
                createdAt = System.currentTimeMillis(),
                state = com.ios.safari.data.SafariStore.withoutPrivateTabs(state).copy(downloads = emptyList()),
                webApps = (pinned(context) + webAppsToAdd(context)).distinctBy { it.url to it.asWebApp },
                appIcon = currentAppIcon(context).alias,
                widgetFrosted = WidgetWallpaper.frosted(context),
                widgetSpots = WidgetWallpaper.spots(context),
                passwords = PasswordVault(context).read(),
                vpnConfig = Vpn.savedConfig(context)
            ),
            pictures
        )
    }

    /**
     * Puts everything but the browsing state back, which the caller has already written.
     * Ends by starting Safari afresh, so every part of it reads the restored data.
     */
    fun finishRestore(context: Context, backup: Backup, oldWatches: List<String>) {
        // Safari has to restart whatever happens here: the restored state is already on disk
        runCatching {
            val data = backup.data
            backup.pictures.forEach { (name, bytes) ->
                runCatching {
                    if (name == BackupFile.WIDGET_PICTURE) WidgetWallpaper.picture(context).writeBytes(bytes)
                    else File(context.filesDir, name).writeBytes(bytes)
                }
            }
            WidgetWallpaper.restore(context, data.widgetFrosted, data.widgetSpots)
            data.passwords?.let { saved ->
                val vault = PasswordVault(context)
                // A vault that cannot be opened is left alone rather than written over
                vault.read()?.let { vault.write(BackupFile.mergedPasswords(it, saved)) }
            }
            data.vpnConfig?.let { Vpn.restoreConfig(context, it) }
            keepWebApps(context, data.webApps)
            prefs(context).edit()
                .putStringSet(OLD_WATCHES, oldWatches.toSet())
                .putBoolean(RESTORED, true)
                .commit()
            (AppStyles + AppTints).firstOrNull { it.alias == data.appIcon }?.let {
                if (it.alias != currentAppIcon(context).alias) setAppIcon(context, it)
            }
        }
        context.startActivity(Intent.makeRestartActivityTask(ComponentName(context, MainActivity::class.java)))
        Runtime.getRuntime().exit(0)
    }

    /** True once, on the first start after a restore. Moves "Notify Me" over to the restored pages. */
    fun afterRestore(context: Context, state: PersistedSafariState): Boolean {
        val prefs = prefs(context)
        if (!prefs.getBoolean(RESTORED, false)) return false
        prefs.getStringSet(OLD_WATCHES, emptySet()).orEmpty().forEach { PageWatcher.cancel(context, it) }
        state.pageWatches.forEach { PageWatcher.schedule(context, it) }
        prefs.edit().remove(RESTORED).remove(OLD_WATCHES).apply()
        return true
    }
}
