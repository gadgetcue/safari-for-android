package com.ios.safari.engine

import com.wireguard.config.Config

/** Reads a WireGuard configuration file and narrows it to this browser alone. */
object VpnConfig {
    private val appRule = Regex("^\\s*(Included|Excluded)Applications\\s*=.*", RegexOption.IGNORE_CASE)
    private val section = Regex("^\\s*\\[\\s*Interface\\s*]\\s*(#.*)?$", RegexOption.IGNORE_CASE)

    /** Null when the text is not a configuration that can carry web traffic. */
    fun parse(text: String, packageName: String): Config? = runCatching {
        val lines = text.removePrefix("\uFEFF").lines().filterNot { appRule.matches(it) }.toMutableList()
        val start = lines.indexOfFirst { section.matches(it) }
        check(start >= 0)
        lines.add(start + 1, "IncludedApplications = $packageName")
        val config = Config.parse(lines.joinToString("\n").byteInputStream())
        // Without a default route only some addresses would be tunnelled, which is not a VPN
        check(config.peers.any { peer ->
            peer.endpoint.isPresent && peer.allowedIps.any { it.mask == 0 }
        })
        config
    }.getOrNull()

    /** The server's address as written in the file, for Settings. */
    fun server(config: Config): String = config.peers.firstNotNullOfOrNull { it.endpoint.orElse(null)?.host }.orEmpty()
}
