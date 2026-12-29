package nl.nasi.app.cast

import android.content.Context
import androidx.media3.common.MediaItem
import kotlinx.coroutines.CompletableDeferred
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
import kotlinx.coroutines.withTimeoutOrNull
import nl.nasi.app.BuildConfig
import nl.nasi.app.cast.sonos.SonosDiscovery
import nl.nasi.app.cast.sonos.SonosHttp
import nl.nasi.app.cast.sonos.SonosLink
import nl.nasi.app.data.library.TrackTags
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.settings.ProgressStore
import nl.nasi.app.playback.MusicController
import nl.nasi.app.ui.theme.tintFor
import java.net.Inet4Address
import java.net.InetAddress

private const val CONNECT_TIMEOUT_MS = 20_000L
private const val LOAD_WAIT_MS = 8_000L
private const val CONNECT_FAILED = "Verbinden met de tv lukte niet. Staan beide op dezelfde wifi?"
private const val NO_ANSWER = "De tv reageert niet. Kies het nog eens."
private const val NO_WIFI = "Zet wifi aan: je telefoon en de tv moeten op dezelfde wifi zitten."
private const val CANNOT_PLAY = "De tv kan dit bestand niet afspelen."
private const val SPEAKER_CONNECT_FAILED = "Verbinden met de speaker lukte niet. Zit je telefoon op dezelfde wifi?"
private const val SPEAKER_NO_ANSWER = "De speaker reageert niet. Kies het nog eens."
private const val SPEAKER_NO_WIFI = "Zet wifi aan: je telefoon en de speaker moeten op dezelfde wifi zitten."
private const val SPEAKER_CANNOT_PLAY = "De speaker kan dit bestandstype niet afspelen."

