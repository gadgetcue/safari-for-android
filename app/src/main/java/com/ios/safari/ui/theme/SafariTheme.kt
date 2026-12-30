package com.ios.safari.ui.theme

import androidx.compose.ui.graphics.luminance
import android.graphics.Bitmap
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp

@Immutable
data class SafariColors(
    val isDark: Boolean,
    val isPrivate: Boolean,
    val background: Color,
    val secondaryBackground: Color,
    val tertiaryBackground: Color,
    val groupedBackground: Color,
    val cardBackground: Color,
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val separator: Color,
    val opaqueSeparator: Color,
    val accent: Color,
    val destructive: Color,
    val green: Color,
    val orange: Color,
    val purple: Color,
    val glassSurface: Color,
    val glassElevated: Color,
    val glassBorder: Color,
    val glassInnerHighlight: Color,
    val glassBottomHighlight: Color,
    val barBackdrop: Color,
    val pillBackground: Color,
    val toolbarIcon: Color,
    val toolbarIconDisabled: Color,
    val scrim: Color,
    val selectionTint: Color,
    val liquidGlassTint: Float
)

private val LightSafariColors = SafariColors(
    isDark = false,
    isPrivate = false,
    background = Color(0xFFFFFFFF),
    secondaryBackground = Color(0xFFF2F2F7),
    tertiaryBackground = Color(0xFFFFFFFF),
    groupedBackground = Color(0xFFF2F2F7),
    cardBackground = Color(0xFFFFFFFF),
    label = Color(0xFF000000),
    secondaryLabel = Color(0x9E3C3C43),
    tertiaryLabel = Color(0x523C3C43),
    separator = Color(0x2B3C3C43),
    opaqueSeparator = Color(0xFFC6C6C8),
    accent = Color(0xFF007AFF),
    destructive = Color(0xFFFF3B30),
    green = Color(0xFF34C759),
    orange = Color(0xFFFF9500),
    purple = Color(0xFFAF52DE),
    glassSurface = Color(0x88FFFFFF),
    glassElevated = Color(0xB8FFFFFF),
    glassBorder = Color(0x2E000000),
    glassInnerHighlight = Color(0xE6FFFFFF),
    glassBottomHighlight = Color(0x70FFFFFF),
    barBackdrop = Color(0x99F7F7FA),
    pillBackground = Color(0x1E767680),
    toolbarIcon = Color(0xFF000000),
    toolbarIconDisabled = Color(0x3D000000),
    scrim = Color(0x47000000),
    selectionTint = Color(0x1F007AFF),
    liquidGlassTint = 0.42f
)

internal val DarkSafariColors = SafariColors(
    isDark = true,
    isPrivate = false,
    background = Color(0xFF000000),
    secondaryBackground = Color(0xFF1C1C1E),
    tertiaryBackground = Color(0xFF2C2C2E),
    groupedBackground = Color(0xFF000000),
    cardBackground = Color(0xFF1C1C1E),
    label = Color(0xFFFFFFFF),
    secondaryLabel = Color(0xA6EBEBF5),
    tertiaryLabel = Color(0x52EBEBF5),
    separator = Color(0x47545458),
    opaqueSeparator = Color(0xFF38383A),
    accent = Color(0xFF0A84FF),
    destructive = Color(0xFFFF453A),
    green = Color(0xFF30D158),
    orange = Color(0xFFFF9F0A),
    purple = Color(0xFFBF5AF2),
    glassSurface = Color(0x7A262626),
    glassElevated = Color(0xA82E2E2E),
    glassBorder = Color(0x26FFFFFF),
    glassInnerHighlight = Color(0x59FFFFFF),
    glassBottomHighlight = Color(0x24FFFFFF),
    barBackdrop = Color(0xA6141416),
    pillBackground = Color(0x38787880),
    toolbarIcon = Color(0xFFFFFFFF),
    toolbarIconDisabled = Color(0x40FFFFFF),
    scrim = Color(0x80000000),
    selectionTint = Color(0x290A84FF),
    liquidGlassTint = 0.42f
)

private val PrivateSafariColors = SafariColors(
    isDark = true,
    isPrivate = true,
    background = Color(0xFF121215),
    secondaryBackground = Color(0xFF202026),
    tertiaryBackground = Color(0xFF2E2E35),
    groupedBackground = Color(0xFF111114),
    cardBackground = Color(0xFF222228),
    label = Color(0xFFFFFFFF),
    secondaryLabel = Color(0xB8EBEBF5),
    tertiaryLabel = Color(0x5CEBEBF5),
    separator = Color(0x5263636A),
    opaqueSeparator = Color(0xFF424248),
    // Blue as in Safari: controls draw white glyphs on the accent, which a white one hides
    accent = Color(0xFF0A84FF),
    destructive = Color(0xFFFF453A),
    green = Color(0xFF30D158),
    orange = Color(0xFFFF9F0A),
    purple = Color(0xFFBF5AF2),
    glassSurface = Color(0x8C2C2C34),
    glassElevated = Color(0xB8383842),
    glassBorder = Color(0x33FFFFFF),
    glassInnerHighlight = Color(0x5EFFFFFF),
    glassBottomHighlight = Color(0x2EFFFFFF),
    barBackdrop = Color(0xB818181D),
    pillBackground = Color(0x45787880),
    toolbarIcon = Color(0xFFFFFFFF),
    toolbarIconDisabled = Color(0x47FFFFFF),
    scrim = Color(0x94000000),
    selectionTint = Color(0x290A84FF),
    liquidGlassTint = 0.48f
)

val LocalSafariColors = staticCompositionLocalOf { LightSafariColors }

