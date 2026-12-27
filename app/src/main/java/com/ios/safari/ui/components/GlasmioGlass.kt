package com.ios.safari.ui.components

import androidx.annotation.RequiresApi
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.liquiddroid.portable.RuneBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.drawBackdrop
import io.github.neoruaa.glasmio.glass.render.effects.blur
import io.github.neoruaa.glasmio.glass.render.effects.lens
import io.github.neoruaa.glasmio.glass.render.effects.vibrancy
import io.github.neoruaa.glasmio.glass.render.highlight.Highlight

/** True when the "Glasmio" glass style is chosen. */
val LocalGlasmioGlass = compositionLocalOf { false }

/** Hands the page recording the other styles use to Glasmio's renderer. */
private class PageBackdrop(private val page: RuneBackdrop, private val fill: Color) : Backdrop {
    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        val origin: Offset? = page.origin
        val layer = page.layer
        val here = coordinates?.takeIf { it.isAttached }?.positionInWindow()
        // Nothing is recorded while the page moves; a plain fill stands in, as in the other styles
        if (origin == null || layer == null || here == null || page.paused || page.recording) {
            drawRect(fill.copy(alpha = 0.88f))
            return
        }
        drawRect(fill)
        translate(origin.x - here.x, origin.y - here.y) { drawLayer(layer) }
    }
}

/**
 * Glasmio's glass (https://github.com/NEORUAA/Glasmio, Apache 2.0) over the web page: its
 * saturation, frost, edge refraction with colour fringes and rim light. Android 12 frosts only;
 * refraction and rim light need Android 13.
 */
@RequiresApi(31)
@Composable
fun Modifier.glasmioGlass(page: RuneBackdrop, shape: Shape, tint: Color, fill: Color): Modifier {
    val backdrop = remember(page, fill) { PageBackdrop(page, fill) }
    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(5.dp.toPx())
            // Glasmio's measured sizes: the bent band grows with the glass, up to 20 by 60 dp
            val side = size.minDimension
            lens(
                minOf(side * 0.25f, 20.dp.toPx()),
                minOf(side * 0.5f, 60.dp.toPx()),
                depthEffect = true,
                chromaticAberration = true
            )
        },
        highlight = { Highlight.Default },
        // The surface around this draws the shadow
        shadow = null,
        onDrawSurface = { drawRect(tint) }
    )
}
