package nl.nasi.app.data.index

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

private const val MAGIC = 0x4E415349
private const val FORMAT = 1
private const val END = 0
private const val GROUP = 1

/*
 * Compacte, stromend te lezen vorm van de index: de map van bestanden bij elkaar staat er maar een keer in,
 * zodat ook honderdduizenden bestanden weinig ruimte en geheugen kosten.
 */

internal fun writeIndex(index: MediaIndex, output: OutputStream) {
    val out = DataOutputStream(output)
    out.writeInt(MAGIC)
    out.writeInt(FORMAT)
    out.writeLong(index.scannedAt)
    out.writeBoolean(index.truncated)
    out.writeBoolean(index.partial)
    out.writeInt(index.version)
    writeEntries(out, index.items)
    writeEntries(out, index.folders)
    out.flush()
}

internal fun readIndex(input: InputStream): MediaIndex {
    val data = DataInputStream(input)
    if (data.readInt() != MAGIC || data.readInt() != FORMAT) throw IOException("Onbekende index.")
    val scannedAt = data.readLong()
    val truncated = data.readBoolean()
    val partial = data.readBoolean()
    val version = data.readInt()
    // Elke share maar een keer in het geheugen.
    val shares = HashMap<String, String>()
    val items = readEntries(data, shares)
    val folders = readEntries(data, shares)
    return MediaIndex(items, scannedAt, truncated, partial, folders, version)
}

/** Per reeks uit dezelfde map: share, map, aantal en dan alleen de namen. De volgorde blijft. */
private fun writeEntries(out: DataOutputStream, entries: List<NasEntry>) {
    var start = 0
    while (start < entries.size) {
        val first = entries[start].path
        val folder = first.parent ?: first
        var end = start + 1
        while (end < entries.size && !first.isRoot && entries[end].path.isDirectlyIn(folder)) end++
        out.writeByte(GROUP)
        out.writeUTF(folder.share)
        // Een share zelf heeft geen map erboven; dat is null.
        out.writeBoolean(first.isRoot)
        out.writeUTF(folder.path)
        out.writeInt(end - start)
        for (at in start until end) writeEntry(out, entries[at])
        start = end
    }
    out.writeByte(END)
}

private fun writeEntry(out: DataOutputStream, entry: NasEntry) {
    out.writeUTF(if (entry.path.isRoot) "" else entry.path.name)
    out.writeBoolean(entry.isFolder)
    out.writeLong(entry.size)
    out.writeLong(entry.modified)
}

private fun readEntries(data: DataInputStream, shares: HashMap<String, String>): List<NasEntry> {
    val entries = ArrayList<NasEntry>()
    while (data.readByte().toInt() == GROUP) {
        val share = data.readUTF().let { shares.getOrPut(it) { it } }
        val isShare = data.readBoolean()
        val folder = data.readUTF()
        val count = data.readInt()
        repeat(count) {
            val name = data.readUTF()
            val path = when {
                isShare -> NasPath(share)
                folder.isEmpty() -> NasPath(share, name)
                else -> NasPath(share, "$folder/$name")
            }
            entries.add(NasEntry(path, data.readBoolean(), data.readLong(), data.readLong()))
        }
    }
    entries.trimToSize()
    return entries
}
