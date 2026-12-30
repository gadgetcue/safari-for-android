package com.ios.safari.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.components.iosBounceClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import com.ios.safari.ui.components.backdropBlur
import com.ios.safari.ui.components.backdropSource
import com.ios.safari.ui.components.rememberBackdrop
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

// Measured from Safari: 68pt from the sheet's top edge, grabber strip included
private val HEADER = 68.dp

/** A sheet as Safari draws it: the list runs under the title bar and shows through it, blurred. */
@Composable
internal fun SheetScaffold(
    title: String,
    button: @Composable BoxScope.(Modifier) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val scroll = rememberScrollState()
    SheetFrame(title, button, scrolled = scroll.value > 0) { behind, top ->
        Column(behind.verticalScroll(scroll).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(top))
            content()
        }
    }
}

/**
 * The title bar over a list of any kind. The list takes the modifier it is handed, which lets the
 * bar see it, and starts [top] down so its first row clears the bar. The sheet must be shown with
 * its drag strip over the content, so rows run up to the sheet's own edge.
 */
@Composable
internal fun SheetFrame(
    title: String,
    button: @Composable BoxScope.(Modifier) -> Unit,
    scrolled: Boolean,
    leading: (@Composable BoxScope.(Modifier) -> Unit)? = null,
    /** A switcher that belongs to the bar, under the title. */
    below: (@Composable () -> Unit)? = null,
    /** A control floating at the foot of the sheet. The modifier it is handed blurs what is under it. */
    floating: (@Composable BoxScope.(glass: Modifier) -> Unit)? = null,
    list: @Composable (behind: Modifier, top: Dp) -> Unit
) {
    val colors = SafariTheme.colors
    val behind = rememberBackdrop(true, true)
    val bar = if (below == null) HEADER else HEADER + 48.dp
    Box(Modifier.fillMaxSize()) {
        list(Modifier.fillMaxSize().backdropSource(behind).background(colors.groupedBackground), bar)
        // Clipped, or the blurred copy of the whole list spills down over the rows
        Box(Modifier.fillMaxWidth().height(bar).clipToBounds().backdropBlur(behind)) {
            // Thinner when the blur is there to show through it
            Box(Modifier.matchParentSize().background(colors.groupedBackground.copy(
                alpha = if (behind != null) (0.78f + 0.4f * (colors.liquidGlassTint - 0.42f)).coerceIn(0.6f, 0.96f) else 1f
            )))
            Box(Modifier.fillMaxWidth().height(HEADER).padding(top = 8.dp)) {
                Text(title, style = SafariTypography.headline, color = colors.label, modifier = Modifier.align(Alignment.Center))
                button(Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
                leading?.invoke(this, Modifier.align(Alignment.CenterStart).padding(start = 16.dp))
            }
            if (below != null) Box(Modifier.align(Alignment.BottomCenter)) { below() }
            if (scrolled) HorizontalDivider(Modifier.align(Alignment.BottomCenter), color = colors.separator)
        }
        floating?.invoke(
            this,
            Modifier.clip(CircleShape).backdropBlur(behind)
                .background(colors.cardBackground.copy(alpha = if (behind != null) 0.82f else 1f))
        )
    }
}

/** The round button of a sheet's title bar. Every sheet uses this one, so they match. */
@Composable
internal fun SheetIconButton(
    icon: SafariIcon,
    label: String,
    modifier: Modifier = Modifier,
    prominent: Boolean = false,
    onClick: () -> Unit
) {
    val colors = SafariTheme.colors
    Box(
        modifier
            .size(44.dp)
            .iosBounceClick(onClick = onClick)
            .clip(CircleShape)
            .background(if (prominent) colors.accent else colors.cardBackground)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        SafariGlyph(icon, if (prominent) Color.White else colors.label, size = 19.dp, strokeWidth = 2.3f)
    }
}

/** The same button holding a word, for Clear, Cancel and Add. */
@Composable
internal fun SheetTextButton(text: String, modifier: Modifier = Modifier, prominent: Boolean = false, onClick: () -> Unit) {
    val colors = SafariTheme.colors
    Box(
        modifier
            .height(44.dp)
            .iosBounceClick(onClick = onClick)
            .clip(CircleShape)
            .background(if (prominent) colors.accent else colors.cardBackground)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = SafariTypography.body.copy(fontWeight = FontWeight.SemiBold),
            color = if (prominent) Color.White else colors.label
        )
    }
}
