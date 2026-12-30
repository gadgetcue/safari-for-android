package com.ios.safari.ui.screens

import com.ios.safari.ui.theme.popupTint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ios.safari.data.ReaderArticle
import com.ios.safari.ui.components.LiquidGlassSurface
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon

@Composable
fun ReaderModeView(
    article: ReaderArticle,
    themeId: String,
    fontId: String,
    fontSizeSp: Int,
    isSpeaking: Boolean,
    speechRate: Float,
    topPadding: Dp,
    bottomPadding: Dp,
    onToggleSpeak: () -> Unit,
    onCycleRate: () -> Unit,
    onOpenOptions: () -> Unit,
    onCloseReader: () -> Unit,
    modifier: Modifier = Modifier,
    highlights: List<String> = emptyList()
) {
    val bgColor = when (themeId) {
        "sepia" -> Color(0xFFF6EFE2)
        "gray" -> Color(0xFFE5E5EA)
        "dark" -> Color(0xFF141416)
        else -> Color(0xFFFFFFFF)
    }
    val textColor = when (themeId) {
        "sepia" -> Color(0xFF3E3224)
        "gray" -> Color(0xFF1C1C1E)
        "dark" -> Color(0xFFEBEBF0)
        else -> Color(0xFF1C1C1E)
    }
    val subColor = textColor.copy(alpha = 0.62f)
    val fontFamily = when (fontId) {
        "sans" -> FontFamily.SansSerif
        "mono" -> FontFamily.Monospace
        "charter" -> FontFamily.Serif
        else -> FontFamily.Serif
    }

    // A different article starts at its top
    val listState = remember(article) { androidx.compose.foundation.lazy.LazyListState() }
    val readProgress by remember(article) {
        derivedStateOf {
            val total = article.blocks.size.coerceAtLeast(1)
            // The last screenful never brings the final block to the top, so the end counts as full
            if (!listState.canScrollForward && listState.layoutInfo.totalItemsCount > 0) 1f
            else (listState.firstVisibleItemIndex.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 24.dp,
                end = 24.dp,
                top = topPadding + 72.dp,
                bottom = bottomPadding + 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${article.siteName.uppercase()} • ${article.readMinutes} MIN READ",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                            color = subColor
                        )
                    }
                    Text(
                        text = article.title,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (fontSizeSp + 10).sp,
                        lineHeight = (fontSizeSp + 16).sp,
                        color = textColor
                    )
                    if (article.byline.isNotBlank()) {
                        Text(
                            text = article.byline,
                            fontFamily = fontFamily,
                            fontSize = (fontSizeSp - 3).sp,
                            color = subColor
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(textColor.copy(alpha = 0.14f))
                    )
                }
            }

            // Highlights: the page's main points, picked on the phone
            if (highlights.isNotEmpty()) item {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(textColor.copy(alpha = 0.06f)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Highlights", fontWeight = FontWeight.SemiBold, fontSize = (fontSizeSp - 2).sp, color = textColor)
                    highlights.forEach {
                        Text(it, fontFamily = fontFamily, fontSize = (fontSizeSp - 3).sp, lineHeight = (fontSizeSp + 4).sp, color = subColor)
                    }
                }
            }

            items(article.blocks) { block ->
                when (block.type) {
                    "h1", "h2" -> Text(
                        text = block.text,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (fontSizeSp + 5).sp,
                        lineHeight = (fontSizeSp + 11).sp,
                        color = textColor,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    "h3" -> Text(
                        text = block.text,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (fontSizeSp + 2).sp,
                        lineHeight = (fontSizeSp + 8).sp,
                        color = textColor,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    "blockquote" -> Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(42.dp)
                                .background(Color(0xFF007AFF).copy(alpha = 0.7f), CircleShape)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = block.text,
                            fontFamily = fontFamily,
                            fontStyle = FontStyle.Italic,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.52f).sp,
                            color = textColor.copy(alpha = 0.85f)
                        )
                    }
                    "code" -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(textColor.copy(alpha = 0.08f))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = block.text,
                            fontFamily = FontFamily.Monospace,
                            fontSize = (fontSizeSp - 3).coerceAtLeast(12).sp,
                            lineHeight = (fontSizeSp + 3).sp,
                            color = textColor
                        )
                    }
                    "li" -> Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "•",
                            fontSize = fontSizeSp.sp,
                            color = Color(0xFF007AFF),
                            modifier = Modifier.padding(end = 10.dp)
                        )
                        Text(
                            text = block.text,
                            fontFamily = fontFamily,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.55f).sp,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    "img" -> ReaderImage(block.src, block.text)
                    else -> if (block.text.isNotBlank()) {
                        Text(
                            text = block.text,
                            fontFamily = fontFamily,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.6f).sp,
                            color = textColor
                        )
                    }
                }
            }
        }

        // Top Reader Header with Reading Progress Line
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgColor)
                .statusBarsPadding()
                .padding(top = topPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .iosBounceClick { onCloseReader() }
                        .clip(CircleShape)
                        .background(textColor.copy(alpha = 0.08f))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hide Reader",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .iosBounceClick { onToggleSpeak() }
                            .clip(CircleShape)
                            .background(if (isSpeaking) Color(0xFF007AFF) else textColor.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        SafariGlyph(
                            SafariIcon.Waveform,
                            if (isSpeaking) Color.White else textColor,
                            size = 17.dp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .iosBounceClick { onOpenOptions() }
                            .clip(CircleShape)
                            .background(textColor.copy(alpha = 0.08f))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("aA", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(textColor.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(readProgress)
                        .height(2.dp)
                        .background(Color(0xFF007AFF))
                )
            }
        }

        // Animated Listening / TTS Floating Mini-Player
        AnimatedVisibility(
            visible = isSpeaking,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomPadding + 16.dp, start = 20.dp, end = 20.dp)
        ) {
            val pulse = rememberInfiniteTransition(label = "ttsWave")
            val barPhase by pulse.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
                label = "wave"
            )
            LiquidGlassSurface(
                shape = CircleShape,
                elevation = 12.dp,
                tintColor = com.ios.safari.ui.theme.DarkSafariColors.popupTint,
                borderColor = Color(0x33FFFFFF)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf(0.6f, barPhase, 0.9f, (1.35f - barPhase).coerceIn(0.3f, 1f)).forEach { h ->
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height((16 * h).dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0A84FF))
                            )
                        }
                    }
                    Text("Listening to Page", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${speechRate}x",
                        color = Color(0xFF0A84FF),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .iosBounceClick { onCycleRate() }
                            .clip(CircleShape)
                            .background(Color(0x280A84FF))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .iosBounceClick { onToggleSpeak() }
                            .clip(CircleShape)
                            .background(Color(0x33FFFFFF)),
                        contentAlignment = Alignment.Center
                    ) {
                        SafariGlyph(SafariIcon.Pause, Color.White, size = 14.dp)
                    }
                }
            }
        }
    }
}

/** A picture from the article. It takes no room until it has loaded, so a broken one leaves no gap. */
@Composable
private fun ReaderImage(url: String, description: String) {
    val picture by produceState<ImageBitmap?>(null, url) {
        value = withContext(Dispatchers.IO) { runCatching { loadArticleImage(url)?.asImageBitmap() }.getOrNull() }
    }
    picture?.let {
        Image(
            bitmap = it,
            contentDescription = description.ifBlank { null },
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        )
    }
}

private fun loadArticleImage(url: String): Bitmap? {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 10_000
    connection.readTimeout = 10_000
    val bytes = try {
        connection.inputStream.use { it.readAtMost(8 shl 20) }
    } finally {
        connection.disconnect()
    } ?: return null
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    // A phone screen needs no more than this, and full camera pictures would run it out of memory
    var sample = 1
    while (options.outWidth / sample > 1440 || options.outHeight / sample > 2880) sample *= 2
    options.inJustDecodeBounds = false
    options.inSampleSize = sample
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

/** Null when there is more than [limit] to read. */
private fun InputStream.readAtMost(limit: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val n = read(buffer)
        if (n < 0) return out.toByteArray()
        if (out.size() + n > limit) return null
        out.write(buffer, 0, n)
    }
}
