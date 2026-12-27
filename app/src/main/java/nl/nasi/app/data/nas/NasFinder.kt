package nl.nasi.app.data.nas

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

/** Zoekt apparaten in het thuisnetwerk die op de SMB-poort antwoorden. */
object NasFinder {
    private const val PARALLEL = 64

    /** [subnetPrefix] is bijvoorbeeld "192.168.1". */
    suspend fun find(
        subnetPrefix: String,
        port: Int = NasAccount.DEFAULT_PORT,
        hosts: IntRange = 1..254,
        timeoutMs: Int = 400,
    ): List<String> = coroutineScope {
        val gate = Semaphore(PARALLEL)
        hosts.map { number ->
            val host = "${subnetPrefix.trimEnd('.')}.$number"
            async(Dispatchers.IO) { gate.withPermit { host.takeIf { answers(it, port, timeoutMs) } } }
        }.awaitAll().filterNotNull()
    }

    private fun answers(host: String, port: Int, timeoutMs: Int): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(host, port), timeoutMs) }
        true
    } catch (_: IOException) {
        false
    }
}
