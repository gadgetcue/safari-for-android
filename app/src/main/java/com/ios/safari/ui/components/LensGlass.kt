package com.ios.safari.ui.components

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Offset

/** What a lens looks through: the labels of the bar it rides on. */
class LensSource(val layer: GraphicsLayer) {
    var origin = Offset.Zero
}

@Composable
fun rememberLensSource(): LensSource {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LensSource(layer) }
}

/** Marks the labels a lens bends. The lens sits beside them, never inside, or it would draw itself. */
fun Modifier.lensSource(source: LensSource): Modifier =
    onGloballyPositioned { source.origin = it.positionInRoot() }.drawWithContent {
        source.layer.record { this@drawWithContent.drawContent() }
        drawLayer(source.layer)
    }

/**
 * A raised lens: clear in the middle, bending and colour-splitting what is under its rounded ends, as the
 * selection does on an iPhone while it is held. Below Android 13 there is no shader, so nothing is added.
 */
@Composable
fun Modifier.lensGlass(source: LensSource, up: () -> Float, base: Color): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    val bent = rememberGraphicsLayer()
    val shader = remember { glassShader() }
    val place = remember { floatArrayOf(0f, 0f) }
    return onGloballyPositioned { val at = it.positionInRoot(); place[0] = at.x; place[1] = at.y }
        .drawBehind {
            val lifted = up().coerceIn(0f, 1f)
            if (lifted > 0.05f && size.minDimension > 1f) {
                bent.record {
                    drawRect(base)
                    translate(source.origin.x - place[0], source.origin.y - place[1]) { drawLayer(source.layer) }
                }
                bent.renderEffect = glassOptics(size.width, size.height, size.height / 2f, density, lifted, shader = shader, sidesOnly = true)
                    .asComposeRenderEffect()
                bent.alpha = lifted
                drawLayer(bent)
            }
        }
}
