package nl.nasi.app.cast.sonos

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.cast.TvEvents
import nl.nasi.app.cast.TvLink
import nl.nasi.app.cast.TvQueue
import java.io.IOException
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

private const val MAX_QUEUE = 500
private const val POLL_MS = 1_000L
private const val PAUSED_FACTOR = 3
private const val MAX_FAILURES = 5
private const val MAX_REFUSALS = 3
private const val RESTART_MS = 3_000L
private const val GUESS_MS = 3_500L
private const val OWN_VOLUME_MS = 3_000L

internal const val SONOS_GONE = "Deze speaker is niet meer gevonden. Zet hem aan en probeer opnieuw."
internal const val SONOS_QUIET = "De speaker reageert niet meer. Staat hij aan en zit je telefoon op dezelfde wifi?"
internal const val SONOS_WIFI = "De wifi viel weg, dus het afspelen op de speaker is gestopt."
internal const val SONOS_TAKEN = "Een andere app gebruikt de speaker nu. Nasi stuurt hem niet meer."
internal const val SONOS_GROUPED = "De speaker is bij een andere groep gezet. Kies de speaker opnieuw."
internal const val SONOS_SKIPPED =
    "De speaker kan dit nummer niet afspelen (misschien een te hoge kwaliteit). Het volgende nummer begint."
internal const val SONOS_REFUSED = "De speaker kan dit nummer niet afspelen (misschien een te hoge kwaliteit)."
internal const val SONOS_CANNOT_FETCH =
    "De speaker kan de muziek niet afspelen. Kan hij je telefoon wel bereiken (geen gastnetwerk)?"
private const val NO_ANSWER = "De speaker reageert niet."

