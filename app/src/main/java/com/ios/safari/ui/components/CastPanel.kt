package com.ios.safari.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ios.safari.engine.TvCast
import com.ios.safari.engine.TvDevice

/** The TVs on the network, in the player: one tap on a name sends it the video. */
@Composable
fun CastPanel(
    tv: TvCast,
    modifier: Modifier,
    onPick: (TvDevice) -> Unit,
    onMirror: () -> Unit
) {
    // Looks only while the list is open
    DisposableEffect(tv) {
        tv.startSearch()
        onDispose { tv.stopSearch() }
    }
    PlayerGlass(modifier.width(270.dp).pointerInput(Unit) { detectTapGestures { } }, RoundedCornerShape(26.dp)) {
        Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            Text(
                "Cast to", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
            )
            tv.devices.forEach { device ->
                val connecting = tv.connecting?.id == device.id
                CastRow(device.name, enabled = tv.connecting == null, onClick = { onPick(device) }) {
                    when {
                        connecting -> Spinner()
                        tv.playing?.id == device.id -> Text("Playing", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                    }
                }
            }
            if (tv.devices.isEmpty()) {
                CastRow("Looking for TVs…", enabled = false, onClick = {}) { Spinner() }
            }
            tv.problem?.let {
                Text(it, color = Color(0xFFFFB4AB), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
            }
            if (tv.playing != null) CastRow("Stop Casting", onClick = tv::stop)
            CastRow("Screen Mirroring…", onClick = onMirror)
        }
    }
}

@Composable
private fun CastRow(label: String, enabled: Boolean = true, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 46.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Box { trailing() }
    }
}

@Composable
private fun Spinner() = CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
