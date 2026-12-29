package nl.nasi.app.cast.sonos

import java.io.IOException
import java.net.InetAddress

private const val INSTANCE = "InstanceID"

/** Hoe de speaker ervoor staat. */
data class SonosStatus(
    val trackUri: String,
    /** PLAYING, PAUSED_PLAYBACK, STOPPED of TRANSITIONING. */
    val state: String,
    /** "OK", of ERROR_OCCURRED als iets niet te spelen was. */
    val health: String,
    val positionMs: Long,
    val durationMs: Long,
)

/**
 * De opdrachten aan één speaker. Alles blokkeert. Gooit [IOException] als hij niet bereikbaar is en
 * [SoapFault] als hij weigert. De eigen wachtrij van de speaker blijft met rust.
 */
class SonosPlayer(private val http: SonosHttp, val host: InetAddress, val port: Int) {

    private fun call(service: SonosService, action: String, vararg arguments: Pair<String, String>): Map<String, String> {
        val reply = http.request(
            host, port, service.path,
            listOf("Content-Type: text/xml; charset=\"utf-8\"", "SOAPACTION: \"${service.urn}#$action\""),
            soapRequest(service, action, arguments.toList()),
        )
        return soapValues(action, reply.status, reply.body)
    }

    private fun transport(action: String, vararg arguments: Pair<String, String>) =
        call(SonosService.TRANSPORT, action, INSTANCE to "0", *arguments)

    fun load(track: SonosTrack) {
        transport("SetAVTransportURI", "CurrentURI" to track.url, "CurrentURIMetaData" to didlOf(track))
    }

    fun loadNext(track: SonosTrack) {
        transport("SetNextAVTransportURI", "NextURI" to track.url, "NextURIMetaData" to didlOf(track))
    }

    fun play() {
        transport("Play", "Speed" to "1")
    }

    fun pause() {
        transport("Pause")
    }

    fun stop() {
        transport("Stop")
    }

    fun seek(positionMs: Long) {
        transport("Seek", "Unit" to "REL_TIME", "Target" to formatClock(positionMs))
    }

    fun trackUri(): String = transport("GetPositionInfo")["TrackURI"].orEmpty()

    fun status(): SonosStatus {
        val position = transport("GetPositionInfo")
        val info = transport("GetTransportInfo")
        return SonosStatus(
            position["TrackURI"].orEmpty(),
            info["CurrentTransportState"].orEmpty(),
            info["CurrentTransportStatus"] ?: "OK",
            parseClock(position["RelTime"].orEmpty()),
            parseClock(position["TrackDuration"].orEmpty()),
        )
    }

    /** Het volume van de hele groep, 0 tot 100. */
    fun volume(): Int =
        call(SonosService.VOLUME, "GetGroupVolume", INSTANCE to "0")["CurrentVolume"]?.toIntOrNull()?.coerceIn(0, 100)
            ?: throw SoapFault(0)

    /** Onthoudt de verhouding tussen de speakers van de groep; verandert niets aan het volume. */
    fun snapshotVolume() {
        call(SonosService.VOLUME, "SnapshotGroupVolume", INSTANCE to "0")
    }

    fun setVolume(volume: Int) {
        call(SonosService.VOLUME, "SetGroupVolume", INSTANCE to "0", "DesiredVolume" to volume.coerceIn(0, 100).toString())
    }

    fun topology(): SonosTopology? =
        parseTopology(call(SonosService.TOPOLOGY, "GetZoneGroupState")["ZoneGroupState"].orEmpty())

    fun description(): SonosSpeaker? {
        val reply = http.request(host, port, "/xml/device_description.xml")
        return if (reply.status == 200) parseDescription(reply.body, host.hostAddress.orEmpty(), port) else null
    }
}
