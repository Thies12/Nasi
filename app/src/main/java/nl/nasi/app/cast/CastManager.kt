package nl.nasi.app.cast

import android.content.Context
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.cast.CastPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.BuildConfig
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.settings.ProgressStore
import nl.nasi.app.playback.MusicController

private const val MAX_QUEUE = 100
private const val NO_WIFI = "Zet wifi aan: je telefoon en de Chromecast moeten op dezelfde wifi zitten."
private const val CANNOT_PLAY = "De tv kan dit bestand niet afspelen."

data class CastState(
    /** Zonder Google Play-services is er geen castknop. */
    val available: Boolean = false,
    val targets: List<CastTarget> = emptyList(),
    /** null als er geen verbinding met een tv is. */
    val deviceName: String? = null,
    val kind: FileKind? = null,
    val queue: List<NasEntry> = emptyList(),
    val index: Int = 0,
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val volume: Float = 0f,
    val message: String? = null,
) {
    val connected: Boolean get() = deviceName != null
    val current: NasEntry? get() = queue.getOrNull(index)
}

/** Alles rond afspelen op de tv. Alleen op de main thread gebruiken. */
@OptIn(UnstableApi::class)
class CastManager(
    context: Context,
    private val client: () -> NasClient?,
    private val music: MusicController,
    private val progress: ProgressStore,
) {
    private val app = context.applicationContext
    private val scope: CoroutineScope = MainScope()
    private val mutable = MutableStateFlow(CastState())
    val state: StateFlow<CastState> = mutable.asStateFlow()

    private var cast: CastContext? = null
    private var player: CastPlayer? = null
    private var devices: CastDevices? = null
    private var server: CastServer? = null
    private var serverAddress: LanAddress? = null
    private var loading: Job? = null
    private var ticker: Job? = null
    private var media: RemoteMediaClient? = null

    /** Waar de tv was toen de verbinding stopte. */
    var videoEnd: Pair<NasPath, Long>? = null
        private set

    val position: Long get() = player?.currentPosition?.coerceAtLeast(0) ?: 0
    val duration: Long get() = player?.duration?.coerceAtLeast(0) ?: 0

    init {
        start()
    }

    private fun start() {
        if (!BuildConfig.CAST) return
        val play = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(app)
        if (play != ConnectionResult.SUCCESS) return
        // Gaat er iets mis, dan is er gewoon geen castknop.
        runCatching {
            CastContext.getSharedInstance(app, ContextCompat.getMainExecutor(app)).addOnSuccessListener { context ->
                runCatching {
                    player = CastPlayer(context).apply { addListener(playerListener) }
                    context.sessionManager.addSessionManagerListener(sessionListener, CastSession::class.java)
                    devices = CastDevices(app) { found -> mutable.update { it.copy(targets = found) } }
                    cast = context
                    mutable.update { it.copy(available = true) }
                }
            }
        }
    }

    fun scan(active: Boolean) {
        devices?.scan(active)
    }

    fun connect(id: String) {
        if (findLanAddress(app) == null) return say(NO_WIFI)
        say(null)
        devices?.select(id)
    }

    fun disconnect() {
        cast?.sessionManager?.endCurrentSession(true)
    }

    fun playVideo(path: NasPath, positionMs: Long) {
        if (state.value.kind == FileKind.VIDEO && state.value.current?.path == path) return
        val entry = NasEntry(path, false, 0, 0)
        val mimeType = castMimeType(path.name)
        if (mimeType == null) return refuse(FileKind.VIDEO, entry)
        load(FileKind.VIDEO, listOf(entry), 0, positionMs) { listOf(video(path, mimeType)) }
    }

    fun playMusic(songs: List<NasEntry>, start: Int, positionMs: Long = 0, shuffle: Boolean = false) {
        val playable = songs.filter { castMimeType(it.name) != null }
        val wanted = songs.getOrNull(start)
        if (playable.isEmpty() || (!shuffle && wanted != null && castMimeType(wanted.name) == null)) {
            return refuse(FileKind.AUDIO, wanted ?: return)
        }
        val ordered = if (shuffle) playable.shuffled() else playable
        val at = if (shuffle) 0 else ordered.indexOf(wanted).coerceAtLeast(0)
        // Niet meer dan de tv en de server aankunnen.
        val from = (at - MAX_QUEUE / 2).coerceIn(0, (ordered.size - MAX_QUEUE).coerceAtLeast(0))
        val window = ordered.drop(from).take(MAX_QUEUE)
        load(FileKind.AUDIO, window, at - from, positionMs) { songs(window, at - from) }
    }

    fun showPhoto(entry: NasEntry) {
        if (state.value.kind == FileKind.IMAGE && state.value.current?.path == entry.path) return
        load(FileKind.IMAGE, listOf(entry), 0, 0) { listOf(photo(entry)) }
    }

    fun togglePlay() {
        player?.let { if (it.playWhenReady && it.playbackState != Player.STATE_IDLE) it.pause() else it.play() }
    }

    fun seekTo(positionMs: Long) {
        player?.seekTo(positionMs.coerceAtLeast(0))
    }

    fun next() {
        player?.seekToNext()
    }

    fun previous() {
        player?.seekToPrevious()
    }

    fun playAt(index: Int) {
        player?.seekTo(index, 0)
    }

    fun setVolume(volume: Float) {
        runCatching { cast?.sessionManager?.currentCastSession?.volume = volume.toDouble() }
        mutable.update { it.copy(volume = volume) }
    }

    private fun load(
        kind: FileKind,
        queue: List<NasEntry>,
        index: Int,
        positionMs: Long,
        build: CastItems.() -> List<MediaItem>,
    ) {
        if (!state.value.connected) return
        val nas = client() ?: return
        saveVideoPosition()
        val http = serverForLan() ?: return say(NO_WIFI)
        loading?.cancel()
        mutable.update {
            it.copy(
                kind = kind, queue = queue, index = index, message = null,
                title = queue[index].name.substringBeforeLast('.'), artist = "",
            )
        }
        loading = scope.launch {
            // Oude adressen werken niet meer zodra er iets nieuws speelt.
            http.forgetAll()
            val items = runCatching { withContext(Dispatchers.IO) { CastItems(nas, http).build() } }.getOrNull()
            if (items == null) return@launch say("Dit bestand kan nu niet van de NAS gelezen worden.")
            player?.run {
                setMediaItems(items, index, positionMs)
                play()
            }
        }
    }

    /** De server hoort bij het huidige wifi-adres; bij een ander netwerk een nieuwe. */
    private fun serverForLan(): CastServer? {
        val lan = findLanAddress(app) ?: return null
        server?.takeIf { lan == serverAddress }?.let { return it }
        server?.close()
        serverAddress = lan
        server = runCatching { CastServer(lan.address, lan.prefixLength) }.getOrNull()
        return server
    }

    private fun refuse(kind: FileKind, entry: NasEntry) {
        loading?.cancel()
        player?.stop()
        server?.forgetAll()
        mutable.update {
            it.copy(
                kind = kind, queue = listOf(entry), index = 0, message = CANNOT_PLAY,
                title = entry.name.substringBeforeLast('.'), artist = "",
            )
        }
    }

    private fun say(message: String?) = mutable.update { it.copy(message = message) }

    private fun saveVideoPosition() {
        val now = state.value
        val path = now.current?.path ?: return
        if (now.kind == FileKind.VIDEO && duration > 0 && position > 0) progress.savePosition(path, position, duration)
    }

    private fun connected(session: CastSession) {
        val name = session.castDevice?.friendlyName ?: "de tv"
        videoEnd = null
        mutable.update { it.copy(deviceName = name, volume = session.volume.toFloat(), message = null) }
        media = session.remoteMediaClient?.also { it.registerCallback(mediaCallback) }
        CastService.start(app)
        ticker?.cancel()
        ticker = scope.launch {
            var seconds = 0
            while (isActive) {
                delay(1000)
                if (++seconds % 3 == 0) saveVideoPosition()
            }
        }
        // Muziek die hier speelt gaat op de tv verder.
        val local = music.state.value
        if (local.isPlaying) {
            val at = music.position
            music.pause()
            playMusic(local.queue, local.index, at)
        }
    }

    /** Nog vóór het einde: onthouden waar de tv was. */
    private fun ending() {
        saveVideoPosition()
        val now = state.value
        val path = now.current?.path ?: return
        if (now.kind == FileKind.VIDEO && position > 0) videoEnd = path to position
        if (now.kind == FileKind.AUDIO) {
            // Hier klaarzetten op dezelfde plek, maar niet ineens geluid maken.
            val local = music.state.value.queue.indexOfFirst { it.path == path }
            if (local >= 0) music.moveTo(local, position)
        }
    }

    private fun ended() {
        loading?.cancel()
        ticker?.cancel()
        media?.unregisterCallback(mediaCallback)
        media = null
        server?.close()
        server = null
        serverAddress = null
        CastService.stop(app)
        mutable.update { CastState(available = it.available, targets = it.targets, message = it.message) }
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            mutable.update { now ->
                if (now.kind == null) return@update now
                val index = if (now.kind == FileKind.AUDIO && player.mediaItemCount == now.queue.size) {
                    player.currentMediaItemIndex.coerceIn(0, now.queue.size - 1)
                } else {
                    now.index
                }
                val metadata = player.currentMediaItem?.mediaMetadata.takeIf { now.kind == FileKind.AUDIO }
                now.copy(
                    index = index,
                    title = metadata?.title?.toString() ?: now.queue[index].name.substringBeforeLast('.'),
                    artist = metadata?.artist?.toString().orEmpty(),
                    isPlaying = player.playWhenReady && player.playbackState != Player.STATE_IDLE,
                )
            }
        }
    }

    private val mediaCallback = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() {
            val status = media?.mediaStatus ?: return
            val failed = status.playerState == MediaStatus.PLAYER_STATE_IDLE &&
                status.idleReason == MediaStatus.IDLE_REASON_ERROR
            if (failed && state.value.kind != FileKind.IMAGE) say(CANNOT_PLAY)
        }
    }

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarting(session: CastSession) = Unit
        override fun onSessionStarted(session: CastSession, sessionId: String) = connected(session)
        override fun onSessionStartFailed(session: CastSession, error: Int) {
            say("Verbinden met de tv lukte niet. Staan beide op dezelfde wifi?")
        }
        override fun onSessionEnding(session: CastSession) = ending()
        override fun onSessionEnded(session: CastSession, error: Int) = ended()
        override fun onSessionResuming(session: CastSession, sessionId: String) = Unit
        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) = Unit
        override fun onSessionResumeFailed(session: CastSession, error: Int) = ended()
        override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
    }
}
