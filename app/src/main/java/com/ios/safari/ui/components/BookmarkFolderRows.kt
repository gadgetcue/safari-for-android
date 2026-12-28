package com.ios.safari.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ios.safari.data.BookmarkFolder
import com.ios.safari.data.BookmarkItem
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

/** The unnamed folder is "Bookmarks" everywhere, whatever name it was first saved with. */
fun folderTitle(folder: BookmarkFolder) = if (folder.id == BookmarkItem.ROOT_FOLDER_ID) "Bookmarks" else folder.name

/** Deleting takes the bookmarks too, so a folder that has some asks for a second tap. */
@Composable
fun DeleteFolderRow(count: Int, onDelete: () -> Unit) {
    var asked by remember { mutableStateOf(false) }
    Text(
        if (!asked) "Delete Folder" else "Tap again to delete the folder and $count ${if (count == 1) "bookmark" else "bookmarks"}",
        style = SafariTypography.subheadline,
        color = SafariTheme.colors.destructive,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { if (asked || count == 0) onDelete() else asked = true }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    )
}
