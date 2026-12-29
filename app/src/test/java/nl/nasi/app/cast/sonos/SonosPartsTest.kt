package nl.nasi.app.cast.sonos

import nl.nasi.app.cast.sonosChoice
import nl.nasi.app.cast.sonosPlays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class SonosPartsTest {
    private fun member(uuid: String, room: String, ip: String, extra: String = "") =
        """<ZoneGroupMember UUID="$uuid" ZoneName="$room" Location="http://$ip:1400/xml/device_description.xml" $extra/>"""

    private fun group(coordinator: String, vararg members: String) =
        """<ZoneGroup Coordinator="$coordinator" ID="x">${members.joinToString("")}</ZoneGroup>"""

    private fun state(vararg groups: String) = "<ZoneGroupState><ZoneGroups>${groups.joinToString("")}</ZoneGroups></ZoneGroupState>"

    @Test fun groupsHaveTheCoordinatorFirst() {
        val topology = parseTopology(
            state(group("B", member("A", "Woonkamer", "192.168.0.2"), member("B", "Keuken", "192.168.0.3"))),
        )!!
        val only = topology.groups.single()
        assertEquals("Keuken + Woonkamer", only.name)
        assertEquals("192.168.0.3" to 1400, only.host to only.port)
        assertEquals("sonos:B", only.id)
    }

    @Test fun pairsSurroundsAndBridgesStayHidden() {
        val surround = """<ZoneGroupMember UUID="T" ZoneName="Kamer" Location="http://192.168.0.4:1400/x">
            <Satellite UUID="S" ZoneName="Kamer" Location="http://192.168.0.5:1400/x" Invisible="1"/></ZoneGroupMember>"""
        val topology = parseTopology(
            state(
                group("L", member("L", "Slaapkamer", "192.168.0.2"), member("R", "Slaapkamer", "192.168.0.3", """Invisible="1"""")),
                group("T", surround),
                group("Z", member("Z", "Brug", "192.168.0.9", """IsZoneBridge="1"""")),
            ),
        )!!
        assertEquals(listOf("Slaapkamer", "Kamer"), topology.groups.map { it.name })
    }

    @Test fun brokenOrDangerousXmlGivesNothing() {
        assertNull(parseTopology("<ZoneGroupState><ZoneGroups>"))
        assertNull(parseTopology(""))
        assertNull(parseXml("""<!DOCTYPE a [<!ENTITY x SYSTEM "file:///etc/passwd">]><a>&x;</a>"""))
        assertNull(parseXml("<a>" + "b".repeat(MAX_XML) + "</a>"))
    }

    @Test fun roomNameFromTheDescription() {
        val xml = """<root xmlns="urn:schemas-upnp-org:device-1-0"><device><roomName>Zolder</roomName>
            <UDN>uuid:RINCON_1</UDN></device></root>"""
        assertEquals(SonosSpeaker("RINCON_1", "Zolder", "10.0.0.2", 1400), parseDescription(xml, "10.0.0.2", 1400))
        assertNull(parseDescription("<root/>", "10.0.0.2", 1400))
    }

    @Test fun didlSurvivesStrangeNames() {
        val track = SonosTrack("http://10.0.0.1:5/a.mp3?x=1&y=2", "audio/mpeg", """A <B> & "C"""", "D'E\u0001", artUrl = "u")
        val didl = didlOf(track)
        val root = parseXml(didl)!!
        assertEquals("""A <B> & "C"""", root.textOf("title"))
        assertEquals("D'E", root.textOf("creator"))
        assertEquals(track.url, root.textOf("res"))
        // Nog een keer ge-escapet in de vraag, en heel terug.
        val request = soapRequest(SonosService.TRANSPORT, "SetAVTransportURI", listOf("CurrentURIMetaData" to didl))
        assertEquals(didl, parseXml(request)!!.textOf("CurrentURIMetaData"))
    }

    @Test fun clockTimes() {
        assertEquals(205_000L, parseClock("0:03:25"))
        assertEquals(3_600_000L, parseClock("1:00:00.500"))
        assertEquals(0L, parseClock("NOT_IMPLEMENTED"))
        assertEquals(0L, parseClock(""))
        assertEquals("0:03:25", formatClock(205_999))
        assertEquals("1:00:00", formatClock(3_600_000))
    }

    @Test fun soapAnswersAndFaults() {
        val ok = """<s:Envelope xmlns:s="x"><s:Body><u:GetGroupVolumeResponse xmlns:u="y">
            <CurrentVolume>12</CurrentVolume></u:GetGroupVolumeResponse></s:Body></s:Envelope>"""
        assertEquals("12", soapValues("GetGroupVolume", 200, ok)["CurrentVolume"])
        val fault = """<s:Envelope xmlns:s="x"><s:Body><s:Fault><detail><UPnPError><errorCode>714</errorCode>
            </UPnPError></detail></s:Fault></s:Body></s:Envelope>"""
        assertEquals(714, assertThrows(SoapFault::class.java) { soapValues("Play", 500, fault) }.code)
        assertThrows(SoapFault::class.java) { soapValues("Play", 200, "kapot") }
    }

    @Test fun repliesWithLengthOrChunks() {
        fun reply(text: String, ended: Boolean = false) = parseReply(text.toByteArray(), ended)
        assertNull(reply("HTTP/1.1 200 OK\r\nContent-Length: 5\r\n\r\nab"))
        assertEquals("abcde", reply("HTTP/1.1 200 OK\r\nContent-Length: 5\r\n\r\nabcde")!!.body)
        val chunked = "HTTP/1.1 500 X\r\nTransfer-Encoding: chunked\r\n\r\n3\r\nabc\r\n2\r\nde\r\n0\r\n\r\n"
        assertEquals("abcde", reply(chunked)!!.body)
        assertEquals("tot het einde", reply("HTTP/1.1 200 OK\r\n\r\ntot het einde", ended = true)!!.body)
    }

    @Test fun onlyAddressesAtHome() {
        listOf("10.1.2.3", "172.16.0.1", "192.168.1.5", "169.254.1.1").forEach {
            assertTrue(it, isPrivateAddress(literalAddress(it)!!))
        }
        listOf("8.8.8.8", "172.32.0.1", "127.0.0.1").forEach { assertFalse(it, isPrivateAddress(literalAddress(it)!!)) }
        assertFalse(isPrivateAddress(InetAddress.getByName("::1")))
        assertNull(literalAddress("speaker.local"))
        assertNull(literalAddress("300.1.1.1"))
    }

    @Test fun publicAddressIsNeverContacted() {
        assertThrows(java.io.IOException::class.java) { SonosHttp().request(literalAddress("8.8.8.8")!!, 1400, "/") }
    }

    @Test fun ssdpAnswerMustPointAtItsSender() {
        val answer = "HTTP/1.1 200 OK\r\nLOCATION: http://192.168.0.2:1400/xml/device_description.xml\r\n" +
            "ST: urn:schemas-upnp-org:device:ZonePlayer:1\r\n\r\n"
        assertEquals(1400, ssdpPort(answer, "192.168.0.2"))
        assertNull(ssdpPort(answer, "192.168.0.3"))
        assertNull(ssdpPort(answer.replace("ZonePlayer", "Printer"), "192.168.0.2"))
    }

    @Test fun whichFormatsPlay() {
        listOf("a.mp3", "a.M4A", "a.aac", "a.flac", "a.wav", "a.ogg").forEach { assertTrue(it, sonosPlays(it)) }
        listOf("a.opus", "a.wma", "a").forEach { assertFalse(it, sonosPlays(it)) }
        val choice = sonosChoice(listOf("a.mp3", "b.opus", "c.flac"), 1) { it }!!
        assertEquals(listOf("a.mp3", "c.flac"), choice.songs)
        assertEquals(1, choice.start)
        assertEquals(1, choice.skipped)
        assertNull(sonosChoice(listOf("b.opus"), 0) { it })
    }
}
