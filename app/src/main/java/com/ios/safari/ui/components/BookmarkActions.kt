package com.ios.safari.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.ios.safari.data.BookmarkFolder
import com.ios.safari.data.BookmarkItem
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

/** What can be done to a saved bookmark or folder, wherever the list of them is shown. */
class BookmarkActions(
    val edit: (BookmarkItem) -> Unit = {},
    val move: (id: String, by: Int) -> Unit = { _, _ -> },
    val delete: (id: String) -> Unit = {},
    val renameFolder: (BookmarkFolder) -> Unit = {},
    val moveFolder: (id: String, by: Int) -> Unit = { _, _ -> }
)

val LocalBookmarkActions = staticCompositionLocalOf { BookmarkActions() }

/** A bookmark's row: a tap opens it, holding it offers Edit, Move and Delete. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeldBookmark(bookmark: BookmarkItem, onOpen: () -> Unit, content: @Composable (Modifier) -> Unit) {
    val actions = LocalBookmarkActions.current
    val colors = SafariTheme.colors
    val haptic = LocalHapticFeedback.current
    var menu by remember(bookmark.id) { mutableStateOf(false) }
    Box {
        content(
            Modifier.combinedClickable(onClick = onOpen, onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                menu = true
            })
        )
        IosDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            listOf<Pair<String, () -> Unit>>(
                "Edit" to { actions.edit(bookmark) },
                "Move Up" to { actions.move(bookmark.id, -1) },
                "Move Down" to { actions.move(bookmark.id, 1) },
                "Delete" to { actions.delete(bookmark.id) }
            ).forEach { (label, run) ->
                DropdownMenuItem(
                    text = { Text(label, color = if (label == "Delete") colors.destructive else colors.label) },
                    onClick = { menu = false; run() }
                )
            }
        }
    }
}

/** "Edit Folder" at the foot of a folder of one's own: rename it or move it. */
@Composable
fun EditFolderRow(folder: BookmarkFolder) {
    val actions = LocalBookmarkActions.current
    val colors = SafariTheme.colors
    var menu by remember(folder.id) { mutableStateOf(false) }
    Box {
        Text(
            "Edit Folder",
            style = SafariTypography.subheadline,
            color = colors.accent,
            modifier = Modifier.fillMaxWidth().clickable { menu = true }.padding(horizontal = 16.dp, vertical = 12.dp)
        )
        IosDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            listOf<Pair<String, () -> Unit>>(
                "Rename" to { actions.renameFolder(folder) },
                "Move Folder Up" to { actions.moveFolder(folder.id, -1) },
                "Move Folder Down" to { actions.moveFolder(folder.id, 1) }
            ).forEach { (label, run) ->
                DropdownMenuItem(text = { Text(label, color = colors.label) }, onClick = { menu = false; run() })
            }
        }
    }
}
