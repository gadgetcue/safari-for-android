package com.ios.safari.ui.components

import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.viewinterop.AndroidView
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
    val width: Int = 0, val height: Int = 0
)

object VideoScripts {
    private const val FIND =
        "var f=document.fullscreenElement||document.webkitFullscreenElement;" +
            "var v=f&&(f.tagName==='VIDEO'?f:f.querySelector('video'));"

    /** Null when the video is in a frame from another site, which only its own controls can reach. */
    const val STATE = "(function(){$FIND if(!v)return null;" +
        "if(v.controls){v.controls=false;v.dataset.safariControls='1';}" +
        "return JSON.stringify({t:v.currentTime,d:isFinite(v.duration)?v.duration:0,p:v.paused,m:v.muted,r:v.playbackRate,w:v.videoWidth,h:v.videoHeight});})()"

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

    fun command(action: String) = "(function(){$FIND if(!v)return;$action})()"

    fun parse(result: String?): VideoState? = runCatching {
        val text = org.json.JSONTokener(result ?: return null).nextValue() as? String ?: return null
        val o = JSONObject(text)
        VideoState(o.getDouble("t").toFloat(), o.getDouble("d").toFloat(), o.getBoolean("p"), o.getBoolean("m"), o.getDouble("r").toFloat(), o.optInt("w"), o.optInt("h"))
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
private fun PlayerGlass(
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
            Modifier.matchParentSize().clickable(interactionSource = source, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center
        ) { content() }
    }
}

@Composable
private fun Icon(size: Dp, draw: DrawScope.() -> Unit) = Canvas(Modifier.size(size), onDraw = draw)

private fun DrawScope.play() {
    val path = Path().apply {
        moveTo(size.width * 0.2f, size.height * 0.08f)
        lineTo(size.width * 0.94f, size.height / 2)
        lineTo(size.width * 0.2f, size.height * 0.92f)
        close()
    }
    drawPath(path, Color.White)
    // Rounds the corners off
    drawPath(path, Color.White, style = Stroke(size.width * 0.12f, join = StrokeJoin.Round))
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
    drawPath(Path().apply {
        moveTo(base + way * size.width * 0.23f, 0f)
        lineTo(base, -size.height * 0.16f)
        lineTo(base, size.height * 0.16f)
        close()
    }, Color.White)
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
    drawPath(Path().apply { moveTo(w * 0.42f, w * 0.33f); lineTo(w * 0.42f, w * 0.5f); lineTo(w * 0.25f, w * 0.5f) }, Color.White, style = line)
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
    drawPath(Path().apply { moveTo(w * 0.5f, w * 0.62f); lineTo(w * 0.73f, w * 0.92f); lineTo(w * 0.27f, w * 0.92f); close() }, Color.White)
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
    drawPath(Path().apply {
        moveTo(0f, h * 0.34f); lineTo(w * 0.16f, h * 0.34f); lineTo(w * 0.38f, h * 0.12f)
        lineTo(w * 0.38f, h * 0.88f); lineTo(w * 0.16f, h * 0.66f); lineTo(0f, h * 0.66f); close()
    }, Color.White)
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
    onCast: () -> Unit,
    onState: (VideoState?) -> Unit = {}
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
    fun run(action: String) {
        touched++
        evaluate(VideoScripts.command(action)) {}
    }
    LaunchedEffect(shown, touched, video.paused, scrubbing, speeds, turning) {
        if (shown && !video.paused && !scrubbing && !speeds && !turning) {
            delay(3200)
            shown = false
        }
    }
    // While scrubbing only the scrubber stays
    val others by animateFloatAsState(if (scrubbing) 0f else 1f, tween(150), label = "others")

    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            // Tap shows or hides; double tap on a side skips
            detectTapGestures(
                onTap = { if (speeds) speeds = false else shown = !shown },
                onDoubleTap = { at -> run("v.currentTime+=${if (at.x < size.width / 2) -10 else 10};") }
            )
        }
    ) {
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
                        GlassButton(Button, onCast) { Icon(21.dp) { airplay() } }
                    }
                    VolumeBar(
                        level = if (video.muted) 0f else volume,
                        modifier = Modifier.align(Alignment.TopEnd).graphicsLayer { alpha = others },
                        turning = turning,
                        onTurn = { turning = it },
                        onChange = { to ->
                            volume = to
                            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (to * loudest).roundToInt(), 0)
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
                    // The menu takes the button's place while it is open
                    if (!speeds) {
                        GlassButton(
                            Button, { speeds = true; touched++ },
                            Modifier.align(Alignment.BottomEnd).padding(bottom = BarHeight + 12.dp).size(Button)
                                .graphicsLayer { alpha = others }
                        ) { Icon(19.dp) { gauge() } }
                    }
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
                            if (seek) run("v.currentTime=$scrubTo;")
                            scrubbing = false
                        }
                    )
                    SpeedMenu(
                        open = speeds,
                        rate = video.rate,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = BarHeight + 6.dp),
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
    onTurn: (Boolean) -> Unit,
    onChange: (Float) -> Unit,
    onSpeaker: () -> Unit
) {
    val latest by rememberUpdatedState(level)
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
                    at = (at + amount / 130.dp.toPx()).coerceIn(0f, 1f)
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
        Canvas(Modifier.weight(1f).height(8.dp)) { track(level) }
        Box(
            Modifier.padding(start = 6.dp).size(30.dp).clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onSpeaker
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
 * Playback Speed, poured out of its button as one drop of glass: the drop swells and rounds out into
 * the menu, still tied to the button by its tail, and runs back the same way.
 */
@Composable
private fun SpeedMenu(open: Boolean, rate: Float, modifier: Modifier, onPick: (Float) -> Unit) {
    val grown = remember { Animatable(0f) }
    LaunchedEffect(open) {
        if (open) grown.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 240f))
        else grown.animateTo(0f, tween(260))
    }
    val p = grown.value
    if (!open && p < 0.01f) return
    val focus = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
    // The button sits this far in from the menu's right edge and below its bottom
    val inset = 6.dp
    val drop = remember { DropShape() }
    Box(
        modifier.padding(end = 0.dp).graphicsLayer { translationX = inset.toPx() }
            .size(MenuWidth, MenuHeight)
    ) {
        // The pop-ups' glass and tint. Open, it is a plain rounded shape, so the lens bends at its corners
        LiquidGlassSurface(
            modifier = Modifier.fillMaxSize()
                // Taps on the glass stay in the menu
                .pointerInput(Unit) { detectTapGestures { } },
            shape = if (p > 0.985f && p < 1.015f) RoundedCornerShape(34.dp) else drop.at(p),
            elevation = 32.dp,
            tintColor = SafariTheme.colors.popupTint,
            cornerRadiusDp = 34f,
            popupBlur = true
        ) {}
        Column(
            Modifier.fillMaxSize().graphicsLayer { alpha = focus }.blur(((1f - focus) * 8f).dp)
                .padding(vertical = 14.dp)
        ) {
            Text("Playback Speed", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, modifier = Modifier.padding(start = 38.dp, bottom = 6.dp))
            Speeds.forEach { speed ->
                Row(
                    Modifier.fillMaxWidth().height(35.dp).clickable(enabled = open) { onPick(speed) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.width(38.dp), contentAlignment = Alignment.Center) {
                        if (rate == speed) Text("\u2713", color = Color.White, fontSize = 15.sp)
                    }
                    Text("${if (speed % 1f == 0f) speed.toInt() else speed}\u00d7", color = Color.White, fontSize = 16.sp)
                }
            }
        }
    }
}

