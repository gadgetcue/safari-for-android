package com.ios.safari.ui.components

import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.unit.toSize
import com.ios.safari.engine.WebWallpapers
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.AnimationVector1D
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import kotlinx.coroutines.launch
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.selected
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import dev.liquiddroid.portable.runeGlass
import com.ios.safari.ui.theme.SafariMotion
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.popupTint
import com.ios.safari.ui.theme.SafariTypography
import kotlin.math.abs
import kotlin.math.roundToInt

/** Dark glass has a black line round its sides. It goes outside the glass, which keeps its full width. */
private fun Modifier.toolbarShadowLine(shape: Shape): Modifier = drawWithCache {
    val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val brush = Brush.verticalGradient(
        0f to Color.Transparent, 0.15f to Color.Black.copy(alpha = 0.15f), 0.5f to Color.Black.copy(alpha = 0.45f),
        0.85f to Color.Black.copy(alpha = 0.15f), 1f to Color.Transparent
    )
    val width = 1.2.dp.toPx()
    onDrawBehind {
        clipPath(path, ClipOp.Difference) { drawPath(path, brush, style = Stroke(width)) }
    }
}

/**
 * The edge of Safari's toolbar glass, measured from iOS 27.3. Dark: light catches the top and bottom
 * and a black line closes the sides. Light: a grey line, strongest at the sides, faint top and bottom.
 */
private fun Modifier.toolbarRim(shape: Shape, dark: Boolean): Modifier = drawWithCache {
    // Stops run down the height: 0.15 is the 45 degree point of a round end, 0.5 its side
    fun vertical(color: Color, edge: Float, diagonal: Float, near: Float, side: Float) = Brush.verticalGradient(
        0f to color.copy(alpha = edge), 0.15f to color.copy(alpha = diagonal), 0.35f to color.copy(alpha = near),
        0.5f to color.copy(alpha = side), 0.65f to color.copy(alpha = near), 0.85f to color.copy(alpha = diagonal),
        1f to color.copy(alpha = edge)
    )
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = Path().apply { addOutline(outline) }
    val line = 0.67.dp.toPx()
    // The faint light down the sides closes the circle, so a round button never looks flattened
    val shine = vertical(Color.White, 0.3f, 0.15f, 0.1f, 0.09f)
    val edge = vertical(Color.Black, 0.11f, 0.2f, 0.28f, 0.31f)
    onDrawBehind {
        // Half of each stroke falls outside the clipped shape, so widths are doubled
        if (dark) {
            drawPath(path, shine, alpha = 0.35f, style = Stroke(line * 4f))
            drawPath(path, shine, style = Stroke(line * 2f))
        } else {
            drawPath(path, edge, style = Stroke(line * 2f))
        }
    }
}

