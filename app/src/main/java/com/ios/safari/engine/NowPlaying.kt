package com.ios.safari.engine

/** One video or song of a page, as its page last reported it. */
data class Track(
    val playing: Boolean,
    val title: String = "",
    val artist: String = "",
    val position: Double = 0.0,
    val duration: Double = 0.0,
    val rate: Float = 1f,
    val seenAt: Long = 0,
    val startedAt: Long = 0
)

/**
 * What is playing across every tab and web app, and which of it the lock screen speaks for: the
 * one that started last, or else the one heard last. Kept apart from Android so it can be tested.
 */
class NowPlaying<K : Any> {
    private val tracks = LinkedHashMap<K, Track>()

    fun update(key: K, track: Track, now: Long) {
        val before = tracks[key]
        // A page's silent or finished players are of no interest until they have been heard
        if (before == null && !track.playing) return
        val started = if (track.playing && before?.playing != true) now else before?.startedAt ?: now
        tracks[key] = track.copy(seenAt = now, startedAt = started)
    }

    fun remove(key: K) {
        tracks.remove(key)
    }

    fun removeIf(match: (K) -> Boolean) {
        tracks.keys.removeAll(match)
    }

    fun forgetPaused() {
        tracks.values.removeAll { !it.playing }
    }

    /**
     * Forgets players that say they are playing and have gone quiet: their frame or page was taken
     * away without a word. A paused one says nothing anyway, so it stays.
     */
    fun prune(now: Long, quietMs: Long = 10_000) {
        tracks.values.removeAll { it.playing && now - it.seenAt > quietMs }
    }

    fun current(): Pair<K, Track>? =
        (tracks.entries.filter { it.value.playing }.maxByOrNull { it.value.startedAt }
            ?: tracks.entries.maxByOrNull { it.value.seenAt })?.let { it.key to it.value }

    fun playing(match: (K) -> Boolean = { true }) = tracks.any { it.value.playing && match(it.key) }

    fun isEmpty() = tracks.isEmpty()
}
