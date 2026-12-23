package com.ios.safari.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ios.safari.data.TouchIcons
import com.ios.safari.util.BrowserUtils
import kotlin.math.abs

/**
 * A Favorites tile as Safari draws it: the site's large icon fills the square; failing that a
 * small favicon sits on white; failing that a thin initial on a flat colour.
 */
@Composable
fun FavoriteTile(title: String, url: String, favicon: Bitmap?, size: Dp = 62.dp) {
    val context = LocalContext.current
    val host = BrowserUtils.extractHost(url)
    LaunchedEffect(host) { TouchIcons.load(context.applicationContext, host, url) }
    val large = TouchIcons.get(host)
    val colors = listOf(0xFF3D7BF0, 0xFF5B57D9, 0xFF2FA8C0, 0xFF3AAE5C, 0xFFE0893A, 0xFFD6495A, 0xFF8E8E93)
    val icon = large ?: favicon?.takeIf { !it.isRecycled }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.22f))
            .background(if (icon != null) Color.White else Color(colors[abs(host.hashCode() % colors.size)])),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            val fills = icon.width >= 96
            Image(
                icon.asImageBitmap(), contentDescription = title,
                modifier = if (fills) Modifier.fillMaxSize() else Modifier.size(size * 0.56f),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                title.trim().ifEmpty { host }.take(1).uppercase(),
                color = Color.White, fontWeight = FontWeight.Light, fontSize = (size.value * 0.52f).sp
            )
        }
    }
}
