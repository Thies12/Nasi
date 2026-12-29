package nl.nasi.desktop

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.transfer.TransferState
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.file.Files

/** Downloaden van de test-NAS (alleen lezen); overgeslagen als die niet draait. */
class DownloadTest {
    @Test
    fun downloadsTwiceWithoutReplacing() = runBlocking {
        assumeTrue(runCatching { Socket().use { it.connect(InetSocketAddress("127.0.0.1", 1445), 500) } }.isSuccess)
        val account = NasAccount("127.0.0.1", 1445, "persoon1", "test-persoon1", sharedShare = "testshare")
        val folder = Files.createTempDirectory("nasi-download").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            NasClient(account, true).use { nas ->
                val entry = nas.list(NasPath("testshare")).first { it.name == "Lees mij.txt" }
                val transfers = DesktopTransfers(scope, { folder }) { nas }
                transfers.enqueueDownloads(listOf(entry, entry))
                val done = withTimeout(30_000) {
                    transfers.transfers.first { list -> list.all { it.state == TransferState.DONE || it.state == TransferState.FAILED } }
                }
                assertEquals(listOf(TransferState.DONE, TransferState.DONE), done.map { it.state })
                assertEquals(listOf("Lees mij (1).txt", "Lees mij.txt"), folder.list()!!.sorted())
                assertEquals(entry.size, folder.resolve("Lees mij.txt").length())
            }
        } finally {
            scope.cancel()
            folder.deleteRecursively()
        }
    }
}
