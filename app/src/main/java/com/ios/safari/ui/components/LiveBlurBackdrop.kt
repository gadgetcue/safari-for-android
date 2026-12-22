package com.ios.safari.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Outline
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.lang.ref.WeakReference
import kotlin.math.roundToInt

/**
 * Snapshot of a live WebView captured safely off the Choreographer/onDraw path
 * so Chromium's GPU compositor NEVER flashes, tears, or stalls.
 */
data class WebViewBlurSnapshot(
    val bitmap: Bitmap,
    val capturedAtScrollY: Int,
    val sourceWidthPx: Int,
    val sourceHeightPx: Int,
    val sourceLeftInRootPx: Int,
    val sourceTopInRootPx: Int
)

/**
 * Holds a reference to a PURE Compose sibling View (SafariHomeHub / TabOverview)
 * for smooth live scroll-reactive RenderNode blur (NEVER a WebView!).
 */
val LocalComposeBlurSourceView = staticCompositionLocalOf<WeakReference<View>?> { null }

/**
 * Holds the latest safely-captured WebView blur snapshot + current live scrollY
 * for zero-flash, scroll-locked Liquid Glass blur over webpages.
 */
val LocalWebViewBlurSnapshot = staticCompositionLocalOf<WebViewBlurSnapshot?> { null }
val LocalCurrentWebScrollY = staticCompositionLocalOf { 0 }

/**
 * Zero-flash Liquid Glass backdrop blur layer:
 * 1) Over a WebView: crops the exact screen-aligned sub-region from the downscaled WebView snapshot,
 *    translating smoothly with live scrollY + GPU Modifier.blur() (API 31+) or pre-blurred FastBlur (API 26-30).
 *    NEVER calls webView.draw() during onDraw() or Choreographer — 100% eliminates webpage flashing!
 * 2) Over Compose screens (Home Hub / Bookmarks / Reading List / History): renders a scroll-reactive
 *    GPU RenderNode blur (API 31+) driven strictly by scroll/layout observers (zero idle 120Hz spin!).
 */
@Composable
fun LiveGpuBlurLayer(
    blurRadiusDp: Float = 24f,
    saturation: Float = 1.45f,
    cornerRadiusDp: Float = 999f,
    modifier: Modifier = Modifier,
    composeSourceView: View? = LocalComposeBlurSourceView.current?.get(),
    webSnapshot: WebViewBlurSnapshot? = LocalWebViewBlurSnapshot.current,
    currentScrollY: Int = LocalCurrentWebScrollY.current
) {
    // Path 1: Safe zero-flash scroll-locked WebView snapshot blur (exact aspect-correct sub-region crop)
    if (webSnapshot != null && !webSnapshot.bitmap.isRecycled) {
        var pillLeftInRoot by remember { mutableIntStateOf(0) }
        var pillTopInRoot by remember { mutableIntStateOf(0) }
        var pillWidthPx by remember { mutableIntStateOf(1) }
        var pillHeightPx by remember { mutableIntStateOf(1) }

        val imageBitmap = remember(webSnapshot.bitmap) {
            webSnapshot.bitmap.asImageBitmap()
        }
        val colorFilter = remember(saturation) {
            val satMatrix = androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(saturation) }
            ColorFilter.colorMatrix(satMatrix)
        }

        Box(
            modifier = modifier
                .clipToBounds()
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInRoot()
                    val nl = pos.x.roundToInt()
                    val nt = pos.y.roundToInt()
                    if (nl != pillLeftInRoot) pillLeftInRoot = nl
                    if (nt != pillTopInRoot) pillTopInRoot = nt
                    val nw = coords.size.width.coerceAtLeast(1)
                    val nh = coords.size.height.coerceAtLeast(1)
                    if (nw != pillWidthPx) pillWidthPx = nw
                    if (nh != pillHeightPx) pillHeightPx = nh
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .let {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            it.blur(blurRadiusDp.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                        } else {
                            it
                        }
                    }
            ) {
                if (webSnapshot.bitmap.isRecycled) return@Canvas
                val bw = imageBitmap.width
                val bh = imageBitmap.height
                if (bw <= 1 || bh <= 1) return@Canvas

                val srcW = webSnapshot.sourceWidthPx.coerceAtLeast(1).toFloat()
                val srcH = webSnapshot.sourceHeightPx.coerceAtLeast(1).toFloat()
                val scaleX = bw / srcW
                val scaleY = bh / srcH

                val scrollDeltaPx = (currentScrollY - webSnapshot.capturedAtScrollY).toFloat()
                val leftInView = (pillLeftInRoot - webSnapshot.sourceLeftInRootPx).toFloat()
                val topInView = (pillTopInRoot - webSnapshot.sourceTopInRootPx).toFloat() + scrollDeltaPx

                val rawSrcX = (leftInView * scaleX).roundToInt()
                val rawSrcY = (topInView * scaleY).roundToInt()
                val rawSrcW = (pillWidthPx * scaleX).roundToInt().coerceAtLeast(1)
                val rawSrcH = (pillHeightPx * scaleY).roundToInt().coerceAtLeast(1)

                val clampedW = rawSrcW.coerceIn(1, bw)
                val clampedH = rawSrcH.coerceIn(1, bh)
                val clampedX = rawSrcX.coerceIn(0, (bw - clampedW).coerceAtLeast(0))
                val clampedY = rawSrcY.coerceIn(0, (bh - clampedH).coerceAtLeast(0))

                drawImage(
                    image = imageBitmap,
                    srcOffset = IntOffset(clampedX, clampedY),
                    srcSize = IntSize(clampedW, clampedH),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                    colorFilter = colorFilter
                )
            }
        }
        return
    }

    // Path 2: Live GPU RenderNode blur strictly for pure Compose sibling views (Home Hub)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && composeSourceView != null) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                ScrollReactiveRenderNodeBlurView(ctx).apply {
                    setConfig(composeSourceView, blurRadiusDp, saturation, cornerRadiusDp)
                }
            },
            update = { view ->
                view.setConfig(composeSourceView, blurRadiusDp, saturation, cornerRadiusDp)
            }
        )
    }
}