object SafariTheme {
    val colors: SafariColors
        @Composable get() = LocalSafariColors.current
}

object SafariMotion {
    fun <T> iosSpring(
        dampingRatio: Float = 0.78f,
        stiffness: Float = 360f
    ) = spring<T>(dampingRatio = dampingRatio, stiffness = stiffness)

    /** Liquid droplet morph spring used by iOS 27.3 Safari floating pill transitions */
    val liquidMorph = spring<Float>(
        dampingRatio = 0.76f,
        stiffness = 400f
    )

    val snappySpring = spring<Float>(
        dampingRatio = 0.78f,
        stiffness = 500f
    )

    val tabZoomSpring = spring<Float>(
        dampingRatio = 0.84f,
        stiffness = 320f
    )

    val sheetSpring = spring<IntOffset>(
        dampingRatio = 0.84f,
        stiffness = 340f
    )

    val quickFade = tween<Float>(durationMillis = 170)
    val mediumFade = tween<Float>(durationMillis = 240)

    val bouncyPress = spring<Float>(
        dampingRatio = 0.82f,
        stiffness = Spring.StiffnessMedium
    )
}

object SafariTypography {
    val largeTitle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp
    )
    val title1 = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp
    )
    val title2 = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.3).sp
    )
    val title3 = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.2).sp
    )
    val headline = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.2).sp
    )
    val body = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp
    )
    val callout = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp
    )
    val subheadline = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp
    )
    val footnote = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 17.sp
    )
    val caption = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 14.sp
    )
}

/**
 * The bars over a web page take its colour, and turn light or dark with it so that their
 * text stays readable, as Safari's do.
 */
@Composable
fun PageTint(pageColor: Color?, content: @Composable () -> Unit) {
    val current = LocalSafariColors.current
    val palette = if (pageColor == null) current else {
        val base = if (pageColor.luminance() < 0.45f) DarkSafariColors else LightSafariColors
        base.copy(
            liquidGlassTint = current.liquidGlassTint,
            glassSurface = pageColor.copy(alpha = 0.78f),
            glassElevated = lerp(base.glassElevated, pageColor, 0.35f).copy(alpha = 0.82f),
            barBackdrop = pageColor.copy(alpha = 0.85f)
        )
    }
    CompositionLocalProvider(LocalSafariColors provides palette, content = content)
}

/** The app's own colours. Page tinting of the bars does not reach pop-ups through this. */
val LocalAppColors = androidx.compose.runtime.compositionLocalOf<SafariColors?> { null }

/** The one glass every menu and alert is tinted with: neutral, so only a hint of the page shows. */
val SafariColors.popupTint: Color
    get() {
        // The Clear to Tinted slider reaches menus too, within what keeps their labels readable
        // Over a dark page, how thick the glass is barely shows, so there the slider moves its shade too
        // Dark, matched to iOS: mid grey over a white page, near black over a dark one
        val base = if (isDark) lerp(Color(0xFF08080A), Color(0xFF3E3E3E), liquidGlassTint).copy(alpha = 0.66f) else Color(0xD6F6F6F8)
        return base.copy(alpha = (base.alpha + 0.35f * (liquidGlassTint - 0.42f)).coerceIn(0.6f, 0.97f))
    }

@Composable
fun ProvideSafariTheme(
    appearanceMode: String, // "auto", "light", "dark"
    isPrivate: Boolean,
    liquidGlassTint: Float = 0.42f, // iOS 27 Clear (0.0) <-> Tinted/Frosted (1.0) slider
    siteThemeColor: Color? = null,
    websiteTinting: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (appearanceMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }
    val clampedTint = liquidGlassTint.coerceIn(0f, 1f)
    val base = when {
        isPrivate -> PrivateSafariColors
        useDark -> DarkSafariColors
        else -> LightSafariColors
    }

    // Drive real iOS 27 Liquid Glass translucency directly from the slider
    val surfaceAlpha = (0.18f + clampedTint * 0.48f).coerceIn(0.16f, 0.74f)
    val elevatedAlpha = (0.36f + clampedTint * 0.46f).coerceIn(0.34f, 0.86f)
    val backdropAlpha = (0.26f + clampedTint * 0.46f).coerceIn(0.24f, 0.78f)

    val glassAdjusted = base.copy(
        liquidGlassTint = clampedTint,
        glassSurface = base.glassSurface.copy(alpha = surfaceAlpha),
        glassElevated = base.glassElevated.copy(alpha = elevatedAlpha),
        barBackdrop = base.barBackdrop.copy(alpha = backdropAlpha)
    )

    val tinted = if (websiteTinting && siteThemeColor != null && !isPrivate) {
        val blendAmount = if (useDark) 0.20f else 0.12f
        glassAdjusted.copy(
            barBackdrop = lerp(glassAdjusted.barBackdrop, siteThemeColor.copy(alpha = backdropAlpha), blendAmount),
            glassSurface = lerp(glassAdjusted.glassSurface, siteThemeColor.copy(alpha = surfaceAlpha), blendAmount * 0.7f)
        )
    } else {
        glassAdjusted
    }

    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
    val clampedDensity = androidx.compose.runtime.remember(baseDensity.density, baseDensity.fontScale) {
        androidx.compose.ui.unit.Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale.coerceIn(0.85f, 1.15f)
        )
    }

    CompositionLocalProvider(
        LocalSafariColors provides tinted,
            LocalAppColors provides tinted,
        androidx.compose.foundation.LocalIndication provides com.ios.safari.ui.components.IosIndication(),
        androidx.compose.ui.platform.LocalDensity provides clampedDensity
    ) {
        content()
    }
}
