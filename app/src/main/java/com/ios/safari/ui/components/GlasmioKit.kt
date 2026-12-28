package com.ios.safari.ui.components

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ios.safari.ui.theme.SafariTheme
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.render.drawBackdrop
import io.github.neoruaa.glasmio.glass.render.effects.blur
import io.github.neoruaa.glasmio.glass.render.effects.lens
import io.github.neoruaa.glasmio.glass.render.effects.vibrancy
import io.github.neoruaa.glasmio.glass.render.highlight.Highlight
import io.github.neoruaa.glasmio.glass.render.Backdrop as GlassSource

/** True where Glasmio is chosen and the phone can draw it. */
@Composable
fun usesGlasmio(): Boolean = LocalGlasmioGlass.current && Build.VERSION.SDK_INT >= 31

/** Glasmio's own colours and type, only around its own controls. */
@Composable
fun GlasmioSkin(dark: Boolean = SafariTheme.colors.isDark, content: @Composable () -> Unit) {
    GlasmioTheme(isDark = dark, content = content)
}

/** The screen behind a pop-up (or the Start Page under the bars), handed to Glasmio's renderer. */
private class ScreenBackdrop(private val screen: Backdrop?, private val fill: Color) : GlassSource {
    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        drawRect(fill)
        if (screen == null || !screen.active || screen.layer.size.width == 0) return
        val here = coordinates?.takeIf { it.isAttached }?.positionOnScreen() ?: return
        val shift = screen.origin - here
        translate(shift.x, shift.y) { drawLayer(screen.layer) }
    }
}

/** Glasmio's glass over what [screen] recorded: menus, cards, and the bars on the Start Page. */
@RequiresApi(31)
@Composable
fun Modifier.glasmioOver(screen: Backdrop, shape: Shape, tint: Color, fill: Color, frost: Dp): Modifier {
    val source = remember(screen, fill) { ScreenBackdrop(screen, fill) }
    return drawBackdrop(
        backdrop = source,
        shape = { shape },
        effects = {
            vibrancy()
            blur(frost.toPx())
            val side = size.minDimension
            lens(
                minOf(side * 0.25f, 20.dp.toPx()),
                minOf(side * 0.5f, 60.dp.toPx()),
                depthEffect = true,
                chromaticAberration = true
            )
        },
        highlight = { Highlight.Default },
        shadow = null,
        onDrawSurface = { drawRect(tint) }
    )
}
