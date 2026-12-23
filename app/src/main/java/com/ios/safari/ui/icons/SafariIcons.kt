package com.ios.safari.ui.icons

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
    Assistant, PlusSquare, ShieldHalf, ReportBubble, FindDoc, HalfCircle, Shrink
}

@Composable
fun SafariGlyph(
    icon: SafariIcon,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    strokeWidth: Float = 1.85f
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension
        val sw = (strokeWidth / 24f) * s
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawGlyph(icon, tint, s, sw, stroke)
    }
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
            val shield = Path().apply {
                moveTo(x(0.50f), y(0.10f))
                cubicTo(x(0.62f), y(0.18f), x(0.72f), y(0.21f), x(0.83f), y(0.21f))
                cubicTo(x(0.84f), y(0.58f), x(0.72f), y(0.78f), x(0.50f), y(0.90f))
                cubicTo(x(0.28f), y(0.78f), x(0.16f), y(0.58f), x(0.17f), y(0.21f))
                cubicTo(x(0.28f), y(0.21f), x(0.38f), y(0.18f), x(0.50f), y(0.10f))
                close()
            }
            drawPath(shield, c, style = stroke)
            val half = Path().apply {
                moveTo(x(0.50f), y(0.12f))
                cubicTo(x(0.38f), y(0.18f), x(0.28f), y(0.21f), x(0.18f), y(0.22f))
                cubicTo(x(0.17f), y(0.58f), x(0.28f), y(0.78f), x(0.50f), y(0.89f))
                close()
            }
            drawPath(half, c)
        }
        SafariIcon.ReportBubble -> {
            val bubble = Path().apply {
                moveTo(x(0.28f), y(0.16f))
                lineTo(x(0.72f), y(0.16f))
                cubicTo(x(0.82f), y(0.16f), x(0.87f), y(0.21f), x(0.87f), y(0.31f))
                lineTo(x(0.87f), y(0.57f))
                cubicTo(x(0.87f), y(0.67f), x(0.82f), y(0.72f), x(0.72f), y(0.72f))
                lineTo(x(0.50f), y(0.72f))
                lineTo(x(0.32f), y(0.88f))
                lineTo(x(0.32f), y(0.72f))
                lineTo(x(0.28f), y(0.72f))
                cubicTo(x(0.18f), y(0.72f), x(0.13f), y(0.67f), x(0.13f), y(0.57f))
                lineTo(x(0.13f), y(0.31f))
                cubicTo(x(0.13f), y(0.21f), x(0.18f), y(0.16f), x(0.28f), y(0.16f))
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
        SafariIcon.HalfCircle -> {
            drawCircle(c, radius = x(0.39f), center = p(0.5f, 0.5f), style = stroke)
            drawArc(c, startAngle = 90f, sweepAngle = 180f, useCenter = true, topLeft = p(0.11f, 0.11f), size = Size(x(0.78f), y(0.78f)))
            drawArc(c, startAngle = -90f, sweepAngle = 180f, useCenter = true, topLeft = p(0.32f, 0.32f), size = Size(x(0.36f), y(0.36f)))
        }
        SafariIcon.Shrink -> {
            drawLine(c, p(0.19f, 0.19f), p(0.40f, 0.40f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.60f, 0.60f), p(0.81f, 0.81f), strokeWidth = sw, cap = StrokeCap.Round)
            drawPath(Path().apply { moveTo(x(0.17f), y(0.38f)); lineTo(x(0.17f), y(0.17f)); lineTo(x(0.38f), y(0.17f)) }, c, style = stroke)
            drawPath(Path().apply { moveTo(x(0.83f), y(0.62f)); lineTo(x(0.83f), y(0.83f)); lineTo(x(0.62f), y(0.83f)) }, c, style = stroke)
        }
        SafariIcon.Back -> {
            val path = Path().apply {
                moveTo(x(0.64f), y(0.18f))
                lineTo(x(0.32f), y(0.50f))
                lineTo(x(0.64f), y(0.82f))
            }
            drawPath(path, c, style = stroke)
        }
        SafariIcon.Forward -> {
            val path = Path().apply {
                moveTo(x(0.36f), y(0.18f))
                lineTo(x(0.68f), y(0.50f))
                lineTo(x(0.36f), y(0.82f))
            }
            drawPath(path, c, style = stroke)
        }
        SafariIcon.ChevronRight -> {
            val path = Path().apply {
                moveTo(x(0.38f), y(0.24f))
                lineTo(x(0.64f), y(0.50f))
                lineTo(x(0.38f), y(0.76f))
            }
            drawPath(path, c, style = stroke)
        }
        SafariIcon.ChevronUp -> {
            val path = Path().apply {
                moveTo(x(0.24f), y(0.62f))
                lineTo(x(0.50f), y(0.36f))
                lineTo(x(0.76f), y(0.62f))
            }
            drawPath(path, c, style = stroke)
        }
        SafariIcon.ChevronDown -> {
            val path = Path().apply {
                moveTo(x(0.24f), y(0.38f))
                lineTo(x(0.50f), y(0.64f))
                lineTo(x(0.76f), y(0.38f))
            }
            drawPath(path, c, style = stroke)
        }
        SafariIcon.Share, SafariIcon.ShareArrowBox -> {
            val box = Path().apply {
                moveTo(x(0.35f), y(0.38f))
                lineTo(x(0.20f), y(0.38f))
                lineTo(x(0.20f), y(0.86f))
                lineTo(x(0.80f), y(0.86f))
                lineTo(x(0.80f), y(0.38f))
                lineTo(x(0.65f), y(0.38f))
            }
            drawPath(box, c, style = stroke)
            drawLine(c, p(0.50f, 0.14f), p(0.50f, 0.60f), strokeWidth = sw, cap = StrokeCap.Round)
            val arrow = Path().apply {
                moveTo(x(0.35f), y(0.29f))
                lineTo(x(0.50f), y(0.14f))
                lineTo(x(0.65f), y(0.29f))
            }
            drawPath(arrow, c, style = stroke)
        }
        SafariIcon.Book -> {
            val left = Path().apply {
                moveTo(x(0.50f), y(0.26f))
                cubicTo(x(0.36f), y(0.18f), x(0.20f), y(0.18f), x(0.12f), y(0.22f))
                lineTo(x(0.12f), y(0.78f))
                cubicTo(x(0.20f), y(0.74f), x(0.36f), y(0.74f), x(0.50f), y(0.82f))
                close()
            }
            val right = Path().apply {
                moveTo(x(0.50f), y(0.26f))
                cubicTo(x(0.64f), y(0.18f), x(0.80f), y(0.18f), x(0.88f), y(0.22f))
                lineTo(x(0.88f), y(0.78f))
                cubicTo(x(0.80f), y(0.74f), x(0.64f), y(0.74f), x(0.50f), y(0.82f))
                close()
            }
            drawPath(left, c, style = stroke)
            drawPath(right, c, style = stroke)
        }
        SafariIcon.Tabs -> {
            // square.on.square: the front one low and to the right
            drawRoundRect(c, topLeft = p(0.34f, 0.35f), size = Size(x(0.52f), y(0.52f)), cornerRadius = CornerRadius(x(0.11f)), style = stroke)
            val back = Path().apply {
                moveTo(x(0.23f), y(0.66f))
                cubicTo(x(0.17f), y(0.66f), x(0.14f), y(0.62f), x(0.14f), y(0.56f))
                lineTo(x(0.14f), y(0.25f))
                cubicTo(x(0.14f), y(0.18f), x(0.18f), y(0.14f), x(0.25f), y(0.14f))
                lineTo(x(0.56f), y(0.14f))
                cubicTo(x(0.62f), y(0.14f), x(0.66f), y(0.17f), x(0.66f), y(0.23f))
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
            // arrow.clockwise: three quarters of a ring from the right round to the top, head pointing on
            drawArc(c, startAngle = -5f, sweepAngle = 275f, useCenter = false, topLeft = p(0.19f, 0.22f), size = Size(x(0.62f), y(0.62f)), style = stroke)
            val tip = Path().apply {
                moveTo(x(0.49f), y(0.08f))
                lineTo(x(0.64f), y(0.22f))
                lineTo(x(0.49f), y(0.36f))
            }
            drawPath(tip, c, style = stroke)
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
            val shield = Path().apply {
                moveTo(x(0.50f), y(0.12f))
                lineTo(x(0.82f), y(0.24f))
                cubicTo(x(0.82f), y(0.56f), x(0.68f), y(0.76f), x(0.50f), y(0.88f))
                cubicTo(x(0.32f), y(0.76f), x(0.18f), y(0.56f), x(0.18f), y(0.24f))
                close()
            }
            drawPath(shield, c, style = stroke)
            if (icon == SafariIcon.LockShield) {
                drawLine(c, p(0.38f, 0.50f), p(0.47f, 0.59f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(c, p(0.47f, 0.59f), p(0.64f, 0.41f), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }
        SafariIcon.ShieldFilled -> {
            val shield = Path().apply {
                moveTo(x(0.50f), y(0.12f))
                lineTo(x(0.82f), y(0.24f))
                cubicTo(x(0.82f), y(0.56f), x(0.68f), y(0.76f), x(0.50f), y(0.88f))
                cubicTo(x(0.32f), y(0.76f), x(0.18f), y(0.56f), x(0.18f), y(0.24f))
                close()
            }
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
            drawRect(c, p(0.58f, 0.58f), Size(x(0.10f), y(0.10f)))
            drawRect(c, p(0.74f, 0.74f), Size(x(0.10f), y(0.10f)))
            drawRect(c, p(0.74f, 0.58f), Size(x(0.10f), y(0.08f)))
        }
        SafariIcon.Trash -> {
            drawLine(c, p(0.18f, 0.28f), p(0.82f, 0.28f), strokeWidth = sw, cap = StrokeCap.Round)
            drawRoundRect(c, p(0.38f, 0.16f), Size(x(0.24f), y(0.12f)), CornerRadius(x(0.04f)), style = stroke)
            val body = Path().apply {
                moveTo(x(0.26f), y(0.28f))
                lineTo(x(0.30f), y(0.84f))
                lineTo(x(0.70f), y(0.84f))
                lineTo(x(0.74f), y(0.28f))
            }
            drawPath(body, c, style = stroke)
            drawLine(c, p(0.43f, 0.42f), p(0.43f, 0.70f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
            drawLine(c, p(0.57f, 0.42f), p(0.57f, 0.70f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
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
            val star = Path().apply {
                for (i in 0 until 10) {
                    val angle = -PI / 2.0 + i * PI / 5.0
                    val r = if (i % 2 == 0) 0.38f else 0.16f
                    val px = x(0.50f + (cos(angle) * r).toFloat())
                    val py = y(0.52f + (sin(angle) * r).toFloat())
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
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
            val arr = Path().apply {
                moveTo(x(0.35f), y(0.53f))
                lineTo(x(0.50f), y(0.68f))
                lineTo(x(0.65f), y(0.53f))
            }
            drawPath(arr, c, style = stroke)
        }
        SafariIcon.Clock, SafariIcon.History -> {
            drawCircle(c, radius = x(0.38f), center = p(0.50f, 0.50f), style = stroke)
            drawLine(c, p(0.50f, 0.28f), p(0.50f, 0.52f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(c, p(0.50f, 0.52f), p(0.66f, 0.60f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.Folder -> {
            val f = Path().apply {
                moveTo(x(0.14f), y(0.28f))
                lineTo(x(0.40f), y(0.28f))
                lineTo(x(0.48f), y(0.38f))
                lineTo(x(0.86f), y(0.38f))
                lineTo(x(0.86f), y(0.78f))
                lineTo(x(0.14f), y(0.78f))
                close()
            }
            drawPath(f, c, style = stroke)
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
            val path = Path().apply {
                moveTo(x(0.20f), y(0.53f))
                lineTo(x(0.42f), y(0.74f))
                lineTo(x(0.82f), y(0.28f))
            }
            drawPath(path, c, style = stroke)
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
            val a = Path().apply {
                moveTo(x(0.54f), y(0.82f))
                lineTo(x(0.70f), y(0.44f))
                lineTo(x(0.86f), y(0.82f))
            }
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
            drawCircle(c, radius = x(0.16f), center = p(0.50f, 0.50f), style = stroke)
            drawCircle(c, radius = x(0.32f), center = p(0.50f, 0.50f), style = Stroke(sw * 1.15f))
            for (i in 0 until 8) {
                val angle = i * PI / 4.0
                val x1 = 0.50f + (cos(angle) * 0.33f).toFloat()
                val y1 = 0.50f + (sin(angle) * 0.33f).toFloat()
                val x2 = 0.50f + (cos(angle) * 0.44f).toFloat()
                val y2 = 0.50f + (sin(angle) * 0.44f).toFloat()
                drawLine(c, p(x1, y1), p(x2, y2), strokeWidth = sw * 1.35f, cap = StrokeCap.Round)
            }
        }
        SafariIcon.Eraser, SafariIcon.Sparkles -> {
            val star = Path().apply {
                moveTo(x(0.50f), y(0.14f))
                quadraticTo(x(0.53f), y(0.47f), x(0.86f), y(0.50f))
                quadraticTo(x(0.53f), y(0.53f), x(0.50f), y(0.86f))
                quadraticTo(x(0.47f), y(0.53f), x(0.14f), y(0.50f))
                quadraticTo(x(0.47f), y(0.47f), x(0.50f), y(0.14f))
                close()
            }
            drawPath(star, c, style = stroke)
            drawCircle(c, radius = x(0.045f), center = p(0.78f, 0.22f))
        }
        SafariIcon.ExternalLink, SafariIcon.ArrowUpRight -> {
            drawLine(c, p(0.28f, 0.72f), p(0.74f, 0.26f), strokeWidth = sw, cap = StrokeCap.Round)
            val corner = Path().apply {
                moveTo(x(0.42f), y(0.26f))
                lineTo(x(0.74f), y(0.26f))
                lineTo(x(0.74f), y(0.58f))
            }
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
                moveTo(x(0.18f), y(0.38f))
                cubicTo(x(0.32f), y(0.28f), x(0.68f), y(0.28f), x(0.82f), y(0.38f))
                lineTo(x(0.82f), y(0.60f))
                cubicTo(x(0.78f), y(0.72f), x(0.62f), y(0.74f), x(0.54f), y(0.62f))
                lineTo(x(0.50f), y(0.56f))
                lineTo(x(0.46f), y(0.62f))
                cubicTo(x(0.38f), y(0.74f), x(0.22f), y(0.72f), x(0.18f), y(0.60f))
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
            drawPath(Path().apply { moveTo(x(0.50f), y(0.36f)); lineTo(x(0.50f), y(0.55f)); lineTo(x(0.45f), y(0.55f)) }, c, style = stroke)
            drawArc(c, 20f, 140f, false, p(0.33f, 0.48f), Size(x(0.34f), y(0.22f)), style = stroke)
        }
        SafariIcon.Warning -> {
            val tri = Path().apply {
                moveTo(x(0.50f), y(0.16f))
                lineTo(x(0.86f), y(0.80f))
                lineTo(x(0.14f), y(0.80f))
                close()
            }
            drawPath(tri, c, style = stroke)
            drawLine(c, p(0.50f, 0.40f), p(0.50f, 0.60f), strokeWidth = sw, cap = StrokeCap.Round)
            drawCircle(c, radius = x(0.035f), center = p(0.50f, 0.70f))
        }
        SafariIcon.Sort -> {
            drawLine(c, p(0.32f, 0.22f), p(0.32f, 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
            drawPath(Path().apply { moveTo(x(0.20f), y(0.34f)); lineTo(x(0.32f), y(0.22f)); lineTo(x(0.44f), y(0.34f)) }, c, style = stroke)
            drawLine(c, p(0.68f, 0.22f), p(0.68f, 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
            drawPath(Path().apply { moveTo(x(0.56f), y(0.66f)); lineTo(x(0.68f), y(0.78f)); lineTo(x(0.80f), y(0.66f)) }, c, style = stroke)
        }
        SafariIcon.Edit -> {
            val p1 = Path().apply {
                moveTo(x(0.22f), y(0.78f))
                lineTo(x(0.28f), y(0.56f))
                lineTo(x(0.68f), y(0.16f))
                lineTo(x(0.84f), y(0.32f))
                lineTo(x(0.44f), y(0.72f))
                close()
            }
            drawPath(p1, c, style = stroke)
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
                moveTo(x(0.12f), y(0.50f))
                quadraticTo(x(0.50f), y(0.16f), x(0.88f), y(0.50f))
                quadraticTo(x(0.50f), y(0.84f), x(0.12f), y(0.50f))
                close()
            }
            drawPath(eye, c, style = stroke)
            drawCircle(c, radius = x(0.12f), center = p(0.50f, 0.50f), style = stroke)
        }
        SafariIcon.EyeSlash -> {
            val eye = Path().apply {
                moveTo(x(0.12f), y(0.50f))
                quadraticTo(x(0.50f), y(0.16f), x(0.88f), y(0.50f))
                quadraticTo(x(0.50f), y(0.84f), x(0.12f), y(0.50f))
                close()
            }
            drawPath(eye, c, style = stroke)
            drawLine(c, p(0.20f, 0.20f), p(0.80f, 0.80f), strokeWidth = sw, cap = StrokeCap.Round)
        }
        SafariIcon.Play -> {
            val tri = Path().apply {
                moveTo(x(0.28f), y(0.18f))
                lineTo(x(0.82f), y(0.50f))
                lineTo(x(0.28f), y(0.82f))
                close()
            }
            drawPath(tri, c)
        }
        SafariIcon.Pause -> {
            drawRoundRect(c, p(0.26f, 0.20f), Size(x(0.18f), y(0.60f)), CornerRadius(x(0.05f)))
            drawRoundRect(c, p(0.56f, 0.20f), Size(x(0.18f), y(0.60f)), CornerRadius(x(0.05f)))
        }
        SafariIcon.AddBookmark -> {
            val bm = Path().apply {
                moveTo(x(0.26f), y(0.18f))
                lineTo(x(0.74f), y(0.18f))
                lineTo(x(0.74f), y(0.84f))
                lineTo(x(0.50f), y(0.66f))
                lineTo(x(0.26f), y(0.84f))
                close()
            }
            drawPath(bm, c, style = stroke)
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
                moveTo(x(0.58f), y(0.16f))
                cubicTo(x(0.34f), y(0.16f), x(0.16f), y(0.34f), x(0.16f), y(0.56f))
                cubicTo(x(0.16f), y(0.76f), x(0.33f), y(0.88f), x(0.54f), y(0.88f))
                cubicTo(x(0.69f), y(0.88f), x(0.81f), y(0.79f), x(0.86f), y(0.66f))
                cubicTo(x(0.62f), y(0.73f), x(0.42f), y(0.56f), x(0.48f), y(0.31f))
                cubicTo(x(0.50f), y(0.24f), x(0.54f), y(0.19f), x(0.58f), y(0.16f))
                close()
            }
            drawPath(moon, c, style = stroke)
            drawCircle(c, radius = x(0.045f), center = p(0.75f, 0.24f))
            drawCircle(c, radius = x(0.03f), center = p(0.84f, 0.38f))
        }
        SafariIcon.ShieldBan -> {
            val shield = Path().apply {
                moveTo(x(0.50f), y(0.12f))
                lineTo(x(0.82f), y(0.24f))
                cubicTo(x(0.82f), y(0.56f), x(0.68f), y(0.76f), x(0.50f), y(0.88f))
                cubicTo(x(0.32f), y(0.76f), x(0.18f), y(0.56f), x(0.18f), y(0.24f))
                close()
            }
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
            val head = Path().apply {
                moveTo(x(0.38f), y(0.46f))
                lineTo(x(0.38f), y(0.62f))
                lineTo(x(0.54f), y(0.62f))
            }
            drawPath(head, c, style = Stroke(sw * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        SafariIcon.BookmarkRibbon -> {
            val bm = Path().apply {
                moveTo(x(0.28f), y(0.16f))
                lineTo(x(0.72f), y(0.16f))
                lineTo(x(0.72f), y(0.84f))
                lineTo(x(0.50f), y(0.68f))
                lineTo(x(0.28f), y(0.84f))
                close()
            }
            drawPath(bm, c, style = stroke)
        }
        SafariIcon.Bell -> {
            val bell = Path().apply {
                moveTo(x(0.50f), y(0.16f))
                cubicTo(x(0.32f), y(0.16f), x(0.26f), y(0.34f), x(0.26f), y(0.54f))
                lineTo(x(0.18f), y(0.70f))
                lineTo(x(0.82f), y(0.70f))
                lineTo(x(0.74f), y(0.54f))
                cubicTo(x(0.74f), y(0.34f), x(0.68f), y(0.16f), x(0.50f), y(0.16f))
                close()
            }
            drawPath(bell, c, style = stroke)
            drawArc(c, 0f, 180f, false, p(0.40f, 0.70f), Size(x(0.20f), y(0.14f)), style = stroke)
        }
        SafariIcon.Puzzle -> {
            val pz = Path().apply {
                moveTo(x(0.22f), y(0.32f))
                lineTo(x(0.42f), y(0.32f))
                cubicTo(x(0.42f), y(0.16f), x(0.58f), y(0.16f), x(0.58f), y(0.32f))
                lineTo(x(0.72f), y(0.32f))
                lineTo(x(0.72f), y(0.46f))
                cubicTo(x(0.86f), y(0.46f), x(0.86f), y(0.62f), x(0.72f), y(0.62f))
                lineTo(x(0.72f), y(0.80f))
                lineTo(x(0.22f), y(0.80f))
                close()
            }
            drawPath(pz, c, style = stroke)
        }
    }
}

@Composable
fun SafariCompassLogo(modifier: Modifier = Modifier, size: Dp = 64.dp) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension
        val r = s / 2f
        val center = Offset(r, r)

        // Outer white ring shadow plate
        drawCircle(color = Color.White, radius = r, center = center)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF39D0FF), Color(0xFF1998FF), Color(0xFF0867E6)),
                center = Offset(r, r * 0.72f),
                radius = r * 1.25f
            ),
            radius = r * 0.86f,
            center = center
        )

        // Tick marks
        for (i in 0 until 60) {
            val angle = Math.toRadians(i * 6.0)
            val isMajor = i % 5 == 0
            val inner = r * if (isMajor) 0.68f else 0.74f
            val outer = r * 0.81f
            drawLine(
                color = Color.White.copy(alpha = if (isMajor) 0.96f else 0.65f),
                start = Offset(
                    center.x + (cos(angle) * inner).toFloat(),
                    center.y + (sin(angle) * inner).toFloat()
                ),
                end = Offset(
                    center.x + (cos(angle) * outer).toFloat(),
                    center.y + (sin(angle) * outer).toFloat()
                ),
                strokeWidth = if (isMajor) s * 0.022f else s * 0.012f,
                cap = StrokeCap.Round
            )
        }

        // Tilted needle
        rotate(45f, pivot = center) {
            val tip = r * 0.74f
            val halfW = r * 0.125f
            val northLeft = Path().apply {
                moveTo(center.x, center.y - tip)
                lineTo(center.x - halfW, center.y)
                lineTo(center.x, center.y)
                close()
            }
            val northRight = Path().apply {
                moveTo(center.x, center.y - tip)
                lineTo(center.x + halfW, center.y)
                lineTo(center.x, center.y)
                close()
            }
            val southLeft = Path().apply {
                moveTo(center.x, center.y + tip)
                lineTo(center.x - halfW, center.y)
                lineTo(center.x, center.y)
                close()
            }
            val southRight = Path().apply {
                moveTo(center.x, center.y + tip)
                lineTo(center.x + halfW, center.y)
                lineTo(center.x, center.y)
                close()
            }
            drawPath(northLeft, Color(0xFFFF453A))
            drawPath(northRight, Color(0xFFD92117))
            drawPath(southLeft, Color.White)
            drawPath(southRight, Color(0xFFD5DAE3))
        }
    }
}
