package nl.nasi.tv

import nl.nasi.tv.logic.gainOf
import nl.nasi.tv.logic.Takeover
import nl.nasi.tv.logic.extraHosts
import nl.nasi.tv.logic.peerAllowed
import nl.nasi.tv.logic.skipTo
import nl.nasi.tv.logic.startIndex
import nl.nasi.tv.logic.takeover
import nl.nasi.tv.logic.urlAllowed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class RulesTest {
    private val phone = "192.0.2.10"

    @Test
    fun onlyHttpFromThePhoneItself() {
        assertTrue(urlAllowed("http://192.0.2.10:8080/abc", phone))
        assertTrue(urlAllowed("https://192.0.2.10/abc", phone))
        assertTrue(urlAllowed("http://[2001:db8::1]:80/a", "2001:db8::1"))
        for (bad in listOf(
            "http://192.0.2.11/a", "file:///sdcard/a", "content://media/1", "ftp://192.0.2.10/a",
            "http://evil@192.0.2.10/a", "http://192.0.2.10.example.org/a", "http://localhost/a", "rommel",
        )) assertFalse(bad, urlAllowed(bad, phone))
        assertFalse(urlAllowed("http://192.0.2.10/a", null))
    }

    @Test
    fun loopbackOnlyInDebug() {
        assertTrue(urlAllowed("http://127.0.0.1:9/a", phone, extraHosts(debug = true)))
        assertFalse(urlAllowed("http://127.0.0.1:9/a", phone, extraHosts(debug = false)))
        val loopback = InetAddress.getByName("127.0.0.1")
        assertFalse(peerAllowed(loopback, loopback, 8, loopback = false))
        assertTrue(peerAllowed(loopback, loopback, 8, loopback = true))
    }

    @Test
    fun peersFromTheSameSubnetOnly() {
        val tv = InetAddress.getByName("192.0.2.1")
        assertTrue(peerAllowed(InetAddress.getByName("192.0.2.200"), tv, 24, false))
        assertFalse(peerAllowed(InetAddress.getByName("192.0.3.2"), tv, 24, false))
        assertFalse(peerAllowed(InetAddress.getByName("192.0.2.2"), tv, null, false))
    }

    @Test
    fun takeoverAndReconnect() {
        assertEquals(Takeover.FIRST, takeover(null, "a"))
        assertEquals(Takeover.SAME_PHONE, takeover("a", "a"))
        assertEquals(Takeover.OTHER_PHONE, takeover("a", "b"))
    }

    @Test
    fun indexAndSkipStayInRange() {
        assertEquals(0, startIndex(-1, 3))
        assertEquals(2, startIndex(9, 3))
        assertEquals(0, startIndex(4, 0))
        assertEquals(0L, skipTo(3_000, 60_000, -10_000))
        assertEquals(60_000L, skipTo(55_000, 60_000, 10_000))
        assertEquals(65_000L, skipTo(55_000, 0, 10_000))
    }

    @Test
    fun volumeBlijftBinnenDeGrenzen() {
        org.junit.Assert.assertEquals(0f, gainOf(-1f), 0f)
        org.junit.Assert.assertEquals(0.25f, gainOf(0.5f), 0.001f)
        org.junit.Assert.assertEquals(1f, gainOf(2f), 0f)
    }
}
