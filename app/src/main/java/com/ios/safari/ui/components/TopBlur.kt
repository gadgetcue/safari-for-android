package com.ios.safari.ui.components

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * iPad's frosted strip under the toolbar and tab bar: what scrolls up there is blurred and washed with
 * [tint], closed by a hairline. With only the status bar above, it is [soft] instead: no line, and it
 * fades out below so that no band shows on a wallpaper. Android 11 and older cannot blur, so the wash is just heavier there.
 */
@Composable
fun Modifier.topBlur(height: Dp, tint: Color, line: Color, soft: Boolean = false): Modifier {
    if (height <= 0.dp) return this
    val content = rememberGraphicsLayer()
    val blurred = rememberGraphicsLayer()
    return drawWithContent {
        content.record { this@drawWithContent.drawContent() }
        drawLayer(content)
        val strip = height.toPx()
        val radius = 32.dp.toPx()
        // A soft strip is drawn apart, so that its lower edge can be faded away
        val canvas = drawContext.canvas
        if (soft) canvas.saveLayer(Rect(0f, 0f, size.width, strip), Paint())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // A margin below the strip, so the blur has something to take from at its lower edge
            blurred.record(IntSize(size.width.roundToInt(), (strip + radius).roundToInt())) { drawLayer(content) }
            blurred.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
            blurred.colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.5f) })
            clipRect(bottom = strip) {
                drawLayer(blurred)
                drawRect(
                    Brush.verticalGradient(
                        0f to tint.copy(alpha = (tint.alpha * 1.3f).coerceAtMost(1f)),
                        1f to tint.copy(alpha = tint.alpha * 0.8f),
                        endY = strip
                    ),
                    size = Size(size.width, strip)
                )
            }
        } else {
            drawRect(tint.copy(alpha = 0.92f), size = Size(size.width, strip))
        }
        if (soft) {
            drawRect(
                Brush.verticalGradient(0f to Color.Black, 0.65f to Color.Black, 1f to Color.Transparent, endY = strip),
                size = Size(size.width, strip),
                blendMode = BlendMode.DstIn
            )
            canvas.restore()
        } else {
            drawLine(line, Offset(0f, strip), Offset(size.width, strip), 1f)
        }
    }
}