/**
 * Authentic iOS 27.3 Liquid Glass material surface:
 * - Real blurred backdrop bitmap underneath (GPU Modifier.blur on Android 12+ / pre-blurred on 8-11)
 * - Diagonal specular rim reflection (lensing edge)
 * - Inner light sheen reacting to the user's Clear <-> Tinted Liquid Glass slider
 * - Soft ambient floating shadow (zero heavy rectangular chrome)
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    elevation: Dp = 14.dp,
    tintColor: Color? = null,
    borderColor: Color? = null,
    cornerRadiusDp: Float = 999f,
    enableLiveBlur: Boolean = true,
    popupBlur: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = SafariTheme.colors
    val base = tintColor ?: colors.glassSurface
    // Bars over a page: the Clear to Tinted slider sets how much colour is in the glass, over its whole length
    // 0 at the slider's default; a bar taking a page's colour (PageTint) starts with more of it
    val slid = if (tintColor == null) 0.6f * (colors.liquidGlassTint - 0.42f) else null
    val onPage = base.alpha > 0.75f
    fun slidAlpha(plain: Float, tinted: Float) = slid?.let { ((if (onPage) tinted else plain) + it).coerceIn(0.05f, 0.95f) }
    // The glass must bend at the same corners the shape has, or a sheet bulges into an oval
    val density = androidx.compose.ui.platform.LocalDensity.current
    val corner = if (shape is androidx.compose.foundation.shape.CornerBasedShape && shape != CircleShape) {
        with(density) { shape.topStart.toPx(androidx.compose.ui.geometry.Size(10_000f, 10_000f), this).toDp().value }
    } else cornerRadiusDp
    val rimBottom = borderColor ?: colors.glassBottomHighlight
    val source = if (enableLiveBlur) LocalGlassSource.current else null
    val frosted = LocalFrostedGlass.current
    val glasmio = LocalGlasmioGlass.current && source != null && android.os.Build.VERSION.SDK_INT >= 31
    val chrome = if (source == null && !popupBlur) LocalChromeBackdrop.current else null

    // Toolbar buttons and pills; menus, sheets and custom borders keep their own edge
    val bars = !popupBlur && borderColor == null
    // What Glasmio looks through where there is no web page: the screen under a pop-up or under the bars
    val enclosing = LocalEnclosingBackdrop.current
    val screen = if (usesGlasmio() && source == null) {
        (if (popupBlur) LocalBackdrop.current else chrome)?.takeIf { it !== enclosing }
    } else null

    Box(
        modifier = modifier
            .then(if (bars && colors.isDark) Modifier.toolbarShadowLine(shape) else Modifier)
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.16f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.48f else 0.18f)
            )
            .clip(shape)
            .then(if (popupBlur && source == null && screen == null) Modifier.backdropBlur() else Modifier)
            .then(if (chrome != null && screen == null) Modifier.backdropBlur(chrome, if (frosted) null else corner) else Modifier)
    ) {
        val seeThrough = popupBlur && LocalBackdrop.current != null && LocalBackdrop.current !== LocalEnclosingBackdrop.current
        if (glasmio && source != null && android.os.Build.VERSION.SDK_INT >= 31) {
            Box(
                Modifier.matchParentSize().glasmioGlass(
                    page = source,
                    shape = shape,
                    tint = base.copy(alpha = slidAlpha(0.28f, 0.55f) ?: (base.alpha * 0.7f).coerceIn(0.28f, 0.62f)),
                    fill = base.copy(alpha = 1f)
                )
            )
        } else if (screen != null && android.os.Build.VERSION.SDK_INT >= 31) {
            Box(
                Modifier.matchParentSize().glasmioOver(
                    screen = screen,
                    shape = shape,
                    tint = base.copy(alpha = if (popupBlur) 0.6f else (base.alpha * 0.7f).coerceIn(0.28f, 0.62f)),
                    fill = colors.background,
                    frost = if (popupBlur) 16.dp else 5.dp
                )
            )
        } else if (source != null) {
            // LiquidDroid samples and blurs the page; the edge lens on it is ours
            Box(
                Modifier.matchParentSize().runeGlass(
                    backdrop = source,
                    shape = shape,
                    tint = base.copy(
                        alpha = (if (frosted) slidAlpha(0.58f, 0.75f) else slidAlpha(0.32f, 0.59f))
                            ?: if (frosted) (base.alpha + 0.2f).coerceIn(0.4f, 0.75f) else (base.alpha * 0.75f).coerceIn(0.32f, 0.68f)
                    ),
                    fallback = base,
                    blur = if (frosted) 18.dp else 6.dp,
                    lens = !frosted,
                    // Bars keep the rim measured from iOS; sheets and menus take the lens's
                    shine = 0f
                )
            )
        } else {
            Box(Modifier.matchParentSize().background(base.copy(alpha = if (chrome != null && tintColor == null) {
                base.alpha.coerceIn(0.18f, 0.66f)
            } else if (seeThrough) (base.alpha - 0.2f).coerceIn(0.4f, 0.9f) else if (bars && enableLiveBlur && LocalOverWebPage.current) {
                // Over a web page there is no blur, so the fill lets it show while keeping labels readable
                (if (frosted) 0.9f else 0.8f) + 0.2f * (colors.liquidGlassTint - 0.42f)
            } else (base.alpha + 0.3f).coerceAtMost(0.96f))))
            // Menus and pop-ups have no outline, as in Safari; only a custom border draws one
            if (borderColor != null) Box(Modifier.matchParentSize().border(0.85.dp, Brush.linearGradient(listOf(colors.glassInnerHighlight, colors.glassBorder, rimBottom)), shape))
        }
        if (bars) {
            // Dark glass sits a clear step lighter than a black page
            if (colors.isDark) Box(Modifier.matchParentSize().background(Color.White.copy(alpha = 0.09f)))
            // Glasmio draws its own rim light
            if (!(glasmio || screen != null) || android.os.Build.VERSION.SDK_INT < 33) {
                Box(Modifier.matchParentSize().toolbarRim(shape, colors.isDark))
            }
        }

        // Foreground interactive content
        content()
    }
}

/**
 * Signature iOS 27.3 sculpted circular Liquid Glass button (48dp default).
 */
@Composable
fun LiquidGlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    enabled: Boolean = true,
    tintColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    LiquidGlassSurface(
        shape = CircleShape,
        elevation = 12.dp,
        tintColor = tintColor,
        borderColor = borderColor,
        modifier = modifier
            .liquidPress(enabled)
            .size(size)
            .clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center, content = content)
    }
}

/**
 * Pressable iOS spring bounce modifier (scales smoothly on press).
 */
