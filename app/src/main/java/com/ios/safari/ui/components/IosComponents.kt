package com.ios.safari.ui.components

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.sp
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariMotion
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import kotlin.math.abs
import kotlin.math.roundToInt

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
    backdropBitmap: Bitmap? = null,
    cornerRadiusDp: Float = 999f,
    enableLiveBlur: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = SafariTheme.colors
    val base = tintColor ?: colors.glassSurface
    val rimBottom = borderColor ?: colors.glassBottomHighlight
    val blurRadiusDp = 24f + colors.liquidGlassTint * 16f
    val composeSource = if (enableLiveBlur) LocalComposeBlurSourceView.current?.get() else null
    val webSnap = if (enableLiveBlur) LocalWebViewBlurSnapshot.current else null

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.16f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.48f else 0.18f)
            )
            .clip(shape)
    ) {
        // Zero-flash Live Blur (scroll-locked WebView snapshot OR scroll-reactive Compose RenderNode)
        if (enableLiveBlur && (webSnap != null || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && composeSource != null))) {
            LiveGpuBlurLayer(
                blurRadiusDp = blurRadiusDp,
                saturation = 1.72f,
                cornerRadiusDp = cornerRadiusDp,
                composeSourceView = composeSource,
                webSnapshot = webSnap,
                modifier = Modifier.matchParentSize()
            )
        } else if (backdropBitmap != null && !backdropBitmap.isRecycled) {
            Image(
                bitmap = backdropBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .let {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            it.blur(blurRadiusDp.dp)
                        } else {
                            it
                        }
                    }
            )
        }

        // Optical tinted refraction veil controlled by iOS 27 Liquid Glass slider
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            base.copy(alpha = (base.alpha + 0.06f).coerceAtMost(0.86f)),
                            base.copy(alpha = (base.alpha - 0.06f).coerceAtLeast(0.16f)),
                            base.copy(alpha = (base.alpha + 0.02f).coerceAtMost(0.82f))
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(400f, 200f)
                    )
                )
        )

        // Subtle inner top specular reflection (gives the convex "liquid lens" sheen)
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.34f),
                        0.38f to Color.Transparent,
                        1f to Color.Black.copy(alpha = if (colors.isDark) 0.12f else 0.03f)
                    )
                )
        )

        // Crisp diagonal Liquid Glass specular rim border
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(
                    width = 0.85.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            colors.glassInnerHighlight,
                            colors.glassBorder,
                            rimBottom
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(260f, 180f)
                    ),
                    shape = shape
                )
        )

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
    backdropBitmap: Bitmap? = null,
    content: @Composable BoxScope.() -> Unit
) {
    LiquidGlassSurface(
        shape = CircleShape,
        elevation = 12.dp,
        tintColor = tintColor,
        borderColor = borderColor,
        backdropBitmap = backdropBitmap,
        modifier = modifier
            .size(size)
            .iosBounceClick(enabled = enabled, scalePressed = 0.91f, onClick = onClick)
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
    scalePressed: Float = 0.93f,
    onClick: () -> Unit
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) scalePressed else 1f,
        animationSpec = SafariMotion.bouncyPress,
        label = "iosBounce"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}

/**
 * Exact iOS UISwitch replica with animated sliding white knob & green active track.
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
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = SafariMotion.iosSpring(dampingRatio = 0.72f, stiffness = 500f),
        label = "switchOffset"
    )
    val trackColor = if (checked) activeColor else {
        if (colors.isDark) Color(0xFF39393D) else Color(0xFFE9E9EA)
    }
    Box(
        modifier = modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(27.dp)
                .shadow(3.dp, CircleShape, ambientColor = Color.Black.copy(0.25f))
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

/**
 * iOS 27 Liquid Glass transparency slider (Clear <-> Tinted).
 */
@Composable
fun IosGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = 0f..1f,
        modifier = modifier,
        colors = SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = colors.accent,
            inactiveTrackColor = colors.pillBackground
        )
    )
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
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val segmentWidthPx = if (items.isNotEmpty()) trackWidthPx / items.size else 0f
    val thumbOffsetX by animateFloatAsState(
        targetValue = selectedIndex * segmentWidthPx,
        animationSpec = SafariMotion.iosSpring(dampingRatio = 0.78f, stiffness = 460f),
        label = "segmentThumb"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(CircleShape)
            .background(if (colors.isDark) Color(0xFF2C2C30) else Color(0x1E767680))
            .padding(3.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
    ) {
        if (segmentWidthPx > 0f) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbOffsetX.roundToInt(), 0) }
                    .width(with(density) { segmentWidthPx.toDp() })
                    .fillMaxSize()
                    .shadow(3.dp, CircleShape, ambientColor = Color.Black.copy(0.18f))
                    .clip(CircleShape)
                    .background(if (colors.isDark) Color(0xFF636368) else Color.White)
            )
        }
        Row(modifier = Modifier.fillMaxSize()) {
            items.forEachIndexed { idx, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (idx != selectedIndex) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelected(idx)
                            }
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

/**
 * Concentric rounded-32dp iOS 27 modal bottom sheet with grabber handle & swipe-down dismiss.
 */
@Composable
fun IosBottomSheetOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    heightFraction: Float = 0.86f,
    backgroundColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = SafariTheme.colors
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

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
                    .shadow(28.dp, RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
                    .clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
                    .background(backgroundColor ?: colors.groupedBackground)
                    .border(
                        0.8.dp,
                        Brush.verticalGradient(listOf(colors.glassInnerHighlight, colors.glassBorder)),
                        RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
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
                            .background(colors.tertiaryLabel)
                    )
                }
                content()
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
                .shadow(28.dp, RoundedCornerShape(28.dp))
                .clip(RoundedCornerShape(28.dp))
                .background(colors.glassElevated)
                .border(
                    0.85.dp,
                    Brush.linearGradient(listOf(colors.glassInnerHighlight, colors.glassBorder)),
                    RoundedCornerShape(28.dp)
                )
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
                        .clip(CircleShape)
                        .background(colors.pillBackground)
                        .iosBounceClick { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(dismissText, style = SafariTypography.headline.copy(fontSize = 15.5.sp), color = colors.label)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(if (isDestructive) colors.destructive else colors.accent)
                        .iosBounceClick { onConfirm() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(confirmText, style = SafariTypography.headline.copy(fontSize = 15.5.sp), color = Color.White)
                }
            }
        }
    }
}

/**
 * iOS 27 concentric inset grouped card (20dp radius).
 */
@Composable
fun IosInsetGroup(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    backgroundColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = SafariTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (header != null) {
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
        if (footer != null) {
            Text(
                text = footer,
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
        if (leadingIcon != null) {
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
                maxLines = 1,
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
        "obsidian" to "Midnight"
    )
}

@Composable
fun SafariWallpaperBackground(
    wallpaperId: String,
    isPrivate: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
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

        when (wallpaperId) {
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
            else -> drawRect(colors.groupedBackground)
        }
        if (colors.isDark && wallpaperId != "obsidian" && wallpaperId != "default") {
            drawRect(Color(0x99000000))
        }
    }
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
    val autoColor = remember(url, title) {
        val idx = abs((url.ifBlank { title }).hashCode()) % palette.size
        palette[idx]
    }
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .shadow(2.dp, shape, ambientColor = Color.Black.copy(0.10f))
            .clip(shape)
            .background(if (favicon != null) Color.White else (backgroundColor ?: autoColor)),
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
