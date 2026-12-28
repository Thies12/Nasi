package nl.nasi.tv.net

import nl.nasi.link.Link
import nl.nasi.link.LinkSession
import nl.nasi.link.PairingGate
import nl.nasi.link.TvHandshake
import nl.nasi.tv.BuildConfig
import nl.nasi.tv.logic.peerAllowed
import java.io.Closeable
import java.io.IOException
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Semaphore
import kotlin.concurrent.thread

/** Zoveel aanmeldingen tegelijk; meer wordt meteen gesloten. */
private const val MAX_HANDSHAKES = 4

interface ServerEvents {
    fun showCode(code: String?)

    /** Een telefoon is door de controle; de ontvanger moet [LinkSession.start] roepen. */
    fun connected(phoneId: String, next: LinkSession)
}

/** Wacht op telefoons uit het eigen netwerk. */
class TvServer(keys: TvKeys, private val events: ServerEvents) : Closeable {
    private val socket = runCatching { ServerSocket(Link.PREFERRED_PORT) }.getOrElse { ServerSocket(0) }
    private val busy = Semaphore(MAX_HANDSHAKES)
    private val handshake = TvHandshake(
        keys.installId, PairingGate(), keys::keyOf, { id, _, key -> keys.save(id, key) }, events::showCode,
    )

    val port: Int get() = socket.localPort

    init {
        thread(isDaemon = true, name = "tv-server") { acceptLoop() }
    }

    private fun acceptLoop() {
        while (!socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (_: IOException) {
                // Bij een aanhoudende fout niet de processor laten draaien.
                Thread.sleep(500)
                continue
            }
            if (!near(client) || !busy.tryAcquire()) {
                runCatching { client.close() }
                continue
            }
            thread(isDaemon = true, name = "tv-hello") { welcome(client) }
        }
    }

    private fun welcome(client: Socket) {
        try {
            val accepted = handshake.accept(client)
            events.connected(accepted.phoneId, LinkSession(accepted.channel))
        } catch (_: IOException) {
            // Niet door de controle: al gesloten.
        } finally {
            busy.release()
        }
    }

    private fun near(client: Socket): Boolean {
        val local = client.localAddress
        val prefix = runCatching {
            NetworkInterface.getByInetAddress(local)?.interfaceAddresses
                ?.firstOrNull { it.address.address.contentEquals(local.address) }?.networkPrefixLength?.toInt()
        }.getOrNull()
        return peerAllowed(client.inetAddress, local, prefix, loopback = BuildConfig.DEBUG)
    }

    override fun close() {
        runCatching { socket.close() }
    }
}
