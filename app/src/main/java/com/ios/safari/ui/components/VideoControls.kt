package com.ios.safari.ui.components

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
data class VideoState(val time: Float, val duration: Float, val paused: Boolean, val muted: Boolean, val rate: Float)

object VideoScripts {
    private const val FIND =
        "var f=document.fullscreenElement||document.webkitFullscreenElement;" +
            "var v=f&&(f.tagName==='VIDEO'?f:f.querySelector('video'));"

    /** Null when the video is in a frame from another site, which only its own controls can reach. */
    const val STATE = "(function(){$FIND if(!v)return null;" +
        "if(v.controls){v.controls=false;v.dataset.safariControls='1';}" +
        "return JSON.stringify({t:v.currentTime,d:isFinite(v.duration)?v.duration:0,p:v.paused,m:v.muted,r:v.playbackRate});})()"

    const val RESTORE = "(function(){var v=document.querySelector('video[data-safari-controls]');" +
        "if(v){v.controls=true;delete v.dataset.safariControls;}})()"

    fun command(action: String) = "(function(){$FIND if(!v)return;$action})()"

    fun parse(result: String?): VideoState? = runCatching {
        val text = org.json.JSONTokener(result ?: return null).nextValue() as? String ?: return null
        val o = JSONObject(text)
        VideoState(o.getDouble("t").toFloat(), o.getDouble("d").toFloat(), o.getBoolean("p"), o.getBoolean("m"), o.getDouble("r").toFloat())
    }.getOrNull()

    fun clock(seconds: Float): String {
        val s = seconds.toInt().coerceAtLeast(0)
        val h = s / 3600
        val rest = "%02d".format(s % 60)
        return if (h > 0) "$h:%02d:$rest".format(s / 60 % 60) else "${s / 60}:$rest"
    }
}

private val Glass = Color(0x66202024)
private val Speeds = listOf(0.5f, 1f, 1.25f, 1.5f, 2f)

@Composable
private fun RoundButton(size: Dp, onClick: () -> Unit, icon: DrawScope.() -> Unit) {
    Box(
        Modifier.liquidPress(grow = 1.12f).size(size).clip(CircleShape).background(Glass).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Canvas(Modifier.size(size * 0.46f), onDraw = icon) }
}

private fun DrawScope.play() = drawPath(Path().apply {
    moveTo(size.width * 0.16f, 0f); lineTo(size.width, size.height / 2); lineTo(size.width * 0.16f, size.height); close()
}, Color.White)

private fun DrawScope.pause() {
    val bar = Size(size.width * 0.26f, size.height * 0.92f)
    listOf(0.16f, 0.58f).forEach { drawRoundRect(Color.White, Offset(size.width * it, size.height * 0.04f), bar, CornerRadius(bar.width * 0.3f)) }
}

/** The circular arrow of the 10 second skips. */
private fun DrawScope.skip(forward: Boolean) {
    val stroke = Stroke(size.width * 0.09f, cap = StrokeCap.Round)
    drawArc(Color.White, if (forward) -60f else -120f, if (forward) 300f else -300f, false, style = stroke)
    val tipX = if (forward) size.width * 0.75f else size.width * 0.25f
    val way = if (forward) 1f else -1f
    drawPath(Path().apply {
        moveTo(tipX + way * size.width * 0.16f, size.height * 0.07f)
        lineTo(tipX - way * size.width * 0.1f, -size.height * 0.1f)
        lineTo(tipX - way * size.width * 0.1f, size.height * 0.24f)
        close()
    }, Color.White)
}

private fun DrawScope.close() {
    val w = size.width * 0.11f
    drawLine(Color.White, Offset(size.width * 0.15f, size.height * 0.15f), Offset(size.width * 0.85f, size.height * 0.85f), w, StrokeCap.Round)
    drawLine(Color.White, Offset(size.width * 0.85f, size.height * 0.15f), Offset(size.width * 0.15f, size.height * 0.85f), w, StrokeCap.Round)
}

private fun DrawScope.pip() {
    drawRoundRect(Color.White, Offset(0f, size.height * 0.12f), Size(size.width, size.height * 0.76f), CornerRadius(size.width * 0.14f), style = Stroke(size.width * 0.09f))
    drawRoundRect(Color.White, Offset(size.width * 0.48f, size.height * 0.47f), Size(size.width * 0.38f, size.height * 0.28f), CornerRadius(size.width * 0.06f))
}

