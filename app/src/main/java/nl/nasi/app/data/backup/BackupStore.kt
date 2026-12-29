package nl.nasi.app.data.backup

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import nl.nasi.app.data.index.writeAtomically
import java.io.File

internal const val DAMAGED_WARNING = "De lijst van de fotoback-up was beschadigd. Het beschadigde bestand is " +
    "bewaard en Nasi begint een nieuwe lijst. Kies je albums en zet de back-up weer aan."

/** De gegevens van de fotoback-up in één bestand. Elke wijziging staat meteen op schijf. */
class BackupStore(private val file: File, private val now: () -> Long = System::currentTimeMillis) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Onwaar als een beschadigd bestand niet opzij gezet kon worden: dan komt er niets overheen. */
    private var writable = true

    /** Is deze lijst opgegaan in een andere, dan gaat alles daarheen. */
    @Volatile
    private var successor: BackupStore? = null

    private val current = MutableStateFlow(load())
    val data: StateFlow<BackupData> get() = successor?.data ?: current

    @Synchronized
    fun update(change: (BackupData) -> BackupData) {
        successor?.let { return it.update(change) }
        val new = change(current.value)
        if (new == current.value) return
        save(new.copy(usedAt = now()))
    }

    fun settings(change: (BackupSettings) -> BackupSettings) = update { it.copy(settings = change(it.settings)) }

    fun add(record: BackupRecord) = update { it.adding(record) }

    fun remove(record: BackupRecord) =
        update { data -> data.copy(records = data.records.filter { it.nasPath != record.nasPath }) }

    /** Voegt deze lijst bij [target] en verwijst voortaan daarheen. Mislukt dat, dan blijft alles zoals het was. */
    @Synchronized
    internal fun handOver(target: BackupStore, exists: (BackupRecord) -> Boolean) {
        if (successor != null || target === this) return
        // Zonder bestand is er niets van deze lijst om mee te nemen.
        if (file.exists()) target.absorb(current.value, exists)
        successor = target
    }

    @Synchronized
    private fun absorb(other: BackupData, exists: (BackupRecord) -> Boolean) {
        successor?.let { return it.absorb(other, exists) }
        save(mergeBackups(current.value, other, exists))
    }

    private fun save(new: BackupData) {
        if (writable) writeAtomically(file, json.encodeToString(BackupData.serializer(), new))
        current.value = new
    }

    /** Een onleesbaar bestand wordt opzij gezet, nooit stilletjes als leeg behandeld. */
    private fun load(): BackupData {
        if (!file.exists()) return BackupData()
        return runCatching {
            val read = json.decodeFromString(BackupData.serializer(), file.readText())
            if (read.usedAt == 0L) read.copy(usedAt = file.lastModified()) else read
        }.getOrElse {
            val fresh = BackupData(warning = DAMAGED_WARNING)
            writable = file.renameTo(File(file.parentFile, "${file.name}.kapot-${now()}"))
            if (writable) writeAtomically(file, json.encodeToString(BackupData.serializer(), fresh))
            fresh
        }
    }
}
