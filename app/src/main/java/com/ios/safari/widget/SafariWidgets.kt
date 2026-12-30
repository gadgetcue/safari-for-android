package com.ios.safari.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.os.Build
import androidx.annotation.RequiresApi
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.ios.safari.MainActivity
import com.ios.safari.R
import com.ios.safari.data.BookmarkItem
import com.ios.safari.data.PersistedSafariState
import com.ios.safari.data.SafariStore
import com.ios.safari.data.TouchIcons
import com.ios.safari.util.BrowserUtils
import java.util.concurrent.Executors
import kotlin.math.abs

/** What a tap on a widget asks the browser to do. It travels as safariwidget://<key>. */
enum class WidgetAction(val key: String) {
    SEARCH("search"), VOICE("voice"), NEW_TAB("new"), PRIVATE("private"),
    BOOKMARKS("bookmarks"), READING_LIST("reading"), PRIVACY("privacy"), OPEN("open")
}

/** The sizes and picks behind each widget, kept apart from Android so they can be tested. */
object WidgetRules {
    enum class SearchLayout { BAR, SMALL, WIDE }

    fun searchLayout(width: Int, height: Int): SearchLayout = when {
        height < 100 -> SearchLayout.BAR
        width < 230 -> SearchLayout.SMALL
        else -> SearchLayout.WIDE
    }

    /** Columns and rows of Favorites tiles that fit, sizes in dp. */
    fun tileGrid(width: Int, height: Int): Pair<Int, Int> =
        (if (width < 230) 2 else 4) to ((height - 48) / 68).coerceIn(1, 4)

    fun readingRows(height: Int): Int = ((height - 48) / 40).coerceIn(1, 8)

    fun favorites(state: PersistedSafariState): List<BookmarkItem> = com.ios.safari.data.startFavorites(state.bookmarks, state.settings.startFavoritesFolder)

    fun blockedSince(state: PersistedSafariState, now: Long): Int =
        state.privacyRecords.count { it.timestamp >= now - 7L * 24 * 60 * 60 * 1000 }
}

/** Safari's Home Screen widgets: Search, Favorites, Reading List and Privacy Report. */
object SafariWidgets {
    const val ACTION_OPEN = "com.ios.safari.widget.OPEN"
    private const val SCHEME = "safariwidget"

    private val worker = Executors.newSingleThreadExecutor()
    private val providers = listOf(
        SearchWidget::class.java, FavoritesWidget::class.java,
        ReadingListWidget::class.java, PrivacyWidget::class.java
    )

    /** The action and address a widget tap carried, or null for any other intent. */
    fun read(intent: Intent): Pair<WidgetAction, String?>? {
        val data = intent.data
        if (intent.action != ACTION_OPEN || data?.scheme != SCHEME) return null
        val action = WidgetAction.entries.firstOrNull { it.key == data.host } ?: return null
        return action to data.getQueryParameter("u")
    }

    private fun tap(context: Context, action: WidgetAction, url: String? = null): PendingIntent {
        val data = Uri.Builder().scheme(SCHEME).authority(action.key)
        if (url != null) data.appendQueryParameter("u", url)
        val intent = Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN)
            .setData(data.build())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** Redraws every widget on the Home Screen from what was last saved. */
    fun refresh(context: Context, done: () -> Unit = {}) {
        val app = context.applicationContext
        worker.execute {
            try {
                val manager = AppWidgetManager.getInstance(app) ?: return@execute
                val placed = providers.associateWith { manager.getAppWidgetIds(ComponentName(app, it)) }
                if (placed.values.all { it.isEmpty() }) return@execute
                val state = SafariStore(app).load()
                placed.forEach { (provider, ids) -> ids.forEach { draw(app, manager, provider, it, state) } }
            } catch (e: Exception) {
                android.util.Log.w("SafariWidgets", "Could not draw widgets", e)
            } finally {
                done()
            }
        }
    }

    private fun iconFile(context: Context, url: String) = TouchIcons.file(context, BrowserUtils.extractHost(url))

    private fun draw(
        context: Context, manager: AppWidgetManager, provider: Class<out AppWidgetProvider>,
        id: Int, state: PersistedSafariState
    ) {
        // Portrait size: the narrowest width goes with the tallest height
        val options = manager.getAppWidgetOptions(id)
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 250
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 110
        val views = when (provider) {
            SearchWidget::class.java -> search(context, width, height)
            FavoritesWidget::class.java -> favorites(context, state, width, height)
            ReadingListWidget::class.java -> readingList(context, state, height)
            else -> privacy(context, state)
        }
        if (Build.VERSION.SDK_INT >= 33) glass(context, views, provider, width, height)
        manager.updateAppWidget(id, views)
    }