private fun DrawScope.speaker(muted: Boolean) {
    drawPath(Path().apply {
        moveTo(0f, size.height * 0.34f); lineTo(size.width * 0.22f, size.height * 0.34f); lineTo(size.width * 0.5f, size.height * 0.08f)
        lineTo(size.width * 0.5f, size.height * 0.92f); lineTo(size.width * 0.22f, size.height * 0.66f); lineTo(0f, size.height * 0.66f); close()
    }, Color.White)
    val w = size.width * 0.09f
    if (muted) {
        drawLine(Color.White, Offset(size.width * 0.65f, size.height * 0.34f), Offset(size.width, size.height * 0.66f), w, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width, size.height * 0.34f), Offset(size.width * 0.65f, size.height * 0.66f), w, StrokeCap.Round)
    } else {
        listOf(0.2f, 0.4f).forEach {
            drawArc(Color.White, -45f, 90f, false, Offset(size.width * (0.55f - it), size.height * (0.5f - it)), Size(size.width * it * 2, size.height * it * 2), style = Stroke(w, cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.rotate() {
    val stroke = Stroke(size.width * 0.09f, cap = StrokeCap.Round)
    drawRoundRect(Color.White, Offset(size.width * 0.3f, size.height * 0.3f), Size(size.width * 0.4f, size.height * 0.4f), CornerRadius(size.width * 0.08f), style = stroke)
    drawArc(Color.White, 200f, 110f, false, style = stroke)
    drawArc(Color.White, 20f, 110f, false, style = stroke)
}

/** Safari's full screen video player: glass buttons, a scrubber, speed and Picture in Picture. */
@Composable
fun VideoControls(
    evaluate: (String, (String?) -> Unit) -> Unit,
    onClose: () -> Unit,
    onPictureInPicture: () -> Unit,
    onRotate: () -> Unit
) {
    var state by remember { mutableStateOf<VideoState?>(null) }
    var shown by remember { mutableStateOf(true) }
    var touched by remember { mutableIntStateOf(0) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubTo by remember { mutableFloatStateOf(0f) }
    var speeds by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            evaluate(VideoScripts.STATE) { state = VideoScripts.parse(it) }
            delay(300)
        }
    }
    val video = state ?: return
    val latest by rememberUpdatedState(video)
    fun run(action: String) {
        touched++
        evaluate(VideoScripts.command(action)) {}
    }
    LaunchedEffect(shown, touched, video.paused, scrubbing, speeds) {
        if (shown && !video.paused && !scrubbing && !speeds) {
            delay(3200)
            shown = false
        }
    }

    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            // Tap shows or hides; double tap on a side skips
            detectTapGestures(
                onTap = { shown = !shown; speeds = false },
                onDoubleTap = { at -> run("v.currentTime+=${if (at.x < size.width / 2) -10 else 10};") }
            )
        }
    ) {
        AnimatedVisibility(shown, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color(0x40000000)).safeDrawingPadding().padding(16.dp)) {
                Row(Modifier.align(Alignment.TopStart), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RoundButton(46.dp, onClose) { close() }
                    RoundButton(46.dp, onPictureInPicture) { pip() }
                    RoundButton(46.dp, onRotate) { rotate() }
                }
                Box(Modifier.align(Alignment.TopEnd)) {
                    RoundButton(46.dp, { run("v.muted=!v.muted;") }) { speaker(video.muted) }
                }
                Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(34.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(contentAlignment = Alignment.Center) {
                        RoundButton(58.dp, { run("v.currentTime-=10;") }) { skip(false) }
                        Text("10", color = Color.White, fontSize = 10.sp)
                    }
                    RoundButton(76.dp, { run("if(v.paused)v.play();else v.pause();") }) { if (video.paused) play() else pause() }
                    Box(contentAlignment = Alignment.Center) {
                        RoundButton(58.dp, { run("v.currentTime+=10;") }) { skip(true) }
                        Text("10", color = Color.White, fontSize = 10.sp)
                    }
                }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), horizontalAlignment = Alignment.End) {
                    AnimatedVisibility(
                        speeds,
                        enter = fadeIn() + scaleIn(spring(dampingRatio = 0.65f), initialScale = 0.5f),
                        exit = fadeOut() + scaleOut(targetScale = 0.7f)
                    ) {
                        Row(Modifier.padding(bottom = 8.dp).clip(CircleShape).background(Glass).padding(4.dp)) {
                            Speeds.forEach { speed ->
                                Text(
                                    "${if (speed % 1f == 0f) speed.toInt() else speed}×",
                                    color = if (video.rate == speed) Color.Black else Color.White,
                                    modifier = Modifier.clip(CircleShape)
                                        .background(if (video.rate == speed) Color.White else Color.Transparent)
                                        .clickable { run("v.playbackRate=$speed;"); speeds = false }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    Text(
                        "${if (video.rate % 1f == 0f) video.rate.toInt() else video.rate}×",
                        color = Color.White,
                        modifier = Modifier.clip(CircleShape).background(Glass).clickable { speeds = !speeds; touched++ }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    val length = video.duration.coerceAtLeast(0.01f)
                    val at = if (scrubbing) scrubTo else video.time
                    Column(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp)).background(Glass).padding(horizontal = 16.dp, vertical = 10.dp)) {
                        // Dragging moves the video from where it is, and the bar thickens, as on iOS
                        Canvas(
                            Modifier.fillMaxWidth().height(24.dp).pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragStart = { scrubbing = true; scrubTo = latest.time },
                                    onDragEnd = { run("v.currentTime=$scrubTo;"); scrubbing = false },
                                    onDragCancel = { scrubbing = false }
                                ) { change, amount ->
                                    change.consume()
                                    val total = latest.duration.coerceAtLeast(0.01f)
                                    scrubTo = (scrubTo + amount / size.width * total).coerceIn(0f, total)
                                }
                            }
                        ) {
                            val thick = (if (scrubbing) 12.dp else 6.dp).toPx()
                            val top = Offset(0f, (size.height - thick) / 2)
                            val round = CornerRadius(thick / 2)
                            drawRoundRect(Color(0x55FFFFFF), top, Size(size.width, thick), round)
                            drawRoundRect(Color.White, top, Size(size.width * (at / length).coerceIn(0f, 1f), thick), round)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(VideoScripts.clock(at), color = Color.White, fontSize = 12.sp)
                            Text(if (video.duration > 0f) "-" + VideoScripts.clock(video.duration - at) else "LIVE", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
