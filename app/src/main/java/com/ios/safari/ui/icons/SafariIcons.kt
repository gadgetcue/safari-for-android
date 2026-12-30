package com.ios.safari.ui.icons

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import com.ios.safari.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class SafariIcon {
    Back, Forward, Share, Book, Tabs, Plus, Reload, Stop, Lock, Unlock,
    Shield, ShieldFilled, PageMenu, Search, Mic, QrCode, Close, CloseCircle,
    Trash, Copy, Star, StarFilled, Glasses, Reader, Desktop, Mobile, Print,
    Download, Clock, Folder, TabGroups, Pin, Check, EllipsisCircle,
    ChevronRight, ChevronUp, ChevronDown, Translate, Waveform, Gear,
    Eraser, ExternalLink, HomeAdd, Globe, PrivateMask, FaceId, Warning,
    Sort, Edit, Palette, RefreshCircle, Eye, EyeSlash, Play, Pause,
    History, AddBookmark, Sparkles, Info, LockShield, ZoomIn, ZoomOut,
    ShareArrowBox, Sidebar, Key, ArrowUpRight, Sliders,
    FilterLines, VerticalTabs, MoonStars, ShieldBan,
    MenuBarsLeft, Grid3x3, ArrowDownLeftCircle, BookmarkRibbon, Bell, Puzzle,
    Assistant, PlusSquare, ShieldHalf, ReportBubble, FindDoc, HalfCircle, Shrink, PictureInPicture,
    CheckCircle, ArrowRight, Link, Camera, Expand, Person, Ellipsis,
    FileVideo, FileImage, FileDoc, FileArchive, Wifi, CellBars, Compass, Scissors
}

@Composable
fun SafariGlyph(
    icon: SafariIcon,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    strokeWidth: Float = 1.85f
) {
    // A see-through tint is applied to the finished glyph. Stroke by stroke it would show darker
    // or lighter patches wherever two strokes of a symbol cross.
    val through = if (tint.alpha < 1f) {
        Modifier.graphicsLayer { alpha = tint.alpha; compositingStrategy = CompositingStrategy.Offscreen }
    } else Modifier
    Canvas(modifier = modifier.size(size).then(through)) {
        val s = this.size.minDimension
        val sw = (strokeWidth / 24f) * s
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawGlyph(icon, tint.copy(alpha = 1f), s, sw, stroke)
    }
}

/**
 * A polyline whose corners are rounded off, the way SF Symbols draws them. [radius] is how far
 * along each side a corner starts to turn; short sides give up no more than half their length.
 */
internal fun roundedPath(points: List<Offset>, radius: Float, closed: Boolean = false): Path {
    fun toward(from: Offset, to: Offset): Offset {
        val dx = to.x - from.x
        val dy = to.y - from.y
        val length = hypot(dx, dy)
        val t = if (length == 0f) 0f else minOf(radius, length / 2f) / length
        return Offset(from.x + dx * t, from.y + dy * t)
    }
    val path = Path()
    val n = points.size
    for (i in 0 until n) {
        val corner = points[i]
        if (!closed && (i == 0 || i == n - 1)) {
            if (i == 0) path.moveTo(corner.x, corner.y) else path.lineTo(corner.x, corner.y)
            continue
        }
        val enter = toward(corner, points[(i + n - 1) % n])
        val leave = toward(corner, points[(i + 1) % n])
        if (i == 0) path.moveTo(enter.x, enter.y) else path.lineTo(enter.x, enter.y)
        path.quadraticTo(corner.x, corner.y, leave.x, leave.y)
    }
    if (closed) path.close()
    return path
}

private fun shieldPath(s: Float): Path = Path().apply {
    moveTo((s * 0.440f), (s * 0.143f))
    quadraticTo((s * 0.500f), (s * 0.120f), (s * 0.560f), (s * 0.143f))
    lineTo((s * 0.760f), (s * 0.218f))
    quadraticTo((s * 0.820f), (s * 0.240f), (s * 0.820f), (s * 0.300f))
    cubicTo((s * 0.820f), (s * 0.570f), (s * 0.690f), (s * 0.760f), (s * 0.530f), (s * 0.867f))
    quadraticTo((s * 0.500f), (s * 0.887f), (s * 0.470f), (s * 0.867f))
    cubicTo((s * 0.310f), (s * 0.760f), (s * 0.180f), (s * 0.570f), (s * 0.180f), (s * 0.300f))
    quadraticTo((s * 0.180f), (s * 0.240f), (s * 0.240f), (s * 0.218f))
    close()
}

