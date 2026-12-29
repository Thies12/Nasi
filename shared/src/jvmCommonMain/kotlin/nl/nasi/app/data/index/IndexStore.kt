package nl.nasi.app.data.index

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import nl.nasi.app.data.nas.NasAccount
import java.io.File
import java.security.MessageDigest

/** Bewaart de index per account als bestand in [directory]. */
class IndexStore(private val directory: File) {
    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun load(account: NasAccount): MediaIndex? {
        val file = file(account, "bin")
        if (file.exists()) return runCatching { file.inputStream().buffered().use(::readIndex) }.getOrNull()
        return convertOld(account)
    }

    /** Een tegelijk: twee schrijvers zouden door elkaars kladbestand gaan. */
    @Synchronized
    fun save(account: NasAccount, index: MediaIndex) {
        writeAtomically(file(account, "bin")) { writeIndex(index, it) }
        file(account, "json").delete()
    }

    @Synchronized
    fun clear() {
        directory.listFiles()?.filter { it.name.startsWith(PREFIX) }?.forEach { it.delete() }
    }

    /** De JSON-index van eerdere versies een keer omzetten, zodat de lijst in beeld blijft. */
    @OptIn(ExperimentalSerializationApi::class)
    private fun convertOld(account: NasAccount): MediaIndex? {
        val old = runCatching {
            file(account, "json").inputStream().buffered().use { json.decodeFromStream(MediaIndex.serializer(), it) }
        }.getOrNull() ?: return null
        // Toen afgekapt: er ontbreekt van alles, dus als verouderd merken zodat alles een keer opnieuw gelezen wordt.
        val index = if (old.truncated) old.copy(version = 1) else old
        runCatching { save(account, index) }
        return index
    }

    private fun file(account: NasAccount, extension: String): File {
        val key = "${account.host}|${account.port}|${account.user}"
        val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        return File(directory, PREFIX + hash.take(8).joinToString("") { "%02x".format(it) } + "." + extension)
    }

    private companion object {
        const val PREFIX = "index-"
    }
}
