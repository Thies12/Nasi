package nl.nasi.app.data.nas

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket

class NasFinderTest {
    @Test fun findsOnlyRespondingHosts() = runBlocking {
        ServerSocket(0, 10, InetAddress.getByName("127.0.0.1")).use { server ->
            assertEquals(listOf("127.0.0.1"), NasFinder.find("127.0.0", server.localPort, hosts = 1..1))
        }
        assertEquals(emptyList<String>(), NasFinder.find("127.0.0.", port = 1, hosts = 1..1))
    }
}
