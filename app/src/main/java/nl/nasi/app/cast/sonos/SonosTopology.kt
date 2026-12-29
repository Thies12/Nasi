package nl.nasi.app.cast.sonos

import java.net.URI

/** Een groep zoals je hem kiest; het adres is dat van de speaker die de groep aanstuurt. */
data class SonosSpeaker(val uuid: String, val name: String, val host: String, val port: Int) {
    val id: String get() = "sonos:$uuid"
}

/** De groepen en de adressen van alle speakers die erin genoemd worden. */
class SonosTopology(val groups: List<SonosSpeaker>, val hosts: Set<String>)

private class Member(val uuid: String, val room: String, val host: String, val port: Int, val hidden: Boolean)

/**
 * Leest het antwoord van GetZoneGroupState. Verborgen leden (de tweede van een stereopaar, een sub,
 * achterspeakers) en bruggen krijgen geen eigen naam. Null als er niets van te maken is.
 */
fun parseTopology(xml: String): SonosTopology? {
    val root = parseXml(xml) ?: return null
    val hosts = HashSet<String>()
    val groups = root.descendants("ZoneGroup").mapNotNull { group ->
        val members = group.children().filter { it.localTag == "ZoneGroupMember" }.mapNotNull member@{
            val place = runCatching { URI(it.getAttribute("Location")) }.getOrNull() ?: return@member null
            val host = place.host ?: return@member null
            hosts += host
            Member(
                it.getAttribute("UUID"), it.getAttribute("ZoneName"), host, if (place.port > 0) place.port else 1400,
                it.getAttribute("Invisible") == "1" || it.getAttribute("IsZoneBridge") == "1",
            )
        }
        val coordinator = members.firstOrNull { it.uuid == group.getAttribute("Coordinator") } ?: return@mapNotNull null
        val names = (listOf(coordinator) + members).filter { !it.hidden && it.room.isNotBlank() }
            .map { it.room }.distinct()
        if (names.isEmpty()) return@mapNotNull null
        SonosSpeaker(coordinator.uuid, names.joinToString(" + "), coordinator.host, coordinator.port)
    }
    return SonosTopology(groups, hosts).takeIf { hosts.isNotEmpty() }
}

/** Uit device_description.xml, als de groepen niet te lezen zijn: de speaker met zijn kamernaam. */
fun parseDescription(xml: String, host: String, port: Int): SonosSpeaker? {
    val root = parseXml(xml) ?: return null
    val room = root.textOf("roomName")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val uuid = root.textOf("UDN")?.trim()?.removePrefix("uuid:")?.takeIf { it.isNotEmpty() } ?: return null
    return SonosSpeaker(uuid, room, host, port)
}