    /** Puts the browser's own glass behind the widget, one picture for light and one for dark. */
    @RequiresApi(33)
    private fun glass(
        context: Context, views: RemoteViews,
        provider: Class<out AppWidgetProvider>, width: Int, height: Int
    ) {
        val frosted = WidgetWallpaper.frosted(context)
        val widget = provider.simpleName
        val light = WidgetGlass.draw(context, width, height, false, widget, frosted) ?: return
        val dark = WidgetGlass.draw(context, width, height, true, widget, frosted) ?: return
        views.setIcon(R.id.widget_glass, "setImageIcon", Icon.createWithBitmap(light), Icon.createWithBitmap(dark))
    }

    private fun views(context: Context, layout: Int) = RemoteViews(context.packageName, layout)

    private fun search(context: Context, width: Int, height: Int): RemoteViews {
        val layout = when (WidgetRules.searchLayout(width, height)) {
            WidgetRules.SearchLayout.BAR -> R.layout.widget_search_bar
            WidgetRules.SearchLayout.SMALL -> R.layout.widget_search_small
            WidgetRules.SearchLayout.WIDE -> R.layout.widget_search
        }
        return views(context, layout).apply {
            if (layout == R.layout.widget_search_small) logo(context)?.let { setImageViewBitmap(R.id.widget_logo, it) }
            listOf(
                R.id.widget_search to WidgetAction.SEARCH,
                R.id.widget_voice to WidgetAction.VOICE,
                R.id.widget_new_tab to WidgetAction.NEW_TAB,
                R.id.widget_private to WidgetAction.PRIVATE,
                R.id.widget_reading to WidgetAction.READING_LIST,
                R.id.widget_bookmarks to WidgetAction.BOOKMARKS
            ).forEach { (view, action) -> setOnClickPendingIntent(view, tap(context, action)) }
        }
    }

    /** The app icon with iOS corners, whatever shape this launcher cuts its own icons to. */
    private fun logo(context: Context): Bitmap? {
        val icon = context.getDrawable(R.mipmap.ic_launcher) as? AdaptiveIconDrawable ?: return null
        val size = 132
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val corner = size * 0.22f
        canvas.clipPath(Path().apply { addRoundRect(0f, 0f, size.toFloat(), size.toFloat(), corner, corner, Path.Direction.CW) })
        // Adaptive layers are drawn a quarter larger than what shows
        val bleed = size / 4
        listOfNotNull(icon.background, icon.foreground).forEach {
            it.setBounds(-bleed, -bleed, size + bleed, size + bleed)
            it.draw(canvas)
        }
        return out
    }

    private fun favorites(context: Context, state: PersistedSafariState, width: Int, height: Int): RemoteViews {
        val root = views(context, R.layout.widget_favorites)
        val (columns, rows) = WidgetRules.tileGrid(width, height)
        val items = WidgetRules.favorites(state).take(columns * rows)
        root.setOnClickPendingIntent(R.id.widget_header, tap(context, WidgetAction.BOOKMARKS))
        root.removeAllViews(R.id.widget_rows)
        showEmpty(context, root, items.isEmpty(), "Your Favorites appear here", WidgetAction.BOOKMARKS)
        if (items.isEmpty()) return root
        items.chunked(columns).forEach { line ->
            val row = views(context, R.layout.widget_row)
            line.forEach { item ->
                val tile = views(context, R.layout.widget_tile)
                tile.setImageViewBitmap(R.id.widget_tile_icon, tileBitmap(context, item.title, item.url))
                tile.setTextViewText(R.id.widget_tile_title, item.title)
                tile.setOnClickPendingIntent(R.id.widget_tile, tap(context, WidgetAction.OPEN, item.url))
                row.addView(R.id.widget_row, tile)
            }
            // Empty tiles keep the last row lined up under the ones above
            repeat(columns - line.size) {
                val gap = views(context, R.layout.widget_tile)
                gap.setViewVisibility(R.id.widget_tile, View.INVISIBLE)
                row.addView(R.id.widget_row, gap)
            }
            root.addView(R.id.widget_rows, row)
        }
        return root
    }

