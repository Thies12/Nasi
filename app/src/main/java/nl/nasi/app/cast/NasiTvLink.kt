package nl.nasi.app.cast

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.ui.graphics.toArgb
import androidx.media3.common.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.BuildConfig
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.theme.Tint
import nl.nasi.link.Colors
import nl.nasi.link.Item
import nl.nasi.link.LinkException
import nl.nasi.link.LinkMessage
import nl.nasi.link.LinkSession
import nl.nasi.link.MediaKind
import nl.nasi.link.PhoneHandshake
import nl.nasi.link.SecureChannel
import nl.nasi.link.fitLoad
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

private const val MAX_QUEUE = 500
private const val CONNECT_MS = 5_000
private const val RECONNECT_MS = 20_000L
private const val GONE = "Deze tv is niet meer gevonden. Zet hem aan en probeer opnieuw."
private const val LOST = "De verbinding met de tv is verbroken."
private const val AGAIN = "Verbinding kwijt, opnieuw verbinden…"

/** Een tv met de app Nasi TV, over de beveiligde verbinding van :link. Alleen op de main thread gebruiken. */
class NasiTvLink(
    private val app: Context,
    private val scope: CoroutineScope,
    private val pairings: TvPairings,
    private val find: (String) -> FoundTv?,
    private val events: TvEvents,
) : TvLink {
    private var tv: FoundTv? = null
    private var session: LinkSession? = null
    private var pairing: PhoneHandshake.Pairing? = null
    private var job: Job? = null

    private var sent: LinkMessage.Load? = null
    private var queue: TvQueue? = null

    /** Zoveel nummers vooraan pasten niet in het bericht. */
    private var offset = 0
    private var status = LinkMessage.Status()
    private var statusAt = 0L

    /** Na opnieuw verbinden: speelt de tv nog onze opdracht? */
    private var verify = false
    private var nextLoad = System.currentTimeMillis()

    override val maxQueue = MAX_QUEUE
    override var peer: InetAddress? = null
        private set

    override val duration: Long get() = status.durationMs

    override val position: Long
        get() {
            if (!status.playing || status.buffering) return status.positionMs
            val now = status.positionMs + SystemClock.elapsedRealtime() - statusAt
            return if (duration > 0) now.coerceAtMost(duration) else now
        }

    fun isPaired(id: String): Boolean = find(id)?.let { pairings.has(it.key) } == true

    /** Verbinden met een gekoppelde tv. */
    fun connect(id: String) {
        val target = choose(id) ?: return events.connectFailed(this, GONE)
        val key = pairings.keyOf(target.key) ?: return pair(id)
        job = scope.launch {
            val result = runCatching { resume(target, key) }
            result.onSuccess { attach(it) }
            result.onFailure { error ->
                val reason = (error as? LinkException)?.reason
                if (reason == LinkException.Reason.UNKNOWN_KEY || reason == LinkException.Reason.REFUSED) {
                    // De oude sleutel blijft staan tot opnieuw koppelen lukt; de melding is niet bewezen echt.
                    events.connectFailed(this@NasiTvLink, textOf(error))
                    pair(id)
                } else {
                    events.connectFailed(this@NasiTvLink, textOf(error))
                }
            }
        }
    }

    /** De tv laat een code zien; daarna volgt [submitCode]. */
    fun pair(id: String) {
        val target = choose(id) ?: return events.connectFailed(this, GONE)
        cancelPairing()
        val waiting = PairingState(id, target.name)
        events.pairing(this, waiting)
        job = scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { handshake().startPairing(open(target)) }
            }
            result.onSuccess {
                pairing = it
                events.pairing(this@NasiTvLink, waiting.copy(ready = true, busy = false))
            }
            result.onFailure { events.pairing(this@NasiTvLink, waiting.copy(busy = false, error = textOf(it))) }
        }
    }

    fun submitCode(code: String) {
        val attempt = pairing ?: return
        val target = tv ?: return
        val state = PairingState(target.id, target.name, ready = true)
        events.pairing(this, state)
        job = scope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { attempt.tryCode(code) } }
            result.onSuccess {
                pairing = null
                pairings.save(target.key, it.key)
                events.pairing(this@NasiTvLink, null)
                attach(it.channel)
            }
            result.onFailure { error ->
                // Na een verkeerde code mag het nog eens; anders is een nieuwe code nodig.
                val again = (error as? LinkException)?.reason == LinkException.Reason.WRONG_CODE
                if (!again) cancelPairing()
                events.pairing(this@NasiTvLink, state.copy(ready = again, busy = false, error = textOf(error)))
            }
        }
    }

    fun cancelPairing() {
        pairing?.let { attempt -> scope.launch(Dispatchers.IO) { attempt.cancel() } }
        pairing = null
    }

    private fun choose(id: String): FoundTv? = find(id)?.also { tv = it }

    private fun textOf(error: Throwable): String = (error as? LinkException)?.message ?: LinkException.Reason.UNREACHABLE.text

    private fun handshake() = PhoneHandshake(pairings.phoneId, phoneName())

    private fun phoneName(): String =
        Settings.Global.getString(app.contentResolver, Settings.Global.DEVICE_NAME) ?: Build.MODEL

    /** Vanaf het wifi-adres, zodat de tv hetzelfde adres ziet als in de adressen van de bestanden. */
    private fun open(target: FoundTv): Socket {
        val socket = Socket()
        try {
            if (BuildConfig.TV_SERVE.isEmpty()) findLanAddress(app)?.let { socket.bind(InetSocketAddress(it.address, 0)) }
            val host = target.host ?: InetAddress.getByName(target.hostName)
            socket.connect(InetSocketAddress(host, target.port), CONNECT_MS)
        } catch (_: Exception) {
            runCatching { socket.close() }
            throw LinkException(LinkException.Reason.UNREACHABLE)
        }
        return socket
    }

    private suspend fun resume(target: FoundTv, key: ByteArray): SecureChannel =
        withContext(Dispatchers.IO) { handshake().resume(open(target), key) }

    private fun start(channel: SecureChannel) {
        val next = LinkSession(channel)
        session = next
        // Alleen als het echte thuisnetwerk: in de testopstelling komt alles via loopback.
        peer = channel.remoteAddress.takeIf { BuildConfig.TV_SERVE.isEmpty() }
        next.start(
            onMessage = { message -> scope.launch { if (session === next) handle(message) } },
            onClosed = { scope.launch { if (session === next) reconnect() } },
        )
    }

    private fun attach(channel: SecureChannel) {
        val name = tv?.name ?: "de tv"
        start(channel)
        status = LinkMessage.Status()
        sent = null
        queue = null
        if (!events.connected(this, "Nasi op $name", 0f)) disconnect()
    }

    private fun reconnect() {
        session = null
        val target = tv
        val key = target?.let { pairings.keyOf(it.key) }
        if (target == null || key == null) return finish(LOST)
        status = status.copy(positionMs = position, playing = false)
        events.message(this, AGAIN)
        job = scope.launch {
            val until = SystemClock.elapsedRealtime() + RECONNECT_MS
            while (SystemClock.elapsedRealtime() < until) {
                val channel = runCatching { resume(find(target.id) ?: target, key) }.getOrNull()
                if (channel != null) {
                    verify = true
                    start(channel)
                    events.message(this@NasiTvLink, null)
                    return@launch
                }
                delay(1_000)
            }
            finish(LOST)
        }
    }

    /** Einde van de verbinding, buiten onze wil. */
    private fun finish(reason: String) {
        events.message(this, reason)
        events.ending(this)
        drop(null)
        events.ended(this)
    }

    private fun handle(message: LinkMessage) {
        when (message) {
            is LinkMessage.Status -> note(message)
            is LinkMessage.Closed -> finish(message.reason.take(200))
            else -> Unit
        }
    }

    private fun note(next: LinkMessage.Status) {
        events.volume(this, next.volume.coerceIn(0f, 1f))
        val load = sent
        if (verify) {
            verify = false
            val again = queue
            if (load != null && again != null && next.loadId != load.loadId) {
                return send(TvQueue(again.items, again.kind, status.index + offset, status.positionMs, again.tint))
            }
        }
        if (load == null || next.loadId != load.loadId) return
        status = next
        statusAt = SystemClock.elapsedRealtime()
        val urls = queue?.items?.mapNotNull { it.localConfiguration?.uri?.toString() }.orEmpty()
        events.arrived(this, urls, busy = true)
        val item = load.items.getOrNull(next.index)
        val count = queue?.items?.size ?: 0
        events.played(this, next.index + offset, count, item?.title, item?.artist, next.playing)
        if (next.error != null) events.cannotPlay(this)
    }

    override fun forget() {
        sent = null
        status = LinkMessage.Status()
    }

    override fun send(queue: TvQueue) {
        val kind = when (queue.kind) {
            FileKind.AUDIO -> MediaKind.MUSIC
            FileKind.IMAGE -> MediaKind.PHOTO
            else -> MediaKind.VIDEO
        }
        val full = LinkMessage.Load(
            ++nextLoad, kind, queue.items.map(::item), queue.index, queue.positionMs, colorsOf(queue.tint),
        )
        val (load, from) = fitLoad(full)
        this.queue = queue
        offset = from
        sent = load
        status = LinkMessage.Status(kind, load.index, queue.positionMs, playing = false)
        session?.send(load)
    }

    private fun item(media: MediaItem) = Item(
        url = media.localConfiguration?.uri?.toString().orEmpty(),
        mime = media.localConfiguration?.mimeType.orEmpty(),
        title = media.mediaMetadata.title?.toString().orEmpty().take(200),
        artist = media.mediaMetadata.artist?.toString().orEmpty().take(200),
        album = media.mediaMetadata.albumTitle?.toString().orEmpty().take(200),
        // Bij een foto is het plaatje het bestand zelf.
        artUrl = media.mediaMetadata.artworkUri?.toString()
            ?.takeIf { it != media.localConfiguration?.uri?.toString() }.orEmpty(),
    )

    private fun colorsOf(tint: Tint): Colors {
        fun hex(color: androidx.compose.ui.graphics.Color) = "#%06X".format(color.toArgb() and 0xFFFFFF)
        return Colors(hex(tint.base), hex(tint.on), hex(tint.second))
    }

    override fun togglePlay() {
        val playing = status.playing
        status = status.copy(positionMs = position, playing = !playing)
        statusAt = SystemClock.elapsedRealtime()
        session?.send(if (playing) LinkMessage.Pause else LinkMessage.Play)
    }

    override fun seekTo(positionMs: Long) {
        status = status.copy(positionMs = positionMs)
        statusAt = SystemClock.elapsedRealtime()
        session?.send(LinkMessage.Seek(positionMs))
    }

    override fun next() {
        session?.send(LinkMessage.Next)
    }

    override fun previous() {
        session?.send(LinkMessage.Previous)
    }

    override fun playAt(index: Int) {
        val load = sent ?: return
        if (index - offset in load.items.indices) session?.send(LinkMessage.PlayAt(index - offset))
    }

    override fun setVolume(volume: Float) {
        session?.send(LinkMessage.SetVolume(volume))
    }

    override fun stopMedia() {
        forget()
        session?.send(LinkMessage.Stop)
    }

    /** Zelf stoppen: eerst onthouden waar de tv was, dan de tv stoppen. */
    override fun disconnect() {
        val active = session != null || job?.isActive == true
        if (session != null) events.ending(this)
        drop(LinkMessage.Stop)
        if (active) events.ended(this)
    }

    private fun drop(last: LinkMessage?) {
        job?.cancel()
        job = null
        cancelPairing()
        session?.close(last)
        session = null
        sent = null
        queue = null
        verify = false
        peer = null
    }
}
