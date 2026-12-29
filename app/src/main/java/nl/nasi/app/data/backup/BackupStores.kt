package nl.nasi.app.data.backup

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import nl.nasi.app.data.index.writeAtomically
import nl.nasi.app.data.nas.NasAccount
import java.io.File
import java.security.MessageDigest

private const val INDEX_NAME = "backup-nassen.json"

private fun fileName(prefix: String, key: String): String {
    val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
    return prefix + hash.take(8).joinToString("") { "%02x".format(it) } + ".json"
}

/** Bestandsnaam per gebruiker, adres en eigen map: zo lang de NAS zelf nog niet herkend is. */
internal fun backupFileName(account: NasAccount): String =
    fileName("backup-", "${account.user}|${account.host}|${account.port}|${account.personalShare}")

/** Bestandsnaam per gebruiker, NAS en eigen map: thuis en onderweg dezelfde lijst. */
internal fun nasBackupFileName(account: NasAccount, nasId: String): String = fileName(
    "backup-nas-",
    "${account.user.lowercase()}|$nasId|${account.personalShare.lowercase()}",
)

/**
 * Welke lijst bij welk account hoort. Welke NAS achter een adres zit wordt op de telefoon onthouden, zodat de
 * lijst er ook zonder verbinding is. Een ander account ziet de gegevens nooit.
 */
class BackupStores(private val folder: File) {
    private val indexSerializer = MapSerializer(String.serializer(), String.serializer())
    private val index: MutableMap<String, String> = loadIndex()
    private val open = HashMap<String, BackupStore>()

    private val changes = MutableStateFlow(0)
    /** Verandert als een account voortaan een andere lijst heeft. */
    val revision: StateFlow<Int> = changes.asStateFlow()

    @Synchronized
    fun get(account: NasAccount): BackupStore = named(nameFor(account))

    /** Waar als er voor dit account al iets bewaard is; anders zeggen de instellingen nog niets. */
    @Synchronized
    fun hasData(account: NasAccount): Boolean = File(folder, nameFor(account)).exists()

    /**
     * De NAS achter dit adres heeft [nasId]; null als hij er geen geeft, dan blijft de lijst bij het adres. Een
     * lijst die nog onder het adres stond gaat bij die van de NAS; het oude bestand blijft onder een andere naam
     * bewaard. [exists] kijkt op de NAS en mag een fout gooien: dan gebeurt het een volgende keer.
     */
    @Synchronized
    fun identify(account: NasAccount, nasId: String?, exists: (BackupRecord) -> Boolean) {
        val address = backupFileName(account)
        if (nasId == null) {
            if (index.remove(address) != null) changed()
            return
        }
        val name = nasBackupFileName(account, nasId)
        val old = File(folder, address)
        if (index[address] == name && !old.exists()) return
        // Ook een beschadigd bestand wordt hier eerst opzij gezet en geeft zijn melding mee.
        if (old.exists() || address in open) named(address).handOver(named(name), exists)
        index[address] = name
        saveIndex()
        open.remove(address)
        if (old.exists()) old.renameTo(spare(old))
        changes.value++
    }

    private fun nameFor(account: NasAccount): String =
        backupFileName(account).let { address -> index[address] ?: address }

    private fun named(name: String): BackupStore = open.getOrPut(name) { BackupStore(File(folder, name)) }

    private fun changed() {
        saveIndex()
        changes.value++
    }

    private fun spare(old: File): File = generateSequence(1) { it + 1 }
        .map { File(folder, "${old.name}.bewaard-$it") }
        .first { !it.exists() }

    /** Is dit bestand stuk, dan wordt de NAS bij de volgende verbinding opnieuw herkend. */
    private fun loadIndex(): MutableMap<String, String> = runCatching {
        Json.decodeFromString(indexSerializer, File(folder, INDEX_NAME).readText()).toMutableMap()
    }.getOrDefault(HashMap())

    private fun saveIndex() =
        writeAtomically(File(folder, INDEX_NAME), Json.encodeToString(indexSerializer, index))
}