    private fun readingList(context: Context, state: PersistedSafariState, height: Int): RemoteViews {
        val root = views(context, R.layout.widget_reading)
        val items = state.readingList.take(WidgetRules.readingRows(height))
        root.setOnClickPendingIntent(R.id.widget_header, tap(context, WidgetAction.READING_LIST))
        root.removeAllViews(R.id.widget_rows)
        showEmpty(context, root, items.isEmpty(), "Pages you add to Reading List appear here", WidgetAction.READING_LIST)
        items.forEach { item ->
            val row = views(context, R.layout.widget_item)
            row.setTextViewText(R.id.widget_item_title, item.title)
            row.setTextViewText(R.id.widget_item_host, BrowserUtils.formatDisplayDomain(item.url))
            row.setOnClickPendingIntent(R.id.widget_item, tap(context, WidgetAction.OPEN, item.url))
            root.addView(R.id.widget_rows, row)
        }
        return root
    }

    private fun showEmpty(context: Context, root: RemoteViews, empty: Boolean, message: String, action: WidgetAction) {
        root.setViewVisibility(R.id.widget_rows, if (empty) View.GONE else View.VISIBLE)
        root.setViewVisibility(R.id.widget_empty, if (empty) View.VISIBLE else View.GONE)
        root.setTextViewText(R.id.widget_empty, message)
        root.setOnClickPendingIntent(R.id.widget_empty, tap(context, action))
    }

    private fun privacy(context: Context, state: PersistedSafariState): RemoteViews {
        val count = WidgetRules.blockedSince(state, System.currentTimeMillis())
        return views(context, R.layout.widget_privacy).apply {
            setTextViewText(R.id.widget_count, count.toString())
            setTextViewText(R.id.widget_caption, (if (count == 1) "tracker" else "trackers") + " blocked in the last 7 days")
            setOnClickPendingIntent(android.R.id.background, tap(context, WidgetAction.PRIVACY))
        }
    }

    /**
     * The same tile the Start Page draws: the site's large icon, or its initial on a flat colour.
     * Only icons already saved are used, so a widget never goes online outside the VPN.
     */
    private fun tileBitmap(context: Context, title: String, url: String): Bitmap {
        val size = 128
        val host = BrowserUtils.extractHost(url)
        val icon = iconFile(context, url).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val colors = intArrayOf(0xFF3D7BF0.toInt(), 0xFF5B57D9.toInt(), 0xFF2FA8C0.toInt(), 0xFF3AAE5C.toInt(),
            0xFFE0893A.toInt(), 0xFFD6495A.toInt(), 0xFF8E8E93.toInt())
        paint.color = if (icon != null) -1 else colors[abs(host.hashCode() % colors.size)]
        val corner = size * 0.22f
        canvas.drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), corner, corner, paint)
        if (icon != null) {
            paint.shader = BitmapShader(icon, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(Matrix().apply { setScale(size.toFloat() / icon.width, size.toFloat() / icon.height) })
            }
            canvas.drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), corner, corner, paint)
        } else {
            paint.color = -1
            paint.textSize = size * 0.52f
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            val letter = title.trim().ifEmpty { host }.take(1).uppercase()
            canvas.drawText(letter, size / 2f, size / 2f - (paint.ascent() + paint.descent()) / 2f, paint)
        }
        // A glass edge like the pane behind it: lit at the top, faint at the sides
        paint.shader = LinearGradient(0f, 0f, size * 0.35f, size.toFloat(),
            intArrayOf(0xE6FFFFFF.toInt(), 0x1AFFFFFF, 0x80FFFFFF.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = size / 48f
        val half = paint.strokeWidth / 2f
        canvas.drawRoundRect(half, half, size - half, size - half, corner - half, corner - half, paint)
        return out
    }
}

/** All four widgets redraw the same way; only the class tells them apart. */
abstract class SafariWidgetProvider : AppWidgetProvider() {
    private fun redraw(context: Context) {
        val pending = goAsync()
        SafariWidgets.refresh(context) { pending?.finish() }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) = redraw(context)

    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle
    ) = redraw(context)
}

class SearchWidget : SafariWidgetProvider()
class FavoritesWidget : SafariWidgetProvider()
class ReadingListWidget : SafariWidgetProvider()
class PrivacyWidget : SafariWidgetProvider()
