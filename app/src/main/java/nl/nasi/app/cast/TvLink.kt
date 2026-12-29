package nl.nasi.app.cast

import androidx.media3.common.MediaItem
import nl.nasi.app.ui.theme.Tint
import java.net.InetAddress

/** Wat er naar de tv gaat. */
class TvQueue(
    val items: List<MediaItem>,
    val kind: nl.nasi.app.data.nas.FileKind,
    val index: Int,
    val positionMs: Long,
    val tint: Tint,
    /** Leest de duur van een nummer alsnog uit het bestand; 0 als dat niet lukt. Blokkeert. */
    val lengthOf: (Int) -> Long = { 0 },
)

/** De tv achter [CastManager]: een Chromecast of een tv met Nasi TV. Alleen op de main thread. */
interface TvLink {
    val position: Long
    val duration: Long

    /** Hoeveel nummers er in één keer mee kunnen. */
    val maxQueue: Int

    /** Alleen dit apparaat haalt bestanden op; null als dat niet bekend is. */
    val peer: InetAddress?

    /** Er komt iets nieuws aan: meldingen over het oude tellen niet meer. */
    fun forget()
    fun send(queue: TvQueue)
    fun togglePlay()
    fun seekTo(positionMs: Long)
    fun next()
    fun previous()
    fun playAt(index: Int)
    fun setVolume(volume: Float)

    /** Stoppen met wat speelt; de verbinding blijft. */
    fun stopMedia()

    /** Verbinding verbreken, ook tijdens het verbinden. */
    fun disconnect()
}

/** Wat een [TvLink] meldt. Meldingen van een tv die niet (meer) gekozen is, worden genegeerd. */
interface TvEvents {
    /** De tv begon zelf met verbinden (een Cast-sessie van buiten de keuzelijst). */
    fun connecting(from: TvLink, name: String)

    /** Onwaar als deze verbinding niet gebruikt wordt. */
    fun connected(from: TvLink, name: String, volume: Float): Boolean
    fun connectFailed(from: TvLink, reason: String? = null)
    fun ending(from: TvLink)
    fun ended(from: TvLink)

    /** [index] en [count] van de wachtrij op de tv. */
    fun played(from: TvLink, index: Int, count: Int, title: String?, artist: String?, isPlaying: Boolean)
    fun volume(from: TvLink, volume: Float)

    /** De tv noemt deze adressen, of is zichtbaar bezig ([busy]). */
    fun arrived(from: TvLink, ids: List<String>, busy: Boolean)
    fun cannotPlay(from: TvLink)
    fun message(from: TvLink, text: String?)
    fun pairing(from: TvLink, state: PairingState?)
}