@Composable
fun Modifier.iosBounceClick(
    enabled: Boolean = true,
    // Only for a control that should give way; by default a small one swells, as glass does on iOS
    scalePressed: Float? = null,
    onClick: () -> Unit
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    // Rows of text only highlight, as on iOS. Small round controls also answer the finger with size.
    var small by remember { mutableStateOf(false) }
    var width by remember { mutableIntStateOf(0) }
    val room = with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.toPx() }
    val held = scalePressed ?: (1f + (room / width.coerceAtLeast(1)).coerceAtMost(0.22f))
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) held else 1f,
        animationSpec = SafariMotion.bouncyPress,
        label = "iosBounce"
    )
    val limit = with(androidx.compose.ui.platform.LocalDensity.current) { 72.dp.roundToPx() }
    return this
        .onSizeChanged { small = it.width <= limit; width = it.width }
        .graphicsLayer {
            val shown = if (small) scale else 1f
            scaleX = shown
            scaleY = shown
        }
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = androidx.compose.foundation.LocalIndication.current,
            onClick = onClick
        )
}

/**
 * iOS 26/27 switch: a 64x28 track with a 39x24 capsule knob. While it is pressed or
 * dragged the knob lifts into a larger clear lens and stretches with its speed.
 */
@Composable
fun IosToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = SafariTheme.colors.green
) {
    val haptic = LocalHapticFeedback.current
    val colors = SafariTheme.colors
    val scope = rememberCoroutineScope()
    val latestChecked by rememberUpdatedState(checked)
    val latestChange by rememberUpdatedState(onCheckedChange)
    val position = remember { Animatable(if (checked) 1f else 0f) }
    var pressed by remember { mutableStateOf(false) }
    // Liquid Glass UI's switch: springs of speed 15 to travel, 40 to follow a finger, 16 to swell
    val travelling by remember { derivedStateOf { !pressed && kotlin.math.abs(position.value - position.targetValue) > 0.08f } }
    val lift by animateFloatAsState(
        targetValue = if (pressed || travelling) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 256f),
        label = "switchLift"
    )
    LaunchedEffect(checked) {
        position.animateTo(if (checked) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 225f))
    }
    val off = if (colors.isDark) Color(0x5C787880) else Color(0x33787878)

    fun settle(target: Boolean) {
        scope.launch { position.animateTo(if (target) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 225f)) }
        if (target != latestChecked) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            latestChange(target)
        }
    }

    val glass = rememberGraphicsLayer()
    val shader = remember { if (glassOpticsSupported) glassShader() else null }

    Canvas(
        modifier = modifier
            .size(width = 64.dp, height = 28.dp)
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                onClick { settle(!latestChecked); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    pressed = true
                    var dragged = false
                    var fraction = position.value
                    val travel = 21.dp.toPx()
                    var last = down.position.x
                    var up = false
                    // Where the finger has been in the last 80 ms, to tell a flick
                    val trail = ArrayDeque<Pair<Long, Float>>()
                    trail.add(down.uptimeMillis to down.position.x)
                    var speed = 0f
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        // A parent took the gesture, or the finger is scrolling the list the switch is in
                        if (change.isConsumed || (!dragged && isScrolling(change.position, down.position))) break
                        trail.add(change.uptimeMillis to change.position.x)
                        while (trail.size > 2 && change.uptimeMillis - trail.first().first > 80) trail.removeFirst()
                        if (!change.pressed) {
                            val span = change.uptimeMillis - trail.first().first
                            if (span in 1..160) speed = (change.position.x - trail.first().second).toDp().value / span
                            up = true
                            change.consume()
                            break
                        }
                        if (!dragged && kotlin.math.abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) dragged = true
                        if (dragged) {
                            fraction = (fraction + (change.position.x - last) / travel).coerceIn(0f, 1f)
                            change.consume()
                            val goal = fraction
                            scope.launch { position.animateTo(goal, spring(dampingRatio = 1f, stiffness = 1600f)) }
                        }
                        last = change.position.x
                    }
                    pressed = false
                    val flicked = kotlin.math.abs(speed) >= 0.11f
                    if (up) settle(if (!dragged) !latestChecked else if (flicked) speed > 0f else fraction >= 0.5f)
                    else if (dragged) settle(latestChecked)
                }
            }
    ) {
        val t = position.value
        drawRoundRect(lerp(off, activeColor, t.coerceIn(0f, 1f)), cornerRadius = CornerRadius(size.height / 2f))
        val stretch = (kotlin.math.abs(position.velocity) / 40f).coerceAtMost(0.18f)
        val grow = 1f + 0.55f * lift
        val width = 39.dp.toPx() * grow * (1f + stretch)
        val height = 24.dp.toPx() * grow * (1f - stretch * 0.4f)
        val centerX = 21.5.dp.toPx() + 21.dp.toPx() * t
        val topLeft = Offset(centerX - width / 2f, center.y - height / 2f)
        val knob = Size(width, height)
        val round = CornerRadius(height / 2f)
        drawRoundRect(Color.Black.copy(alpha = 0.10f), topLeft + Offset(0f, 1.5.dp.toPx()), knob, round)
        // Lifted, the knob is a lens over the track
        knobLens(glass, shader, topLeft, knob, lift, colors.cardBackground) {
            drawRoundRect(lerp(off, activeColor, position.value.coerceIn(0f, 1f)), cornerRadius = CornerRadius(this@Canvas.size.height / 2f), size = this@Canvas.size)
        }
        // Solid at rest, see-through with a bright rim while lifted
        drawRoundRect(Color.White.copy(alpha = (1f - lift).coerceIn(0.06f, 1f)), topLeft, knob, round)
        if (lift > 0.01f) {
            drawRoundRect(Color.White.copy(alpha = lift.coerceIn(0f, 1f) * 0.9f), topLeft, knob, round, style = Stroke(1.2.dp.toPx()))
        }
    }
}

