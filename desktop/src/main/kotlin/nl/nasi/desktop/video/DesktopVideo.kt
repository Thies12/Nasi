package nl.nasi.desktop.video

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.settings.Prefs
import nl.nasi.app.data.settings.ProgressStore
import nl.nasi.desktop.mpv.Format
import nl.nasi.desktop.mpv.MpvEvent
import nl.nasi.desktop.mpv.MpvHandle
import nl.nasi.desktop.mpv.NasStreams
import nl.nasi.desktop.system.KeepAwake

private const val CANNOT_PLAY = "Deze video kan niet afgespeeld worden."
private const val SAVE_EVERY_MS = 3_000L
const val SKIP_MS = 10_000L

data class VideoState(
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val playing: Boolean = true,
    val ended: Boolean = false,
    val volume: Float = 1f,
    val audio: List<MediaTrack> = emptyList(),
    val subtitles: List<MediaTrack> = emptyList(),
    val error: String? = null,
)

/** Een video die nu openstaat. [close] bewaart de plek en ruimt alles op. */
class DesktopVideo(
    private val path: NasPath,
    private val client: () -> NasClient?,
    private val progress: ProgressStore,
    private val prefs: Prefs,
    private val scope: CoroutineScope,
) : AutoCloseable {
    private val current = MutableStateFlow(VideoState(volume = prefs.getInt("videoVolume", 100) / 100f))
    val state: StateFlow<VideoState> = current.asStateFlow()

    /** Telt de beelden; wie het leest tekent opnieuw. */
    var frame by mutableIntStateOf(0)
        private set

    private var width = 0
    private var height = 0
    private var paused = false
    private var labels = emptyMap<String, String>()
    @Volatile private var loaded = false
    @Volatile private var closed = false

    private val mpv = MpvHandle(
        mapOf(
            "vo" to "libmpv", "hwdec" to "auto-copy-safe", "keep-open" to "yes", "audio-client-name" to "Nasi",
            "sid" to "no", "demuxer-max-bytes" to "64MiB", "volume-max" to "100",
        ),
        events = ::on,
    )
    val surface: VideoSurface
    private val saver: Job

    init {
        NasStreams(client, ::lost).register(mpv)
        surface = VideoSurface(mpv) { frame++ }
        mpv.observe("time-pos", Format.DOUBLE)
        mpv.observe("duration", Format.DOUBLE)
        mpv.observe("pause", Format.FLAG)
        mpv.observe("eof-reached", Format.FLAG)
        mpv.observe("dwidth", Format.INT64)
        mpv.observe("dheight", Format.INT64)
        mpv.set("volume", (current.value.volume * 100).toString())
        open(progress.position(path))
        saver = scope.launch(Dispatchers.Default) {
            while (isActive) {
                delay(SAVE_EVERY_MS)
                if (current.value.playing) save()
            }
        }
    }

    private fun open(fromMs: Long) {
        mpv.set("start", (fromMs / 1000.0).toString())
        mpv.command("loadfile", path.toUriString())
        KeepAwake.set(true)
    }

    /** Beelden die mpv oversloeg omdat tekenen niet bijbleef. */
    val droppedFrames: Int
        get() = listOf("frame-drop-count", "decoder-frame-drop-count").sumOf { mpv.get(it)?.toIntOrNull() ?: 0 }

    /** Zet de ondertiteling boven de bedieningsbalk, of weer onderaan. */
    fun liftSubtitles(lifted: Boolean) {
        mpv.set("sub-pos", if (lifted) "80" else "100")
    }

    fun retry() {
        current.update { it.copy(error = null) }
        mpv.set("pause", false)
        open(current.value.positionMs)
    }

    private fun lost(problem: NasException) {
        current.update { it.copy(error = problem.message, playing = false) }
        KeepAwake.set(false)
    }

    fun togglePlay() {
        if (current.value.ended) {
            seekTo(0)
            mpv.set("pause", false)
        } else {
            mpv.set("pause", !paused)
        }
    }

    fun pause() {
        mpv.set("pause", true)
    }

    fun seekTo(positionMs: Long) {
        val end = current.value.durationMs
        val to = positionMs.coerceIn(0, if (end > 0) end else Long.MAX_VALUE)
        current.update { it.copy(positionMs = to, ended = false) }
        mpv.command("seek", (to / 1000.0).toString(), "absolute")
    }

    fun skip(byMs: Long) = seekTo(current.value.positionMs + byMs)

    fun setVolume(value: Float) {
        val volume = value.coerceIn(0f, 1f)
        current.update { it.copy(volume = volume) }
        prefs.edit { putInt("videoVolume", (volume * 100).toInt()) }
        mpv.set("volume", (volume * 100).toString())
    }

    fun chooseAudio(id: Int) {
        mpv.set("aid", id.toString())
        readTracks()
    }

    /** Null zet de ondertiteling uit. */
    fun chooseSubtitle(id: Int?) {
        mpv.set("sid", id?.toString() ?: "no")
        readTracks()
    }

    private fun on(event: MpvEvent) {
        if (closed) return
        when (event) {
            is MpvEvent.Changed -> changed(event.name, event.value)
            MpvEvent.Loaded -> {
                loaded = true
                addSubtitles()
                readTracks()
            }
            is MpvEvent.Ended -> if (event.failed) {
                current.update { it.copy(error = it.error ?: CANNOT_PLAY, playing = false) }
                KeepAwake.set(false)
            }
            else -> Unit
        }
    }

    private fun changed(name: String, value: Any?) {
        when (name) {
            "time-pos" -> (value as? Double)?.let { at -> current.update { it.copy(positionMs = (at * 1000).toLong()) } }
            "duration" -> (value as? Double)?.let { end -> current.update { it.copy(durationMs = (end * 1000).toLong()) } }
            "pause" -> {
                paused = value as? Boolean ?: return
                playingChanged()
            }
            "eof-reached" -> {
                val ended = value as? Boolean ?: false
                current.update { it.copy(ended = ended) }
                playingChanged()
            }
            "dwidth" -> {
                width = (value as? Long)?.toInt() ?: return
                surface.videoSize(width, height)
            }
            "dheight" -> {
                height = (value as? Long)?.toInt() ?: return
                surface.videoSize(width, height)
            }
        }
    }

    private fun playingChanged() {
        val playing = !paused && !current.value.ended && current.value.error == null
        current.update { it.copy(playing = playing) }
        KeepAwake.set(playing)
        if (!playing) save()
    }

    /** Ondertitelbestanden naast de video, ook van de NAS; niet vanzelf aan. */
    private fun addSubtitles() {
        val folder = path.parent ?: return
        scope.launch(Dispatchers.IO) {
            val found = runCatching {
                val names = client()?.list(folder).orEmpty().filterNot { it.isFolder }.map { it.name }
                subtitlesFor(path.name, names)
            }.getOrDefault(emptyList())
            if (closed || found.isEmpty()) return@launch
            val added = found.associate { (name, label) -> folder.child(name).toUriString() to label }
            labels = added
            added.forEach { (address, label) -> mpv.command("sub-add", address, "auto", label) }
            mpv.set("sid", "no")
            readTracks()
        }
    }

    private fun readTracks() {
        scope.launch(Dispatchers.IO) {
            if (closed) return@launch
            val count = mpv.get("track-list/count")?.toIntOrNull() ?: return@launch
            val audio = mutableListOf<MediaTrack>()
            val subtitles = mutableListOf<MediaTrack>()
            for (index in 0 until count) {
                fun part(name: String) = mpv.get("track-list/$index/$name")
                val into = when (part("type")) {
                    "audio" -> audio
                    "sub" -> subtitles
                    else -> continue
                }
                val id = part("id")?.toIntOrNull() ?: continue
                val kind = if (into === audio) "Geluid" else "Ondertiteling"
                val name = part("external-filename")?.let(labels::get)
                    ?: part("title")
                    ?: part("lang")?.takeIf { it != "und" }?.let(::languageName)
                    ?: "$kind ${into.size + 1}"
                into.add(MediaTrack(id, name, part("selected") == "yes"))
            }
            current.update { it.copy(audio = audio, subtitles = subtitles) }
        }
    }

    private fun save() {
        val now = current.value
        if (!loaded || now.durationMs <= 0 || now.error != null) return
        progress.savePosition(path, if (now.ended) now.durationMs else now.positionMs, now.durationMs)
    }

    override fun close() {
        if (closed) return
        save()
        closed = true
        saver.cancel()
        KeepAwake.set(false)
        surface.close()
        mpv.close()
    }
}