/** The menu's outline part way between its button (0) and the open menu (1). */
private class DropShape {
    fun at(p: Float): Shape = GenericShape { size, _ ->
        val d = size.width / MenuWidth.value
        val button = 42f * d
        val buttonCentre = Offset(size.width - 6f * d - button / 2, size.height + 6f * d - button / 2)
        fun mix(a: Float, b: Float) = a + (b - a) * p
        val w = mix(button, size.width)
        val h = mix(button, size.height)
        val cx = mix(buttonCentre.x, size.width / 2)
        val cy = mix(buttonCentre.y, size.height / 2)
        // A round drop at first, squaring off as it fills out
        val corner = minOf(w, h) / 2 * (1f - p * p).coerceAtLeast(0f) + 34f * d * (p * p).coerceAtMost(1f)
        val body = Path().apply {
            addRoundRect(RoundRect(Rect(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2), CornerRadius(corner)))
        }
        if (p > 0.05f && p < 0.75f) {
            // The tail that still reaches the button
            val r = button * 0.5f * (1f - p)
            val tail = Path().apply {
                moveTo(buttonCentre.x - r, buttonCentre.y)
                quadraticTo(cx - w * 0.2f, cy + h * 0.3f, cx - w * 0.35f, cy)
                lineTo(cx + w * 0.4f, cy)
                quadraticTo(cx + w * 0.3f, cy + h * 0.4f, buttonCentre.x + r, buttonCentre.y)
                close()
                addOval(Rect(buttonCentre, r))
            }
            addPath(Path.combine(PathOperation.Union, body, tail))
        } else addPath(body)
    }
}