/**
 * True once a finger on a control is plainly moving up or down: it is scrolling the list, and the
 * control must neither act on it nor consume it. Asked before the list has moved the control along.
 */
internal fun AwaitPointerEventScope.isScrolling(at: Offset, from: Offset): Boolean {
    val down = kotlin.math.abs(at.y - from.y)
    return down > viewConfiguration.touchSlop && down > kotlin.math.abs(at.x - from.x)
}

/**
 * iOS 27 slider: a thin track with a white capsule knob that lifts into a clear lens while held.
 */
@Composable
fun IosGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    // The finger has let go, for a change too heavy to make while it is still moving
    onValueChangeFinished: () -> Unit = {}
) {
    val colors = SafariTheme.colors
    val latestChange by rememberUpdatedState(onValueChange)
    val latestFinished by rememberUpdatedState(onValueChangeFinished)
    var pressed by remember { mutableStateOf(false) }
    val lift by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = SafariMotion.iosSpring(dampingRatio = 0.62f, stiffness = 420f),
        label = "sliderLift"
    )
    val rest = if (colors.isDark) Color(0x5C787880) else Color(0x33787878)

    val glass = rememberGraphicsLayer()
    val shader = remember { if (glassOpticsSupported) glassShader() else null }

    Canvas(
        modifier = modifier
            .height(36.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                setProgress { target -> latestChange(target.coerceIn(0f, 1f)); latestFinished(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val knobWidth = 37.dp.toPx()
                    val travel = (size.width - knobWidth).coerceAtLeast(1f)
                    fun report(x: Float) = latestChange(((x - knobWidth / 2f) / travel).coerceIn(0f, 1f))
                    pressed = true
                    var dragged = false
                    var scrolled = false
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed || (!dragged && isScrolling(change.position, down.position))) {
                            scrolled = !dragged
                            break
                        }
                        if (!change.pressed) {
                            if (!dragged) report(change.position.x)
                            change.consume()
                            break
                        }
                        if (!dragged && kotlin.math.abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) dragged = true
                        if (dragged) {
                            report(change.position.x)
                            change.consume()
                        }
                    }
                    pressed = false
                    if (!scrolled) latestFinished()
                }
            }
    ) {
        val knobWidth = 37.dp.toPx()
        val line = 6.dp.toPx()
        val centerX = knobWidth / 2f + (size.width - knobWidth) * value.coerceIn(0f, 1f)
        val top = center.y - line / 2f
        val corner = CornerRadius(line / 2f)
        drawRoundRect(rest, Offset(0f, top), Size(size.width, line), corner)
        drawRoundRect(colors.accent, Offset(0f, top), Size(centerX, line), corner)
        val width = knobWidth * (1f + 0.3f * lift)
        val height = 24.dp.toPx() * (1f + 0.3f * lift)
        val topLeft = Offset(centerX - width / 2f, center.y - height / 2f)
        val knob = Size(width, height)
        val round = CornerRadius(height / 2f)
        drawRoundRect(Color.Black.copy(alpha = 0.14f), topLeft + Offset(0f, 1.5.dp.toPx()), knob, round)
        knobLens(glass, shader, topLeft, knob, lift, colors.cardBackground) {
            drawRoundRect(rest, Offset(0f, top), Size(this@Canvas.size.width, line), corner)
            drawRoundRect(colors.accent, Offset(0f, top), Size(centerX, line), corner)
        }
        drawRoundRect(Color.White.copy(alpha = (1f - lift).coerceIn(0.06f, 1f)), topLeft, knob, round)
        drawRoundRect(rest, topLeft, knob, round, style = Stroke(0.7.dp.toPx()))
    }
}

/**
 * Authentic iOS 27 segmented capsule pill with animated sliding liquid thumb.
 */
