package com.ios.safari.ui.components

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import kotlin.math.max
import kotlin.math.min

/**
 * [drop] as an outline in pixels. [middle] and [floor] are where the menu's middle and bottom edge
 * are, [dp] the pixels in a dp, [button] and [pill] the menu button's offset and the bar's height.
 * With [fromTop] the bar is above, so the whole drop hangs downwards.
 */
fun menuDropPath(
    drop: MenuMorph.Drop, middle: Float, floor: Float, dp: Float,
    button: Float, pill: Float, fromTop: Boolean
): Path {
    fun x(v: Float) = middle + v * dp
    fun y(up: Float) = if (fromTop) floor + up * dp else floor - up * dp

    val left = drop.centre - drop.width / 2f
    val right = drop.centre + drop.width / 2f
    val r = drop.corner
    val tall = drop.top - drop.bottom
    // The point under the drop leans towards the button it came from
    val point = drop.centre + (button - drop.centre) * 0.35f
    val k = drop.tip
    fun mix(a: Float, b: Float) = a + (b - a) * k
    val rise = mix(r, max(r, min(drop.width * 0.75f, tall * 0.6f)))
    val round = r * 0.45f

    val path = Path().apply {
        moveTo(x(left + r), y(drop.top))
        lineTo(x(right - r), y(drop.top))
        cubicTo(x(right - round), y(drop.top), x(right), y(drop.top - round), x(right), y(drop.top - r))
        lineTo(x(right), y(drop.bottom + rise))
        cubicTo(
            x(right), y(drop.bottom + mix(round, rise * 0.45f)),
            x(mix(right - round, point + drop.width * 0.1f)), y(drop.bottom + mix(0f, drop.width * 0.05f)),
            x(mix(right - r, point)), y(drop.bottom)
        )
        lineTo(x(mix(left + r, point)), y(drop.bottom))
        cubicTo(
            x(mix(left + round, point - drop.width * 0.1f)), y(drop.bottom + mix(0f, drop.width * 0.05f)),
            x(left), y(drop.bottom + mix(round, rise * 0.45f)),
            x(left), y(drop.bottom + rise)
        )
        lineTo(x(left), y(drop.top - r))
        cubicTo(x(left), y(drop.top - round), x(left + round), y(drop.top), x(left + r), y(drop.top))
        close()
    }

    // The liquid neck that still ties the drop to the bar
    // Only once the drop has cleared the bar: while they overlap they are one shape already
    val base = pill - 4f
    if (drop.neck <= 0.01f || drop.bottom <= base + 2f) return path
    val foot = 40f * drop.neck
    val waist = 15f * drop.neck
    val join = drop.bottom + drop.width * 0.3f
    val half = drop.width * 0.28f
    val pinch = (base + drop.bottom) / 2f
    val neck = Path().apply {
        moveTo(x(point - foot), y(base))
        cubicTo(x(point - waist), y(base + 4f), x(point - waist), y(pinch), x(drop.centre - half), y(join))
        lineTo(x(drop.centre + half), y(join))
        cubicTo(x(point + waist), y(pinch), x(point + waist), y(base + 4f), x(point + foot), y(base))
        close()
    }
    return Path.combine(PathOperation.Union, path, neck)
}
