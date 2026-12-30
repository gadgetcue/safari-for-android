package com.ios.safari.ui.components

import com.ios.safari.ui.icons.roundedPath
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.DpOffset
import kotlin.math.acos
import kotlin.math.atan2
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.viewinterop.AndroidView
import com.ios.safari.ui.components.IosIndication
import com.ios.safari.ui.theme.ProvideSafariTheme
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.popupTint
import dev.liquiddroid.portable.rememberRuneBackdrop
import dev.liquiddroid.portable.runeSource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import android.content.Context
import android.media.AudioManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject

/** What the full screen player is doing, as the page reports it. */
data class VideoState(
    val time: Float, val duration: Float, val paused: Boolean, val muted: Boolean, val rate: Float,
    val width: Int = 0, val height: Int = 0, val boost: Float = 1f, val noBoost: Boolean = false
)

object VideoScripts {
    private const val FIND =
        "var f=document.fullscreenElement||document.webkitFullscreenElement;" +
            "var v=f&&(f.tagName==='VIDEO'?f:f.querySelector('video'));" +
            "if(!v)v=document.querySelector('video[data-safari-float]');"

    /** Null when the video is in a frame from another site, which only its own controls can reach. */
    const val STATE = "(function(){$FIND if(!v)return null;" +
        "if(v.controls){v.controls=false;v.dataset.safariControls='1';}" +
        "return JSON.stringify({t:v.currentTime,d:isFinite(v.duration)?v.duration:0,p:v.paused,m:v.muted,r:v.playbackRate,w:v.videoWidth,h:v.videoHeight,g:v.__safariGain?v.__safariGain.gain.value:1,x:!!v.__safariNoBoost});})()"

    const val RESTORE = "(function(){var v=document.querySelector('video[data-safari-controls]');" +
        "if(v){v.controls=true;delete v.dataset.safariControls;}})()"

    /**
     * Covers the page so that the next tap puts its video full screen: a page only lets a tap do that.
     * Picks a playing video first, then the largest. Returns false when the page has none of its own.
     */
    const val FULLSCREEN_ON_TAP = "(function(){" +
        "function area(v){var r=v.getBoundingClientRect();return r.width*r.height;}" +
        "var all=Array.prototype.filter.call(document.querySelectorAll('video'),function(v){return v.readyState>0&&area(v)>0;});" +
        "all.sort(function(a,b){return (a.paused-b.paused)||(area(b)-area(a));});" +
        "var v=all[0];if(!v)return false;" +
        "var o=document.createElement('div');o.style.cssText='position:fixed;left:0;top:0;right:0;bottom:0;z-index:2147483647';" +
        "['touchstart','touchend','pointerdown','pointerup','mousedown','mouseup'].forEach(function(n){o.addEventListener(n,function(e){e.stopPropagation();});});" +
        "o.addEventListener('click',function(e){e.preventDefault();e.stopPropagation();o.remove();" +
        "var ask=v.requestFullscreen||v.webkitRequestFullscreen;var p=ask&&ask.call(v);if(p&&p.catch)p.catch(function(){});" +
        "var q=v.play();if(q&&q.catch)q.catch(function(){});});" +
        "document.documentElement.appendChild(o);setTimeout(function(){o.remove();},1500);return true;})()"

