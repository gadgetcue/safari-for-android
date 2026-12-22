package com.ios.safari.ui.sheets

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ios.safari.data.TabItem
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariMotion
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

/**
 * Exact photo-2.png floating ultra-rounded Liquid Glass vertical popover Page Menu!
 * Displays the live blurred webpage colors glowing right through the translucent card.
 */
@Composable
fun FloatingPageMenuPopover(
    visible: Boolean,
    tab: TabItem,
    fullPageBackdrop: Bitmap?,
    glassBlurEnabled: Boolean,
    zoomPercent: Int,
    blockedOnPageCount: Int,
    isAdBlockPaused: Boolean,
    isAdaptiveDarkActive: Boolean,
    hiddenItemsCount: Int,
    onToggleReader: () -> Unit,
    onListenToPage: () -> Unit,
    onShare: () -> Unit,
    onQuickAddBookmark: () -> Unit,
    onAddBookmarkTo: () -> Unit,
    onFindOnPage: () -> Unit,
    onAdjustZoom: (Int) -> Unit,
    onHideDistractions: () -> Unit,
    onRestoreDistractions: () -> Unit,
    onToggleAdaptiveDark: () -> Unit,
    onToggleAdBlockSite: () -> Unit,
    onToggleDesktop: () -> Unit,
    onOpenPrivacyReport: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    val shape = RoundedCornerShape(34.dp)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(130))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.08f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.88f, animationSpec = SafariMotion.iosSpring(0.76f, 440f)),
        exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.90f, animationSpec = SafariMotion.iosSpring(0.84f, 460f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 16.dp, bottom = 74.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .widthIn(min = 256.dp, max = 286.dp)
                    .heightIn(max = 560.dp)
                    .shadow(32.dp, shape, ambientColor = Color.Black.copy(0.32f), spotColor = Color.Black.copy(0.36f))
                    .clip(shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                // Zero-flash crisp blurred webpage glowing directly through the floating Page Menu (exact photo-2.png!)
                val webSnap = com.ios.safari.ui.components.LocalWebViewBlurSnapshot.current
                if (glassBlurEnabled && webSnap != null && !webSnap.bitmap.isRecycled) {
                    com.ios.safari.ui.components.LiveGpuBlurLayer(
                        blurRadiusDp = 24f + colors.liquidGlassTint * 14f,
                        saturation = 1.65f,
                        cornerRadiusDp = 34f,
                        webSnapshot = webSnap,
                        composeSourceView = null,
                        modifier = Modifier.matchParentSize()
                    )
                } else if (glassBlurEnabled && fullPageBackdrop != null && !fullPageBackdrop.isRecycled) {
                    Image(
                        bitmap = fullPageBackdrop.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .let { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) it.blur(26.dp) else it }
                    )
                }

                // Tinted translucent refraction veil
                val veilAlpha = (0.36f + colors.liquidGlassTint * 0.36f).coerceIn(0.30f, 0.78f)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF1F2229).copy(alpha = veilAlpha),
                                    Color(0xFF14161B).copy(alpha = (veilAlpha + 0.08f).coerceAtMost(0.84f))
                                )
                            )
                        )
                )

                // Specular diagonal lens rim
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0.14f),
                                    Color.White.copy(alpha = 0.34f)
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(400f, 900f)
                            ),
                            shape = shape
                        )
                )

                // Vertical Menu Content (exact photo-2 grouped cadence)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp)
                ) {
                    // Group 1: Reader & Listen
                    PopoverRow(SafariIcon.Reader, if (tab.isReaderMode) "Hide Reader" else "Show Reader", onClick = { onDismiss(); onToggleReader() })
                    PopoverRow(SafariIcon.Waveform, "Listen to Page", onClick = { onDismiss(); onListenToPage() })

                    PopoverGroupDivider()

                    // Group 2: Share & Bookmarks (exact photo-2!)
                    PopoverRow(SafariIcon.Share, "Share", onClick = { onDismiss(); onShare() })
                    PopoverRow(SafariIcon.BookmarkRibbon, "Add to Bookmarks", onClick = { onDismiss(); onQuickAddBookmark() })
                    PopoverRow(SafariIcon.AddBookmark, "Add Bookmark to...", onClick = onAddBookmarkTo)

                    PopoverGroupDivider()

                    // Group 3: Page Tools (exact photo-2!)
                    PopoverRow(SafariIcon.Search, "Find on Page", onClick = onFindOnPage)
                    // Inline Page Zoom row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SafariGlyph(SafariIcon.ZoomIn, Color.White, size = 19.dp)
                        Spacer(Modifier.width(14.dp))
                        Text("Page Zoom", style = SafariTypography.callout.copy(fontWeight = FontWeight.Medium), color = Color.White, modifier = Modifier.weight(1f))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f)),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("-", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onAdjustZoom(-15) }.padding(horizontal = 9.dp, vertical = 2.dp))
                            Text("$zoomPercent%", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("+", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onAdjustZoom(15) }.padding(horizontal = 9.dp, vertical = 2.dp))
                        }
                    }
                    PopoverRow(
                        SafariIcon.MoonStars,
                        if (isAdaptiveDarkActive) "Adaptive Dark: On" else "Adaptive Dark Mode",
                        accentDot = if (isAdaptiveDarkActive) Color(0xFFBF5AF2) else null,
                        onClick = onToggleAdaptiveDark
                    )
                    PopoverRow(SafariIcon.EyeSlash, "Hide Distracting Items", onClick = onHideDistractions)
                    if (hiddenItemsCount > 0) {
                        PopoverRow(SafariIcon.Eye, "Show Hidden ($hiddenItemsCount)", onClick = { onDismiss(); onRestoreDistractions() })
                    }

                    PopoverGroupDivider()

                    // Group 4: Ad Blocker, Desktop, Privacy & Settings
                    PopoverRow(
                        SafariIcon.ShieldBan,
                        if (isAdBlockPaused) "Blocker: Paused" else "Blocker ($blockedOnPageCount)",
                        accentDot = if (isAdBlockPaused) Color(0xFFFF9F0A) else Color(0xFF30D158),
                        onClick = onToggleAdBlockSite
                    )
                    PopoverRow(
                        if (tab.isDesktopMode) SafariIcon.Mobile else SafariIcon.Desktop,
                        if (tab.isDesktopMode) "Mobile Website" else "Desktop Website",
                        onClick = { onDismiss(); onToggleDesktop() }
                    )
                    PopoverRow(SafariIcon.LockShield, "Privacy Report", onClick = onOpenPrivacyReport)
                    PopoverRow(SafariIcon.Puzzle, "Settings & Blocker", onClick = onOpenSettings)
                }
            }
        }
    }
}

@Composable
private fun PopoverRow(
    icon: SafariIcon,
    label: String,
    accentDot: Color? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .iosBounceClick(scalePressed = 0.96f, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SafariGlyph(icon, Color.White, size = 19.dp, strokeWidth = 1.9f)
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            style = SafariTypography.callout.copy(fontWeight = FontWeight.Medium),
            color = Color.White,
            modifier = Modifier.weight(1f)
        )
        if (accentDot != null) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(accentDot))
        }
    }
}

@Composable
private fun PopoverGroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 5.dp),
        thickness = 0.7.dp,
        color = Color.White.copy(alpha = 0.22f)
    )
}