/** Alles rond afspelen op de tv. Alleen op de main thread gebruiken. */
class CastManager(
    context: Context,
    private val client: () -> NasClient?,
    private val music: MusicController,
    private val progress: ProgressStore,
    private val pairings: TvPairings,
    private val knownTags: () -> Map<String, TrackTags>,
) : TvEvents {
    private val app = context.applicationContext
    private val scope: CoroutineScope = MainScope()
    private val mutable = MutableStateFlow(CastState())
    val state: StateFlow<CastState> = mutable.asStateFlow()

    private var chromecasts = emptyList<CastTarget>()
    private var nasiTvs = emptyList<CastTarget>()
    private var speakers = emptyList<CastTarget>()
    private val testTv = parseHostPort(BuildConfig.TV_TEST)
        ?.let { (host, port) -> FoundTv("test", "testtv", null, host, port) }
    private val testServe = parseHostPort(BuildConfig.TV_SERVE)
    private val testSpeaker = parseHostPort(BuildConfig.SONOS_TEST)
    private val speakerHttp = SonosHttp(bind = { lanIp().takeIf { testSpeaker == null } })

    private val discovery by lazy {
        TvDiscovery(app) { found ->
            nasiTvs = (listOfNotNull(testTv) + found).map { CastTarget(it.id, "Nasi op ${it.name}", nasi = true) }
            publishTargets()
        }
    }
    private val chromecast = ChromecastLink(app, this) {
        chromecasts = it
        publishTargets()
    }
    private val nasi = NasiTvLink(app, scope, pairings, { id -> testTv?.takeIf { it.id == id } ?: discovery.find(id) }, this)

    private val speakerSearch by lazy {
        SonosDiscovery(app, scope, speakerHttp, testSpeaker) { found ->
            speakers = found.map { CastTarget(it.id, it.name, speaker = true) }
            publishTargets()
        }
    }
    private val sonos: SonosLink = SonosLink(
        scope, this, { speakerSearch.find(it) }, speakerHttp,
        lan = { lanIp().takeIf { testServe == null } }, restrict = testServe == null,
    )

    /** De gekozen tv of speaker. */
    private var link: TvLink = chromecast

    private var server: CastServer? = null
    private var serverFor: Pair<LanAddress, InetAddress?>? = null
    private var loading: Job? = null
    private var ticker: Job? = null
    private var connectTimer: Job? = null
    private var pending: MusicRequest? = null

    /** De adressen van de laatste opdracht en wie wacht tot de tv ze noemt. */
    private var expected: Pair<Set<String>, CompletableDeferred<Unit>>? = null

    /** Waar de tv was toen de verbinding stopte. */
    var videoEnd: Pair<NasPath, Long>? = null
        private set

    val position: Long get() = link.position
    val duration: Long get() = link.duration

    init {
        if (BuildConfig.CAST) {
            mutable.update { it.copy(available = true) }
            chromecast.start()
        }
    }

    private fun publishTargets() = mutable.update { it.copy(targets = nasiTvs + chromecasts + speakers) }

    /** [withSpeakers] niet vanuit een video of foto: een speaker kan alleen muziek. */
    fun scan(active: Boolean, withSpeakers: Boolean = false) {
        chromecast.scan(active)
        if (active) discovery.start() else discovery.stop()
        if (active && withSpeakers) speakerSearch.start() else speakerSearch.stop()
    }

    private fun lanIp(): InetAddress? = findLanAddress(app)?.address

    /** De melding in woorden die bij het gekozen apparaat horen. */
    private fun words(tv: String, speaker: String): String = if (link === sonos) speaker else tv

    private fun lanReady() = testServe != null || findLanAddress(app) != null

    fun connect(id: String) {
        if (!lanReady()) return say(NO_WIFI)
        if (state.value.connected || state.value.connecting != null) return
        val target = state.value.targets.firstOrNull { it.id == id }
        val name = target?.name ?: "de tv"
        cancelPairing()
        if (target?.speaker == true) {
            link = sonos
            startConnecting(target.name)
            return sonos.connect(id)
        }
        if (target?.nasi != true) {
            link = chromecast
            return chromecast.connect(id) { startConnecting(name) }
        }
        link = nasi
        if (!nasi.isPaired(id)) return nasi.pair(id)
        startConnecting(name)
        nasi.connect(id)
    }

    fun submitCode(code: String) = nasi.submitCode(code)

    /** Koppelscherm weg. */
    fun cancelPairing() {
        if (state.value.pairing == null) return
        nasi.cancelPairing()
        mutable.update { it.copy(pairing = null) }
    }

    fun forgetPairedTvs() {
        cancelPairing()
        if (link === nasi) disconnect()
        pairings.forgetAll()
    }

    private fun startConnecting(name: String) {
        mutable.update { it.startingWith(name).copy(pairing = null) }
        connectTimer?.cancel()
        connectTimer = scope.launch {
            delay(CONNECT_TIMEOUT_MS)
            val slow = link
            connectFailed(slow, words(CONNECT_FAILED, SPEAKER_CONNECT_FAILED))
            // Komt de verbinding later toch, dan niet ineens beginnen.
            slow.disconnect()
        }
    }

    /** Wat tijdens het verbinden gekozen was, speelt dan alsnog op de telefoon. */
    override fun connectFailed(from: TvLink, reason: String?) {
        if (from !== link || state.value.connecting == null) return
        val waiting = pending
        dropAttempt()
        mutable.update { it.connectFailed(reason ?: words(CONNECT_FAILED, SPEAKER_CONNECT_FAILED)) }
        if (waiting != null) {
            music.play(waiting.songs, waiting.start, waiting.shuffle)
            if (waiting.positionMs > 0) music.seekTo(waiting.positionMs)
        }
    }

    private fun dropAttempt() {
        connectTimer?.cancel()
        connectTimer = null
        pending = null
    }

    fun disconnect() {
        dropAttempt()
        cancelPairing()
        mutable.update { if (it.connecting == null) it else it.connectFailed("").copy(message = null) }
        link.disconnect()
    }

    /** Onthouden tot de verbinding er is; de speler laat het alvast zien. */
    private fun hold(request: MusicRequest) {
        val song = request.songs.getOrNull(request.start) ?: return
        pending = request
        music.pause()
        mutable.update {
            it.copy(
                kind = FileKind.AUDIO, queue = request.songs, index = request.start,
                title = song.name.substringBeforeLast('.'), artist = "",
                message = "Verbinden met ${it.connecting}…",
            )
        }
    }

    fun playVideo(path: NasPath, positionMs: Long) {
        if (state.value.audioOnly || state.value.kind == FileKind.VIDEO && state.value.current?.path == path) return
        val entry = NasEntry(path, false, 0, 0)
        val mimeType = castMimeType(path.name, nasiTv = link === nasi)
        if (mimeType == null) return refuse(FileKind.VIDEO, entry)
        load(FileKind.VIDEO, listOf(entry), 0, positionMs) { listOf(video(path, mimeType)) }
    }

    fun playMusic(songs: List<NasEntry>, start: Int, positionMs: Long = 0, shuffle: Boolean = false) {
        if (!state.value.connected) {
            if (state.value.connecting != null) hold(MusicRequest(songs, start, positionMs, shuffle))
            return
        }
        if (link === sonos) return playOnSpeaker(songs, start, positionMs, shuffle)
        val playable = songs.filter { castMimeType(it.name) != null }
        val wanted = songs.getOrNull(start)
        if (playable.isEmpty() || (!shuffle && wanted != null && castMimeType(wanted.name) == null)) {
            return refuse(FileKind.AUDIO, wanted ?: return)
        }
        val ordered = if (shuffle) playable.shuffled() else playable
        val at = if (shuffle) 0 else ordered.indexOf(wanted).coerceAtLeast(0)
        loadSongs(ordered, at, positionMs)
    }

    /** Wat de speaker niet kan wordt overgeslagen, met een melding. */
    private fun playOnSpeaker(songs: List<NasEntry>, start: Int, positionMs: Long, shuffle: Boolean) {
        val choice = sonosChoice(if (shuffle) songs.shuffled() else songs, if (shuffle) 0 else start) { it.name }
            ?: return refuse(FileKind.AUDIO, songs.getOrNull(start) ?: return)
        val same = !shuffle && choice.songs[choice.start] == songs.getOrNull(start)
        val note = when (choice.skipped) {
            0 -> null
            1 -> "1 nummer overgeslagen: de speaker kan dat bestandstype niet afspelen."
            else -> "${choice.skipped} nummers overgeslagen: de speaker kan dat bestandstype niet afspelen."
        }
        loadSongs(choice.songs, choice.start, if (same) positionMs else 0, note)
    }

    /** Niet meer dan de tv of speaker en de server aankunnen. */
    private fun loadSongs(ordered: List<NasEntry>, at: Int, positionMs: Long, note: String? = null) {
        val most = link.maxQueue
        val from = (at - most / 2).coerceIn(0, (ordered.size - most).coerceAtLeast(0))
        val window = ordered.drop(from).take(most)
        load(FileKind.AUDIO, window, at - from, positionMs, note) { songs(window, at - from) }
    }

    fun showPhoto(entry: NasEntry) {
        if (state.value.audioOnly || state.value.kind == FileKind.IMAGE && state.value.current?.path == entry.path) return
        load(FileKind.IMAGE, listOf(entry), 0, 0) { listOf(photo(entry)) }
    }

    fun togglePlay() = link.togglePlay()

    fun seekTo(positionMs: Long) = link.seekTo(positionMs.coerceAtLeast(0))

    fun next() = link.next()

    fun previous() = link.previous()

    fun playAt(index: Int) {
        pending?.let { return hold(it.copy(start = index, positionMs = 0, shuffle = false)) }
        link.playAt(index)
    }

    fun setVolume(volume: Float) {
        link.setVolume(volume)
        mutable.update { it.copy(volume = volume) }
    }

    private fun load(
        kind: FileKind,
        queue: List<NasEntry>,
        index: Int,
        positionMs: Long,
        note: String? = null,
        build: CastItems.() -> List<MediaItem>,
    ) {
        if (!state.value.connected) return
        val nas = client() ?: return
        saveVideoPosition()
        val http = serverForLan() ?: return say(words(NO_WIFI, SPEAKER_NO_WIFI))
        loading?.cancel()
        link.forget()
        mutable.update {
            it.copy(
                kind = kind, queue = queue, index = index, message = note,
                title = queue[index].name.substringBeforeLast('.'), artist = "",
            )
        }
        val own = link === nasi
        val speaker = link === sonos
        // Een speaker heeft de duur van ons nodig; staat die er niet bij, dan het bestand zelf lezen.
        val known = when {
            own -> knownTags()
            speaker -> knownTags().filterValues { (it.durationMs ?: 0) > 0 }
            else -> emptyMap()
        }
        val tint = tintFor(queue[index].path.parent ?: queue[index].path)
        loading = scope.launch {
            // Oude adressen werken niet meer zodra er iets nieuws speelt.
            http.forgetAll()
            val maker = CastItems(app, nas, http, own, speaker) { current(known, it) }
            val items = runCatching {
                withContext(Dispatchers.IO) { maker.build() }
            }.getOrNull()
            if (items == null) return@launch say("Dit bestand kan nu niet van de NAS gelezen worden.")
            deliver(TvQueue(items, kind, index, positionMs, tint) { maker.length(queue[it]) })
        }
    }

    /** Alleen gegevens die nog bij deze versie van het bestand horen. */
    private fun current(tags: Map<String, TrackTags>, entry: NasEntry): TrackTags? =
        tags[entry.path.toUriString()]?.takeIf { it.modified == entry.modified && it.size == entry.size }

    /**
     * Stuurt de wachtrij en kijkt of de tv haar oppakt; zo niet, nog één keer. De tv begint zelf met spelen,
     * een losse play() op een lege ontvanger is niet nodig. Stoppen of iets anders kiezen breekt dit af.
     */
    private suspend fun deliver(queue: TvQueue) {
        val sent = queue.items.mapNotNull { it.localConfiguration?.uri?.toString() }.toSet()
        var attempt = 1
        while (true) {
            val arrival = CompletableDeferred<Unit>()
            expected = sent to arrival
            link.send(queue)
            // Van een foto meldt de tv niet betrouwbaar iets; die niet opnieuw sturen.
            if (queue.kind == FileKind.IMAGE) return
            val seen = withTimeoutOrNull(LOAD_WAIT_MS) { arrival.await() } != null
            when (afterLoad(seen, attempt)) {
                LoadStep.DONE -> return
                LoadStep.RETRY -> attempt++
                LoadStep.GIVE_UP -> return say(state.value.message ?: words(NO_ANSWER, SPEAKER_NO_ANSWER))
            }
        }
    }

    /** De server hoort bij het huidige wifi-adres en de gekozen tv; bij iets anders een nieuwe. */
    private fun serverForLan(): CastServer? {
        val test = testServe?.takeIf { link !== chromecast }
        val lan = if (test != null) {
            LanAddress(InetAddress.getByName(test.first), 8)
        } else {
            findLanAddress(app) ?: return null
        }
        val wanted = lan to link.peer?.takeIf { it is Inet4Address }
        server?.takeIf { wanted == serverFor }?.let { return it }
        server?.close()
        serverFor = wanted
        server = runCatching { CastServer(lan.address, lan.prefixLength, wanted.second, test?.second ?: 0) }.getOrNull()
        return server
    }

    private fun refuse(kind: FileKind, entry: NasEntry) {
        loading?.cancel()
        link.stopMedia()
        server?.forgetAll()
        mutable.update {
            it.copy(
                kind = kind, queue = listOf(entry), index = 0, message = words(CANNOT_PLAY, SPEAKER_CANNOT_PLAY),
                title = entry.name.substringBeforeLast('.'), artist = "",
            )
        }
    }

    fun noticeShown() = mutable.update { it.copy(notice = null) }

    private fun say(message: String?) = mutable.update { it.copy(message = message) }

    private fun saveVideoPosition() {
        val now = state.value
        val path = now.current?.path ?: return
        if (now.kind == FileKind.VIDEO && duration > 0 && position > 0) progress.savePosition(path, position, duration)
    }

    override fun connecting(from: TvLink, name: String) {
        if (state.value.connected || state.value.connecting != null) return
        cancelPairing()
        link = from
        startConnecting(name)
    }

    override fun connected(from: TvLink, name: String, volume: Float): Boolean {
        if (state.value.connected) return from === link
        link = from
        videoEnd = null
        val waiting = pending
        dropAttempt()
        mutable.update { it.connectedTo(name, volume, audioOnly = from === sonos) }
        CastService.start(app)
        ticker?.cancel()
        ticker = scope.launch {
            var seconds = 0
            while (isActive) {
                delay(1000)
                if (++seconds % 3 == 0) saveVideoPosition()
            }
        }
        if (waiting != null) playMusic(waiting.songs, waiting.start, waiting.positionMs, waiting.shuffle)
        else moveMusicOver()
        return true
    }

    /** Muziek die hier klaarstaat gaat op de tv verder, ook als ze nog laadde of op pauze stond. */
    private fun moveMusicOver() {
        val local = music.state.value
        val at = moveOverAt(local.current != null, music.position, music.duration) ?: return
        music.pause()
        playMusic(local.queue, local.index, at)
    }

    /** Nog vóór het einde: onthouden waar de tv was. */
    override fun ending(from: TvLink) {
        if (from !== link || !state.value.connected) return
        saveVideoPosition()
        val now = state.value
        val path = now.current?.path ?: return
        if (now.kind == FileKind.VIDEO && position > 0) videoEnd = path to position
        if (now.kind == FileKind.AUDIO) {
            // Hier klaarzetten op dezelfde plek, maar niet ineens geluid maken.
            val local = music.state.value.queue.indexOfFirst { it.path == path }
            if (local >= 0) music.moveTo(local, position)
            // Tijdens het casten gekozen: op de telefoon nog niet bekend.
            else if (from === sonos) music.load(now.queue, now.index, position)
        }
    }

    override fun ended(from: TvLink) {
        if (from !== link) return
        loading?.cancel()
        ticker?.cancel()
        server?.close()
        server = null
        serverFor = null
        CastService.stop(app)
        expected = null
        val why = mutable.value.message.takeIf { from === sonos }
        mutable.update { it.ended().copy(notice = why) }
    }

    override fun played(from: TvLink, index: Int, count: Int, title: String?, artist: String?, isPlaying: Boolean) {
        if (from !== link) return
        mutable.update { now ->
            if (now.kind == null || now.queue.isEmpty()) return@update now
            val songs = now.kind == FileKind.AUDIO
            val at = if (songs && count == now.queue.size) index.coerceIn(0, now.queue.size - 1) else now.index
            now.copy(
                index = at,
                title = title.takeIf { songs } ?: now.queue[at].name.substringBeforeLast('.'),
                artist = artist.takeIf { songs }.orEmpty(),
                isPlaying = isPlaying,
            )
        }
    }

    override fun volume(from: TvLink, volume: Float) {
        if (from === link) mutable.update { it.copy(volume = volume) }
    }

    override fun arrived(from: TvLink, ids: List<String>, busy: Boolean) {
        if (from !== link) return
        val (sent, arrival) = expected ?: return
        if (loadSeen(ids, sent, busy)) arrival.complete(Unit)
    }

    override fun cannotPlay(from: TvLink) {
        if (from === link && state.value.kind != FileKind.IMAGE) say(CANNOT_PLAY)
    }

    override fun message(from: TvLink, text: String?) {
        if (from === link) say(text)
    }

    override fun pairing(from: TvLink, state: PairingState?) {
        if (from === link) mutable.update { it.copy(pairing = state) }
    }
}
