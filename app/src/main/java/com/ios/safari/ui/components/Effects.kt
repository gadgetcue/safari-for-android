package com.ios.safari.ui.components

import android.app.Activity
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.popupTint
import com.ios.safari.ui.theme.SafariTypography
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.hypot
import kotlin.math.roundToInt

/** A picture of the window as it looks now, web page included. */
private suspend fun captureWindow(view: View): Bitmap? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
    var context = view.context
    while (context is ContextWrapper && context !is Activity) context = context.baseContext
    val window = (context as? Activity)?.window ?: return null
    if (view.width <= 0 || view.height <= 0) return null
    val shot = Bitmap.createBitmap(view.rootView.width, view.rootView.height, Bitmap.Config.ARGB_8888)
    return suspendCancellableCoroutine { waiting ->
        runCatching {
            PixelCopy.request(window, shot, { result ->
                waiting.resume(if (result == PixelCopy.SUCCESS) shot else null)
            }, Handler(Looper.getMainLooper()))
        }.onFailure { waiting.resume(null) }
    }
}

/**
 * Changes the look behind a still of the old one, then opens a circle in the still from the
 * page button, so light and dark flow into each other.
 */
class RevealState {
    var still by mutableStateOf<ImageBitmap?>(null)
    val progress = Animatable(0f)
}

@Composable
fun rememberReveal(): Pair<RevealState, (() -> Unit) -> Unit> {
    val state = remember { RevealState() }
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val run: (() -> Unit) -> Unit = { change ->
        scope.launch {
            // Let the menu that asked for the change leave the screen first
            delay(280)
            val shot = captureWindow(view)
            state.progress.snapTo(0f)
            state.still = shot?.asImageBitmap()
            change()
            if (shot != null) {
                delay(320)
                state.progress.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
                state.still = null
            }
        }
    }
    return state to run
}

@Composable
fun RevealOverlay(state: RevealState) {
    val still = state.still ?: return
    Canvas(Modifier.fillMaxSize()) {
        val from = Offset(size.width * 0.12f, size.height * 0.94f)
        val radius = hypot(size.width, size.height) * state.progress.value
        val hole = Path().apply { addOval(Rect(from, radius)) }
        clipPath(hole, clipOp = ClipOp.Difference) {
            drawImage(still, alpha = 1f - state.progress.value * 0.35f)
        }
    }
}

private fun toastIcon(message: String): SafariIcon = when {
    "Reading List" in message -> SafariIcon.Glasses
    "Favorites" in message -> SafariIcon.StarFilled
    "Bookmark" in message -> SafariIcon.BookmarkRibbon
    "Download" in message -> SafariIcon.Download
    "Cop" in message -> SafariIcon.Copy
    else -> SafariIcon.Check
}

/** A glass capsule that drops in, swells to its size and melts away again. */
@Composable
fun SafariToast(message: String?, modifier: Modifier = Modifier) {
    val colors = SafariTheme.colors
    AnimatedContent(
        targetState = message,
        transitionSpec = {
            (fadeIn(tween(160)) + scaleIn(spring(dampingRatio = 0.62f, stiffness = 380f), initialScale = 0.4f)) togetherWith
                (fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 0.7f))
        },
        contentAlignment = Alignment.TopCenter,
        modifier = modifier,
        label = "toast"
    ) { text ->
        if (text == null) {
            Spacer(Modifier.size(1.dp))
        } else {
            LiquidGlassSurface(shape = CircleShape, elevation = 14.dp, popupBlur = true,
            tintColor = colors.popupTint) {
                Row(
                    Modifier.padding(horizontal = 18.dp, vertical = 11.dp).widthIn(max = 300.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SafariGlyph(toastIcon(text), colors.accent, size = 17.dp)
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text,
                        color = colors.label,
                        style = SafariTypography.footnote.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** A new download jumps from the page into the downloads button. */
@Composable
fun DownloadFlight(count: Int, target: Offset) {
    val colors = SafariTheme.colors
    val metrics = androidx.compose.ui.platform.LocalContext.current.resources.displayMetrics
    val width = metrics.widthPixels
    val height = metrics.heightPixels
    val flight = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(count) }
    LaunchedEffect(count) {
        val grew = count > seen
        seen = count
        if (grew) {
            flight.snapTo(0f)
            flight.animateTo(1f, tween(700, easing = LinearOutSlowInEasing))
        }
    }
    if (flight.value >= 1f) return
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .offset {
                    val t = flight.value
                    val screen = Offset(width.toFloat(), height.toFloat())
                    val start = Offset(screen.x * 0.5f, screen.y * 0.55f)
                    val end = if (target == Offset.Zero) Offset(screen.x * 0.5f, screen.y * 0.95f) else target
                    // Up first, then down into the button
                    val lift = -220f * 4f * t * (1f - t)
                    val x = start.x + (end.x - start.x) * t
                    val y = start.y + (end.y - start.y) * t * t + lift
                    val half = 22.dp.toPx()
                    IntOffset((x - half).roundToInt(), (y - half).roundToInt())
                }
                .size(44.dp)
                .graphicsLayer {
                    val s = 1.15f - 0.75f * flight.value
                    scaleX = s
                    scaleY = s
                }
        ) {
            LiquidGlassSurface(shape = CircleShape, elevation = 10.dp, tintColor = colors.accent, modifier = Modifier.size(44.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    SafariGlyph(SafariIcon.Download, androidx.compose.ui.graphics.Color.White, size = 20.dp)
                }
            }
        }
    }
}
