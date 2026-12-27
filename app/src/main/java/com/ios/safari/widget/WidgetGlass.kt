package com.ios.safari.widget

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.HardwareRenderer
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.net.Uri
import androidx.annotation.RequiresApi
import com.ios.safari.ui.components.glassOptics
import com.ios.safari.ui.components.glassOpticsSupported
import java.io.File
import kotlin.math.roundToInt

/** Where on the Home Screen a widget sits, so its glass shows that part of the wallpaper. */
enum class WidgetSpot(val label: String, val at: Float) {
    TOP("Top", 0.08f), MIDDLE("Middle", 0.4f), BOTTOM("Bottom", 0.7f);

    fun next(): WidgetSpot = entries[(ordinal + 1) % entries.size]
}

/** The wallpaper picture and widget positions the person chose in Settings. */
object WidgetWallpaper {
    private fun file(context: Context) = File(context.noBackupFilesDir, "widget_wallpaper.jpg")
    private fun prefs(context: Context) = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    fun exists(context: Context) = file(context).exists()

    fun load(context: Context): Bitmap? = file(context).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    /** Keeps a small copy of the chosen picture. False when it cannot be read. */
    @RequiresApi(28)
    fun save(context: Context, uri: Uri): Boolean = runCatching {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val picture = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = (1600f / maxOf(info.size.width, info.size.height)).coerceAtMost(1f)
            decoder.setTargetSize((info.size.width * scale).roundToInt(), (info.size.height * scale).roundToInt())
        }
        file(context).outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 92, it) }
    }.getOrDefault(false)

    fun remove(context: Context) {
        file(context).delete()
    }

    fun spot(context: Context, widget: String): WidgetSpot =
        WidgetSpot.entries.firstOrNull { it.name == prefs(context).getString(widget, null) } ?: WidgetSpot.TOP

    /** Frosted unless the person picked clear glass. */
    fun frosted(context: Context) = prefs(context).getBoolean("frosted", true)

    fun setFrosted(context: Context, frosted: Boolean) {
        prefs(context).edit().putBoolean("frosted", frosted).apply()
    }

    fun setSpot(context: Context, widget: String, spot: WidgetSpot) {
        prefs(context).edit().putString(widget, spot.name).apply()
    }
}

/**
 * The pane behind a widget, drawn once into a picture with the same blur, tint and edge lens
 * (GlassOptics) as the browser's own glass. A widget is never told what is behind it, so the
 * lens bends the chosen wallpaper picture, or failing that the wallpaper's colours.
 */
object WidgetGlass {
    /** The part of the screen-filling wallpaper that lies under a widget, in picture pixels. */
    fun slice(
        pictureWidth: Int, pictureHeight: Int, screenWidth: Int, screenHeight: Int,
        width: Int, height: Int, spot: WidgetSpot
    ): FloatArray {
        // The launcher fills the screen with the wallpaper and crops what spills over
        val scale = maxOf(screenWidth.toFloat() / pictureWidth, screenHeight.toFloat() / pictureHeight)
        val cropX = (pictureWidth * scale - screenWidth) / 2f
        val cropY = (pictureHeight * scale - screenHeight) / 2f
        val x = (screenWidth - width) / 2f
        val y = (screenHeight * spot.at).coerceAtMost((screenHeight - height).toFloat()).coerceAtLeast(0f)
        return floatArrayOf(
            (x + cropX) / scale, (y + cropY) / scale,
            (x + cropX + width) / scale, (y + cropY + height) / scale
        )
    }

    val supported: Boolean get() = glassOpticsSupported

    @RequiresApi(33)
    fun draw(context: Context, widthDp: Int, heightDp: Int, dark: Boolean, widget: String, frosted: Boolean): Bitmap? = runCatching {
        val metrics = context.resources.displayMetrics
        // Twice the dp size is sharp enough for glass and keeps light and dark within a widget's budget
        val density = minOf(metrics.density, 2f)
        val width = (widthDp * density).roundToInt().coerceIn(1, 900)
        val height = (heightDp * density).roundToInt().coerceIn(1, 1000)
        val corner = 28f * density
        val picture = WidgetWallpaper.load(context)

        val node = RenderNode("widgetGlass")
        node.setPosition(0, 0, width, height)
        val blur = (if (frosted) 24f else 7f) * density
        node.setRenderEffect(
            RenderEffect.createChainEffect(
                glassOptics(width.toFloat(), height.toFloat(), corner, density, shine = 1f),
                RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP)
            )
        )
        val canvas = node.beginRecording()
        if (picture != null) {
            val spot = WidgetWallpaper.spot(context, widget)
            val toScreen = metrics.density / density
            val s = slice(
                picture.width, picture.height, metrics.widthPixels, metrics.heightPixels,
                (width * toScreen).roundToInt(), (height * toScreen).roundToInt(), spot
            )
            canvas.drawBitmap(
                picture, android.graphics.Rect(s[0].toInt(), s[1].toInt(), s[2].toInt(), s[3].toInt()),
                RectF(0f, 0f, width.toFloat(), height.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG)
            )
        } else {
            wallpaperColours(context, canvas, width, height, dark)
        }
        // The browser's glass tint, a little denser when frosted, so labels stay readable
        val tint = if (dark) 0x242428 else 0xFFFFFF
        val strength = if (frosted) { if (dark) 0.56f else 0.5f } else 0.24f
        canvas.drawColor((strength * 255).toInt() shl 24 or tint)
        node.endRecording()

