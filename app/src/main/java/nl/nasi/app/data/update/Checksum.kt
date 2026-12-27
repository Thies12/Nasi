package nl.nasi.app.data.update

import java.io.File
import java.security.MessageDigest

object Checksum {
    private val HEX = Regex("[0-9a-fA-F]{64}")

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** [published] is de inhoud van een .sha256-bestand: de som, eventueel met de bestandsnaam erachter. */
    fun matches(file: File, published: String): Boolean {
        val expected = published.trim().substringBefore(' ').trim()
        return HEX.matches(expected) && expected.equals(sha256(file), ignoreCase = true)
    }
}
