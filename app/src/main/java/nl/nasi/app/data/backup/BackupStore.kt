package nl.nasi.app.data.backup

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import nl.nasi.app.data.index.writeAtomically
import nl.nasi.app.data.nas.NasAccount
import java.io.File
import java.security.MessageDigest

/** Bestandsnaam per gebruiker, adres en eigen map: een ander account ziet deze gegevens nooit. */
internal fun backupFileName(account: NasAccount): String {
    val key = "${account.user}|${account.host}|${account.port}|${account.personalShare}"
    val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
    return "backup-" + hash.take(8).joinToString("") { "%02x".format(it) } + ".json"
}

/** De gegevens van de fotoback-up van één account. Elke wijziging staat meteen op schijf. */
class BackupStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val current = MutableStateFlow(load())
    val data: StateFlow<BackupData> = current.asStateFlow()

    @Synchronized
    fun update(change: (BackupData) -> BackupData) {
        val new = change(current.value)
        if (new == current.value) return
        current.value = new
        writeAtomically(file, json.encodeToString(BackupData.serializer(), new))
    }

    fun settings(change: (BackupSettings) -> BackupSettings) = update { it.copy(settings = change(it.settings)) }

    fun add(record: BackupRecord) = update { data ->
        data.copy(records = data.records.filter { it.nasPath != record.nasPath } + record)
    }

    /** Vervangt alleen wat intussen niet veranderd is; alles wordt in één keer opgeslagen. */
    fun replaceAll(changes: List<Pair<BackupRecord, BackupRecord>>) {
        if (changes.isEmpty()) return
        val byOld = changes.toMap()
        update { data -> data.copy(records = data.records.map { byOld[it] ?: it }) }
    }

    fun replace(old: BackupRecord, new: BackupRecord) = replaceAll(listOf(old to new))

    fun remove(record: BackupRecord) = update { data -> data.copy(records = data.records - record) }

    private fun load(): BackupData = runCatching {
        json.decodeFromString(BackupData.serializer(), file.readText())
    }.getOrDefault(BackupData())
}
