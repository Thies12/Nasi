package nl.nasi.app.data.backup

import android.content.Context
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.nas.isReadOnly
import java.util.concurrent.CancellationException

/** LATER: onderbroken, straks opnieuw proberen. */
enum class RunResult { DONE, LATER }

data class BackupProgress(val done: Int, val total: Int)

private const val ASK_AGAIN_MS = 7L * 24 * 60 * 60 * 1000

/** Bij deze fouten heeft doorgaan geen zin. */
internal val STOPPING = setOf(
    NasException.Reason.UNREACHABLE,
    NasException.Reason.INTERRUPTED,
    NasException.Reason.WRONG_LOGIN,
    NasException.Reason.NO_SPACE,
    NasException.Reason.SHARE_MISSING,
)

/** Hoe het uploaden afliep. [stopped] is de reden als niet alles geprobeerd is. */
private class Uploads(var uploaded: Int = 0, var failed: Int = 0, var stopped: NasException.Reason? = null)

/** Eén back-up. Blokkeert, en haalt zelf nooit iets van de NAS weg. */
internal class BackupRunner(
    private val context: Context,
    private val gallery: PhoneGallery,
    private val notifications: BackupNotifications,
    private val trash: BackupTrash,
    /** Er staat een nieuw bestand op de NAS, met de gegevens zoals de NAS ze noemt. */
    private val stored: (PhoneItem, NasEntry) -> Unit,
) {
    fun run(
        client: NasClient,
        store: BackupStore,
        onProgress: (BackupProgress) -> Unit,
        isStopped: () -> Boolean,
        /** Hoeveel bestanden er nieuw verstuurd zijn. */
        onUploaded: (Int) -> Unit,
    ): RunResult {
        if (!store.data.value.settings.enabled || client.account.isReadOnly()) return RunResult.DONE
        val access = galleryAccess(context)
        if (access == GalleryAccess.NONE) return fail(store, "Nasi mag niet bij je foto's.")
        if (!onWifi(context)) return later(store)
        val phone = gallery.read()
        if (phone.volumes.isEmpty()) return fail(store, "De galerij van de telefoon kon niet gelezen worden.")

        val plan = planBackup(
            phone.items,
            store.data.value.records,
            chosenAlbums(store, phone),
            access == GalleryAccess.FULL,
            phone.volumes,
        )
        store.update { it.following(plan.updated) }
        val checked = check(client, store, plan.loose, isStopped)
        val uploads = upload(client, store, plan.new + checked.new, onProgress, isStopped)
        uploads.failed += checked.failed
        uploads.stopped = uploads.stopped ?: checked.stopped
        onUploaded(uploads.uploaded)
        ask(client, store, plan.gone)
        if (uploads.uploaded > 0) notifications.done(uploads.uploaded)
        return finish(store, uploads)
    }

    /** Kijkt welke kandidaten echt een gehouden foto zijn en onthoudt dat, zodat het bij één keer blijft. */
    private fun check(
        client: NasClient,
        store: BackupStore,
        loose: List<LooseMatch>,
        isStopped: () -> Boolean,
    ): Checked {
        val checked = checkLoose(loose, { isStopped() || !onWifi(context) }) { item, record ->
            sameContent(item.size, { gallery.open(item) }, client, record.nasPath)
        }
        store.update { it.following(checked.confirmed) }
        return checked
    }

    /** Is er nog niet gekozen, dan alleen de camera; dat wordt meteen vastgelegd. */
    private fun chosenAlbums(store: BackupStore, phone: Gallery): Set<String> {
        val chosen = store.data.value.settings.albums
            ?: albumsOf(phone.items).filter { it.isCamera }.map { BackupAlbum(it.id, it.name) }
                .also { found -> if (found.isNotEmpty()) store.settings { it.copy(albums = found) } }
        return chosen.mapTo(HashSet()) { it.id }
    }

    private fun upload(
        client: NasClient,
        store: BackupStore,
        items: List<PhoneItem>,
        onProgress: (BackupProgress) -> Unit,
        isStopped: () -> Boolean,
    ): Uploads {
        val result = Uploads()
        val listings = HashMap<NasPath, List<NasEntry>>()
        val known = store.data.value.records.mapTo(HashSet()) { it.nasPath }
        val cancelled = { isStopped() || !onWifi(context) }
        for ((index, item) in items.sortedBy { it.taken }.withIndex()) {
            if (cancelled()) {
                result.stopped = NasException.Reason.INTERRUPTED
                break
            }
            onProgress(BackupProgress(index, items.size))
            try {
                val folder = monthFolder(client.account.personalShare, item.taken)
                val present = listings.getOrPut(folder) {
                    client.createFolders(folder)
                    client.list(folder)
                }
                val name = NasPath.safeName(item.name)
                // Staat het er al (bijvoorbeeld na opnieuw installeren), dan niet nog eens versturen.
                val same = present.firstOrNull {
                    !it.isFolder && it.name == name && it.size == item.size && it.path !in known
                }
                val record = if (same != null) {
                    record(item, same.path, same.size)
                } else {
                    send(client, folder, name, item, cancelled).also { result.uploaded++ }
                }
                store.add(record)
                known += record.nasPath
            } catch (error: CancellationException) {
                result.stopped = NasException.Reason.INTERRUPTED
                break
            } catch (error: NasException) {
                if (error.reason in STOPPING) {
                    result.stopped = error.reason
                    break
                }
                result.failed++
            } catch (error: Exception) {
                result.failed++
            }
        }
        return result
    }

    private fun send(
        client: NasClient,
        folder: NasPath,
        name: String,
        item: PhoneItem,
        cancelled: () -> Boolean,
    ): BackupRecord {
        var written = 0L
        var checkedAt = 0L
        // Niet bij elk blok naar het netwerk kijken.
        val stop = {
            val now = System.currentTimeMillis()
            now - checkedAt > 2_000 && run {
                checkedAt = now
                cancelled()
            }
        }
        val target = gallery.open(item).use { input ->
            client.upload(folder, name, input, item.size, { written = it }, stop, item.taken)
        }
        // Extra: mislukt dit, dan is de foto nog steeds bewaard.
        runCatching { stored(item, client.stat(target)) }
        return record(item, target, written)
    }

    private fun record(item: PhoneItem, path: NasPath, nasSize: Long) = BackupRecord(
        item.mediaId, item.volume, item.bucketId, item.name, item.size, item.taken, path, nasSize,
    )

    /** Verwijderde foto's op ASK zetten; niet elke avond opnieuw melden. */
    private fun ask(client: NasClient, store: BackupStore, gone: List<BackupRecord>) {
        store.update { it.asking(gone) }
        // Eerst kijken of ze er nog zijn: over een verdwenen bestand komt geen melding.
        trash.dropMissing(client, store)
        val data = store.data.value
        val open = data.asked().size
        if (open == 0) {
            notifications.cancelAsk()
            return
        }
        val now = System.currentTimeMillis()
        val fresh = gone.mapTo(HashSet()) { it.nasPath }
        if (data.asked().none { it.nasPath in fresh } && now - data.lastAskAt < ASK_AGAIN_MS) return
        notifications.ask(open)
        store.update { it.copy(lastAskAt = now) }
    }

    private fun finish(store: BackupStore, uploads: Uploads): RunResult {
        val stopped = uploads.stopped
        if (stopped == NasException.Reason.INTERRUPTED || stopped == NasException.Reason.UNREACHABLE) {
            return later(store)
        }
        if (stopped != null) return fail(store, stopped.text)
        val error = if (uploads.failed == 0) null
        else "${uploads.failed} bestanden lukten niet. De volgende keer probeert Nasi ze opnieuw."
        val text = if (uploads.uploaded == 0) "Niets nieuws" else "${uploads.uploaded} nieuw bewaard"
        store.settings { it.copy(lastRun = System.currentTimeMillis(), lastResult = text, lastError = error) }
        return RunResult.DONE
    }

    private fun later(store: BackupStore): RunResult {
        store.settings { it.copy(lastError = "De back-up is onderbroken (geen wifi of NAS). Hij gaat later verder.") }
        return RunResult.LATER
    }

    private fun fail(store: BackupStore, message: String): RunResult {
        store.settings { it.copy(lastError = message) }
        return RunResult.DONE
    }
}