    /**
     * Makes the page nothing but its video: in the small Picture in Picture window, and in the full
     * screen player, where a site that puts its own box full screen would otherwise show its controls
     * under ours. It does not ask the page for full screen (YouTube drops that as the window shrinks).
     * Safe to run again, and follows a video the page swaps in. Subtitles a site draws itself stay.
     * With [play] a video stopped on the way carries on; with [cover] it fills the screen, cropped.
     * With [stay] the page is not told it was hidden, and its own calls to pause are ignored: set for
     * the small window only. False when the page has no video of its own.
     */
    fun float(play: Boolean, cover: Boolean = false, stay: Boolean = false) = "(function(){" +
        "function area(e){var r=e.getBoundingClientRect();return r.width*r.height;}" +
        "var f=document.fullscreenElement||document.webkitFullscreenElement;" +
        "var within=f&&f.tagName==='VIDEO'?[f]:(f||document).querySelectorAll('video');" +
        "var all=Array.prototype.filter.call(within,function(e){return e.readyState>0&&area(e)>0;});" +
        "all.sort(function(a,b){return (a.paused-b.paused)||(area(b)-area(a));});" +
        "var old=document.querySelector('video[data-safari-float]'),v=all[0]||old;if(!v)return false;" +
        "if(old&&old!==v&&!old.paused&&all.indexOf(old)>=0)v=old;" +
        "if(v!==old){Array.prototype.forEach.call(document.querySelectorAll('[data-safari-float],[data-safari-float-path]')," +
        "function(e){e.removeAttribute('data-safari-float');e.removeAttribute('data-safari-float-path');});" +
        "v.setAttribute('data-safari-float','');if($play){var q=v.play();if(q&&q.catch)q.catch(function(){});}}" +
        "for(var p=v.parentElement;p;p=p.parentElement)p.setAttribute('data-safari-float-path','');" +
        "if($stay)document.documentElement.setAttribute('data-safari-stay','');" +
        "else document.documentElement.removeAttribute('data-safari-stay');" +
        "if(!window.__safariStay){window.__safariStay=true;" +
        "var on=function(){return document.documentElement.hasAttribute('data-safari-stay');};" +
        "['visibilitychange','webkitvisibilitychange'].forEach(function(n){" +
        "window.addEventListener(n,function(e){if(on())e.stopImmediatePropagation();},true);});" +
        // Some pages pause their video as the window shrinks (YouTube in a web app does), and again after
        // every press of play. In the small window only our own buttons may pause it
        "var pause=HTMLMediaElement.prototype.pause;" +
        "HTMLMediaElement.prototype.pause=function(){" +
        "if(on()&&!this.__safariOurs&&this.hasAttribute('data-safari-float')){console.log('safari-pip kept playing: '+new Error().stack);return;}" +
        "return pause.apply(this,arguments);};" +
        "[['hidden',false],['visibilityState','visible'],['webkitHidden',false],['webkitVisibilityState','visible']].forEach(function(d){" +
        "var g=Object.getOwnPropertyDescriptor(Document.prototype,d[0]);if(g&&g.get)Object.defineProperty(document,d[0]," +
        "{configurable:true,get:function(){return on()?d[1]:g.get.call(document);}});});}" +
        "if($cover)document.documentElement.setAttribute('data-safari-cover','');" +
        "else document.documentElement.removeAttribute('data-safari-cover');" +
        "if(!document.getElementById('safari-float')){var s=document.createElement('style');s.id='safari-float';" +
        "var text='.ytp-caption-window-container,.vjs-text-track-display,.jw-captions,.plyr__captions,.shaka-text-container,.art-subtitle';" +
        "s.textContent='html,body{overflow:hidden!important;background:#000!important}" +
        "body *{visibility:hidden!important}" +
        "[data-safari-float-path]{transform:none!important;translate:none!important;scale:none!important;filter:none!important;" +
        "perspective:none!important;contain:none!important;container-type:normal!important;will-change:auto!important;" +
        "clip-path:none!important;opacity:1!important;z-index:2147483647!important}" +
        "video[data-safari-float]{visibility:visible!important;opacity:1!important;position:fixed!important;left:0!important;top:0!important;" +
        "width:100vw!important;height:100vh!important;min-width:0!important;min-height:0!important;max-width:none!important;" +
        "max-height:none!important;margin:0!important;padding:0!important;transform:none!important;object-fit:contain!important;" +
        "background:#000!important;z-index:2147483647!important}" +
        "html[data-safari-cover] video[data-safari-float]{object-fit:cover!important}'" +
        "+':is('+text+'),:is('+text+') *{visibility:visible!important;z-index:2147483647!important}';" +
        "document.documentElement.appendChild(s);}return true;})()"

    /** Gives the page back after [float]. */
    const val UNFLOAT = "(function(){var s=document.getElementById('safari-float');if(s)s.remove();" +
        "document.documentElement.removeAttribute('data-safari-cover');" +
        "document.documentElement.removeAttribute('data-safari-stay');" +
        "['data-safari-float','data-safari-float-path'].forEach(function(n){" +
        "Array.prototype.forEach.call(document.querySelectorAll('['+n+']'),function(e){e.removeAttribute(n);});});})()"

    /**
     * The size of a video that is playing with sound in the page, as "1280x720", or nothing. Such a video
     * carries on in Picture in Picture when you leave the browser, full screen or not.
     */
    const val PLAYING = "(function(){var v=Array.prototype.filter.call(document.querySelectorAll('video'),function(v){" +
        "return !v.paused&&!v.ended&&!v.muted&&v.readyState>2&&v.videoWidth>0&&v.getBoundingClientRect().width>120;})[0];" +
        "return v?v.videoWidth+'x'+v.videoHeight:'';})()"

    fun playingSize(result: String?): Pair<Int, Int>? {
        val match = Regex("(\\d+)x(\\d+)").find(result ?: return null) ?: return null
        val (width, height) = match.destructured
        return (width.toIntOrNull() ?: return null) to (height.toIntOrNull() ?: return null)
    }

    /** Width to height of the Picture in Picture window, in thousandths, within what Android accepts. */
    fun pipRatio(width: Int, height: Int): Int? =
        if (width <= 0 || height <= 0) null else (width * 1000L / height).toInt().coerceIn(420, 2380)

    /**
     * Louder than full, by [gain] (1 is as recorded), as VLC does: the sound goes through the page's own
     * audio graph with a limiter. Taking a video into that graph cannot be undone and silences one that
     * the page may not read, so only a stream the page built itself or a file of its own site is taken,
     * and only once the graph is running.
     */
    fun boost(gain: Float) = command(
        "v.__safariWant=$gain;if(v.__safariGain){v.__safariGain.gain.value=$gain;return;}" +
            "if($gain<=1)return;" +
            "var own=false;try{own=v.currentSrc.indexOf('blob:')===0||new URL(v.currentSrc,location.href).origin===location.origin;}catch(e){}" +
            "if(!own||v.mediaKeys||!window.AudioContext){v.__safariNoBoost=true;return;}" +
            "var c=window.__safariAudio||(window.__safariAudio=new AudioContext());" +
            "c.resume().then(function(){if(v.__safariGain||c.state!=='running')return;" +
            "var g=c.createGain(),l=c.createDynamicsCompressor();" +
            "l.threshold.value=-3;l.knee.value=0;l.ratio.value=20;l.attack.value=0.003;l.release.value=0.25;" +
            "c.createMediaElementSource(v).connect(g);g.connect(l);l.connect(c.destination);" +
            "g.gain.value=v.__safariWant;v.__safariGain=g;});"
    )

    /** The page's address and the video's own, for handing the video to a TV. */
    val SOURCE = "(function(){$FIND return JSON.stringify({page:location.href,src:v?(v.currentSrc||''):''});})()"

