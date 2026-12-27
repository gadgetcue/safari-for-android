package com.ios.safari.ui.sheets

import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.ios.safari.engine.Vpn
import com.ios.safari.engine.VpnStatus
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.ui.components.IosInsetGroup
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.components.IosToggleSwitch
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import androidx.compose.ui.unit.dp

/** The VPN group in Settings: add a WireGuard file, then switch it on and off. */
@Composable
fun VpnSettingsGroup(onOpenLink: (String) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Vpn.refresh(context) }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                // Configuration files are tiny; anything larger is the wrong file
                val buffer = ByteArray(64 * 1024)
                var length = 0
                while (length < buffer.size) {
                    val read = input.read(buffer, length, buffer.size - length)
                    if (read < 0) break
                    length += read
                }
                buffer.decodeToString(0, length)
            }
        }.getOrNull()
        Vpn.import(context, text.orEmpty())
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (VpnService.prepare(context) == null) Vpn.connect(context)
    }

    val server = Vpn.server
    val status = Vpn.status
    IosInsetGroup(
        header = "VPN",
        footer = Vpn.error ?: if (server == null) {
            "Make a free Proton VPN account, download a WireGuard file for a free server, then add it here. " +
                "Proton is a separate company with its own terms."
        } else {
            "Only this browser goes through the VPN. Android allows one VPN at a time."
        }
    ) {
        if (server == null) {
            IosRow(
                title = "Add WireGuard File",
                leadingIcon = SafariIcon.LockShield,
                leadingIconBg = Color(0xFF6D4AFF),
                showChevron = true,
                onClick = { pickFile.launch(arrayOf("*/*")) }
            )
            IosDivider(startIndent = 56.dp)
            IosRow(
                title = "How to Get a Free File",
                leadingIcon = SafariIcon.Globe,
                leadingIconBg = SafariTheme.colors.accent,
                showChevron = true,
                onClick = { onOpenLink("https://protonvpn.com/support/wireguard-configurations") }
            )
        } else {
            IosRow(
                title = "VPN",
                subtitle = when (status) {
                    VpnStatus.OFF -> "Off"
                    VpnStatus.CONNECTING -> "Connecting…"
                    VpnStatus.ON -> "Connected to $server"
                    VpnStatus.NO_REPLY -> "No reply from the server. Pages won't load until it answers"
                },
                leadingIcon = SafariIcon.LockShield,
                leadingIconBg = Color(0xFF6D4AFF),
                trailing = {
                    IosToggleSwitch(status != VpnStatus.OFF, { on ->
                        if (!on) {
                            Vpn.disconnect(context)
                        } else {
                            val ask = VpnService.prepare(context)
                            if (ask == null) Vpn.connect(context) else permission.launch(ask)
                        }
                    })
                }
            )
            IosDivider(startIndent = 56.dp)
            IosRow(title = "Replace File", showChevron = true, onClick = { pickFile.launch(arrayOf("*/*")) })
            IosDivider()
            IosRow(title = "Remove VPN File", titleColor = SafariTheme.colors.destructive, onClick = { Vpn.remove(context) })
        }
    }
}
