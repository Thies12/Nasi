package nl.nasi.app.data.media.tags

import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException

/** Leest wat er in een muziekbestand staat. Een kapot bestand levert wat er wel te lezen was. */
fun readAudio(source: TagSource): AudioInfo {
    val found = Found()
    try {
        val start = readId3v2(source, found)
        val magic = source.read(start, 12)
        when {
            magic.has(0, "fLaC") -> readFlac(source, start, found)
            magic.has(0, "OggS") -> readOgg(source, found)
            magic.has(4, "ftyp") -> readMp4(source, found)
            else -> {
                if (found.title == null || found.artist == null) readId3v1(source, found)
                mp3Length(source, start, found)
            }
        }
    } catch (error: NasException) {
        throw error
    } catch (_: RuntimeException) {
        // Onzinnige lengtes in een kapot bestand: houden wat er al was.
    }
    return found.result()
}

/** Van de NAS: alleen de stukken die nodig zijn. */
fun readAudio(client: NasClient, entry: NasEntry): AudioInfo = client.openRead(entry.path).use { file ->
    readAudio(
        TagSource(file.size) { position, length ->
            val bytes = ByteArray(length)
            var filled = 0
            while (filled < length) {
                val read = file.read(position + filled, bytes, filled, length - filled)
                if (read <= 0) break
                filled += read
            }
            if (filled == length) bytes else bytes.copyOf(filled)
        },
    )
}