    // Marked as ours, so a pause asked for here gets past the small window's guard against the page's own
    fun command(action: String) = "(function(){$FIND if(!v)return;v.__safariOurs=1;try{$action}finally{v.__safariOurs=0;}})()"

    fun parse(result: String?): VideoState? = runCatching {
        val text = org.json.JSONTokener(result ?: return null).nextValue() as? String ?: return null
        val o = JSONObject(text)
        VideoState(o.getDouble("t").toFloat(), o.getDouble("d").toFloat(), o.getBoolean("p"), o.getBoolean("m"), o.getDouble("r").toFloat(), o.optInt("w"), o.optInt("h"), o.optDouble("g", 1.0).toFloat(), o.optBoolean("x"))
    }.getOrNull()

    fun clock(seconds: Float): String {
        val s = seconds.toInt().coerceAtLeast(0)
        val h = s / 3600
        val rest = "%02d:%02d".format(s / 60 % 60, s % 60)
        return if (h > 0) "$h:$rest" else rest
    }
}

// Measured from Safari's player on iOS 27.3, in points
private val Speeds = listOf(2f, 1.5f, 1.25f, 1f, 0.5f)
private val Button = 42.dp
private val SkipButton = 60.dp
private val PlayButton = 86.dp
private val BarHeight = 40.dp
private val MenuWidth = 232.dp
private val MenuHeight = 230.dp
private val Boosted = Color(0xFFFF9F0A)
private val Lit = Color(0xFFFFF8EA)

/** How far a press has lit and swollen a piece of glass, from 0 to 1. A quick tap still shows in full. */
@Composable
private fun pressGlow(source: MutableInteractionSource): Float {
    val glow = remember { Animatable(0f) }
    LaunchedEffect(source) {
        var rising: Job? = null
        source.interactions.collect {
            if (it is PressInteraction.Press) {
                rising = launch { glow.animateTo(1f, tween(80)) }
            } else if (it is PressInteraction.Release || it is PressInteraction.Cancel) {
                val up = rising
                launch {
                    up?.join()
                    glow.animateTo(0f, tween(320))
                }
            }
        }
    }
    return glow.value
}

/**
 * The player: the video, recorded as the web page is for the toolbar, with the controls beside it.
 * Their glass is the toolbar's and the pop-ups' own, so it blurs and bends the video behind it and
 * follows the same Liquid Glass settings. The player is always dark, as on iOS.
 */
@Composable
fun VideoPlayer(
    video: View,
    liquidGlassTint: Float,
    glassStyle: String,
    blur: Boolean,
    controlsHidden: Boolean,
    controls: @Composable () -> Unit
) {
    val backdrop = rememberRuneBackdrop()
    ProvideSafariTheme(appearanceMode = "dark", isPrivate = false, liquidGlassTint = liquidGlassTint) {
        CompositionLocalProvider(
            LocalGlassSource provides if (blur && Build.VERSION.SDK_INT >= 31) backdrop else null,
            LocalFrostedGlass provides (glassStyle == "frosted"),
            LocalGlasmioGlass provides (glassStyle == "glasmio"),
            LocalOverWebPage provides true
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().runeSource(backdrop)) {
                    AndroidView(
                        factory = { context ->
                            FrameLayout(context).apply {
                                setBackgroundColor(android.graphics.Color.BLACK)
                                // Without its own layer, sampling a WebView's picture flashes it blank
                                video.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                                (video.parent as? ViewGroup)?.removeView(video)
                                addView(video, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                // Unseen in Picture in Picture, but still there: it keeps the window's buttons up to date
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (controlsHidden) 0f else 1f }) { controls() }
            }
        }
    }
}

/** One piece of the app's Liquid Glass, filled with a warm light while touched. */
@Composable
internal fun PlayerGlass(
    modifier: Modifier,
    shape: Shape = CircleShape,
    glow: Float = 0f,
    content: @Composable BoxScope.() -> Unit
) {
    LiquidGlassSurface(modifier = modifier, shape = shape) {
        if (glow > 0f) Box(Modifier.matchParentSize().background(Lit.copy(alpha = 0.62f * glow.coerceAtMost(1f))))
        content()
    }
}

@Composable
private fun GlassButton(size: Dp, onClick: () -> Unit, modifier: Modifier = Modifier, grow: Float = 0.2f, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val swell by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 420f), label = "swell")
    val glow = pressGlow(source)
    PlayerGlass(
        modifier
            .size(size)
            // It stretches a little wider than tall, as liquid does
            .graphicsLayer { scaleX = 1f + grow * 1.15f * swell; scaleY = 1f + grow * 0.85f * swell },
        glow = glow
    ) {
        Box(
            Modifier.matchParentSize().clickable(interactionSource = source, indication = IosIndication.OnVideo, onClick = onClick),
            contentAlignment = Alignment.Center
        ) { content() }
    }
}

@Composable
private fun Icon(size: Dp, draw: DrawScope.() -> Unit) = Canvas(Modifier.size(size), onDraw = draw)

private fun DrawScope.play() {
    val path = roundedPath(
        listOf(Offset(size.width * 0.14f, 0f), Offset(size.width, size.height / 2), Offset(size.width * 0.14f, size.height)),
        radius = size.width * 0.18f, closed = true
    )
    drawPath(path, Color.White)
}

private fun DrawScope.pause() {
    val bar = Size(size.width * 0.28f, size.height)
    listOf(0.13f, 0.59f).forEach { drawRoundRect(Color.White, Offset(size.width * it, 0f), bar, CornerRadius(bar.width * 0.22f)) }
}