private fun DrawScope.drawGlyph(
    icon: SafariIcon,
    c: Color,
    s: Float,
    sw: Float,
    stroke: Stroke
) {
    fun x(f: Float) = f * s
    fun y(f: Float) = f * s
    fun p(fx: Float, fy: Float) = Offset(fx * s, fy * s)

    when (icon) {
        SafariIcon.Assistant -> {
            drawCircle(c, radius = x(0.37f), center = p(0.5f, 0.5f), style = stroke)
            val wave = Path().apply {
                moveTo(x(0.14f), y(0.54f))
                cubicTo(x(0.32f), y(0.34f), x(0.46f), y(0.36f), x(0.55f), y(0.50f))
                cubicTo(x(0.64f), y(0.64f), x(0.76f), y(0.62f), x(0.86f), y(0.46f))
            }
            drawPath(wave, c, style = stroke)
        }
        SafariIcon.PlusSquare -> {
            drawRoundRect(c, topLeft = p(0.15f, 0.15f), size = Size(x(0.70f), y(0.70f)), cornerRadius = CornerRadius(x(0.17f)), style = stroke)
            drawLine(c, p(0.50f, 0.33f), p(0.50f, 0.67f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.33f, 0.50f), p(0.67f, 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.ShieldHalf -> {
            drawPath(shieldPath(s), c, style = stroke)
            val half = Path().apply {
                moveTo(x(0.500f), y(0.130f))
                quadraticTo(x(0.470f), y(0.132f), x(0.440f), y(0.143f))
                lineTo(x(0.240f), y(0.218f))
                quadraticTo(x(0.180f), y(0.240f), x(0.180f), y(0.300f))
                cubicTo(x(0.180f), y(0.570f), x(0.310f), y(0.760f), x(0.470f), y(0.867f))
                quadraticTo(x(0.485f), y(0.877f), x(0.500f), y(0.877f))
                close()
            }
            drawPath(half, c)
        }
        SafariIcon.ReportBubble -> {
            val bubble = Path().apply {
                moveTo(x(0.280f), y(0.160f))
                lineTo(x(0.720f), y(0.160f))
                cubicTo(x(0.820f), y(0.160f), x(0.870f), y(0.210f), x(0.870f), y(0.310f))
                lineTo(x(0.870f), y(0.570f))
                cubicTo(x(0.870f), y(0.670f), x(0.820f), y(0.720f), x(0.720f), y(0.720f))
                lineTo(x(0.530f), y(0.720f))
                quadraticTo(x(0.500f), y(0.720f), x(0.475f), y(0.743f))
                lineTo(x(0.375f), y(0.832f))
                quadraticTo(x(0.320f), y(0.880f), x(0.320f), y(0.810f))
                lineTo(x(0.320f), y(0.770f))
                quadraticTo(x(0.320f), y(0.720f), x(0.270f), y(0.720f))
                cubicTo(x(0.180f), y(0.720f), x(0.130f), y(0.670f), x(0.130f), y(0.570f))
                lineTo(x(0.130f), y(0.310f))
                cubicTo(x(0.130f), y(0.210f), x(0.180f), y(0.160f), x(0.280f), y(0.160f))
                close()
            }
            drawPath(bubble, c, style = stroke)
            drawLine(c, p(0.50f, 0.29f), p(0.50f, 0.49f), strokeWidth = sw, cap = StrokeCap.Round)
            drawCircle(c, radius = sw * 0.65f, center = p(0.50f, 0.60f))
        }
        SafariIcon.FindDoc -> {
            drawRoundRect(c, topLeft = p(0.17f, 0.11f), size = Size(x(0.62f), y(0.78f)), cornerRadius = CornerRadius(x(0.11f)), style = stroke)
            drawCircle(c, radius = x(0.13f), center = p(0.45f, 0.53f), style = stroke)
            drawLine(c, p(0.55f, 0.63f), p(0.66f, 0.74f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.32f, 0.27f), p(0.64f, 0.27f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.PictureInPicture -> {
            drawRoundRect(c, topLeft = p(0.10f, 0.20f), size = Size(x(0.80f), y(0.60f)), cornerRadius = CornerRadius(x(0.11f)), style = stroke)
            drawRoundRect(c, topLeft = p(0.48f, 0.48f), size = Size(x(0.30f), y(0.21f)), cornerRadius = CornerRadius(x(0.04f)))
        }
        SafariIcon.HalfCircle -> {
            drawCircle(c, radius = x(0.39f), center = p(0.5f, 0.5f), style = stroke)
            drawArc(c, startAngle = 90f, sweepAngle = 180f, useCenter = true, topLeft = p(0.11f, 0.11f), size = Size(x(0.78f), y(0.78f)))
            drawArc(c, startAngle = -90f, sweepAngle = 180f, useCenter = true, topLeft = p(0.32f, 0.32f), size = Size(x(0.36f), y(0.36f)))
        }
        SafariIcon.Shrink -> {
            drawLine(c, p(0.19f, 0.19f), p(0.40f, 0.40f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.60f, 0.60f), p(0.81f, 0.81f), strokeWidth = sw, cap = StrokeCap.Round)
            drawPath(roundedPath(listOf(p(0.17f, 0.38f), p(0.17f, 0.17f), p(0.38f, 0.17f)), radius = x(0.08f)), c, style = stroke)
            drawPath(roundedPath(listOf(p(0.83f, 0.62f), p(0.83f, 0.83f), p(0.62f, 0.83f)), radius = x(0.08f)), c, style = stroke)
        }
        SafariIcon.Expand -> {
            drawLine(c, p(0.20f, 0.80f), p(0.40f, 0.60f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.60f, 0.40f), p(0.80f, 0.20f), strokeWidth = sw, cap = StrokeCap.Round)
            drawPath(roundedPath(listOf(p(0.60f, 0.17f), p(0.83f, 0.17f), p(0.83f, 0.40f)), radius = x(0.08f)), c, style = stroke)
            drawPath(roundedPath(listOf(p(0.40f, 0.83f), p(0.17f, 0.83f), p(0.17f, 0.60f)), radius = x(0.08f)), c, style = stroke)
        }
        SafariIcon.Person -> {
            drawCircle(c, radius = x(0.17f), center = p(0.50f, 0.31f))
            drawPath(Path().apply {
                moveTo(x(0.18f), y(0.80f))
                cubicTo(x(0.18f), y(0.48f), x(0.82f), y(0.48f), x(0.82f), y(0.80f))
                quadraticTo(x(0.82f), y(0.86f), x(0.74f), y(0.86f))
                lineTo(x(0.26f), y(0.86f))
                quadraticTo(x(0.18f), y(0.86f), x(0.18f), y(0.80f))
                close()
            }, c)
        }
        SafariIcon.Ellipsis -> {
            listOf(0.20f, 0.50f, 0.80f).forEach { drawCircle(c, radius = x(0.075f), center = p(it, 0.50f)) }
        }
        SafariIcon.Back -> {
            drawPath(roundedPath(listOf(p(0.64f, 0.18f), p(0.32f, 0.50f), p(0.64f, 0.82f)), radius = x(0.07f)), c, style = stroke)
        }
        SafariIcon.Forward -> {
            drawPath(roundedPath(listOf(p(0.36f, 0.18f), p(0.68f, 0.50f), p(0.36f, 0.82f)), radius = x(0.07f)), c, style = stroke)
        }
        SafariIcon.ChevronRight -> {
            drawPath(roundedPath(listOf(p(0.38f, 0.24f), p(0.64f, 0.50f), p(0.38f, 0.76f)), radius = x(0.06f)), c, style = stroke)
        }
        SafariIcon.ChevronUp -> {
            drawPath(roundedPath(listOf(p(0.24f, 0.62f), p(0.50f, 0.36f), p(0.76f, 0.62f)), radius = x(0.06f)), c, style = stroke)
        }
        SafariIcon.ChevronDown -> {
            drawPath(roundedPath(listOf(p(0.24f, 0.38f), p(0.50f, 0.64f), p(0.76f, 0.38f)), radius = x(0.06f)), c, style = stroke)
        }
        SafariIcon.Share, SafariIcon.ShareArrowBox -> {
            val box = roundedPath(listOf(p(0.35f, 0.38f), p(0.20f, 0.38f), p(0.20f, 0.86f), p(0.80f, 0.86f), p(0.80f, 0.38f), p(0.65f, 0.38f)), radius = x(0.11f))
            drawPath(box, c, style = stroke)
            drawLine(c, p(0.50f, 0.14f), p(0.50f, 0.60f), strokeWidth = sw, cap = StrokeCap.Round)
            val arrow = roundedPath(listOf(p(0.35f, 0.29f), p(0.50f, 0.14f), p(0.65f, 0.29f)), radius = x(0.06f))
            drawPath(arrow, c, style = stroke)
        }
        SafariIcon.Book -> {
            val left = Path().apply {
                moveTo(x(0.500f), y(0.260f))
                cubicTo(x(0.360f), y(0.180f), x(0.220f), y(0.180f), x(0.160f), y(0.200f))
                quadraticTo(x(0.120f), y(0.215f), x(0.120f), y(0.260f))
                lineTo(x(0.120f), y(0.740f))
                quadraticTo(x(0.120f), y(0.793f), x(0.170f), y(0.770f))
                cubicTo(x(0.240f), y(0.740f), x(0.380f), y(0.750f), x(0.500f), y(0.820f))
                close()
            }
            val right = Path().apply {
                moveTo(x(0.500f), y(0.260f))
                cubicTo(x(0.640f), y(0.180f), x(0.780f), y(0.180f), x(0.840f), y(0.200f))
                quadraticTo(x(0.880f), y(0.215f), x(0.880f), y(0.260f))
                lineTo(x(0.880f), y(0.740f))
                quadraticTo(x(0.880f), y(0.793f), x(0.830f), y(0.770f))
                cubicTo(x(0.760f), y(0.740f), x(0.620f), y(0.750f), x(0.500f), y(0.820f))
                close()
            }
            drawPath(left, c, style = stroke)
            drawPath(right, c, style = stroke)
        }
        SafariIcon.Tabs -> {
            // square.on.square: two equal squares, the front one low and to the right
            drawRoundRect(c, topLeft = p(0.32f, 0.32f), size = Size(x(0.58f), y(0.58f)), cornerRadius = CornerRadius(x(0.13f)), style = stroke)
            val back = Path().apply {
                moveTo(x(0.21f), y(0.68f))
                cubicTo(x(0.14f), y(0.68f), x(0.10f), y(0.63f), x(0.10f), y(0.56f))
                lineTo(x(0.10f), y(0.23f))
                cubicTo(x(0.10f), y(0.15f), x(0.15f), y(0.10f), x(0.23f), y(0.10f))
                lineTo(x(0.56f), y(0.10f))
                cubicTo(x(0.63f), y(0.10f), x(0.68f), y(0.14f), x(0.68f), y(0.21f))
            }
            drawPath(back, c, style = stroke)
        }
        SafariIcon.TabGroups -> {
            drawRoundRect(
                color = c,
                topLeft = p(0.14f, 0.34f),
                size = Size(x(0.72f), y(0.50f)),
                cornerRadius = CornerRadius(x(0.10f)),
                style = stroke
            )
            drawLine(c, p(0.22f, 0.23f), p(0.78f, 0.23f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.32f, 0.13f), p(0.68f, 0.13f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.Plus -> {
            drawLine(c, p(0.50f, 0.18f), p(0.50f, 0.82f), strokeWidth = sw * 1.05f, cap = StrokeCap.Round)
            drawLine(c, p(0.18f, 0.50f), p(0.82f, 0.50f), strokeWidth = sw * 1.05f, cap = StrokeCap.Round)
        }
        SafariIcon.Close -> {
            drawLine(c, p(0.24f, 0.24f), p(0.76f, 0.76f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.76f, 0.24f), p(0.24f, 0.76f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.CloseCircle -> {
            drawCircle(c, radius = x(0.42f), center = p(0.5f, 0.5f), alpha = 0.22f)
            drawLine(c, p(0.36f, 0.36f), p(0.64f, 0.64f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
            drawLine(c, p(0.64f, 0.36f), p(0.36f, 0.64f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
        }
        SafariIcon.Reload -> {
            // As in Safari: the ring runs from three o'clock round to the top and on into the chevron's point
            drawArc(c, startAngle = 0f, sweepAngle = 270f, useCenter = false, topLeft = p(0.14f, 0.19f), size = Size(x(0.72f), y(0.72f)), style = stroke)
            drawLine(c, p(0.50f, 0.19f), p(0.68f, 0.19f), strokeWidth = sw, cap = StrokeCap.Round)
            drawPath(roundedPath(listOf(p(0.47f, 0.015f), p(0.68f, 0.19f), p(0.47f, 0.375f)), radius = x(0.06f)), c, style = stroke)
        }
        SafariIcon.Stop -> {
            drawLine(c, p(0.28f, 0.28f), p(0.72f, 0.72f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.72f, 0.28f), p(0.28f, 0.72f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.Lock -> {
            drawRoundRect(
                color = c,
                topLeft = p(0.24f, 0.44f),
                size = Size(x(0.52f), y(0.42f)),
                cornerRadius = CornerRadius(x(0.09f))
            )
            val shackle = Path().apply {
                moveTo(x(0.34f), y(0.44f))
                lineTo(x(0.34f), y(0.30f))
                cubicTo(x(0.34f), y(0.14f), x(0.66f), y(0.14f), x(0.66f), y(0.30f))
                lineTo(x(0.66f), y(0.44f))
            }
            drawPath(shackle, c, style = stroke)
        }
        SafariIcon.Unlock -> {
            drawRoundRect(
                color = c,
                topLeft = p(0.24f, 0.44f),
                size = Size(x(0.52f), y(0.42f)),
                cornerRadius = CornerRadius(x(0.09f)),
                style = stroke
            )
            val shackle = Path().apply {
                moveTo(x(0.34f), y(0.44f))
                lineTo(x(0.34f), y(0.30f))
                cubicTo(x(0.34f), y(0.14f), x(0.66f), y(0.14f), x(0.66f), y(0.26f))
            }
            drawPath(shackle, c, style = stroke)
        }
        SafariIcon.Shield, SafariIcon.LockShield -> {
            val shield = shieldPath(s)
            drawPath(shield, c, style = stroke)
            if (icon == SafariIcon.LockShield) {
                drawLine(c, p(0.38f, 0.50f), p(0.47f, 0.59f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(c, p(0.47f, 0.59f), p(0.64f, 0.41f), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }
        SafariIcon.ShieldFilled -> {
            val shield = shieldPath(s)
            drawPath(shield, c)
        }
        SafariIcon.PageMenu, SafariIcon.Sidebar -> {
            // iOS 18 Safari Page Menu icon (rectangle with lines below)
            drawRoundRect(
                color = c,
                topLeft = p(0.18f, 0.20f),
                size = Size(x(0.64f), y(0.36f)),
                cornerRadius = CornerRadius(x(0.08f)),
                style = stroke
            )
            drawLine(c, p(0.18f, 0.70f), p(0.82f, 0.70f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.18f, 0.84f), p(0.64f, 0.84f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.Search -> {
            drawCircle(c, radius = x(0.27f), center = p(0.44f, 0.44f), style = stroke)
            drawLine(c, p(0.64f, 0.64f), p(0.84f, 0.84f), strokeWidth = sw * 1.1f, cap = StrokeCap.Round)
        }
        SafariIcon.Mic -> {
            drawRoundRect(
                color = c,
                topLeft = p(0.36f, 0.14f),
                size = Size(x(0.28f), y(0.46f)),
                cornerRadius = CornerRadius(x(0.14f)),
                style = stroke
            )
            drawArc(
                color = c,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = p(0.23f, 0.34f),
                size = Size(x(0.54f), y(0.40f)),
                style = stroke
            )
            drawLine(c, p(0.50f, 0.74f), p(0.50f, 0.88f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.36f, 0.88f), p(0.64f, 0.88f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.QrCode -> {
            val st = Stroke(sw * 0.85f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawRoundRect(c, p(0.16f, 0.16f), Size(x(0.26f), y(0.26f)), CornerRadius(x(0.04f)), style = st)
            drawRoundRect(c, p(0.58f, 0.16f), Size(x(0.26f), y(0.26f)), CornerRadius(x(0.04f)), style = st)
            drawRoundRect(c, p(0.16f, 0.58f), Size(x(0.26f), y(0.26f)), CornerRadius(x(0.04f)), style = st)
            drawRoundRect(c, p(0.58f, 0.58f), Size(x(0.10f), y(0.10f)), CornerRadius(x(0.03f)))
            drawRoundRect(c, p(0.74f, 0.74f), Size(x(0.10f), y(0.10f)), CornerRadius(x(0.03f)))
            drawRoundRect(c, p(0.74f, 0.58f), Size(x(0.10f), y(0.08f)), CornerRadius(x(0.03f)))
        }
        SafariIcon.Trash -> {
            drawLine(c, p(0.18f, 0.28f), p(0.82f, 0.28f), strokeWidth = sw, cap = StrokeCap.Round)
            drawRoundRect(c, p(0.38f, 0.16f), Size(x(0.24f), y(0.12f)), CornerRadius(x(0.04f)), style = stroke)
            val body = roundedPath(listOf(p(0.26f, 0.28f), p(0.30f, 0.84f), p(0.70f, 0.84f), p(0.74f, 0.28f)), radius = x(0.09f))
            drawPath(body, c, style = stroke)
            drawLine(c, p(0.43f, 0.42f), p(0.43f, 0.70f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
            drawLine(c, p(0.57f, 0.42f), p(0.57f, 0.70f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
        }
        SafariIcon.Compass -> {
            drawCircle(c, radius = x(0.36f), center = p(0.50f, 0.50f), style = stroke)
            val needle = roundedPath(listOf(p(0.66f, 0.34f), p(0.56f, 0.56f), p(0.34f, 0.66f), p(0.44f, 0.44f)), radius = x(0.02f), closed = true)
            drawPath(needle, c, style = stroke)
        }
        SafariIcon.Copy -> {
            drawRoundRect(c, p(0.30f, 0.30f), Size(x(0.52f), y(0.56f)), CornerRadius(x(0.08f)), style = stroke)
            val back = Path().apply {
                moveTo(x(0.70f), y(0.28f))
                lineTo(x(0.70f), y(0.20f))
                cubicTo(x(0.70f), y(0.16f), x(0.67f), y(0.14f), x(0.63f), y(0.14f))
                lineTo(x(0.24f), y(0.14f))
                cubicTo(x(0.20f), y(0.14f), x(0.18f), y(0.17f), x(0.18f), y(0.21f))
                lineTo(x(0.18f), y(0.64f))
                cubicTo(x(0.18f), y(0.68f), x(0.21f), y(0.70f), x(0.26f), y(0.70f))
            }
            drawPath(back, c, style = stroke)
        }
        SafariIcon.Star, SafariIcon.StarFilled -> {
            val corners = buildList {
                for (i in 0 until 10) {
                    val angle = -PI / 2.0 + i * PI / 5.0
                    val r = if (i % 2 == 0) 0.38f else 0.16f
                    val px = x(0.50f + (cos(angle) * r).toFloat())
                    val py = y(0.52f + (sin(angle) * r).toFloat())
                    add(Offset(px, py))
                }
            }
            val star = roundedPath(corners, radius = x(0.045f), closed = true)
            if (icon == SafariIcon.StarFilled) drawPath(star, c) else drawPath(star, c, style = stroke)
        }
        SafariIcon.Glasses -> {
            drawCircle(c, radius = x(0.16f), center = p(0.30f, 0.54f), style = stroke)
            drawCircle(c, radius = x(0.16f), center = p(0.70f, 0.54f), style = stroke)
            drawLine(c, p(0.46f, 0.52f), p(0.54f, 0.52f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.14f, 0.52f), p(0.22f, 0.28f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.86f, 0.52f), p(0.78f, 0.28f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.Reader -> {
            drawLine(c, p(0.18f, 0.26f), p(0.82f, 0.26f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.18f, 0.43f), p(0.82f, 0.43f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.18f, 0.60f), p(0.82f, 0.60f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.18f, 0.77f), p(0.56f, 0.77f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.Desktop -> {
            drawRoundRect(c, p(0.12f, 0.20f), Size(x(0.76f), y(0.48f)), CornerRadius(x(0.07f)), style = stroke)
            drawLine(c, p(0.50f, 0.68f), p(0.50f, 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.32f, 0.82f), p(0.68f, 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.Mobile -> {
            drawRoundRect(c, p(0.28f, 0.14f), Size(x(0.44f), y(0.72f)), CornerRadius(x(0.08f)), style = stroke)
            drawLine(c, p(0.44f, 0.74f), p(0.56f, 0.74f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.Print -> {
            drawRoundRect(c, p(0.28f, 0.16f), Size(x(0.44f), y(0.22f)), CornerRadius(x(0.03f)), style = stroke)
            drawRoundRect(c, p(0.14f, 0.36f), Size(x(0.72f), y(0.34f)), CornerRadius(x(0.06f)), style = stroke)
            drawRoundRect(c, p(0.28f, 0.58f), Size(x(0.44f), y(0.28f)), CornerRadius(x(0.03f)), style = stroke)
        }
        SafariIcon.Download -> {
            drawCircle(c, radius = x(0.40f), center = p(0.50f, 0.50f), style = stroke)
            drawLine(c, p(0.50f, 0.28f), p(0.50f, 0.66f), strokeWidth = sw, cap = StrokeCap.Round)
            val arr = roundedPath(listOf(p(0.35f, 0.53f), p(0.50f, 0.68f), p(0.65f, 0.53f)), radius = x(0.06f))
            drawPath(arr, c, style = stroke)
        }
        SafariIcon.Clock, SafariIcon.History -> {
            drawCircle(c, radius = x(0.38f), center = p(0.50f, 0.50f), style = stroke)
            drawLine(c, p(0.50f, 0.28f), p(0.50f, 0.52f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.50f, 0.52f), p(0.66f, 0.60f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.FileVideo -> {
            drawPath(roundedPath(listOf(p(0.12f, 0.20f), p(0.88f, 0.20f), p(0.88f, 0.80f), p(0.12f, 0.80f)), radius = x(0.14f), closed = true), c, style = stroke)
            drawPath(roundedPath(listOf(p(0.41f, 0.36f), p(0.66f, 0.50f), p(0.41f, 0.64f)), radius = x(0.05f), closed = true), c, style = stroke)
        }
        SafariIcon.FileImage -> {
            drawPath(roundedPath(listOf(p(0.14f, 0.18f), p(0.86f, 0.18f), p(0.86f, 0.82f), p(0.14f, 0.82f)), radius = x(0.14f), closed = true), c, style = stroke)
            drawCircle(c, radius = x(0.07f), center = p(0.36f, 0.39f), style = stroke)
            drawPath(roundedPath(listOf(p(0.22f, 0.80f), p(0.60f, 0.50f), p(0.86f, 0.70f)), radius = x(0.08f)), c, style = stroke)
        }
        SafariIcon.FileDoc -> {
            drawPath(roundedPath(listOf(p(0.22f, 0.12f), p(0.58f, 0.12f), p(0.78f, 0.32f), p(0.78f, 0.88f), p(0.22f, 0.88f)), radius = x(0.09f), closed = true), c, style = stroke)
            listOf(0.52f, 0.68f).forEach { drawLine(c, p(0.36f, it), p(0.64f, it), strokeWidth = sw, cap = StrokeCap.Round) }
        }
        SafariIcon.FileArchive -> {
            drawPath(roundedPath(listOf(p(0.18f, 0.14f), p(0.82f, 0.14f), p(0.82f, 0.86f), p(0.18f, 0.86f)), radius = x(0.16f), closed = true), c, style = stroke)
            listOf(0.16f to 0.26f, 0.37f to 0.46f, 0.57f to 0.66f).forEach { (from, to) ->
                drawLine(c, p(0.50f, from), p(0.50f, to), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }
        SafariIcon.Wifi -> {
            listOf(0.56f, 0.34f).forEach { r ->
                drawArc(c, 225f, 90f, false, p(0.50f - r, 0.78f - r), Size(x(r * 2), y(r * 2)), style = stroke)
            }
            drawCircle(c, radius = x(0.08f), center = p(0.50f, 0.74f))
        }
        SafariIcon.CellBars -> {
            listOf(0.20f to 0.62f, 0.40f to 0.48f, 0.60f to 0.34f, 0.80f to 0.20f).forEach { (at, top) ->
                drawLine(c, p(at, top), p(at, 0.80f), strokeWidth = sw * 1.3f, cap = StrokeCap.Round)
            }
        }
        SafariIcon.Folder -> {
            drawPath(roundedPath(listOf(p(0.14f, 0.28f), p(0.40f, 0.28f), p(0.48f, 0.38f), p(0.86f, 0.38f), p(0.86f, 0.78f), p(0.14f, 0.78f)), radius = x(0.09f), closed = true), c, style = stroke)
        }
        SafariIcon.Pin -> {
            rotate(38f, pivot = p(0.5f, 0.5f)) {
                drawRoundRect(c, p(0.34f, 0.16f), Size(x(0.32f), y(0.12f)), CornerRadius(x(0.04f)), style = stroke)
                drawLine(c, p(0.40f, 0.28f), p(0.36f, 0.52f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(c, p(0.60f, 0.28f), p(0.64f, 0.52f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(c, p(0.28f, 0.52f), p(0.72f, 0.52f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(c, p(0.50f, 0.52f), p(0.50f, 0.86f), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }
        SafariIcon.Check -> {
            drawPath(roundedPath(listOf(p(0.20f, 0.53f), p(0.42f, 0.74f), p(0.82f, 0.28f)), radius = x(0.06f)), c, style = stroke)
        }
        SafariIcon.EllipsisCircle -> {
            drawCircle(c, radius = x(0.39f), center = p(0.50f, 0.50f), style = stroke)
            drawCircle(c, radius = x(0.045f), center = p(0.33f, 0.50f))
            drawCircle(c, radius = x(0.045f), center = p(0.50f, 0.50f))
            drawCircle(c, radius = x(0.045f), center = p(0.67f, 0.50f))
        }
        SafariIcon.Translate -> {
            drawLine(c, p(0.16f, 0.30f), p(0.52f, 0.30f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.34f, 0.18f), p(0.34f, 0.30f), strokeWidth = sw, cap = StrokeCap.Round)
            drawArc(c, 0f, 100f, false, p(0.18f, 0.18f), Size(x(0.32f), y(0.46f)), style = stroke)
            drawLine(c, p(0.22f, 0.34f), p(0.48f, 0.62f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
            val a = roundedPath(listOf(p(0.54f, 0.82f), p(0.70f, 0.43f), p(0.86f, 0.82f)), radius = x(0.06f))
            drawPath(a, c, style = stroke)
            drawLine(c, p(0.60f, 0.69f), p(0.80f, 0.69f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
        }
        SafariIcon.Waveform -> {
            val heights = listOf(0.24f, 0.56f, 0.78f, 0.42f, 0.66f, 0.28f)
            heights.forEachIndexed { idx, h ->
                val fx = 0.18f + idx * 0.128f
                drawLine(c, p(fx, 0.50f - h / 2f), p(fx, 0.50f + h / 2f), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }
        SafariIcon.Gear -> {
            // As iOS's gearshape: one outline with eight soft teeth, round a small hub
            val points = (0 until 8).flatMap { tooth ->
                listOf(-15.5 to 0.33f, -9.0 to 0.43f, 9.0 to 0.43f, 15.5 to 0.33f).map { (turn, reach) ->
                    val angle = (tooth * 45.0 - 90.0 + turn) * PI / 180.0
                    p(0.5f + (cos(angle) * reach).toFloat(), 0.5f + (sin(angle) * reach).toFloat())
                }
            }
            drawPath(roundedPath(points, radius = x(0.045f), closed = true), c, style = stroke)
            drawCircle(c, radius = x(0.13f), center = p(0.50f, 0.50f), style = stroke)
        }
        SafariIcon.Eraser, SafariIcon.Sparkles -> {
            val star = Path().apply {
                moveTo(x(0.516f), y(0.170f))
                quadraticTo(x(0.545f), y(0.455f), x(0.830f), y(0.484f))
                quadraticTo(x(0.875f), y(0.500f), x(0.830f), y(0.516f))
                quadraticTo(x(0.545f), y(0.545f), x(0.516f), y(0.830f))
                quadraticTo(x(0.500f), y(0.875f), x(0.484f), y(0.830f))
                quadraticTo(x(0.455f), y(0.545f), x(0.170f), y(0.516f))
                quadraticTo(x(0.125f), y(0.500f), x(0.170f), y(0.484f))
                quadraticTo(x(0.455f), y(0.455f), x(0.484f), y(0.170f))
                quadraticTo(x(0.500f), y(0.125f), x(0.516f), y(0.170f))
                close()
            }
            drawPath(star, c, style = stroke)
            drawCircle(c, radius = x(0.045f), center = p(0.78f, 0.22f))
        }
        SafariIcon.ExternalLink, SafariIcon.ArrowUpRight -> {
            drawLine(c, p(0.28f, 0.72f), p(0.74f, 0.26f), strokeWidth = sw, cap = StrokeCap.Round)
            val corner = roundedPath(listOf(p(0.42f, 0.26f), p(0.74f, 0.26f), p(0.74f, 0.58f)), radius = x(0.07f))
            drawPath(corner, c, style = stroke)
        }
        SafariIcon.HomeAdd -> {
            drawRoundRect(c, p(0.18f, 0.18f), Size(x(0.64f), y(0.64f)), CornerRadius(x(0.14f)), style = stroke)
            drawLine(c, p(0.50f, 0.34f), p(0.50f, 0.66f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.34f, 0.50f), p(0.66f, 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.Globe -> {
            drawCircle(c, radius = x(0.38f), center = p(0.50f, 0.50f), style = stroke)
            drawOval(c, topLeft = p(0.32f, 0.12f), size = Size(x(0.36f), y(0.76f)), style = Stroke(sw * 0.85f))
            drawLine(c, p(0.13f, 0.50f), p(0.87f, 0.50f), strokeWidth = sw * 0.85f)
            drawLine(c, p(0.19f, 0.31f), p(0.81f, 0.31f), strokeWidth = sw * 0.75f)
            drawLine(c, p(0.19f, 0.69f), p(0.81f, 0.69f), strokeWidth = sw * 0.75f)
        }
        SafariIcon.PrivateMask -> {
            val mask = Path().apply {
                moveTo(x(0.240f), y(0.347f))
                cubicTo(x(0.400f), y(0.290f), x(0.600f), y(0.290f), x(0.760f), y(0.347f))
                quadraticTo(x(0.820f), y(0.370f), x(0.820f), y(0.430f))
                lineTo(x(0.820f), y(0.570f))
                cubicTo(x(0.810f), y(0.710f), x(0.620f), y(0.750f), x(0.535f), y(0.615f))
                quadraticTo(x(0.500f), y(0.565f), x(0.465f), y(0.615f))
                cubicTo(x(0.380f), y(0.750f), x(0.190f), y(0.710f), x(0.180f), y(0.570f))
                lineTo(x(0.180f), y(0.430f))
                quadraticTo(x(0.180f), y(0.370f), x(0.240f), y(0.347f))
                close()
            }
            drawPath(mask, c, style = stroke)
            drawCircle(c, radius = x(0.065f), center = p(0.34f, 0.52f))
            drawCircle(c, radius = x(0.065f), center = p(0.66f, 0.52f))
        }
        SafariIcon.FaceId -> {
            val corner = Stroke(sw * 1.05f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(Path().apply { moveTo(x(0.16f), y(0.34f)); lineTo(x(0.16f), y(0.22f)); quadraticTo(x(0.16f), y(0.16f), x(0.22f), y(0.16f)); lineTo(x(0.34f), y(0.16f)) }, c, style = corner)
            drawPath(Path().apply { moveTo(x(0.66f), y(0.16f)); lineTo(x(0.78f), y(0.16f)); quadraticTo(x(0.84f), y(0.16f), x(0.84f), y(0.22f)); lineTo(x(0.84f), y(0.34f)) }, c, style = corner)
            drawPath(Path().apply { moveTo(x(0.16f), y(0.66f)); lineTo(x(0.16f), y(0.78f)); quadraticTo(x(0.16f), y(0.84f), x(0.22f), y(0.84f)); lineTo(x(0.34f), y(0.84f)) }, c, style = corner)
            drawPath(Path().apply { moveTo(x(0.66f), y(0.84f)); lineTo(x(0.78f), y(0.84f)); quadraticTo(x(0.84f), y(0.84f), x(0.84f), y(0.78f)); lineTo(x(0.84f), y(0.66f)) }, c, style = corner)
            drawLine(c, p(0.36f, 0.36f), p(0.36f, 0.44f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.64f, 0.36f), p(0.64f, 0.44f), strokeWidth = sw, cap = StrokeCap.Round)
            drawPath(roundedPath(listOf(p(0.50f, 0.36f), p(0.50f, 0.55f), p(0.45f, 0.55f)), radius = x(0.05f)), c, style = stroke)
            drawArc(c, 20f, 140f, false, p(0.33f, 0.48f), Size(x(0.34f), y(0.22f)), style = stroke)
        }
        SafariIcon.Warning -> {
            drawPath(roundedPath(listOf(p(0.50f, 0.14f), p(0.88f, 0.82f), p(0.12f, 0.82f)), radius = x(0.11f), closed = true), c, style = stroke)
            drawLine(c, p(0.50f, 0.40f), p(0.50f, 0.60f), strokeWidth = sw, cap = StrokeCap.Round)
            drawCircle(c, radius = x(0.035f), center = p(0.50f, 0.70f))
        }
        SafariIcon.CheckCircle -> {
            drawCircle(c, radius = x(0.38f), center = p(0.5f, 0.5f), style = stroke)
            drawPath(roundedPath(listOf(p(0.33f, 0.51f), p(0.45f, 0.63f), p(0.68f, 0.38f)), radius = x(0.05f)), c, style = stroke)
        }
        SafariIcon.ArrowRight -> {
            drawLine(c, p(0.16f, 0.50f), p(0.82f, 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
            drawPath(roundedPath(listOf(p(0.58f, 0.26f), p(0.83f, 0.50f), p(0.58f, 0.74f)), radius = x(0.06f)), c, style = stroke)
        }
        SafariIcon.Camera -> {
            drawRoundRect(c, topLeft = p(0.14f, 0.14f), size = Size(x(0.72f), y(0.72f)), cornerRadius = CornerRadius(x(0.22f)), style = stroke)
            drawCircle(c, x(0.17f), p(0.50f, 0.50f), style = stroke)
            drawCircle(c, sw * 0.65f, p(0.69f, 0.31f))
        }
        SafariIcon.Link -> {
            // Two open rings hooked through each other on the diagonal
            rotate(-45f, p(0.5f, 0.5f)) {
                val ring = CornerRadius(x(0.15f), x(0.15f))
                drawRoundRect(c, topLeft = p(0.08f, 0.36f), size = Size(x(0.50f), y(0.28f)), cornerRadius = ring, style = stroke)
                drawRoundRect(c, topLeft = p(0.42f, 0.36f), size = Size(x(0.50f), y(0.28f)), cornerRadius = ring, style = stroke)
            }
        }
        SafariIcon.Sort -> {
            drawLine(c, p(0.32f, 0.22f), p(0.32f, 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
            drawPath(roundedPath(listOf(p(0.20f, 0.34f), p(0.32f, 0.22f), p(0.44f, 0.34f)), radius = x(0.05f)), c, style = stroke)
            drawLine(c, p(0.68f, 0.22f), p(0.68f, 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
            drawPath(roundedPath(listOf(p(0.56f, 0.66f), p(0.68f, 0.78f), p(0.80f, 0.66f)), radius = x(0.05f)), c, style = stroke)
        }
        SafariIcon.Edit -> {
            drawPath(roundedPath(listOf(p(0.22f, 0.78f), p(0.28f, 0.56f), p(0.68f, 0.16f), p(0.84f, 0.32f), p(0.44f, 0.72f)), radius = x(0.06f), closed = true), c, style = stroke)
        }
        SafariIcon.Palette -> {
            drawCircle(c, radius = x(0.38f), center = p(0.50f, 0.50f), style = stroke)
            drawCircle(c, radius = x(0.06f), center = p(0.36f, 0.40f))
            drawCircle(c, radius = x(0.06f), center = p(0.54f, 0.30f))
            drawCircle(c, radius = x(0.06f), center = p(0.68f, 0.44f))
            drawCircle(c, radius = x(0.07f), center = p(0.56f, 0.66f))
        }
        SafariIcon.RefreshCircle -> {
            drawCircle(c, radius = x(0.40f), center = p(0.50f, 0.50f), style = stroke)
            drawArc(c, -40f, 260f, false, p(0.30f, 0.30f), Size(x(0.40f), y(0.40f)), style = Stroke(sw * 0.85f, cap = StrokeCap.Round))
        }
        SafariIcon.Eye -> {
            val eye = Path().apply {
                moveTo(x(0.132f), y(0.480f))
                quadraticTo(x(0.500f), y(0.150f), x(0.868f), y(0.480f))
                quadraticTo(x(0.890f), y(0.500f), x(0.868f), y(0.520f))
                quadraticTo(x(0.500f), y(0.850f), x(0.132f), y(0.520f))
                quadraticTo(x(0.110f), y(0.500f), x(0.132f), y(0.480f))
                close()
            }
            drawPath(eye, c, style = stroke)
            drawCircle(c, radius = x(0.12f), center = p(0.50f, 0.50f), style = stroke)
        }
        SafariIcon.EyeSlash -> {
            val eye = Path().apply {
                moveTo(x(0.132f), y(0.480f))
                quadraticTo(x(0.500f), y(0.150f), x(0.868f), y(0.480f))
                quadraticTo(x(0.890f), y(0.500f), x(0.868f), y(0.520f))
                quadraticTo(x(0.500f), y(0.850f), x(0.132f), y(0.520f))
                quadraticTo(x(0.110f), y(0.500f), x(0.132f), y(0.480f))
                close()
            }
            drawPath(eye, c, style = stroke)
            drawLine(c, p(0.20f, 0.20f), p(0.80f, 0.80f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.Play -> {
            drawPath(roundedPath(listOf(p(0.27f, 0.15f), p(0.85f, 0.50f), p(0.27f, 0.85f)), radius = x(0.1f), closed = true), c)
        }
        SafariIcon.Pause -> {
            drawRoundRect(c, p(0.26f, 0.20f), Size(x(0.18f), y(0.60f)), CornerRadius(x(0.07f)))
            drawRoundRect(c, p(0.56f, 0.20f), Size(x(0.18f), y(0.60f)), CornerRadius(x(0.07f)))
        }
        SafariIcon.AddBookmark -> {
            drawPath(roundedPath(listOf(p(0.26f, 0.16f), p(0.74f, 0.16f), p(0.74f, 0.86f), p(0.50f, 0.67f), p(0.26f, 0.86f)), radius = x(0.09f), closed = true), c, style = stroke)
        }
        SafariIcon.Info -> {
            drawCircle(c, radius = x(0.38f), center = p(0.50f, 0.50f), style = stroke)
            drawCircle(c, radius = x(0.04f), center = p(0.50f, 0.34f))
            drawLine(c, p(0.50f, 0.46f), p(0.50f, 0.70f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.ZoomIn -> {
            drawCircle(c, radius = x(0.27f), center = p(0.44f, 0.44f), style = stroke)
            drawLine(c, p(0.64f, 0.64f), p(0.84f, 0.84f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.44f, 0.32f), p(0.44f, 0.56f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
            drawLine(c, p(0.32f, 0.44f), p(0.56f, 0.44f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
        }
        SafariIcon.ZoomOut -> {
            drawCircle(c, radius = x(0.27f), center = p(0.44f, 0.44f), style = stroke)
            drawLine(c, p(0.64f, 0.64f), p(0.84f, 0.84f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.32f, 0.44f), p(0.56f, 0.44f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
        }
        SafariIcon.Scissors -> {
            drawCircle(c, radius = x(0.11f), center = p(0.24f, 0.28f), style = stroke)
            drawCircle(c, radius = x(0.11f), center = p(0.24f, 0.72f), style = stroke)
            drawLine(c, p(0.33f, 0.35f), p(0.84f, 0.72f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.33f, 0.65f), p(0.84f, 0.28f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.Key -> {
            drawCircle(c, radius = x(0.18f), center = p(0.34f, 0.50f), style = stroke)
            drawLine(c, p(0.52f, 0.50f), p(0.86f, 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.74f, 0.50f), p(0.74f, 0.64f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.84f, 0.50f), p(0.84f, 0.60f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.Sliders -> {
            drawLine(c, p(0.18f, 0.30f), p(0.82f, 0.30f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.18f, 0.70f), p(0.82f, 0.70f), strokeWidth = sw, cap = StrokeCap.Round)
            drawCircle(c, radius = x(0.10f), center = p(0.36f, 0.30f))
            drawCircle(c, radius = x(0.10f), center = p(0.64f, 0.70f))
        }
        SafariIcon.FilterLines -> {
            drawLine(c, p(0.16f, 0.28f), p(0.84f, 0.28f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.28f, 0.50f), p(0.72f, 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.40f, 0.72f), p(0.60f, 0.72f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.VerticalTabs -> {
            drawRoundRect(c, p(0.12f, 0.18f), Size(x(0.76f), y(0.64f)), CornerRadius(x(0.10f)), style = stroke)
            drawLine(c, p(0.36f, 0.18f), p(0.36f, 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.20f, 0.34f), p(0.28f, 0.34f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
            drawLine(c, p(0.20f, 0.50f), p(0.28f, 0.50f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
            drawLine(c, p(0.20f, 0.66f), p(0.28f, 0.66f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
        }
        SafariIcon.MoonStars -> {
            val moon = Path().apply {
                moveTo(x(0.535f), y(0.162f))
                cubicTo(x(0.320f), y(0.180f), x(0.160f), y(0.350f), x(0.160f), y(0.560f))
                cubicTo(x(0.160f), y(0.760f), x(0.330f), y(0.880f), x(0.540f), y(0.880f))
                cubicTo(x(0.680f), y(0.880f), x(0.790f), y(0.810f), x(0.845f), y(0.705f))
                quadraticTo(x(0.875f), y(0.645f), x(0.810f), y(0.668f))
                cubicTo(x(0.600f), y(0.720f), x(0.420f), y(0.550f), x(0.480f), y(0.310f))
                cubicTo(x(0.500f), y(0.250f), x(0.530f), y(0.210f), x(0.565f), y(0.190f))
                quadraticTo(x(0.620f), y(0.155f), x(0.535f), y(0.162f))
                close()
            }
            drawPath(moon, c, style = stroke)
            drawCircle(c, radius = x(0.045f), center = p(0.75f, 0.24f))
            drawCircle(c, radius = x(0.03f), center = p(0.84f, 0.38f))
        }
        SafariIcon.ShieldBan -> {
            val shield = shieldPath(s)
            drawPath(shield, c, style = stroke)
            drawCircle(c, radius = x(0.16f), center = p(0.50f, 0.49f), style = Stroke(sw * 0.9f))
            drawLine(c, p(0.39f, 0.60f), p(0.61f, 0.38f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
        }
        SafariIcon.MenuBarsLeft -> {
            // Exact iOS 27.3 photo-3 pill left icon: 3 left-aligned uneven bars (long, medium, short)
            drawLine(c, p(0.16f, 0.28f), p(0.84f, 0.28f), strokeWidth = sw * 1.15f, cap = StrokeCap.Round)
            drawLine(c, p(0.16f, 0.50f), p(0.84f, 0.50f), strokeWidth = sw * 1.15f, cap = StrokeCap.Round)
            drawLine(c, p(0.16f, 0.72f), p(0.60f, 0.72f), strokeWidth = sw * 1.15f, cap = StrokeCap.Round)
        }
        SafariIcon.Grid3x3 -> {
            val dotR = x(0.08f)
            val coords = listOf(0.26f, 0.50f, 0.74f)
            for (gx in coords) {
                for (gy in coords) {
                    drawRoundRect(
                        color = c,
                        topLeft = Offset(x(gx) - dotR, y(gy) - dotR),
                        size = Size(dotR * 2f, dotR * 2f),
                        cornerRadius = CornerRadius(dotR * 0.45f)
                    )
                }
            }
        }
        SafariIcon.ArrowDownLeftCircle -> {
            drawCircle(c, radius = x(0.40f), center = p(0.50f, 0.50f), style = Stroke(sw * 0.85f))
            drawLine(c, p(0.64f, 0.36f), p(0.38f, 0.62f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
            val head = roundedPath(listOf(p(0.38f, 0.46f), p(0.38f, 0.62f), p(0.54f, 0.62f)), radius = x(0.05f))
            drawPath(head, c, style = Stroke(sw * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        SafariIcon.BookmarkRibbon -> {
            drawPath(roundedPath(listOf(p(0.28f, 0.15f), p(0.72f, 0.15f), p(0.72f, 0.86f), p(0.50f, 0.69f), p(0.28f, 0.86f)), radius = x(0.09f), closed = true), c, style = stroke)
        }
        SafariIcon.Bell -> {
            val bell = Path().apply {
                moveTo(x(0.500f), y(0.160f))
                cubicTo(x(0.320f), y(0.160f), x(0.260f), y(0.340f), x(0.260f), y(0.520f))
                quadraticTo(x(0.260f), y(0.580f), x(0.230f), y(0.620f))
                lineTo(x(0.205f), y(0.655f))
                quadraticTo(x(0.175f), y(0.700f), x(0.230f), y(0.700f))
                lineTo(x(0.770f), y(0.700f))
                quadraticTo(x(0.825f), y(0.700f), x(0.795f), y(0.655f))
                lineTo(x(0.770f), y(0.620f))
                quadraticTo(x(0.740f), y(0.580f), x(0.740f), y(0.520f))
                cubicTo(x(0.740f), y(0.340f), x(0.680f), y(0.160f), x(0.500f), y(0.160f))
                close()
            }
            drawPath(bell, c, style = stroke)
            drawArc(c, 0f, 180f, false, p(0.40f, 0.70f), Size(x(0.20f), y(0.14f)), style = stroke)
        }
        SafariIcon.Puzzle -> {
            val pz = Path().apply {
                moveTo(x(0.300f), y(0.320f))
                lineTo(x(0.420f), y(0.320f))
                cubicTo(x(0.420f), y(0.160f), x(0.580f), y(0.160f), x(0.580f), y(0.320f))
                lineTo(x(0.640f), y(0.320f))
                quadraticTo(x(0.720f), y(0.320f), x(0.720f), y(0.400f))
                lineTo(x(0.720f), y(0.460f))
                cubicTo(x(0.860f), y(0.460f), x(0.860f), y(0.620f), x(0.720f), y(0.620f))
                lineTo(x(0.720f), y(0.720f))
                quadraticTo(x(0.720f), y(0.800f), x(0.640f), y(0.800f))
                lineTo(x(0.300f), y(0.800f))
                quadraticTo(x(0.220f), y(0.800f), x(0.220f), y(0.720f))
                lineTo(x(0.220f), y(0.400f))
                quadraticTo(x(0.220f), y(0.320f), x(0.300f), y(0.320f))
                close()
            }
            drawPath(pz, c, style = stroke)
        }
    }
}

@Composable
fun SafariCompassLogo(modifier: Modifier = Modifier, size: Dp = 64.dp) {
    // The launcher icon itself: an adaptive icon shows the middle 72 of its 108 units.
    Box(
        modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.23f)),
        contentAlignment = Alignment.Center
    ) {
        listOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground).forEach {
            Image(painterResource(it), contentDescription = null, modifier = Modifier.requiredSize(size * 1.5f))
        }
    }
}
