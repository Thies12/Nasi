package nl.nasi.app.data.transfer

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import nl.nasi.app.data.index.writeAtomically
import java.io.File

/** De lijst met overdrachten. Voortgang staat alleen in het geheugen, de rest ook op schijf. */
internal class TransferStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(TransferRecord.serializer())
    private val records = MutableStateFlow(load())

    val transfers: Flow<List<Transfer>> = records.map { list -> list.map { it.transfer } }.distinctUntilChanged()

    fun all(): List<TransferRecord> = records.value

    fun find(id: String): TransferRecord? = records.value.firstOrNull { it.transfer.id == id }

    @Synchronized
    fun add(added: List<TransferRecord>) = save(records.value + added)

    @Synchronized
    fun update(id: String, change: (TransferRecord) -> TransferRecord) =
        save(records.value.map { if (it.transfer.id == id) change(it) else it })

    fun updateTransfer(id: String, change: (Transfer) -> Transfer) =
        update(id) { it.copy(transfer = change(it.transfer)) }

    @Synchronized
    fun progress(id: String, bytes: Long) {
        records.value = records.value.map {
            if (it.transfer.id == id) it.copy(transfer = it.transfer.copy(bytes = bytes)) else it
        }
    }

    @Synchronized
    fun removeIf(predicate: (TransferRecord) -> Boolean) = save(records.value.filterNot(predicate))

    private fun save(list: List<TransferRecord>) {
        records.value = list
        writeAtomically(file, json.encodeToString(serializer, list))
    }

    private fun load(): List<TransferRecord> = runCatching {
        json.decodeFromString(serializer, file.readText())
    }.getOrDefault(emptyList())
}