/**
 * Scroll-reactive RenderNode blur view for pure Compose layers (NOT WebView!).
 * Only invalidates when the source actually scrolls or changes — zero idle GPU burn and zero flashing!
 */
@RequiresApi(Build.VERSION_CODES.S)
private class ScrollReactiveRenderNodeBlurView(context: Context) : View(context) {

    private var sourceRef: WeakReference<View>? = null
    private val renderNode = RenderNode("SafariComposeLiveBlur")
    private var blurRadiusPx = -1f
    private var lastSaturation = -1f
    private var cornerRadiusPx = 999f
    private var isCapturing = false
    private var lastInvalidateMs = 0L

    private val myLoc = IntArray(2)
    private val srcLoc = IntArray(2)

    private val drawListener = ViewTreeObserver.OnDrawListener {
        if (!isCapturing) {
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastInvalidateMs >= 16L) {
                lastInvalidateMs = now
                postInvalidateOnAnimation()
            }
        }
    }

    private val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        postInvalidateOnAnimation()
    }

    init {
        setWillNotDraw(false)
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                val r = cornerRadiusPx.coerceAtMost(minOf(view.width, view.height) / 2f)
                outline.setRoundRect(0, 0, view.width, view.height, r)
            }
        }
    }

    fun setConfig(source: View, blurRadiusDp: Float, saturation: Float, cornerRadiusDp: Float) {
        val prev = sourceRef?.get()
        if (prev !== source) {
            prev?.viewTreeObserver?.takeIf { it.isAlive }?.removeOnDrawListener(drawListener)
            prev?.removeOnLayoutChangeListener(layoutListener)
            sourceRef = WeakReference(source)
            if (isAttachedToWindow) {
                source.viewTreeObserver.takeIf { it.isAlive }?.addOnDrawListener(drawListener)
                source.addOnLayoutChangeListener(layoutListener)
            }
            invalidate()
        }

        val density = resources.displayMetrics.density
        val newBlurPx = (blurRadiusDp * density).coerceIn(4f, 100f)
        val newCornerPx = (cornerRadiusDp * density).coerceAtLeast(0f)

        if (newBlurPx != blurRadiusPx || saturation != lastSaturation) {
            blurRadiusPx = newBlurPx
            lastSaturation = saturation
            val blur = RenderEffect.createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
            val satMatrix = ColorMatrix().apply { setSaturation(saturation) }
            val satEffect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(satMatrix))
            renderNode.setRenderEffect(RenderEffect.createChainEffect(satEffect, blur))
            invalidate()
        }
        if (newCornerPx != cornerRadiusPx) {
            cornerRadiusPx = newCornerPx
            invalidateOutline()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        sourceRef?.get()?.let { src ->
            src.viewTreeObserver.takeIf { it.isAlive }?.addOnDrawListener(drawListener)
            src.addOnLayoutChangeListener(layoutListener)
        }
    }

    override fun onDetachedFromWindow() {
        sourceRef?.get()?.let { src ->
            src.viewTreeObserver.takeIf { it.isAlive }?.removeOnDrawListener(drawListener)
            src.removeOnLayoutChangeListener(layoutListener)
        }
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val src = sourceRef?.get() ?: return
        if (isCapturing || !canvas.isHardwareAccelerated || src === this) return
        if (width <= 0 || height <= 0 || src.width <= 0 || src.height <= 0) return

        // Safety guard against recursive ancestor draw
        var p = parent
        while (p != null) {
            if (p === src) return
            p = p.parent
        }

        getLocationOnScreen(myLoc)
        src.getLocationOnScreen(srcLoc)
        val offsetX = (srcLoc[0] - myLoc[0]).toFloat()
        val offsetY = (srcLoc[1] - myLoc[1]).toFloat()

        val pad = (blurRadiusPx * 0.5f).toInt().coerceAtLeast(12)
        renderNode.setPosition(-pad, -pad, width + pad, height + pad)

        isCapturing = true
        try {
            val rec = renderNode.beginRecording(width + pad * 2, height + pad * 2)
            rec.translate(pad.toFloat(), pad.toFloat())
            rec.translate(offsetX, offsetY)
            src.draw(rec)
            renderNode.endRecording()
            canvas.drawRenderNode(renderNode)
        } catch (_: Exception) {
            // Safe swallow on rare GPU edge cases
        } finally {
            isCapturing = false
        }
    }
}
