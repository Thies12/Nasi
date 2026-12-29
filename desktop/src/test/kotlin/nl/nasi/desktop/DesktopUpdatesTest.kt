package nl.nasi.desktop

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import nl.nasi.desktop.update.DesktopUpdate
import nl.nasi.desktop.update.DesktopUpdates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest

class DesktopUpdatesTest {
    private val installer = "geen echt programma".toByteArray()
    private val sum = MessageDigest.getInstance("SHA-256").digest(installer).joinToString("") { "%02x".format(it) }

    private fun <T> served(published: String, test: suspend (DesktopUpdates, MutableList<File>) -> T): T {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val base = "http://127.0.0.1:${server.address.port}"
        val name = "Nasi-Windows-9.0.0.exe"
        fun asset(file: String) = """{"name":"$file","browser_download_url":"$base/$file","size":${installer.size}}"""
        val list = """[{"tag_name":"v9.0.0","assets":[${asset(name)},${asset("$name.sha256")}]}]"""
        server.createContext("/") { request ->
            val body = when (request.requestURI.path) {
                "/releases" -> list.toByteArray()
                "/$name" -> installer
                else -> "$published  $name".toByteArray()
            }
            request.sendResponseHeaders(200, body.size.toLong())
            request.responseBody.use { it.write(body) }
        }
        server.start()
        val folder = Files.createTempDirectory("nasi-update").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val started = mutableListOf<File>()
        return try {
            val prefs = FilePrefs(File(folder, "updates.json"))
            val updates = DesktopUpdates(scope, base, "1.5.0", prefs, File(folder, "update"), run = { started.add(it) })
            runBlocking { withTimeout(20_000) { test(updates, started) } }
        } finally {
            scope.cancel()
            server.stop(0)
            folder.deleteRecursively()
        }
    }

    private suspend fun DesktopUpdates.fetched(): DesktopUpdate {
        check()
        state.first { it is DesktopUpdate.Available }
        download()
        return state.first { it is DesktopUpdate.Ready || (it is DesktopUpdate.Available && it.message != null) }
    }

    @Test
    fun installsOnlyAfterTheChecksumAndASecondClick() = served(sum) { updates, started ->
        assertTrue(updates.fetched() is DesktopUpdate.Ready)
        assertEquals(emptyList<File>(), started)
        assertTrue(updates.install())
        assertEquals("Nasi-Windows-9.0.0.exe", started.single().name)
    }

    @Test
    fun aWrongChecksumIsThrownAway() = served("0".repeat(64)) { updates, started ->
        assertTrue(updates.fetched() is DesktopUpdate.Available)
        assertEquals(false, updates.install())
        assertTrue(started.isEmpty())
    }

    @Test
    fun aFileChangedOnDiskIsNotStarted() = served(sum) { updates, started ->
        val ready = updates.fetched() as DesktopUpdate.Ready
        ready.installer.appendText("x")
        assertEquals(false, updates.install())
        assertTrue(started.isEmpty())
    }
}
