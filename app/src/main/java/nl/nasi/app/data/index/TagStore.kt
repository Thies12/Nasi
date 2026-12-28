package nl.nasi.app.data.index

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import nl.nasi.app.data.library.TrackTags
import nl.nasi.app.data.nas.NasAccount
import java.io.File
import java.security.MessageDigest

/** Bewaart de gelezen muziekgegevens per account, met het adres van het bestand als sleutel. */
@OptIn(ExperimentalSerializationApi::class)
class TagStore(private val directory: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(String.serializer(), TrackTags.serializer())

    fun load(account: NasAccount): Map<String, TrackTags> = runCatching {
        file(account).inputStream().buffered().use { json.decodeFromStream(serializer, it) }
    }.getOrDefault(emptyMap())

    fun save(account: NasAccount, tags: Map<String, TrackTags>) {
        writeAtomically(file(account)) { json.encodeToStream(serializer, tags, it) }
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
        const val PREFIX = "tags-"
    }
}
