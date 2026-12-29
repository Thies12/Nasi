package nl.nasi.app.data.backup

import android.content.Context
import androidx.work.ExistingWorkPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.nas.isReadOnly

private const val STOP_TIMEOUT_MS = 10_000L
private const val WATCH_TIMEOUT_MS = 5_000L

/** Het bericht na een handmatige ronde; [uploaded] is het aantal nieuw verstuurde bestanden. */
fun manualNotice(settings: BackupSettings, uploaded: Int): String = settings.lastError ?: when {
    settings.albums.isNullOrEmpty() -> "Er is nog geen album gekozen. Kies er hieronder een."
    uploaded == 0 -> "Alles stond al op de NAS."
    uploaded == 1 -> "1 foto bewaard op de NAS."
    else -> "$uploaded foto's bewaard op de NAS."
}

/** De fotoback-up zoals de rest van de app hem gebruikt. */
@OptIn(ExperimentalCoroutinesApi::class)
class BackupManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val account: StateFlow<NasAccount?>,
    private val client: () -> NasClient?,
    /** Er is iets veranderd op de NAS. */
    private val changed: () -> Unit,
    /** Een bestand van de telefoon is net verstuurd. */
    uploaded: (PhoneItem, NasEntry) -> Unit,
) {
    val gallery = PhoneGallery(context)
    private val scheduler = BackupScheduler(context)
    private val notifications = BackupNotifications(context)
    private val trash = BackupTrash()
    private val runner = BackupRunner(context, gallery, notifications, trash, uploaded)
    private val running = Mutex()
    private val stores = BackupStores(context.filesDir)
    /** Keuzes van de gebruiker, één voor één en in de volgorde waarin er getikt is. */
    private val choices = Dispatchers.IO.limitedParallelism(1)

    /** Leeg als niemand ingelogd is. */
    val data: StateFlow<BackupData> = combine(account, stores.revision) { who, _ -> who }
        .flatMapLatest { if (it == null) flowOf(BackupData()) else stores.get(it).data }
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Eagerly, BackupData())

    private val currentProgress = MutableStateFlow<BackupProgress?>(null)
    val progress: StateFlow<BackupProgress?> = currentProgress.asStateFlow()

    /** Hoe het met "Nu back-uppen" staat. */
    val manual: StateFlow<ManualBackup> = scheduler.manual()
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.WhileSubscribed(WATCH_TIMEOUT_MS), ManualBackup.IDLE)

    private val working = MutableStateFlow(false)
    /** Waar zolang er verplaatst of teruggezet wordt. */
    val busy: StateFlow<Boolean> = working.asStateFlow()

    private val message = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = message.asStateFlow()

    private val failed = MutableStateFlow<Map<NasPath, String>>(emptyMap())
    /** Per foto wat er de laatste keer niet lukte. */
    val failures: StateFlow<Map<NasPath, String>> = failed.asStateFlow()

    private val review = MutableStateFlow(false)
    val reviewRequested: StateFlow<Boolean> = review.asStateFlow()

    fun requestReview() {
        review.value = true
    }

    fun reviewShown() {
        review.value = false
    }

    /** Bij het starten van de app en na inloggen: zorgen dat de avondronde gepland staat. */
    fun start() {
        scope.launch(Dispatchers.IO) {
            identify()
            val who = account.value ?: return@launch
            val settings = stores.get(who).data.value.settings
            when {
                settings.enabled -> scheduler.keepPlanned(settings)
                // Zonder bewaarde lijst (nieuw adres, NAS niet bereikbaar) is niet te zeggen dat hij uit staat.
                stores.hasData(who) -> scheduler.cancel()
            }
        }
    }

    /** Kijkt welke NAS dit is, over de verbinding die de app toch al heeft. Lukt dat niet, dan later weer. */
    private fun identify(nas: NasClient? = client()) {
        if (nas == null) return
        runCatching { stores.identify(nas.account, nas.serverId()) { isOnNas(nas, it) } }
    }

    /** Bij uitloggen. De gegevens blijven, zodat opnieuw inloggen geen dubbele uploads geeft. */
    suspend fun stop() {
        scheduler.cancel()
        withTimeoutOrNull(STOP_TIMEOUT_MS) { running.withLock { } }
        notifications.cancelAll()
        currentProgress.value = null
        message.value = null
        failed.value = emptyMap()
        review.value = false
    }

    fun setEnabled(enabled: Boolean) = change { store ->
        store.update { it.copy(settings = it.settings.copy(enabled = enabled, lastError = null), warning = null) }
        if (enabled) scheduler.nightly(store.data.value.settings, ExistingWorkPolicy.REPLACE) else scheduler.cancel()
    }

    fun setTime(hour: Int, minute: Int) = change { store ->
        store.settings { it.copy(hour = hour, minute = minute) }
        val settings = store.data.value.settings
        if (settings.enabled) scheduler.nightly(settings, ExistingWorkPolicy.REPLACE)
    }

    fun setAlbums(albums: List<BackupAlbum>) = change { store -> store.settings { it.copy(albums = albums) } }

    fun backupNow() {
        val wifi = onWifi(context)
        if (!wifi) message.value = "De back-up begint zodra er wifi is."
        scope.launch(Dispatchers.IO) { scheduler.now(wifi) }
    }

    fun noticeShown() {
        message.value = null
    }

    /** Eén ronde; loopt er al een, dan wacht deze tot die klaar is. */
    internal suspend fun run(
        nightly: Boolean,
        isStopped: () -> Boolean,
        onProgress: (BackupProgress) -> Unit,
    ): RunResult = running.withLock {
        val nas = client() ?: run {
            if (!nightly) message.value = "Niet ingelogd, dus er is niets bewaard."
            return RunResult.DONE
        }
        identify(nas)
        val store = stores.get(nas.account)
        if (!store.data.value.settings.enabled) return RunResult.DONE
        val before = store.data.value.records.size
        var uploaded = 0
        try {
            val report = { now: BackupProgress ->
                currentProgress.value = now
                onProgress(now)
            }
            val result = runner.run(nas, store, report, isStopped) { uploaded = it }
            // Alleen 's avonds, en alleen wat al 30 dagen in de prullenbak zit.
            if (nightly && result == RunResult.DONE && onWifi(context)) trash.cleanUp(nas, store)
            result
        } catch (error: Exception) {
            store.settings { it.copy(lastError = "Er ging iets mis bij de back-up.") }
            RunResult.LATER
        } finally {
            currentProgress.value = null
            if (store.data.value.records.size != before) changed()
            if (!nightly) tell(nas, store, uploaded)
        }
    }

    /** Zegt na "Nu back-uppen" wat het opleverde. */
    private fun tell(nas: NasClient, store: BackupStore, uploaded: Int) {
        val settings = store.data.value.settings
        // Op slot doet de runner niets; dan valt er niets te melden.
        if (settings.enabled && !nas.account.isReadOnly()) message.value = manualNotice(settings, uploaded)
    }

    /**
     * Plant de volgende avond. Is er nu niet te zien wat de gebruiker koos (geen account, of een adres dat nog
     * niet herkend is), dan geldt de tijd [hour]:[minute] van de ronde die net klaar is.
     */
    internal fun planNext(hour: Int, minute: Int) {
        val who = account.value
        val settings = if (who != null && stores.hasData(who)) stores.get(who).data.value.settings
        else BackupSettings(enabled = true, hour = hour, minute = minute)
        if (settings.enabled) scheduler.append(settings)
    }

    /**
     * Staat een gevraagde foto weer op de telefoon, of niet meer op de NAS, dan hoeft die vraag niet meer.
     */
    fun recheck() {
        scope.launch(Dispatchers.IO) {
            identify()
            val store = store() ?: return@launch
            followPhone(store)
            client()?.let { trash.dropMissing(it, store) }
            cancelAskWhenDone(store)
        }
    }

    private fun followPhone(store: BackupStore) {
        val access = galleryAccess(context)
        if (access == GalleryAccess.NONE) return
        val phone = gallery.read()
        val albums = store.data.value.settings.albums.orEmpty().mapTo(HashSet()) { it.id }
        val records = store.data.value.records
        val plan = planBackup(phone.items, records, albums, access == GalleryAccess.FULL, phone.volumes)
        store.update { it.following(plan.updated) }
    }

    /** Deze blijven op de NAS staan. */
    fun keep(records: List<BackupRecord>) = choose { it.keeping(records.mapTo(HashSet()) { r -> r.nasPath }) }

    /** Toch niet houden: er wordt weer naar gevraagd. */
    fun unkeep(record: BackupRecord) = choose { it.unkeeping(setOf(record.nasPath)) }

    private fun choose(change: (BackupData) -> BackupData) {
        scope.launch(choices) {
            val store = store() ?: return@launch
            store.update(change)
            cancelAskWhenDone(store)
        }
    }

    /** [remove] gaat naar de prullenbak, voor zover er op dat moment nog naar gevraagd wordt. */
    fun moveToTrash(remove: List<BackupRecord>) = work { nas, store ->
        val errors = trash.moveToTrash(nas, store, remove)
        cancelAskWhenDone(store)
        report(errors, "${remove.size - errors.size} naar de prullenbak.")
    }

    fun restore(records: List<BackupRecord>) = work { nas, store ->
        val errors = trash.restore(nas, store, records)
        report(errors, "${records.size - errors.size} teruggezet.")
    }

    private fun report(errors: Map<BackupRecord, String>, done: String) {
        failed.value = errors.mapKeys { it.key.nasPath }
        message.value = if (errors.isEmpty()) done else "$done Niet gelukt: ${errors.size}. ${errors.values.first()}"
    }

    private fun cancelAskWhenDone(store: BackupStore) {
        if (store.data.value.asked().isEmpty()) notifications.cancelAsk()
    }

    /** Loopt door als het scherm dat erom vroeg verdwijnt. */
    private fun change(action: (BackupStore) -> Unit) {
        scope.launch(Dispatchers.IO) { store()?.let(action) }
    }

    private fun work(action: (NasClient, BackupStore) -> Unit) {
        if (!working.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            try {
                val nas = client() ?: return@launch
                action(nas, stores.get(nas.account))
                changed()
            } catch (error: Exception) {
                message.value = "Er ging iets mis."
            } finally {
                working.value = false
            }
        }
    }

    private fun store(): BackupStore? = account.value?.let(stores::get)

    /** Staat het bestand van [record] op de NAS. Kijkt alleen. */
    private fun isOnNas(nas: NasClient, record: BackupRecord): Boolean = try {
        nas.stat(record.nasPath).size == record.nasSize
    } catch (error: NasException) {
        if (error.reason != NasException.Reason.NOT_FOUND) throw error
        false
    }
}
