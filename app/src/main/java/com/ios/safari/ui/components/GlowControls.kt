package com.ios.safari.ui.components

import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.awaitCancellation

// Material's controls ripple. These are the same controls with the app's light under the finger.

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true
) {
    val source = remember { MutableInteractionSource() }
    // A finger slid over the menu lights this row and can choose it, as on iOS
    val slide = LocalMenuSlide.current
    val row = remember { MenuSlide.Row() }
    row.choose = if (enabled) onClick else null
    if (slide != null) {
        DisposableEffect(slide) {
            slide.rows.add(row)
            onDispose { slide.rows.remove(row) }
        }
        val lit by remember(slide) { derivedStateOf { row.choose != null && slide.under(slide.at) === row } }
        LaunchedEffect(lit) {
            if (!lit) return@LaunchedEffect
            val press = PressInteraction.Press(Offset(slide.at.x - row.bounds.left, slide.at.y - row.bounds.top))
            source.emit(press)
            try {
                awaitCancellation()
            } finally {
                source.tryEmit(PressInteraction.Release(press))
            }
        }
    }
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        androidx.compose.material3.DropdownMenuItem(
            text = text,
            onClick = onClick,
            modifier = modifier.onGloballyPositioned { row.bounds = it.boundsInRoot() }.indication(source, IosIndication.MenuRow),
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            enabled = enabled,
            interactionSource = source
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        androidx.compose.material3.TextButton(
            onClick = onClick,
            modifier = modifier.indication(source, IosIndication.Capsule),
            enabled = enabled,
            interactionSource = source,
            content = content
        )
    }
}