/** The circular arrow of the 10 second skips: it ends at the top, and the arrowhead carries on from there. */
private fun DrawScope.skip(forward: Boolean) {
    val stroke = Stroke(size.width * 0.095f, cap = StrokeCap.Round)
    drawArc(Color.White, if (forward) -30f else 210f, if (forward) 300f else -300f, false, style = stroke)
    val way = if (forward) 1f else -1f
    val base = size.width * (0.5f - way * 0.03f)
    drawPath(
        roundedPath(
            listOf(Offset(base + way * size.width * 0.23f, 0f), Offset(base, -size.height * 0.16f), Offset(base, size.height * 0.16f)),
            radius = size.width * 0.05f, closed = true
        ),
        Color.White
    )
}

private fun DrawScope.close() {
    val w = size.width * 0.11f
    drawLine(Color.White, Offset(size.width * 0.1f, size.height * 0.1f), Offset(size.width * 0.9f, size.height * 0.9f), w, StrokeCap.Round)
    drawLine(Color.White, Offset(size.width * 0.9f, size.height * 0.1f), Offset(size.width * 0.1f, size.height * 0.9f), w, StrokeCap.Round)
}

/** A screen with a small window in its corner and an arrow pointing into it. */
private fun DrawScope.pip() {
    val w = size.width
    val line = Stroke(w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawPath(Path().apply {
        moveTo(w * 0.36f, w * 0.82f)
        lineTo(w * 0.16f, w * 0.82f)
        quadraticTo(w * 0.04f, w * 0.82f, w * 0.04f, w * 0.7f)
        lineTo(w * 0.04f, w * 0.24f)
        quadraticTo(w * 0.04f, w * 0.12f, w * 0.16f, w * 0.12f)
        lineTo(w * 0.72f, w * 0.12f)
        quadraticTo(w * 0.84f, w * 0.12f, w * 0.84f, w * 0.24f)
        lineTo(w * 0.84f, w * 0.34f)
    }, Color.White, style = line)
    drawRoundRect(Color.White, Offset(w * 0.46f, w * 0.48f), Size(w * 0.54f, w * 0.42f), CornerRadius(w * 0.09f))
    drawLine(Color.White, Offset(w * 0.21f, w * 0.29f), Offset(w * 0.4f, w * 0.48f), line.width, StrokeCap.Round)
    drawPath(roundedPath(listOf(Offset(w * 0.42f, w * 0.33f), Offset(w * 0.42f, w * 0.5f), Offset(w * 0.25f, w * 0.5f)), radius = w * 0.06f), Color.White, style = line)
}

/** A screen with a triangle rising into it from below, as on the AirPlay button. */
private fun DrawScope.airplay() {
    val w = size.width
    drawPath(Path().apply {
        moveTo(w * 0.25f, w * 0.7f)
        lineTo(w * 0.17f, w * 0.7f)
        quadraticTo(w * 0.05f, w * 0.7f, w * 0.05f, w * 0.58f)
        lineTo(w * 0.05f, w * 0.22f)
        quadraticTo(w * 0.05f, w * 0.1f, w * 0.17f, w * 0.1f)
        lineTo(w * 0.83f, w * 0.1f)
        quadraticTo(w * 0.95f, w * 0.1f, w * 0.95f, w * 0.22f)
        lineTo(w * 0.95f, w * 0.58f)
        quadraticTo(w * 0.95f, w * 0.7f, w * 0.83f, w * 0.7f)
        lineTo(w * 0.75f, w * 0.7f)
    }, Color.White, style = Stroke(w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(roundedPath(listOf(Offset(w * 0.5f, w * 0.6f), Offset(w * 0.77f, w * 0.93f), Offset(w * 0.23f, w * 0.93f)), radius = w * 0.09f, closed = true), Color.White)
}

/** The dial on the playback speed button. */
private fun DrawScope.gauge() {
    val w = size.width
    drawCircle(Color.White, w * 0.45f, style = Stroke(w * 0.085f))
    for (i in 0..6) {
        val a = Math.toRadians(150.0 + i * 40.0)
        drawCircle(Color.White, w * 0.035f, Offset(center.x + w * 0.28f * cos(a).toFloat(), center.y + w * 0.28f * sin(a).toFloat()))
    }
    drawLine(Color.White, center, Offset(w * 0.33f, w * 0.31f), w * 0.085f, StrokeCap.Round)
    drawCircle(Color.White, w * 0.08f)
}

/** A speaker whose three waves light up with the volume. */
private fun DrawScope.speaker(level: Float) {
    val w = size.width
    val h = size.height
    drawPath(
        roundedPath(
            listOf(Offset(0f, h * 0.34f), Offset(w * 0.16f, h * 0.34f), Offset(w * 0.38f, h * 0.12f),
            Offset(w * 0.38f, h * 0.88f), Offset(w * 0.16f, h * 0.66f), Offset(0f, h * 0.66f)),
            radius = w * 0.08f, closed = true
        ),
        Color.White
    )
    for (i in 0..2) {
        val r = w * (0.17f + 0.2f * i)
        drawArc(
            Color.White.copy(alpha = if (level > i / 3f + 0.001f) 1f else 0.35f), -44f, 88f, false,
            Offset(w * 0.36f - r, h / 2 - r), Size(r * 2, r * 2), style = Stroke(w * 0.07f, cap = StrokeCap.Round)
        )
    }
}

/** Safari's full screen video player: glass buttons, volume, a scrubber, speed and Picture in Picture. */
@Composable
fun VideoControls(
    evaluate: (String, (String?) -> Unit) -> Unit,
    onClose: () -> Unit,
    onPictureInPicture: () -> Unit,
    castList: @Composable (Modifier) -> Unit,
    onState: (VideoState?) -> Unit = {},
    zoomed: Boolean = false,
    onZoom: (Boolean) -> Unit = {}
) {
    val audio = LocalContext.current.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val loudest = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var state by remember { mutableStateOf<VideoState?>(null) }
    var shown by remember { mutableStateOf(true) }
    var touched by remember { mutableIntStateOf(0) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubTo by remember { mutableFloatStateOf(0f) }
    var speeds by remember { mutableStateOf(false) }
    var turning by remember { mutableStateOf(false) }
    var menuUp by remember { mutableStateOf(false) }
    // What the last pinch did, said for a moment as YouTube says it
    var said by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(said) {
        if (said != null) {
            delay(1200)
            said = null
        }
    }
    val zoomTo by rememberUpdatedState<(Boolean) -> Unit> {
        onZoom(it)
        said = it
    }
    var tvs by remember { mutableStateOf(false) }
    var volume by remember { mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / loudest) }

    LaunchedEffect(Unit) {
        while (true) {
            evaluate(VideoScripts.STATE) {
                state = VideoScripts.parse(it)
                onState(state)
            }
            // The side buttons change it too
            if (!turning) volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / loudest
            delay(300)
        }
    }
    val video = state ?: return
    val latest by rememberUpdatedState(video)
    LaunchedEffect(volume < 1f && video.boost > 1f) {
        if (volume < 1f && latest.boost > 1f) evaluate(VideoScripts.boost(1f)) {}
    }
    fun run(action: String) {
        touched++
        evaluate(VideoScripts.command(action)) {}
    }
    LaunchedEffect(shown, touched, video.paused, scrubbing, speeds, turning, tvs) {
        if (shown && !video.paused && !scrubbing && !speeds && !turning && !tvs) {
            delay(3200)
            shown = false
        }
    }
    // While scrubbing only the scrubber stays
    val others by animateFloatAsState(if (scrubbing) 0f else 1f, tween(150), label = "others")

    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            // Spread two fingers to fill the screen, pinch to see the whole picture again
            awaitEachGesture {
                var zoom = 1f
                var done = false
                awaitFirstDown(requireUnconsumed = false)
                do {
                    val event = awaitPointerEvent()
                    if (event.changes.count { it.pressed } >= 2) {
                        zoom *= event.calculateZoom()
                        event.changes.forEach { it.consume() }
                        if (!done && (zoom > 1.15f || zoom < 0.87f)) {
                            done = true
                            zoomTo(zoom > 1f)
                        }
                    }
                } while (event.changes.any { it.pressed })
            }
        }.pointerInput(Unit) {
            // Tap shows or hides; double tap on a side skips
            detectTapGestures(
                onTap = { if (tvs) tvs = false else if (speeds) speeds = false else shown = !shown },
                onDoubleTap = { at -> run("v.currentTime+=${if (at.x < size.width / 2) -10 else 10};") }
            )
        }
    ) {
        said?.let { filled ->
            PlayerGlass(Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 70.dp)) {
                Text(
                    if (filled) "Zoomed to Fill" else "Original",
                    color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
        }
        AnimatedVisibility(shown, enter = fadeIn(tween(150)), exit = fadeOut(tween(150))) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = others }.background(Color(0x66000000)))
                Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 20.dp)) {
                    Row(
                        Modifier.align(Alignment.TopStart).graphicsLayer { alpha = others },
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlassButton(Button, onClose) { Icon(15.dp) { close() } }
                        GlassButton(Button, onPictureInPicture) { Icon(21.dp) { pip() } }
                        GlassButton(Button, { tvs = !tvs; speeds = false; touched++ }) { Icon(21.dp) { airplay() } }
                    }
                    VolumeBar(
                        // Past full, the rest is the video's own boost
                        level = if (video.muted) 0f else if (volume >= 1f) video.boost else volume,
                        modifier = Modifier.align(Alignment.TopEnd).graphicsLayer { alpha = others },
                        turning = turning,
                        most = if (video.noBoost) 1f else 2f,
                        onTurn = { turning = it },
                        onChange = { to ->
                            volume = to.coerceAtMost(1f)
                            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (volume * loudest).roundToInt(), 0)
                            val boost = to.coerceAtLeast(1f)
                            if (boost != latest.boost) {
                                state = latest.copy(boost = boost)
                                evaluate(VideoScripts.boost(boost)) {}
                                touched++
                            }
                            if (video.muted && to > 0f) run("v.muted=false;")
                        },
                        onSpeaker = { run("v.muted=!v.muted;") }
                    )
                    Row(
                        Modifier.align(Alignment.Center).graphicsLayer { alpha = others },
                        horizontalArrangement = Arrangement.spacedBy(62.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SkipControl(false) { run("v.currentTime-=10;") }
                        GlassButton(PlayButton, { run("if(v.paused)v.play();else v.pause();") }, grow = 0.16f) {
                            AnimatedContent(
                                video.paused,
                                transitionSpec = {
                                    (fadeIn(tween(130, delayMillis = 90)) + scaleIn(spring(dampingRatio = 0.6f, stiffness = 500f), initialScale = 0.25f)) togetherWith
                                        (fadeOut(tween(110)) + scaleOut(tween(110), targetScale = 0.25f))
                                },
                                label = "playPause"
                            ) { paused -> Icon(34.dp) { if (paused) play() else pause() } }
                        }
                        SkipControl(true) { run("v.currentTime+=10;") }
                    }
                    // While the menu is up, its drop stands in for the button
                    GlassButton(
                        Button, { speeds = true; tvs = false; touched++ },
                        Modifier.align(Alignment.BottomEnd).padding(bottom = BarHeight + 12.dp).size(Button)
                            .graphicsLayer { alpha = if (speeds || menuUp) 0f else others }
                    ) { Icon(19.dp) { gauge() } }
                    Scrubber(
                        time = if (scrubbing) scrubTo else video.time,
                        duration = video.duration,
                        scrubbing = scrubbing,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        onStart = { scrubbing = true; scrubTo = latest.time },
                        onMove = { fraction ->
                            val total = latest.duration.coerceAtLeast(0.01f)
                            scrubTo = (scrubTo + fraction * total).coerceIn(0f, total)
                        },
                        onEnd = { seek ->
                            // A live stream has no length to seek in: it would jump to the start
                            if (seek && latest.duration > 0f) run("v.currentTime=$scrubTo;")
                            scrubbing = false
                        }
                    )
                    // A touch outside closes the menu as it lands, not after waiting to see if it is a double tap
                    if (speeds) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onPress = { speeds = false }) })
                    // Under the buttons, lined up with the one that opened it
                    if (tvs) castList(Modifier.align(Alignment.TopStart).padding(top = Button + 10.dp, start = Button + 12.dp))
                    SpeedMenu(
                        open = speeds,
                        rate = video.rate,
                        button = DpOffset(Button / 2, BarHeight + 12.dp + Button / 2),
                        onUp = { menuUp = it },
                        onPick = { run("v.playbackRate=$it;"); speeds = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun SkipControl(forward: Boolean, onClick: () -> Unit) {
    GlassButton(SkipButton, onClick) {
        Box(contentAlignment = Alignment.Center) {
            Icon(27.dp) { skip(forward) }
            Text("10", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun VolumeBar(
    level: Float,
    modifier: Modifier,
    turning: Boolean,
    most: Float,
    onTurn: (Boolean) -> Unit,
    onChange: (Float) -> Unit,
    onSpeaker: () -> Unit
) {
    val latest by rememberUpdatedState(level)
    val top by rememberUpdatedState(most)
    val change by rememberUpdatedState(onChange)
    val turn by rememberUpdatedState(onTurn)
    val lift by animateFloatAsState(if (turning) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 420f), label = "volume")
    PlayerGlass(
        modifier
            .width(189.dp).height(Button)
            .graphicsLayer { scaleX = 1f + 0.06f * lift; scaleY = 1f + 0.08f * lift }
            .pointerInput(Unit) { detectTapGestures { } }
            .pointerInput(Unit) {
                var at = 0f
                detectHorizontalDragGestures(
                    onDragStart = { at = latest; turn(true) },
                    onDragEnd = { turn(false) },
                    onDragCancel = { turn(false) }
                ) { touch, amount ->
                    touch.consume()
                    at = (at + amount / 130.dp.toPx()).coerceIn(0f, top)
                    change(at)
                }
            },
        glow = 0.3f * lift.coerceIn(0f, 1f)
    ) {
    Row(
        Modifier.matchParentSize()
            .padding(start = 13.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // A full bar is 100%, as on iOS; past it the bar fills again in orange, as VLC marks its boost
        Canvas(Modifier.weight(1f).height(8.dp)) {
            track(level.coerceAtMost(1f))
            if (level > 1.005f) drawRoundRect(Boosted, size = Size(size.width * (level - 1f).coerceAtMost(1f), size.height), cornerRadius = CornerRadius(size.height / 2))
        }
        if (level > 1.005f) Text("${(level * 100).roundToInt()}%", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
        Box(
            Modifier.padding(start = 6.dp).size(30.dp).clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = IosIndication.OnVideo, onClick = onSpeaker
            ),
            contentAlignment = Alignment.Center
        ) { Icon(20.dp) { speaker(level) } }
    }
    }
}

private fun DrawScope.track(fraction: Float) {
    val round = CornerRadius(size.height / 2)
    drawRoundRect(Color(0x55FFFFFF), size = size, cornerRadius = round)
    clipRect(right = size.width * fraction.coerceIn(0f, 1f)) { drawRoundRect(Color(0xF2FFFFFF), size = size, cornerRadius = round) }
}

@Composable
private fun Scrubber(
    time: Float,
    duration: Float,
    scrubbing: Boolean,
    modifier: Modifier,
    onStart: () -> Unit,
    onMove: (Float) -> Unit,
    onEnd: (seek: Boolean) -> Unit
) {
    val start by rememberUpdatedState(onStart)
    val move by rememberUpdatedState(onMove)
    val end by rememberUpdatedState(onEnd)
    val lift by animateFloatAsState(if (scrubbing) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "scrub")
    val label = Color.White.copy(alpha = if (scrubbing) 1f else 0.6f)
    PlayerGlass(
        modifier
            .fillMaxWidth().height(BarHeight)
            .graphicsLayer { scaleX = 1f + 0.012f * lift; scaleY = 1f + 0.05f * lift }
            .pointerInput(Unit) { detectTapGestures { } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { start() },
                    onDragEnd = { end(true) },
                    onDragCancel = { end(false) }
                ) { touch, amount ->
                    touch.consume()
                    move(amount / size.width)
                }
            },
        glow = 0.45f * lift.coerceIn(0f, 1f)
    ) {
    Row(
        Modifier.matchParentSize()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(VideoScripts.clock(time), color = label, fontSize = 12.sp)
        Canvas(Modifier.weight(1f).height(6.dp)) { track(time / duration.coerceAtLeast(0.01f)) }
        Text(if (duration > 0f) "\u2212" + VideoScripts.clock(duration - time) else "LIVE", color = label, fontSize = 12.sp)
    }
    }
}

/**
 * One frame of the Playback Speed drop, at [at] sixtieths of a second. Every length is in points from
 * the centre of the speed button: a round-cornered body and, for a drop with a tail, the small circle
 * the tail ends in ([tipRadius] 0 for none). [white] lights the glass, [fill] is how much of it from the
 * tail up is still lit, [content] and [blur] belong to the rows and [icon] to the button's gauge.
 */
internal data class Drop(
    val at: Float, val x: Float, val y: Float, val width: Float, val height: Float, val corner: Float,
    val tipX: Float = x, val tipY: Float = y, val tipRadius: Float = 0f,
    val white: Float = 0f, val fill: Float = 1f, val content: Float = 0f, val blur: Float = 10f, val icon: Float = 0f
)

/** Both runs are measured frame by frame from a screen recording of iOS 27 Safari. */
internal object SpeedDrop {
    private fun dot(at: Float, size: Float, white: Float, icon: Float = 0f) =
        Drop(at, 0f, 0f, size, size, size / 2, white = white, icon = icon)

    private fun round(at: Float, x: Float, y: Float, size: Float, tipX: Float, tipY: Float, tip: Float, white: Float = 0f, fill: Float = 1f, content: Float = 0f, icon: Float = 0f) =
        Drop(at, x, y, size, size, size / 2, tipX, tipY, tip, white, fill, content, icon = icon)

    /** The button lights and swells, shrinks to a bright drop, lifts off, rounds out and squares off. */
    val open = listOf(
        dot(0f, 43f, 0.65f, icon = 1f),
        dot(2f, 46f, 0.85f, icon = 0.4f),
        dot(3f, 49f, 1f),
        dot(5f, 54f, 1f),
        dot(7f, 57f, 1f),
        Drop(8f, -1f, 0f, 52f, 52f, 17f, white = 1f),
        Drop(9f, -4f, -6f, 44f, 47f, 22f, white = 1f),
        round(10f, -20f, -33f, 62f, 2f, 1f, 8f, white = 1f, fill = 0.55f),
        round(11f, -21f, -34f, 63f, 2f, 1f, 8f, white = 1f, fill = 0.55f),
        round(12f, -34f, -57f, 90f, 1f, -6f, 8f, white = 1f, fill = 0.22f),
        round(13f, -45f, -77f, 120f, -5f, -21f, 9f, fill = 0f, content = 0.1f),
        round(15f, -65f, -101f, 170f, -12f, -26f, 10f, content = 0.22f),
        round(16f, -72f, -108f, 188f, -19f, -36f, 8f, content = 0.4f),
        Drop(17f, -83f, -108f, 216f, 215f, 80f, content = 0.85f, blur = 3f),
        Drop(19f, -86f, -106f, 227f, 224f, 62f, content = 0.92f, blur = 1.5f),
        Drop(21f, -89f, -99f, 237f, 232f, 46f, content = 1f, blur = 0f),
        Drop(26f, -89f, -93f, 235f, 232f, 36f, content = 1f, blur = 0f),
        Drop(32f, -88f, -89f, 233f, 230f, 34f, content = 1f, blur = 0f)
    )

    /** It lifts a little, lets its rows go, and pours back down its tail into the button. */
    val close = listOf(
        Drop(0f, -88f, -89f, 233f, 230f, 34f, content = 1f, blur = 0f),
        Drop(1f, -90f, -99f, 232f, 230f, 36f, content = 1f, blur = 0f),
        Drop(2f, -88f, -115f, 224f, 221f, 50f, content = 0.9f, blur = 1f),
        Drop(3f, -82f, -124f, 209f, 208f, 66f, content = 0.5f, blur = 6f),
        Drop(4f, -80f, -124f, 208f, 207f, 70f, content = 0.4f, blur = 7f),
        round(5f, -74f, -122f, 191f, -16f, -34f, 9f, content = 0.12f),
        round(7f, -58f, -102f, 152f, -6f, -18f, 9f),
        round(9f, -43f, -73f, 113f, 0f, -4f, 9f),
        round(10f, -36f, -57f, 95f, 1f, 0f, 10f),
        round(11f, -30f, -53f, 78f, 0f, 0f, 16f, icon = 0.35f),
        round(13f, -18f, -33f, 54f, 0f, 0f, 18f, icon = 0.7f),
        round(15f, -9f, -17f, 42f, 0f, 0f, 20f, icon = 1f),
        round(19f, 0f, 0f, 42f, 0f, 0f, 21f, icon = 1f)
    )

    /** The shape at [at], between the two measured frames around it. */
    fun at(run: List<Drop>, at: Float): Drop {
        val next = run.indexOfFirst { it.at >= at }
        if (next == 0) return run.first()
        if (next < 0) return run.last()
        val a = run[next - 1]
        val b = run[next]
        val t = (at - a.at) / (b.at - a.at)
        fun mix(from: Float, to: Float) = from + (to - from) * t
        return Drop(
            at, mix(a.x, b.x), mix(a.y, b.y), mix(a.width, b.width), mix(a.height, b.height), mix(a.corner, b.corner),
            mix(a.tipX, b.tipX), mix(a.tipY, b.tipY), mix(a.tipRadius, b.tipRadius),
            mix(a.white, b.white), mix(a.fill, b.fill), mix(a.content, b.content), mix(a.blur, b.blur), mix(a.icon, b.icon)
        )
    }
}

/** The rectangle a frame's outline fills: its body and the end of its tail. */
private fun Drop.bounds(): Rect {
    val body = Rect(x - width / 2, y - height / 2, x + width / 2, y + height / 2)
    if (tipRadius <= 0.5f) return body
    return Rect(
        minOf(body.left, tipX - tipRadius), minOf(body.top, tipY - tipRadius),
        maxOf(body.right, tipX + tipRadius), maxOf(body.bottom, tipY + tipRadius)
    )
}

/** Body and tail end joined by the two lines that touch both, which makes the teardrop. */
private fun Drop.shape(): Shape {
    if (tipRadius <= 0.5f) return RoundedCornerShape(corner.dp)
    val box = bounds()
    return GenericShape { size, _ ->
        val px = size.width / box.width
        val centre = Offset((x - box.left) * px, (y - box.top) * px)
        val end = Offset((tipX - box.left) * px, (tipY - box.top) * px)
        val big = minOf(width, height) / 2 * px
        val small = tipRadius * px
        var outline = Path().apply {
            addRoundRect(RoundRect(Rect(centre.x - width / 2 * px, centre.y - height / 2 * px, centre.x + width / 2 * px, centre.y + height / 2 * px), CornerRadius(corner * px)))
        }
        fun add(part: Path) { outline = Path.combine(PathOperation.Union, outline, part) }
        add(Path().apply { addOval(Rect(end, small)) })
        val apart = (end - centre).getDistance()
        if (apart > big - small) {
            val along = atan2(end.y - centre.y, end.x - centre.x)
            val open = acos(((big - small) / apart).coerceIn(-1f, 1f))
            fun on(c: Offset, r: Float, angle: Float) = Offset(c.x + r * cos(angle), c.y + r * sin(angle))
            add(Path().apply {
                val a = on(centre, big, along - open)
                val b = on(end, small, along - open)
                val c = on(end, small, along + open)
                val d = on(centre, big, along + open)
                moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
            })
        }
        addPath(outline)
    }
}

/**
 * Playback Speed, poured out of its button as one drop of glass and poured back into it. It fills the
 * controls and places itself from the button's centre, [button] in from the bottom end.
 */
@Composable
private fun SpeedMenu(open: Boolean, rate: Float, button: DpOffset, onUp: (Boolean) -> Unit, onPick: (Float) -> Unit) {
    val clock = remember { Animatable(0f) }
    var run by remember { mutableStateOf<List<Drop>?>(null) }
    LaunchedEffect(open) {
        val next = if (open) SpeedDrop.open else if (run != null) SpeedDrop.close else return@LaunchedEffect
        clock.snapTo(0f)
        run = next
        onUp(true)
        val end = next.last().at
        clock.animateTo(end, tween((end * 1000 / 60).toInt(), easing = LinearEasing))
        if (!open) {
            run = null
            onUp(false)
        }
    }
    val frame = SpeedDrop.at(run ?: return, clock.value)
    val box = frame.bounds()
    val shape = frame.shape()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val x = maxWidth - button.x
        val y = maxHeight - button.y
        // The pop-ups' glass and tint
        LiquidGlassSurface(
            modifier = Modifier.offset(x + box.left.dp, y + box.top.dp)
                .requiredSize(box.width.dp, box.height.dp)
                // Taps on the glass stay in the menu
                .pointerInput(Unit) { detectTapGestures { } },
            shape = shape,
            elevation = 32.dp,
            tintColor = SafariTheme.colors.popupTint,
            cornerRadiusDp = frame.corner,
            popupBlur = true
        ) {
            if (frame.white > 0.01f) {
                val edge = 1f - frame.fill
                val lit = Lit.copy(alpha = frame.white)
                Box(
                    Modifier.matchParentSize().background(
                        if (frame.fill >= 0.99f) SolidColor(lit)
                        else Brush.linearGradient((edge - 0.05f) to Color.Transparent, (edge + 0.05f) to lit)
                    )
                )
            }
            // The rows stay where the open menu has them, and the glass uncovers them
            if (frame.content > 0.01f) {
                Column(
                    Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
                        .offset((-204.5f - box.left).dp, (-204f - box.top + (frame.y + 89f) / 4f).dp)
                        .requiredSize(MenuWidth, MenuHeight)
                        .graphicsLayer { alpha = frame.content }.blur(frame.blur.dp)
                        .padding(top = 14.dp)
                ) {
                    Text("Playback Speed", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, modifier = Modifier.padding(start = 39.dp).height(28.dp))
                    Speeds.forEach { speed ->
                        Row(
                            Modifier.fillMaxWidth().height(36.dp).clickable(enabled = open) { onPick(speed) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.width(39.dp).padding(start = 18.dp)) {
                                if (rate == speed) Text("\u2713", color = Color.White, fontSize = 15.sp)
                            }
                            Text("${if (speed % 1f == 0f) speed.toInt() else speed}\u00d7", color = Color.White, fontSize = 16.sp)
                        }
                    }
                }
            }
        }
        if (frame.icon > 0.01f) {
            Box(Modifier.offset(x - 9.5.dp, y - 9.5.dp).graphicsLayer { alpha = frame.icon }) { Icon(19.dp) { gauge() } }
        }
    }
}