        val glass = render(node, width, height)
        if (frosted) grain(Canvas(glass), width, height, corner)
        rim(Canvas(glass), width, height, corner, density, dark)
        glass
    }.onFailure { android.util.Log.w("SafariWidgets", "Could not draw widget glass", it) }.getOrNull()

    /** Without a picture: soft pools of the wallpaper's own colours, partly see-through. */
    private fun wallpaperColours(context: Context, canvas: Canvas, width: Int, height: Int, dark: Boolean) {
        if (android.os.Build.VERSION.SDK_INT < 27) return
        val colours = runCatching {
            WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        }.getOrNull()
        val first = colours?.primaryColor?.toArgb() ?: if (dark) 0xFF2B2F45.toInt() else 0xFF9DB8E8.toInt()
        val second = colours?.secondaryColor?.toArgb() ?: first
        val third = colours?.tertiaryColor?.toArgb() ?: second
        fun seeThrough(colour: Int, alpha: Int) = colour and 0x00FFFFFF or (alpha shl 24)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            seeThrough(first, 0xB0), seeThrough(second, 0x90), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        val reach = maxOf(width, height) * 0.6f
        for ((colour, at) in listOf(third to (0.82f to 0.2f), second to (0.15f to 0.95f))) {
            paint.shader = RadialGradient(
                width * at.first, height * at.second, reach,
                seeThrough(colour, 0x99), seeThrough(colour, 0), Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        }
    }

    /** Runs the GPU effects on a node and reads the result back as an ordinary picture. */
    @RequiresApi(29)
    private fun render(node: RenderNode, width: Int, height: Int): Bitmap {
        val reader = ImageReader.newInstance(
            width, height, PixelFormat.RGBA_8888, 1,
            HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT
        )
        val renderer = HardwareRenderer()
        try {
            renderer.setSurface(reader.surface)
            renderer.setContentRoot(node)
            renderer.isOpaque = false
            renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
            val image = checkNotNull(reader.acquireNextImage())
            image.use {
                val buffer = checkNotNull(image.hardwareBuffer)
                buffer.use {
                    val hardware = checkNotNull(Bitmap.wrapHardwareBuffer(buffer, ColorSpace.get(ColorSpace.Named.SRGB)))
                    return hardware.copy(Bitmap.Config.ARGB_8888, true)
                }
            }
        } finally {
            renderer.destroy()
            reader.close()
            node.discardDisplayList()
        }
    }

    /** The fine tooth of frosted glass, the same every time it is drawn. */
    private fun grain(canvas: Canvas, width: Int, height: Int, corner: Float) {
        val side = 96
        val random = java.util.Random(7)
        val pixels = IntArray(side * side) {
            val shade = if (random.nextBoolean()) 0xFFFFFF else 0x000000
            random.nextInt(14) shl 24 or shade
        }
        val speckle = Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = android.graphics.BitmapShader(speckle, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), corner, corner, paint)
    }

    /** A thin lit edge, brightest where light from above catches it. */
    private fun rim(canvas: Canvas, width: Int, height: Int, corner: Float, density: Float, dark: Boolean) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.1f * density
        val strong = if (dark) 0x99 else 0xE6
        fun white(alpha: Int) = alpha shl 24 or 0xFFFFFF
        paint.shader = LinearGradient(
            0f, 0f, width * 0.3f, height.toFloat(),
            intArrayOf(white(strong), white(strong / 6), white(strong / 2)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        val half = paint.strokeWidth / 2f
        canvas.drawRoundRect(half, half, width - half, height - half, corner - half, corner - half, paint)
    }
}
