package nl.nasi.tv

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import kotlinx.coroutines.flow.update
import nl.nasi.link.Item
import nl.nasi.link.LinkMessage
import nl.nasi.link.LinkSession
import nl.nasi.link.MediaKind
import nl.nasi.tv.logic.StatusGate
import nl.nasi.tv.logic.gainOf
import nl.nasi.tv.logic.Takeover
import nl.nasi.tv.logic.extraHosts
import nl.nasi.tv.logic.skipTo
import nl.nasi.tv.logic.startIndex
import nl.nasi.tv.logic.takeover
import nl.nasi.tv.logic.urlAllowed
import nl.nasi.tv.net.ServerEvents
import nl.nasi.tv.play.PhoneUrl
import nl.nasi.tv.play.Playback

private const val TICK_MS = 500L
private const val GRACE_MS = 30_000L
private const val LINGER_MS = 30_000L
private const val PAUSE_KEEP_MS = 5 * 60_000L
private const val SKIP_MS = 10_000L
private const val CANNOT_PLAY = "De tv kan dit bestand niet afspelen."
private const val REFUSED = "Dit adres hoort niet bij je telefoon."

/** Wat de tv doet met de berichten van de telefoon en de afstandsbediening. Alles op de main thread. */
class TvController(
    private val context: Context,
    private val open: () -> Unit,
    private val onPlaying: (Boolean) -> Unit,
) : ServerEvents, Remote {
    private val main = Handler(Looper.getMainLooper())
    private val gate = StatusGate(SystemClock::elapsedRealtime)

    private var session: LinkSession? = null
    private var phoneId: String? = null

    /** Het adres van de telefoon; ook gelezen door de draden die bestanden ophalen. */
    @Volatile
    private var phoneHost: String? = null

    private var playback: Playback? = null
    private var load: LinkMessage.Load? = null
    private var error: String? = null
    private var pausedSince = 0L
    private var wasPlaying = false

    /** De stand van de schuif. Via hdmi staat het volume van het apparaat vast, dus regelt Nasi zijn eigen geluid. */
    private var volume = 1f

    private val allowed: (String) -> Boolean = { urlAllowed(it, phoneHost, extraHosts(BuildConfig.DEBUG)) }

    private val tick = object : Runnable {
        override fun run() {
            publish()
            if (load != null) main.postDelayed(this, TICK_MS)
        }
    }
    private val grace = Runnable { stopMedia(linger = true) }
    private val finish = Runnable { closeScreen() }

    override fun showCode(code: String?) {
        main.post {
            if (code != null) {
                main.removeCallbacks(finish)
                TvHub.ui.update { it.copy(screen = Screen.PAIR, code = code) }
                open()
            } else {
                TvHub.ui.update { if (it.screen == Screen.PAIR) it.copy(screen = screenOf(load), code = "") else it.copy(code = "") }
                if (load == null) later(finish, LINGER_MS)
            }
        }
    }

    override fun connected(phoneId: String, next: LinkSession) {
        main.post {
            main.removeCallbacks(grace)
            val old = session
            when (takeover(this.phoneId, phoneId)) {
                Takeover.OTHER_PHONE -> {
                    old?.close(LinkMessage.Closed("Een andere telefoon heeft de tv overgenomen."))
                    stopMedia(linger = true)
                }
                else -> old?.close()
            }
            session = next
            this.phoneId = phoneId
            phoneHost = next.remoteAddress?.hostAddress
            gate.reset()
            next.start(
                onMessage = { message -> main.post { if (session === next) handle(message) } },
                onClosed = { main.post { lost(next) } },
            )
            sendStatus()
        }
    }

    /** De verbinding viel weg: nog even doorspelen, de telefoon komt misschien terug. */
    private fun lost(gone: LinkSession) {
        if (session !== gone) return
        session = null
        if (load != null) later(grace, GRACE_MS)
    }

    private fun handle(message: LinkMessage) {
        when (message) {
            is LinkMessage.Load -> start(message)
            LinkMessage.Play -> play()
            LinkMessage.Pause -> playback?.player?.pause()
            is LinkMessage.Seek -> playback?.player?.seekTo(message.positionMs.coerceAtLeast(0))
            is LinkMessage.PlayAt -> revive()?.let {
                it.seekTo(startIndex(message.index, it.mediaItemCount), 0)
                play()
            }
            LinkMessage.Next -> jump { it.seekToNext() }
            LinkMessage.Previous -> jump { it.seekToPrevious() }
            is LinkMessage.SetVolume -> setVolume(message.volume)
            LinkMessage.Stop -> stopMedia(linger = true)
            else -> Unit
        }
        publish()
    }

    private fun start(next: LinkMessage.Load) {
        if (next.items.isEmpty()) return
        main.removeCallbacks(finish)
        val urls = next.items.flatMap { listOf(it.url, it.artUrl) }.filter { it.isNotEmpty() }
        if (!urls.all(allowed)) {
            session?.send(LinkMessage.Status(next.kind, loadId = next.loadId, error = REFUSED))
            return
        }
        val index = startIndex(next.index, next.items.size)
        load = next.copy(index = index)
        error = null
        pausedSince = SystemClock.elapsedRealtime()
        if (next.kind == MediaKind.PHOTO) releasePlayer() else playerFor().play(next.items, index, next.positionMs, next.paused)
        show()
        open()
        main.removeCallbacks(tick)
        main.post(tick)
    }

    private fun playerFor(): Playback = playback ?: Playback(context, allowed, listener).also {
        playback = it
        it.player.volume = gainOf(volume)
        TvHub.player.value = it.player
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (playback?.player !== player) return
            val going = player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_READY
            if (player.playWhenReady && going) main.removeCallbacks(finish)
            show()
            publish()
            if (events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED) && player.playbackState == Player.STATE_ENDED) ended()
        }

        override fun onPlayerError(failure: PlaybackException) {
            error = CANNOT_PLAY
            publish()
        }
    }

    /** Alles afgespeeld: de telefoon hoort het, de tv gaat terug naar het rustscherm. */
    private fun ended() {
        session?.send(status().copy(ended = true))
        TvHub.ui.update { it.copy(screen = Screen.IDLE, keepOn = false) }
        later(finish, LINGER_MS)
    }

    private fun play() {
        val player = revive() ?: return
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(player.currentMediaItemIndex, 0)
        if (player.playbackState == Player.STATE_IDLE) {
            error = null
            player.prepare()
        }
        player.play()
    }

    /** Na het rustscherm is de speler weg; wat er klaarstond komt dan terug. */
    private fun revive(): Player? {
        playback?.let { return it.player }
        val now = load?.takeIf { it.kind != MediaKind.PHOTO } ?: return null
        main.removeCallbacks(finish)
        playerFor().play(now.items, now.index, 0, paused = false)
        show()
        open()
        main.removeCallbacks(tick)
        main.post(tick)
        return playback?.player
    }

    /** Naar een ander nummer; na een fout opnieuw beginnen met laden. */
    private fun jump(move: (Player) -> Unit) {
        val player = revive() ?: return
        move(player)
        if (player.playbackState == Player.STATE_IDLE) {
            error = null
            player.prepare()
        }
    }

    /** Niets speelt meer: geen speler vasthouden en het scherm mag dicht. */
    private fun closeScreen() {
        if (playback?.player?.playbackState == Player.STATE_ENDED) {
            main.removeCallbacks(tick)
            releasePlayer()
            if (wasPlaying) onPlaying(false)
            wasPlaying = false
        }
        TvHub.finish.tryEmit(Unit)
    }

    private fun item(): Item? {
        val now = load ?: return null
        val index = playback?.player?.currentMediaItemIndex ?: now.index
        return now.items.getOrNull(index)
    }

    private fun screenOf(load: LinkMessage.Load?): Screen = when (load?.kind) {
        MediaKind.MUSIC -> Screen.MUSIC
        MediaKind.VIDEO -> Screen.VIDEO
        MediaKind.PHOTO -> Screen.PHOTO
        null -> Screen.IDLE
    }

    /** Titel, hoes en kleuren van wat nu aan de beurt is. */
    private fun show() {
        val now = load ?: return
        val item = item() ?: return
        val following = now.items.getOrNull((playback?.player?.currentMediaItemIndex ?: 0) + 1)
        TvHub.ui.update {
            it.copy(
                screen = if (it.screen == Screen.PAIR) Screen.PAIR else screenOf(now),
                title = item.title, artist = item.artist, album = item.album, colors = now.colors,
                cover = item.artUrl.takeIf(String::isNotEmpty)?.let(::PhoneUrl),
                photo = if (now.kind == MediaKind.PHOTO) PhoneUrl(item.url) else null,
                next = following?.let { song -> listOf(song.title, song.artist).filter(String::isNotEmpty).joinToString(" – ") }.orEmpty(),
            )
        }
    }

    private fun publish() {
        val player = playback?.player
        val playing = player?.isPlaying == true
        if (playing) pausedSince = SystemClock.elapsedRealtime()
        val recently = SystemClock.elapsedRealtime() - pausedSince < PAUSE_KEEP_MS
        val active = load != null && (load?.kind == MediaKind.PHOTO || (player?.playbackState != Player.STATE_ENDED && recently))
        TvHub.ui.update {
            it.copy(
                playing = playing, paused = player != null && !player.playWhenReady,
                positionMs = player?.currentPosition?.coerceAtLeast(0) ?: 0,
                durationMs = player?.duration?.coerceAtLeast(0) ?: 0,
                message = error, keepOn = active && it.screen != Screen.IDLE,
            )
        }
        if (playing != wasPlaying) {
            wasPlaying = playing
            onPlaying(playing)
        }
        status().let { if (gate.offer(it)) session?.send(it) }
    }

    private fun status(): LinkMessage.Status {
        val now = load
        val player = playback?.player
        return LinkMessage.Status(
            kind = now?.kind,
            index = player?.currentMediaItemIndex ?: now?.index ?: 0,
            positionMs = player?.currentPosition?.coerceAtLeast(0) ?: 0,
            durationMs = player?.duration?.coerceAtLeast(0) ?: 0,
            playing = player != null && player.playWhenReady && player.playbackState != Player.STATE_IDLE &&
                player.playbackState != Player.STATE_ENDED,
            buffering = player?.playbackState == Player.STATE_BUFFERING,
            volume = volume,
            loadId = now?.loadId ?: 0,
            error = error,
        )
    }

    private fun sendStatus() {
        status().let { gate.offer(it); session?.send(it) }
    }

    private fun setVolume(next: Float) {
        if (next.isNaN()) return
        volume = next.coerceIn(0f, 1f)
        playback?.player?.volume = gainOf(volume)
    }

    private fun releasePlayer() {
        TvHub.player.value = null
        playback?.release()
        playback = null
    }

    private fun stopMedia(linger: Boolean) {
        main.removeCallbacks(tick)
        load = null
        error = null
        releasePlayer()
        if (wasPlaying) onPlaying(false)
        wasPlaying = false
        TvHub.ui.update { TvUi(screen = if (it.screen == Screen.PAIR) Screen.PAIR else Screen.IDLE, deviceName = it.deviceName, code = it.code) }
        if (linger) later(finish, LINGER_MS)
    }

    private fun later(task: Runnable, ms: Long) {
        main.removeCallbacks(task)
        main.postDelayed(task, ms)
    }

    override fun toggle() {
        val player = playback?.player ?: return
        val running = player.playbackState != Player.STATE_IDLE && player.playbackState != Player.STATE_ENDED
        if (player.playWhenReady && running) player.pause() else play()
    }

    override fun left() = step(-1)

    override fun right() = step(1)

    /** Muziek: vorige of volgende. Video: tien seconden. */
    private fun step(direction: Int) {
        val player = playback?.player ?: return
        when (load?.kind) {
            MediaKind.MUSIC -> jump { if (direction < 0) it.seekToPrevious() else it.seekToNext() }
            MediaKind.VIDEO -> player.seekTo(skipTo(player.currentPosition, player.duration, direction * SKIP_MS))
            else -> Unit
        }
    }

    /** Terug: stoppen, en de telefoon hoort waar we waren. */
    override fun back() {
        session?.let {
            it.send(status())
            it.close(LinkMessage.Closed("Gestopt op de tv."))
        }
        session = null
        phoneId = null
        main.removeCallbacks(grace)
        stopMedia(linger = false)
    }

    fun release() {
        session?.close(LinkMessage.Closed("Nasi TV is gestopt."))
        session = null
        main.removeCallbacksAndMessages(null)
        releasePlayer()
    }
}
