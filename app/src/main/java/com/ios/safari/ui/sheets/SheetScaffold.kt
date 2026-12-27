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
import androidx.compose.ui.unit.dp
import com.ios.safari.ui.components.backdropBlur
import com.ios.safari.ui.components.backdropSource
import com.ios.safari.ui.components.rememberBackdrop
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

private val HEADER = 56.dp

/** A sheet as Safari draws it: the list runs under the title bar and shows through it, blurred. */
@Composable
internal fun SheetScaffold(
    title: String,
    button: @Composable BoxScope.(Modifier) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = SafariTheme.colors
    val behind = rememberBackdrop(true, true)
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().backdropSource(behind).background(colors.groupedBackground)
                .verticalScroll(scroll).padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(HEADER))
            content()
        }
        // Clipped, or the blurred copy of the whole list spills down over the rows
        Box(Modifier.fillMaxWidth().height(HEADER).clipToBounds().backdropBlur(behind)) {
            // Thinner when the blur is there to show through it
            Box(Modifier.matchParentSize().background(colors.groupedBackground.copy(alpha = if (behind != null) 0.72f else 1f)))
            Text(title, style = SafariTypography.headline, color = colors.label, modifier = Modifier.align(Alignment.Center))
            button(Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
            if (scroll.value > 0) HorizontalDivider(Modifier.align(Alignment.BottomCenter), color = colors.separator)
        }
    }
}