@Composable
fun IosSegmentedControl(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    val haptic = LocalHapticFeedback.current
    val tabs = rememberLiquidTabs(items.size.coerceAtLeast(1), selectedIndex)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .liquidBar(tabs)
            .background(if (colors.isDark) Color(0xFF2C2C30) else Color(0x1E767680), CircleShape)
            .liquidTabGestures(tabs, onSelected)
    ) {
        val labels = rememberLensSource()
        if (items.isNotEmpty()) LiquidTabLens(tabs, resting = if (colors.isDark) Color(0xFF636368) else Color.White, behind = labels)
        Row(modifier = Modifier.fillMaxSize().lensSource(labels).padding(3.dp)) {
            items.forEachIndexed { idx, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .semantics {
                            role = Role.Tab
                            selected = idx == selectedIndex
                            onClick { onSelected(idx); true }
                        }
                        .graphicsLayer {
                            val swell = if (idx == tabs.motion.over) 1f + TAB_MAGNIFY * tabs.frame.lift else 1f
                            scaleX = swell
                            scaleY = swell
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = SafariTypography.footnote.copy(
                            fontWeight = if (idx == selectedIndex) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = colors.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Safari's sheets are a lifted grey in dark mode, with a lighter grey for their rows. */
@Composable
internal fun SheetColors(content: @Composable () -> Unit) {
    val colors = SafariTheme.colors
    val sheet = if (colors.isDark) colors.copy(groupedBackground = Color(0xFF1C1C1E), cardBackground = Color(0xFF2C2C2E)) else colors
    CompositionLocalProvider(com.ios.safari.ui.theme.LocalSafariColors provides sheet, content = content)
}

/**
 * Concentric rounded-32dp iOS 27 modal bottom sheet with grabber handle & swipe-down dismiss.
 */
@Composable
fun IosBottomSheetOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    heightFraction: Float = 0.86f,
    backgroundColor: Color? = null,
    // For sheets with their own title bar: the list then reaches the top edge, under the drag strip
    dragStripOverContent: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    SheetColors {
        val colors = SafariTheme.colors
        var dragOffsetY by remember { mutableFloatStateOf(0f) }
        // The sheet is recorded while a menu is open over it, so the menu can blur it
        val own = rememberBackdrop(LocalBackdrop.current != null, OpenMenus.count.intValue > 0)

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(SafariMotion.quickFade),
            exit = fadeOut(SafariMotion.quickFade)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                animationSpec = SafariMotion.sheetSpring,
                initialOffsetY = { it }
            ),
            exit = slideOutVertically(
                animationSpec = SafariMotion.sheetSpring,
                targetOffsetY = { it }
            )
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxSize(heightFraction)
                        .offset { IntOffset(0, dragOffsetY.roundToInt().coerceAtLeast(0)) }
                        .shadow(28.dp, RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp))
                        .clip(RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp))
                        .backdropSource(own)
                        // Full sheets are solid in Safari: no page colour shows through them
                        .background(backgroundColor ?: colors.groupedBackground)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    val dragStrip: @Composable () -> Unit = {
                        // Grabber handle
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onDragEnd = {
                                            if (dragOffsetY > 170f) {
                                                dragOffsetY = 0f
                                                onDismiss()
                                            } else {
                                                dragOffsetY = 0f
                                            }
                                        },
                                        onDragCancel = { dragOffsetY = 0f },
                                        onVerticalDrag = { _, delta ->
                                            dragOffsetY = (dragOffsetY + delta).coerceAtLeast(0f)
                                        }
                                    )
                                }
                                .padding(top = 9.dp, bottom = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 40.dp, height = 5.dp)
                                    .clip(CircleShape)
                                    // No grabber shows on Safari's sheets; the strip still drags
                                    .background(Color.Transparent)
                            )
                        }
                    }
                    val body: @Composable ColumnScope.() -> Unit = {
                        CompositionLocalProvider(LocalBackdrop provides own, LocalEnclosingBackdrop provides own) { content() }
                    }
                    if (dragStripOverContent) {
                        Box {
                            Column(Modifier.fillMaxSize()) { body() }
                            dragStrip()
                        }
                    } else {
                        dragStrip()
                        body()
                    }
                }
            }
        }
    }
}

/**
 * Centered iOS 27 Liquid Glass rounded-28dp alert dialog with pill action buttons.
 */