/**
 * Een Sonos-speaker (of groep) via zijn eigen netwerkbediening. De wachtrij staat in de app; de speaker krijgt
 * alleen het huidige en het volgende nummer. Neemt een andere app hem over, dan stopt Nasi met sturen.
 * Alleen op de main thread gebruiken. [lan] is het eigen wifi-adres; [restrict] laat alleen de speaker bij de
 * bestanden.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SonosLink(
    private val scope: CoroutineScope,
    private val events: TvEvents,
    private val find: (String) -> SonosSpeaker?,
    private val http: SonosHttp,
    private val lan: () -> InetAddress? = { null },
    private val restrict: Boolean = true,
    private val pollMs: Long = POLL_MS,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
    io: CoroutineDispatcher = Dispatchers.IO,
) : TvLink {
    /** Eén tegelijk, zodat opdrachten in volgorde aankomen. */
    private val line = io.limitedParallelism(1)

    private var player: SonosPlayer? = null
    private var connecting: Job? = null
    private var polling: Job? = null
    private var volumeJob: Job? = null

    private var tracks = emptyList<SonosTrack>()
    private var index = 0

    /** Alle adressen die naar deze speaker gestuurd zijn. */
    private val ours = HashSet<String>()

    /** De duur per adres, voor nummers waarbij die nog niet bekend was. */
    private val lengths = ConcurrentHashMap<String, Long>()

    @Volatile private var measure: (SonosTrack) -> Long = { 0 }

    /** Null zolang er niets van ons loopt: nog niet geladen, of klaar. */
    private var watch: SonosWatch? = null
    private var loads = 0
    private var changes = 0
    private var playing = false
    private var positionMs = 0L
    private var positionAt = 0L
    private var durationMs = 0L
    private var refusals = 0

    private var wantedVolume = 0
    private var volumeAt = 0L
    private var snapshot = false

    override val maxQueue = MAX_QUEUE
    override var peer: InetAddress? = null
        private set

    /** Wat de speaker zegt; meldt hij niets, dan wat in het bestand stond. */
    override val duration: Long get() = if (durationMs > 0) durationMs else lengthOf(tracks.getOrNull(index))

    private fun lengthOf(track: SonosTrack?): Long = when {
        track == null -> 0
        track.durationMs > 0 -> track.durationMs
        else -> lengths[track.url] ?: 0
    }

    override val position: Long
        get() {
            if (!playing || watch == null) return positionMs
            val now = positionMs + (clock() - positionAt).coerceIn(0, GUESS_MS)
            val end = duration
            return if (end > 0) now.coerceAtMost(end) else now
        }

    fun connect(id: String) {
        val speaker = find(id)
        val address = speaker?.let { literalAddress(it.host) }
        if (speaker == null || address == null) return events.connectFailed(this, SONOS_GONE)
        val next = SonosPlayer(http, address, speaker.port)
        connecting = scope.launch {
            val volume = try {
                withContext(line) {
                    next.status()
                    next.volume()
                }
            } catch (_: IOException) {
                return@launch events.connectFailed(this@SonosLink, SONOS_QUIET)
            } catch (_: SoapFault) {
                return@launch events.connectFailed(this@SonosLink, SONOS_QUIET)
            }
            forget()
            ours.clear()
            snapshot = false
            player = next
            peer = address.takeIf { restrict }
            val home = lan()
            if (!events.connected(this@SonosLink, speaker.name, volume / 100f)) return@launch disconnect()
            polling = scope.launch { poll(next, home) }
        }
    }

    private suspend fun poll(target: SonosPlayer, home: InetAddress?) {
        var failures = 0
        while (player === target) {
            delay(if (playing) pollMs else pollMs * PAUSED_FACTOR)
            if (lan() != home) return finish(SONOS_WIFI)
            val seen = changes
            val reading = try {
                withContext(line) { target.status() to target.volume() }
            } catch (_: IOException) {
                null
            } catch (_: SoapFault) {
                null
            }
            if (player !== target) return
            if (reading == null) {
                if (++failures >= MAX_FAILURES) return finish(SONOS_QUIET)
                continue
            }
            failures = 0
            if (clock() - volumeAt > OWN_VOLUME_MS) events.volume(this, reading.second / 100f)
            // Intussen iets anders gevraagd: dit antwoord is oud.
            if (seen == changes) follow(reading.first)
        }
    }

    /** Een Sonos meldt bij losse bestanden vaak 0:00:00 als duur. */
    private fun withLength(status: SonosStatus): SonosStatus {
        if (status.durationMs > 0) return status
        val track = listOfNotNull(tracks.getOrNull(index), tracks.getOrNull(index + 1)).find { it.url == status.trackUri }
        return status.copy(durationMs = lengthOf(track))
    }

    private fun follow(reported: SonosStatus) {
        val watching = watch ?: return
        val status = withLength(reported)
        when (watching.see(status, ours, clock())) {
            Follow.STAY -> stay(status)
            Follow.ADVANCED -> advanced(status)
            Follow.ENDED -> ended()
            Follow.REFUSED -> refused()
            Follow.TAKEN -> finish(SONOS_TAKEN)
            Follow.GROUPED -> finish(SONOS_GROUPED)
        }
    }

    private fun stay(status: SonosStatus) {
        // Een eerder nummer zegt niets over het huidige.
        if (status.trackUri != tracks.getOrNull(index)?.url) return
        playing = status.state == "PLAYING" || status.state == "TRANSITIONING"
        // Gestopt meldt de speaker 0; de plek waar het was blijft staan.
        if (status.state != "STOPPED") {
            positionMs = status.positionMs
            positionAt = clock()
        }
        if (status.durationMs > 0) durationMs = status.durationMs
        if (status.state == "PLAYING") refusals = 0
        report()
    }

    private fun advanced(status: SonosStatus) {
        index++
        refusals = 0
        positionMs = status.positionMs
        positionAt = clock()
        durationMs = status.durationMs
        playing = true
        val following = tracks.getOrNull(index + 1)
        watch = SonosWatch(tracks[index].url, following?.url, clock())
        events.message(this, null)
        if (following != null) command(onFault = {}) { loadNext(measured(following)) }
        report()
    }

    private fun ended() {
        if (index + 1 < tracks.size) return start(index + 1, 0)
        watch = null
        playing = false
        positionMs = 0
        report()
    }

    /** Door naar het volgende, maar niet eindeloos als er niets lukt. */
    private fun refused() {
        watch = null
        playing = false
        positionMs = 0
        val more = index + 1 < tracks.size
        if (++refusals < MAX_REFUSALS && more) {
            events.message(this, SONOS_SKIPPED)
            start(index + 1, 0)
        } else {
            events.message(this, if (more) SONOS_CANNOT_FETCH else SONOS_REFUSED)
            report()
        }
    }

    private fun report() {
        val track = tracks.getOrNull(index) ?: return
        events.played(this, index, tracks.size, track.title, track.artist, playing)
    }

    private fun start(at: Int, from: Long) {
        val track = tracks.getOrNull(at) ?: return
        val following = tracks.getOrNull(at + 1)
        val load = ++loads
        index = at
        watch = null
        playing = true
        positionMs = from
        positionAt = clock()
        durationMs = 0
        report()
        val arrived = { events.arrived(this, listOf(track.url), busy = true) }
        command(
            onFault = {
                if (load == loads) {
                    arrived()
                    refused()
                }
            },
            done = {
                if (load == loads) {
                    watch = SonosWatch(track.url, following?.url, clock())
                    positionAt = clock()
                    arrived()
                }
            },
        ) { begin(track, following, from) }
    }

    /** Draait op [line]. Eerst spoelen; kan dat nog niet, dan na het starten. */
    private fun SonosPlayer.begin(track: SonosTrack, following: SonosTrack?, from: Long) {
        load(measured(track))
        val sought = from <= 0 || accepted { seek(from) }
        play()
        if (!sought) accepted { seek(from) }
        // Weigert hij het volgende, dan start de app dat zelf als dit uit is.
        if (following != null) accepted { loadNext(measured(following)) }
    }

    /** Draait op [line]: leest zo nodig de duur alsnog. */
    private fun measured(track: SonosTrack): SonosTrack {
        if (lengthOf(track) == 0L) {
            val found = runCatching { measure(track) }.getOrDefault(0)
            if (found > 0) lengths[track.url] = found
        }
        return track.copy(durationMs = lengthOf(track))
    }

    private fun accepted(block: () -> Unit): Boolean = try {
        block()
        true
    } catch (_: SoapFault) {
        false
    }

    private fun command(
        onFault: () -> Unit = { events.message(this, NO_ANSWER) },
        done: () -> Unit = {},
        block: SonosPlayer.() -> Unit,
    ) {
        val target = player ?: return
        changes++
        scope.launch {
            try {
                withContext(line) { target.block() }
                if (player === target) done()
            } catch (_: SoapFault) {
                if (player === target) onFault()
            } catch (_: IOException) {
                if (player === target) events.message(this@SonosLink, NO_ANSWER)
            }
        }
    }

    override fun forget() {
        loads++
        changes++
        watch = null
        tracks = emptyList()
        index = 0
        playing = false
        positionMs = 0
        durationMs = 0
        refusals = 0
    }

    override fun send(queue: TvQueue) {
        val list = queue.items.map(::sonosTrack)
        val places = list.withIndex().associate { it.value.url to it.index }
        send(list, queue.index, queue.positionMs) { track -> places[track.url]?.let(queue.lengthOf) ?: 0 }
    }

    /** [lengthOf] leest de duur van een nummer waar die nog bij ontbreekt; mag blokkeren. */
    fun send(queue: List<SonosTrack>, at: Int, from: Long, lengthOf: (SonosTrack) -> Long = { 0 }) {
        lengths.clear()
        measure = lengthOf
        tracks = queue
        refusals = 0
        ours += queue.map { it.url }
        start(at, from)
    }

    override fun togglePlay() {
        // Klaar of mislukt: dit nummer opnieuw.
        if (watch == null) return if (playing) Unit else start(index, 0)
        positionMs = position
        positionAt = clock()
        val pause = playing
        playing = !pause
        command { if (pause) pause() else play() }
        report()
    }

    override fun seekTo(positionMs: Long) {
        if (watch == null) return start(index, positionMs)
        this.positionMs = positionMs
        positionAt = clock()
        command { seek(positionMs) }
    }

    override fun next() = playAt(index + 1)

    override fun previous() = if (position > RESTART_MS || index == 0) seekTo(0) else playAt(index - 1)

    override fun playAt(index: Int) {
        if (index !in tracks.indices) return
        refusals = 0
        events.message(this, null)
        start(index, 0)
    }

    /** Alleen als de gebruiker schuift; uit zichzelf verandert Nasi het volume nooit. */
    override fun setVolume(volume: Float) {
        val target = player ?: return
        wantedVolume = (volume * 100).roundToInt()
        volumeAt = clock()
        if (volumeJob?.isActive == true) return
        volumeJob = scope.launch {
            var sent = -1
            while (player === target && sent != wantedVolume) {
                sent = wantedVolume
                val first = !snapshot
                snapshot = true
                val level = sent
                withContext(line) {
                    runCatching {
                        if (first) accepted { target.snapshotVolume() }
                        target.setVolume(level)
                    }
                }
            }
        }
    }

    override fun stopMedia() {
        forget()
        stopOwn()
    }

    /** Alleen stoppen als ons nummer er nog op staat. */
    private fun stopOwn() {
        val target = player ?: return
        val mine = HashSet(ours)
        scope.launch {
            withContext(line) { runCatching { if (target.trackUri() in mine) target.stop() } }
        }
    }

    override fun disconnect() {
        val active = player != null || connecting?.isActive == true
        if (player != null) {
            events.message(this, null)
            events.ending(this)
            stopOwn()
        }
        drop()
        if (active) events.ended(this)
    }

    /** Einde buiten onze wil: niets meer naar de speaker sturen. */
    private fun finish(reason: String) {
        events.message(this, reason)
        events.ending(this)
        drop()
        events.ended(this)
    }

    private fun drop() {
        connecting?.cancel()
        polling?.cancel()
        volumeJob?.cancel()
        player = null
        peer = null
        forget()
    }
}
