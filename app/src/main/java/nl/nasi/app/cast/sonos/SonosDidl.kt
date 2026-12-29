package nl.nasi.app.cast.sonos

/** Eén nummer zoals de speaker het krijgt. */
data class SonosTrack(
    val url: String,
    val mimeType: String,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val artUrl: String = "",
    /** 0 als hij niet bekend is. */
    val durationMs: Long = 0,
)

/** De gegevens van een nummer in DIDL-Lite; in de SOAP-vraag wordt dit nog een keer ge-escapet. */
fun didlOf(track: SonosTrack): String {
    fun tag(name: String, value: String) = if (value.isEmpty()) "" else "<$name>${escapeXml(value)}</$name>"
    // Zonder duur meldt de speaker zelf ook 0:00:00.
    val length = if (track.durationMs > 0) """ duration="${formatClock(track.durationMs)}"""" else ""
    return """<DIDL-Lite xmlns:dc="http://purl.org/dc/elements/1.1/" """ +
        """xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/" """ +
        """xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/">""" +
        """<item id="-1" parentID="-1" restricted="1">""" +
        tag("dc:title", track.title) + tag("dc:creator", track.artist) + tag("upnp:album", track.album) +
        tag("upnp:albumArtURI", track.artUrl) +
        "<upnp:class>object.item.audioItem.musicTrack</upnp:class>" +
        """<res protocolInfo="http-get:*:${escapeXml(track.mimeType)}:*"$length>${escapeXml(track.url)}</res>""" +
        "</item></DIDL-Lite>"
}