@Composable
fun IosAlertDialog(
    title: String,
    message: String? = null,
    confirmText: String,
    isDestructive: Boolean = false,
    dismissText: String = "Cancel",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    customContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val colors = SafariTheme.colors
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val source = remember { LastTouch.spot(density) }
    val drop = rememberDrop(true)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(304.dp)
                .dropFrom(source, { drop.value }, 28.dp, popupShadowAlpha(colors.isDark))
                .popupGlass(colors, 28.dp, lifted = false)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = SafariTypography.headline.copy(fontSize = 18.sp),
                color = colors.label,
                textAlign = TextAlign.Center
            )
            if (!message.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = SafariTypography.footnote,
                    color = colors.secondaryLabel,
                    textAlign = TextAlign.Center
                )
            }
            if (customContent != null) {
                Spacer(Modifier.height(14.dp))
                customContent()
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .iosBounceClick { onDismiss() }
                        .clip(CircleShape)
                        .background(colors.pillBackground),
                    contentAlignment = Alignment.Center
                ) {
                    Text(dismissText, style = SafariTypography.headline.copy(fontSize = 15.5.sp), color = colors.label)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .iosBounceClick { onConfirm() }
                        .clip(CircleShape)
                        .background(if (isDestructive) colors.destructive else colors.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(confirmText, style = SafariTypography.headline.copy(fontSize = 15.5.sp), color = Color.White)
                }
            }
        }
    }
}

/** The title already over the page, which a group's header then does not say again. */
val LocalPageTitle = androidx.compose.runtime.staticCompositionLocalOf<String?> { null }

/**
 * iOS 27 concentric inset grouped card (20dp radius).
 */
@Composable
fun IosInsetGroup(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    backgroundColor: Color? = null,
    /** A link that ends the footer, or stands under the group by itself. */
    footerLink: String? = null,
    onFooterLink: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = SafariTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (header != null && header != LocalPageTitle.current) {
            Text(
                text = header.uppercase(),
                style = SafariTypography.caption.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp
                ),
                color = colors.secondaryLabel,
                modifier = Modifier.padding(start = 18.dp, bottom = 7.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(backgroundColor ?: colors.cardBackground),
            content = content
        )
        if (footer != null || footerLink != null) {
            Text(
                text = androidx.compose.ui.text.buildAnnotatedString {
                    append(footer.orEmpty())
                    if (footerLink != null) {
                        if (footer != null) append(" ")
                        val link = androidx.compose.ui.text.LinkAnnotation.Clickable(
                            "footer", androidx.compose.ui.text.TextLinkStyles(androidx.compose.ui.text.SpanStyle(color = colors.accent))
                        ) { onFooterLink() }
                        pushLink(link)
                        append(footerLink)
                        pop()
                    }
                },
                style = SafariTypography.caption.copy(fontWeight = FontWeight.Normal),
                color = colors.secondaryLabel,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 7.dp)
            )
        }
    }
}

@Composable
fun IosRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    leadingIcon: SafariIcon? = null,
    leadingIconBg: Color? = null,
    leadingIconTint: Color = SafariTheme.colors.accent,
    titleColor: Color = SafariTheme.colors.label,
    showChevron: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    /** A picture in place of [leadingIcon]. */
    leading: (@Composable () -> Unit)? = null,
    // Keep last: rows pass it as a trailing lambda, and anything after it would take that lambda instead
    onClick: (() -> Unit)? = null
) {
    val colors = SafariTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        } else if (leadingIcon != null) {
            if (leadingIconBg != null) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(leadingIconBg),
                    contentAlignment = Alignment.Center
                ) {
                    SafariGlyph(leadingIcon, Color.White, size = 17.dp, strokeWidth = 2f)
                }
            } else {
                SafariGlyph(leadingIcon, leadingIconTint, size = 21.dp)
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = SafariTypography.body,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = SafariTypography.footnote,
                    color = colors.secondaryLabel,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (value != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                style = SafariTypography.body,
                color = colors.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
        if (showChevron) {
            Spacer(Modifier.width(6.dp))
            SafariGlyph(SafariIcon.ChevronRight, colors.tertiaryLabel, size = 16.dp)
        }
    }
}

@Composable
fun IosDivider(startIndent: Dp = 16.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startIndent),
        thickness = 0.5.dp,
        color = SafariTheme.colors.separator
    )
}

object SafariWallpapers {
    val all = listOf(
        "default" to "Clean",
        "ocean" to "Ocean Glass",
        "sunset" to "Sunset Glow",
        "aurora" to "Aurora Mint",
        "lavender" to "Lavender Dusk",
        "coral" to "Coral Reef",
        "sand" to "Warm Sand",
        "obsidian" to "Midnight",
        "peaks" to "Dusk Peaks",
        "dunes" to "Dunes",
        "tide" to "Tide",
        "meadow" to "Meadow",
        "starlight" to "Starlight",
        "petals" to "Petals",
        "ember" to "Ember"
    )
}

