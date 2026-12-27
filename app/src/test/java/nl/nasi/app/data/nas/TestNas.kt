package nl.nasi.app.data.nas

import org.junit.Assume.assumeTrue
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

/** De testserver uit android/test-nas (docker compose up -d). */
object TestNas {
    const val HOST = "127.0.0.1"
    const val PORT = 1445
    const val SHARED = "testshare"
    private const val CONTAINER = "nasi-test-nas"

    fun account(user: String = "persoon1", password: String = "test-$user") =
        NasAccount(HOST, PORT, user, password, sharedShare = SHARED)

    fun assumeRunning() {
        val up = runCatching { Socket().use { it.connect(InetSocketAddress(HOST, PORT), 1000) } }.isSuccess
        if (!up) println("OVERGESLAGEN: testserver op $HOST:$PORT draait niet (test-nas: docker compose up -d).")
        assumeTrue("Testserver op $HOST:$PORT draait niet", up)
    }

    /** Voert iets uit in de container; alleen voor controles en opruimen. */
    fun shell(command: String): String = docker("exec", CONTAINER, "sh", "-c", command)

    fun restart() {
        docker("restart", CONTAINER)
        repeat(60) {
            if (runCatching { NasClient(account()).use { client -> client.testLogin() } }.isSuccess) return
            Thread.sleep(500)
        }
        error("Testserver kwam niet terug")
    }

    private fun docker(vararg args: String): String {
        val process = ProcessBuilder("docker", *args).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader(Charsets.UTF_8).readText()
        check(process.waitFor(60, TimeUnit.SECONDS) && process.exitValue() == 0) { "docker ${args.toList()}: $output" }
        return output
    }
}
