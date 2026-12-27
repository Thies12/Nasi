package nl.nasi.app.data.index

import kotlinx.serialization.json.Json
import nl.nasi.app.data.nas.NasAccount
import java.io.File
import java.security.MessageDigest

/** Bewaart de index per account als JSON-bestand in [directory]. */
class IndexStore(private val directory: File) {
    private val json = Json { ignoreUnknownKeys = true }

    fun load(account: NasAccount): MediaIndex? = runCatching {
        json.decodeFromString<MediaIndex>(file(account).readText())
    }.getOrNull()

    fun save(account: NasAccount, index: MediaIndex) {
        writeAtomically(file(account), json.encodeToString(MediaIndex.serializer(), index))
    }

    fun clear() {
        directory.listFiles()?.filter { it.name.startsWith(PREFIX) }?.forEach { it.delete() }
    }

    private fun file(account: NasAccount): File {
        val key = "${account.host}|${account.port}|${account.user}"
        val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        return File(directory, PREFIX + hash.take(8).joinToString("") { "%02x".format(it) } + ".json")
    }

    private companion object {
        const val PREFIX = "index-"
    }
}
