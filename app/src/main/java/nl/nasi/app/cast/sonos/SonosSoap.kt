package nl.nasi.app.cast.sonos

/** De onderdelen van een speaker die gebruikt worden. */
enum class SonosService(val path: String, private val type: String) {
    TRANSPORT("/MediaRenderer/AVTransport/Control", "AVTransport"),
    VOLUME("/MediaRenderer/GroupRenderingControl/Control", "GroupRenderingControl"),
    TOPOLOGY("/ZoneGroupTopology/Control", "ZoneGroupTopology");

    val urn: String get() = "urn:schemas-upnp-org:service:$type:1"
}

/** De speaker begreep de vraag maar weigert; [code] is de UPnP-foutcode. */
class SoapFault(val code: Int) : Exception("Fout $code van de speaker")

fun soapRequest(service: SonosService, action: String, arguments: List<Pair<String, String>>): String {
    val inside = arguments.joinToString("") { (name, value) -> "<$name>${escapeXml(value)}</$name>" }
    return """<?xml version="1.0" encoding="utf-8"?>""" +
        """<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" """ +
        """s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body>""" +
        """<u:$action xmlns:u="${service.urn}">$inside</u:$action></s:Body></s:Envelope>"""
}

/** De waarden uit het antwoord op [action]. Gooit [SoapFault] bij een weigering of onleesbaar antwoord. */
fun soapValues(action: String, status: Int, body: String): Map<String, String> {
    val root = parseXml(body)
    val fault = root?.descendants("Fault")?.firstOrNull()
    if (fault != null) throw SoapFault(fault.textOf("errorCode")?.trim()?.toIntOrNull() ?: 0)
    val response = root?.descendants("${action}Response")?.firstOrNull()
    if (status != 200 || response == null) throw SoapFault(0)
    return response.children().associate { it.localTag to it.textContent }
}