@Composable
fun SafariWallpaperBackground(
    wallpaperId: String,
    isPrivate: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    val solid = if (isPrivate) null else ColorWallpaper.rgb(wallpaperId)
    if (solid != null) {
        // Exactly the colour picked, in light and dark mode alike
        Box(modifier.fillMaxSize().background(Color(0xFF000000.toInt() or solid)))
        return
    }
    if (!isPrivate && PhotoWallpaper.isPhoto(wallpaperId)) {
        PhotoWallpaperBackground(wallpaperId, modifier)
        return
    }
    if (!isPrivate && WebWallpapers.isWeb(wallpaperId)) {
        Box(modifier.fillMaxSize()) {
            WebWallpaperBackground(wallpaperId)
            if (colors.isDark && !isDarkWallpaper(wallpaperId)) Box(Modifier.fillMaxSize().background(Color(0x99000000)))
        }
        return
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (isPrivate) {
            drawRect(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1D1D24), Color(0xFF111116), Color(0xFF181620))
                )
            )
            drawCircle(
                Brush.radialGradient(
                    colors = listOf(Color(0x365E5CE6), Color.Transparent),
                    center = Offset(w * 0.25f, h * 0.22f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.25f, h * 0.22f)
            )
            drawCircle(
                Brush.radialGradient(
                    colors = listOf(Color(0x2864D2FF), Color.Transparent),
                    center = Offset(w * 0.85f, h * 0.72f),
                    radius = w * 0.75f
                ),
                radius = w * 0.75f,
                center = Offset(w * 0.85f, h * 0.72f)
            )
            return@Canvas
        }

        when (if (wallpaperId.startsWith("online:")) "ocean" else wallpaperId) {
            "ocean" -> {
                drawRect(Brush.linearGradient(listOf(Color(0xFFD6F0FF), Color(0xFFB3D9FF), Color(0xFFE0ECFF))))
                drawCircle(Brush.radialGradient(listOf(Color(0xB840C4FF), Color.Transparent), Offset(w * 0.2f, h * 0.15f), w * 0.9f), w * 0.9f, Offset(w * 0.2f, h * 0.15f))
                drawCircle(Brush.radialGradient(listOf(Color(0x997C4DFF), Color.Transparent), Offset(w * 0.9f, h * 0.65f), w * 0.8f), w * 0.8f, Offset(w * 0.9f, h * 0.65f))
                drawCircle(Brush.radialGradient(listOf(Color(0x8864FFDA), Color.Transparent), Offset(w * 0.25f, h * 0.85f), w * 0.7f), w * 0.7f, Offset(w * 0.25f, h * 0.85f))
            }
            "sunset" -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFFFFE5D0), Color(0xFFFFC1CC), Color(0xFFD8C2FF))))
                drawCircle(Brush.radialGradient(listOf(Color(0xBBFF8A65), Color.Transparent), Offset(w * 0.8f, h * 0.2f), w * 0.85f), w * 0.85f, Offset(w * 0.8f, h * 0.2f))
                drawCircle(Brush.radialGradient(listOf(Color(0xAAFF4081), Color.Transparent), Offset(w * 0.15f, h * 0.65f), w * 0.75f), w * 0.75f, Offset(w * 0.15f, h * 0.65f))
            }
            "aurora" -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFFCCFBF1), Color(0xFFDBEAFE), Color(0xFFEDE9FE))))
                drawCircle(Brush.radialGradient(listOf(Color(0xAA2DD4BF), Color.Transparent), Offset(w * 0.2f, h * 0.25f), w * 0.9f), w * 0.9f, Offset(w * 0.2f, h * 0.25f))
                drawCircle(Brush.radialGradient(listOf(Color(0x9934D399), Color.Transparent), Offset(w * 0.85f, h * 0.75f), w * 0.75f), w * 0.75f, Offset(w * 0.85f, h * 0.75f))
            }
            "lavender" -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFFF3E8FF), Color(0xFFE0E7FF), Color(0xFFFCE7F3))))
                drawCircle(Brush.radialGradient(listOf(Color(0xAA9C88FF), Color.Transparent), Offset(w * 0.75f, h * 0.18f), w * 0.8f), w * 0.8f, Offset(w * 0.75f, h * 0.18f))
                drawCircle(Brush.radialGradient(listOf(Color(0x88F472B6), Color.Transparent), Offset(w * 0.2f, h * 0.78f), w * 0.8f), w * 0.8f, Offset(w * 0.2f, h * 0.78f))
            }
            "coral" -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFFFFE4E1), Color(0xFFFFD6A5), Color(0xFFFFF1E6))))
                drawCircle(Brush.radialGradient(listOf(Color(0xAAFF758F), Color.Transparent), Offset(w * 0.25f, h * 0.2f), w * 0.8f), w * 0.8f, Offset(w * 0.25f, h * 0.2f))
                drawCircle(Brush.radialGradient(listOf(Color(0x99FFB703), Color.Transparent), Offset(w * 0.85f, h * 0.7f), w * 0.7f), w * 0.7f, Offset(w * 0.85f, h * 0.7f))
            }
            "sand" -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFFF5EFE6), Color(0xFFE8DFCA), Color(0xFFF8F4EE))))
                drawCircle(Brush.radialGradient(listOf(Color(0x88D4A373), Color.Transparent), Offset(w * 0.75f, h * 0.3f), w * 0.85f), w * 0.85f, Offset(w * 0.75f, h * 0.3f))
            }
            "obsidian" -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0A0F1C))))
                drawCircle(Brush.radialGradient(listOf(Color(0x663B82F6), Color.Transparent), Offset(w * 0.2f, h * 0.2f), w * 0.85f), w * 0.85f, Offset(w * 0.2f, h * 0.2f))
                drawCircle(Brush.radialGradient(listOf(Color(0x558B5CF6), Color.Transparent), Offset(w * 0.8f, h * 0.75f), w * 0.8f), w * 0.8f, Offset(w * 0.8f, h * 0.75f))
            }
            else -> if (!drawScene(wallpaperId)) drawRect(colors.groupedBackground)
        }
        if (colors.isDark && !isDarkWallpaper(wallpaperId) && wallpaperId != "default") {
            drawRect(Color(0x99000000))
        }
    }
}

