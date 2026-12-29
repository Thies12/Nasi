package nl.nasi.desktop.music

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import nl.nasi.app.data.library.TrackTags
import nl.nasi.app.data.library.trackOf
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.settings.Prefs
import nl.nasi.app.playback.MusicPlayer
import nl.nasi.app.playback.MusicState
import nl.nasi.app.playback.RepeatMode
import nl.nasi.desktop.mpv.Format
import nl.nasi.desktop.mpv.MpvEvent
import nl.nasi.desktop.mpv.MpvHandle
import nl.nasi.desktop.mpv.NasStreams

private const val CANNOT_PLAY = "Dit nummer kan niet afgespeeld worden."

/** Vanaf zoveel seconden begint "vorige" dit nummer opnieuw, net als op de telefoon. */
private const val RESTART_AFTER = 3.0
private const val FAILURES_BEFORE_STOP = 3

/**
 * De muziekspeler van Nasi op Windows. mpv houdt de wachtrij in speelvolgorde bij, zodat nummers naadloos op
 * elkaar volgen; [order] zegt welk nummer uit de wachtrij op welke plek daarin staat.
 */
class DesktopMusic(
    private val scope: CoroutineScope,
    private val client: () -> NasClient?,
    private val tags: StateFlow<Map<String, TrackTags>>,
    private val wantTags: (List<NasEntry>) -> Unit,
    private val prefs: Prefs,
    /** Er staat muziek klaar of juist niet meer (voor de mediatoetsen). */
    private val active: (Boolean) -> Unit = {},
) : MusicPlayer {
    private val current = MutableStateFlow(MusicState())
    override val state: StateFlow<MusicState> = current.asStateFlow()

    private val level = MutableStateFlow(prefs.getInt("volume", 80).coerceIn(0, 100) / 100f)
    val volume: StateFlow<Float> = level.asStateFlow()

    private var mpv: MpvHandle? = null
    private var queue: List<NasEntry> = emptyList()
    private var order: List<Int> = emptyList()
    private var place = 0
    private var paused = false
    private var shuffle = false
    private var repeat = RepeatMode.OFF
    private var error: String? = null
    private var failures = 0

    @Volatile private var seconds = 0.0
    @Volatile private var length = 0.0

    override val position: Long get() = (seconds * 1000).toLong().coerceAtLeast(0)
    override val duration: Long get() = (length * 1000).toLong().coerceAtLeast(0)

    init {
        // Titel en artiest verschijnen zodra ze uit het bestand gelezen zijn.
        scope.launch { tags.collect { synchronized(this@DesktopMusic) { publish() } } }
    }

    private fun player(): MpvHandle = mpv ?: MpvHandle(
        mapOf(
            "vo" to "null", "vid" to "no", "audio-display" to "no", "gapless-audio" to "yes",
            "prefetch-playlist" to "yes", "keep-open" to "yes", "audio-client-name" to "Nasi",
            "demuxer-max-bytes" to "32MiB",
        ),
        events = ::on,
    ).also { made ->
        NasStreams(client, ::lost).register(made)
        made.observe("time-pos", Format.DOUBLE)
        made.observe("duration", Format.DOUBLE)
        made.observe("pause", Format.FLAG)
        made.observe("playlist-pos", Format.INT64)
        made.set("volume", (level.value * 100).toString())
        mpv = made
    }

    /** De verbinding viel weg: stoppen in plaats van de hele lijst af te lopen. */
    private fun lost(problem: NasException) = synchronized(this) {
        error = problem.message
        mpv?.set("pause", true)
        publish()
    }

    @Synchronized
    fun play(songs: List<NasEntry>, start: Int, shuffle: Boolean) {
        if (songs.isEmpty()) return
        val first = if (shuffle) songs.indices.random() else start.coerceIn(songs.indices)
        this.shuffle = shuffle
        queue = songs
        order = playOrder(songs.size, first, shuffle)
        place = order.indexOf(first)
        error = null
        failures = 0
        seconds = 0.0
        length = 0.0
        val player = player()
        player.command("stop")
        order.forEach { player.command("loadfile", queue[it].path.toUriString(), "append") }
        applyRepeat()
        player.set("pause", false)
        paused = false
        player.command("playlist-play-index", place.toString())
        wantTags(songs)
        active(true)
        publish()
    }

    @Synchronized
    override fun togglePlay() {
        val player = mpv ?: return
        if (queue.isEmpty()) return
        when {
            // Na een fout of een lege speler opnieuw beginnen waar hij was.
            player.get("playlist-pos")?.toIntOrNull().let { it == null || it < 0 } || error != null -> {
                error = null
                failures = 0
                player.set("pause", false)
                player.command("playlist-play-index", place.toString())
            }
            player.get("eof-reached") == "yes" -> {
                player.command("seek", "0", "absolute")
                player.set("pause", false)
            }
            else -> player.set("pause", !paused)
        }
    }

    @Synchronized
    fun pause() {
        mpv?.set("pause", true)
    }

    @Synchronized
    override fun next() {
        if (queue.isEmpty()) return
        when {
            place + 1 < order.size -> jump(place + 1)
            repeat == RepeatMode.ALL -> jump(0)
        }
    }

    @Synchronized
    override fun previous() {
        if (queue.isEmpty()) return
        when {
            seconds > RESTART_AFTER -> seekTo(0)
            place > 0 -> jump(place - 1)
            repeat == RepeatMode.ALL -> jump(order.size - 1)
            else -> seekTo(0)
        }
    }

    private fun jump(to: Int) {
        error = null
        mpv?.command("playlist-play-index", to.toString())
        mpv?.set("pause", false)
    }

    @Synchronized
    override fun seekTo(position: Long) {
        mpv?.command("seek", (position / 1000.0).toString(), "absolute")
    }

    @Synchronized
    override fun playAt(index: Int) {
        val to = order.indexOf(index)
        if (to >= 0) jump(to)
    }

    /** Herschikt wat om het huidige nummer heen staat; dat speelt gewoon door. */
    @Synchronized
    override fun toggleShuffle() {
        val player = mpv ?: return
        if (queue.isEmpty()) return
        shuffle = !shuffle
        val here = order[place]
        order = playOrder(queue.size, here, shuffle)
        place = order.indexOf(here)
        player.command("playlist-clear")
        order.forEachIndexed { at, index ->
            val address = queue[index].path.toUriString()
            if (at < place) player.command("loadfile", address, "insert-at", at.toString())
            else if (at > place) player.command("loadfile", address, "append")
        }
        publish()
    }

    @Synchronized
    override fun nextRepeatMode() {
        repeat = when (repeat) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            else -> RepeatMode.OFF
        }
        applyRepeat()
        publish()
    }

    private fun applyRepeat() {
        mpv?.set("loop-playlist", if (repeat == RepeatMode.ALL) "inf" else "no")
        mpv?.set("loop-file", if (repeat == RepeatMode.ONE) "inf" else "no")
    }

    @Synchronized
    fun setVolume(value: Float) {
        level.value = value.coerceIn(0f, 1f)
        prefs.edit { putInt("volume", (level.value * 100).toInt()) }
        mpv?.set("volume", (level.value * 100).toString())
    }

    @Synchronized
    override fun stop() {
        mpv?.command("stop")
        queue = emptyList()
        order = emptyList()
        place = 0
        error = null
        seconds = 0.0
        length = 0.0
        active(false)
        publish()
    }

    /** Bij afsluiten. */
    fun close() {
        val player = synchronized(this) { mpv.also { mpv = null } }
        // Buiten het slot: mpv wacht op zijn eigen thread, en die kan op het slot wachten.
        player?.close()
    }

    private fun on(event: MpvEvent) = synchronized(this) {
        when (event) {
            is MpvEvent.Changed -> changed(event.name, event.value)
            MpvEvent.Loaded -> {
                failures = 0
                error = null
                publish()
            }
            is MpvEvent.Ended -> if (event.failed) {
                error = error ?: CANNOT_PLAY
                if (++failures >= FAILURES_BEFORE_STOP) mpv?.set("pause", true)
                publish()
            }
            else -> Unit
        }
    }

    private fun changed(name: String, value: Any?) {
        when (name) {
            "time-pos" -> seconds = value as? Double ?: seconds
            "duration" -> length = value as? Double ?: 0.0
            "pause" -> {
                paused = value as? Boolean ?: paused
                publish()
            }
            "playlist-pos" -> {
                val now = (value as? Long)?.toInt() ?: return
                if (now < 0 || now >= order.size) return publish()
                place = now
                seconds = 0.0
                length = 0.0
                publish()
            }
        }
    }

    private fun publish() {
        if (queue.isEmpty()) {
            current.value = MusicState()
            return
        }
        val index = order[place]
        val entry = queue[index]
        val track = trackOf(entry, tags.value[entry.path.toUriString()])
        val playing = !paused && error == null
        val around = if (repeat == RepeatMode.ALL) order.size else 0
        fun neighbour(step: Int): Int? {
            val at = place + step
            return order.getOrNull(if (around > 0) Math.floorMod(at, around) else at)
        }
        current.value = MusicState(
            current = entry,
            title = track.title,
            artist = track.artist.orEmpty(),
            isPlaying = playing,
            wantsPlay = playing,
            shuffle = shuffle,
            repeatMode = repeat,
            queue = queue,
            index = index,
            previousIndex = neighbour(-1),
            nextIndex = neighbour(1),
            error = error,
        )
    }
}
