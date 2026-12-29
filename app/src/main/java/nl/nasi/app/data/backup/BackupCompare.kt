package nl.nasi.app.data.backup

import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import java.io.EOFException
import java.io.InputStream
import java.util.concurrent.CancellationException

private const val HEAD_BYTES = 128 * 1024
private const val TAIL_BYTES = 64 * 1024

/** Het begin van een bestand, en het eind als het groter is dan dat begin. */
internal class Ends(val head: ByteArray, val tail: ByteArray)

/** Leest begin en eind van een bestand van [size] bytes; is het korter, dan een fout. */
internal fun endsOf(input: InputStream, size: Long): Ends {
    val head = input.readExactly(minOf(size, HEAD_BYTES.toLong()).toInt())
    if (size <= HEAD_BYTES) return Ends(head, ByteArray(0))
    val length = minOf(size, TAIL_BYTES.toLong()).toInt()
    val skip = size - length - head.size
    // Het eind kan het begin overlappen.
    if (skip < 0) {
        val rest = input.readExactly((size - head.size).toInt())
        return Ends(head, head.copyOfRange(head.size - (length - rest.size), head.size) + rest)
    }
    input.skipExactly(skip)
    return Ends(head, input.readExactly(length))
}

private fun InputStream.readExactly(length: Int): ByteArray {
    val bytes = ByteArray(length)
    var filled = 0
    while (filled < length) {
        val read = read(bytes, filled, length - filled)
        if (read < 0) throw EOFException()
        filled += read
    }
    return bytes
}

private fun InputStream.skipExactly(count: Long) {
    var left = count
    while (left > 0) {
        val skipped = skip(left)
        if (skipped > 0) {
            left -= skipped
        } else {
            if (read() < 0) throw EOFException()
            left--
        }
    }
}

/** Is het bestand op de NAS op [path] hetzelfde als dat van [size] bytes op de telefoon. Leest alleen. */
internal fun sameContent(size: Long, phone: () -> InputStream, client: NasClient, path: NasPath): Boolean {
    if (client.stat(path).size != size) return false
    val local = phone().use { endsOf(it, size) }
    if (!client.readStart(path, HEAD_BYTES).contentEquals(local.head)) return false
    return local.tail.isEmpty() || client.readEnd(path, TAIL_BYTES).contentEquals(local.tail)
}

/** Wat het vergelijken opleverde. */
internal class Checked(
    /** Toch een gehouden foto: de regel wijst voortaan naar dit bestand. */
    val confirmed: List<Pair<BackupRecord, BackupRecord>>,
    /** Een andere foto, of niet te vergelijken omdat die van de NAS weg is: gewoon versturen. */
    val new: List<PhoneItem>,
    /** Niet gelukt; de volgende ronde weer. */
    val failed: Int,
    /** De reden als niet alles bekeken is. */
    val stopped: NasException.Reason?,
)

/**
 * Vergelijkt elke kandidaat met de gehouden foto's die het kunnen zijn. [same] leest beide bestanden en gooit
 * een fout als dat niet lukt; NOT_FOUND betekent dat het bestand niet meer op de NAS staat. Waarover niets te
 * zeggen is, komt nergens in terecht en blijft dus voor een volgende keer.
 */
internal fun checkLoose(
    matches: List<LooseMatch>,
    isStopped: () -> Boolean,
    same: (PhoneItem, BackupRecord) -> Boolean,
): Checked {
    val confirmed = ArrayList<Pair<BackupRecord, BackupRecord>>()
    val new = ArrayList<PhoneItem>()
    val used = HashSet<NasPath>()
    var failed = 0
    var stopped: NasException.Reason? = null
    for ((item, records) in matches) {
        if (isStopped()) {
            stopped = NasException.Reason.INTERRUPTED
            break
        }
        var unsure = false
        var found: BackupRecord? = null
        try {
            for (record in records) {
                // Elk bestand hoort bij hooguit één regel.
                if (record.nasPath in used) continue
                try {
                    if (same(item, record)) found = record
                } catch (error: CancellationException) {
                    throw error
                } catch (error: NasException) {
                    if (error.reason in STOPPING) throw error
                    if (error.reason != NasException.Reason.NOT_FOUND) unsure = true
                } catch (error: Exception) {
                    unsure = true
                }
                if (found != null) break
            }
        } catch (error: CancellationException) {
            stopped = NasException.Reason.INTERRUPTED
            break
        } catch (error: NasException) {
            stopped = error.reason
            break
        }
        val record = found
        if (record != null) {
            used += record.nasPath
            confirmed += record to record.copy(mediaId = item.mediaId, volume = item.volume, bucketId = item.bucketId)
        } else if (unsure) {
            failed++
        } else {
            new += item
        }
    }
    return Checked(confirmed, new, failed, stopped)
}
