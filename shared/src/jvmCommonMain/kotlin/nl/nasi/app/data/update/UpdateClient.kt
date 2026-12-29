package nl.nasi.app.data.update

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Haalt uitgaven op, zonder sleutel of andere gegevens over de gebruiker.
 * Alleen https, behalve als [baseUrl] zelf een testserver met http is.
 */
class UpdateClient(private val baseUrl: String) {

    /** null als er nog geen (bruikbare) uitgave is. Gooit [IOException] bij netwerkfouten. */
    fun latestJson(): String? = json("$baseUrl/releases/latest")

    /** De laatste uitgaven, nieuwste eerst; voor Windows, dat niet in elke uitgave zit. */
    fun listJson(): String? = json("$baseUrl/releases?per_page=20")

    private fun json(address: String): String? {
        val connection = open(address)
        try {
            if (connection.responseCode == HttpURLConnection.HTTP_NOT_FOUND) return null
            checkOk(connection)
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    fun text(url: String): String {
        val connection = open(url)
        try {
            checkOk(connection)
            return connection.inputStream.bufferedReader().use { it.readText().take(1000) }
        } finally {
            connection.disconnect()
        }
    }

    fun download(url: String, target: File, onProgress: (Long) -> Unit, isCancelled: () -> Boolean) {
        val connection = open(url)
        try {
            checkOk(connection)
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        if (isCancelled()) throw IOException("Gestopt")
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        total += read
                        if (total > MAX_APK) throw IOException("Bestand is te groot")
                        onProgress(total)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection {
        requireSafe(URL(url))
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("User-Agent", "Nasi")
        return connection
    }

    private fun checkOk(connection: HttpURLConnection) {
        val code = connection.responseCode
        requireSafe(connection.url)
        if (code != HttpURLConnection.HTTP_OK) throw IOException("Server gaf $code")
    }

    private fun requireSafe(url: URL) {
        val testServer = baseUrl.startsWith("http://")
        if (url.protocol != "https" && !(testServer && url.protocol == "http")) throw IOException("Alleen https")
    }

    private companion object {
        const val MAX_APK = 300L * 1024 * 1024
    }
}