/** True for an icon that is nearly all clear or white, judged from a small grid of its pixels. */
private fun isWhiteMark(icon: Bitmap): Boolean {
    var clear = 0
    var white = 0
    var other = 0
    for (x in 0 until 12) for (y in 0 until 12) {
        val pixel = runCatching { icon.getPixel((x * icon.width + icon.width / 2) / 12, (y * icon.height + icon.height / 2) / 12) }
            .getOrElse { return false }
        if (pixel ushr 24 < 128) clear++
        else if ((pixel shr 16 and 255) > 225 && (pixel shr 8 and 255) > 225 && (pixel and 255) > 225) white++
        else other++
    }
    // A solid white square has no mark to show on any ground, so it needs clear around it
    return clear > 14 && white > 4 && other * 8 < white
}

@Composable
fun SiteMonogramAvatar(
    title: String,
    url: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    cornerRadius: Dp = 15.dp,
    favicon: Bitmap? = null,
    backgroundColor: Color? = null
) {
    val labelChar = remember(title, url) {
        val clean = url.removePrefix("https://").removePrefix("http://").removePrefix("www.")
        val base = if (title.isNotBlank()) title.trim() else clean
        base.firstOrNull()?.uppercase() ?: "S"
    }
    val palette = listOf(
        Color(0xFF007AFF), Color(0xFF34C759), Color(0xFFFF9500),
        Color(0xFFFF3B30), Color(0xFFAF52DE), Color(0xFF5856D6),
        Color(0xFF00C7BE), Color(0xFF30B0C7), Color(0xFFFF2D55),
        Color(0xFF1C1C1E)
    )
    val picked = remember(url, title) {
        val idx = abs((url.ifBlank { title }).hashCode()) % palette.size
        palette[idx]
    }
    // The near-black tile would vanish into a dark card
    val autoColor = if (picked == Color(0xFF1C1C1E) && SafariTheme.colors.isDark) Color(0xFF48484A) else picked
    val whiteMark = remember(favicon) { favicon != null && !favicon.isRecycled && isWhiteMark(favicon) }
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .shadow(2.dp, shape, ambientColor = Color.Black.copy(0.10f))
            .clip(shape)
            // A white mark on a clear ground (GitHub's, for dark tabs) would vanish on a white tile
            .background(if (favicon == null) backgroundColor ?: autoColor else if (whiteMark) Color(0xFF24292F) else Color.White),
        contentAlignment = Alignment.Center
    ) {
        if (favicon != null && !favicon.isRecycled) {
            Image(
                bitmap = favicon.asImageBitmap(),
                contentDescription = title,
                modifier = Modifier.fillMaxSize().padding(size * 0.16f),
                contentScale = ContentScale.Fit
            )
        } else {
            Text(
                text = labelChar,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.42f).sp
            )
        }
    }
}

/** The one pop-up menu style: a rounded glass-tinted card that grows from its button. */
@Composable
fun IosDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") growFrom: Float = 0.7f,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = com.ios.safari.ui.theme.LocalAppColors.current ?: SafariTheme.colors
    // Where the button is, so the menu can pour out of it
    var button by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    Box(Modifier.onGloballyPositioned {
        it.parentLayoutCoordinates?.let { parent ->
            button = androidx.compose.ui.geometry.Rect(parent.positionOnScreen(), parent.size.toSize())
        }
    })
    GlassMenuPopup(expanded, onDismissRequest, colors, button, modifier) {
        androidx.compose.runtime.CompositionLocalProvider(com.ios.safari.ui.theme.LocalSafariColors provides colors) {
            // Material's menu rows would otherwise use its own smaller label size
            val material = androidx.compose.material3.MaterialTheme.typography
            androidx.compose.material3.MaterialTheme(
                colorScheme = androidx.compose.material3.MaterialTheme.colorScheme,
                typography = material.copy(labelLarge = com.ios.safari.ui.theme.SafariTypography.body)
            ) { content() }
        }
    }
}
