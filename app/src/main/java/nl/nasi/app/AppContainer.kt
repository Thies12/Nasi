package nl.nasi.app

import kotlinx.coroutines.flow.Flow
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.media.tagPermit
import nl.nasi.app.data.media.CoverPreviews
import nl.nasi.app.data.media.PhotoWarmer
import kotlinx.coroutines.flow.collectLatest
import nl.nasi.app.data.index.TagPermit
import nl.nasi.app.data.media.readTrackTags
import nl.nasi.app.data.library.Library
import nl.nasi.app.data.index.TagStore
import nl.nasi.app.data.index.TagIndexer
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.delay
import nl.nasi.app.cast.CastManager
import nl.nasi.app.cast.TvPairings
import android.content.Context
import android.os.BatteryManager
import android.os.SystemClock
import android.provider.Settings
import nl.nasi.app.data.lock.AppLock
import nl.nasi.app.data.lock.LockStore
import nl.nasi.app.data.lock.Moment
import android.util.Size
import coil3.ImageLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.data.index.IndexStore
import nl.nasi.app.data.media.NasDataSourceFactory
import nl.nasi.app.data.media.NasImages
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.isReadOnly
import nl.nasi.app.data.backup.BackupManager
import nl.nasi.app.data.settings.AccountStore
import nl.nasi.app.data.settings.AndroidPrefs
import nl.nasi.app.data.settings.PasswordCipher
import nl.nasi.app.data.media.storeSmall
import nl.nasi.app.data.settings.KindStore
import nl.nasi.app.data.settings.ProgressStore
import nl.nasi.app.data.settings.UiPrefs
import nl.nasi.app.data.transfer.OpenFile
import nl.nasi.app.data.transfer.TransferDirection
import nl.nasi.app.data.transfer.TransferManager
import nl.nasi.app.data.transfer.TransferState
import nl.nasi.app.data.update.UpdateManager
import nl.nasi.app.playback.MusicController

/** Ruimer dan de miniatuur zelf: Android geeft anders soms een heel klein plaatje. */
private const val THUMB_SOURCE = 640

/** Alle onderdelen van de app op één plek. */
class AppContainer(context: Context) : Container {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val accountStore = AccountStore(AndroidPrefs(app, "account")) { PasswordCipher() }
    /** Pincode of vingerafdruk; open tot een uur na het laatste gebruik. */
    val lock = AppLock(LockStore(AndroidPrefs(app, "lock")) { PasswordCipher("nasi_lock") }) {
        Moment(Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, 0), SystemClock.elapsedRealtime())
    }
    override val progressStore = ProgressStore(AndroidPrefs(app, "progress"))
    override val uiPrefs = UiPrefs(AndroidPrefs(app, "ui"))
    /** Zelf gekozen mappen met films of thuisvideo's. */
    override val kinds = KindStore(AndroidPrefs(app, "kinds"))
    val music = MusicController(app)
    val tvPairings = TvPairings(app)
    val cast: CastManager = CastManager(app, { client }, music, progressStore, tvPairings) { tags.tags.value }
    private val indexStore = IndexStore(app.filesDir)

    private val currentAccount = MutableStateFlow(accountStore.load())
    override val account: StateFlow<NasAccount?> = currentAccount.asStateFlow()

    /** null als niemand ingelogd is. */
    @Volatile
    var client: NasClient? = currentAccount.value?.let { NasClient(it, it.isReadOnly()) }
        private set

    override val transferManager = TransferManager(app) { client }
    val openFile = OpenFile(app) { client }
    override val images = NasImages(app, app.noBackupFilesDir, app.cacheDir) { client }
    val imageLoader: ImageLoader get() = images.loader
    val dataSourceFactory = NasDataSourceFactory { client }
    override val mediaIndex = MediaIndexer(scope, indexStore) { client?.let { ScanSource(it.account, it::list) } }

    /** De schakelaar bovenaan: uit is je eigen map, aan de gezamenlijke. */
    override val showShared = MutableStateFlow(false)

    /** Waar als er een video speelt; dan wordt er op de achtergrond niets gelezen. */
    @Volatile
    var videoBusy = false

    @Volatile
    private var transferring = false

    /** Voorproefjes van alle hoezen voor de bak. */
    override val coverPreviews = CoverPreviews(images) { mayReadCovers() }

    override val tags = TagIndexer(
        scope,
        TagStore(app.filesDir),
        permit = {
            tagPermit(app, uiPrefs.readTags.value, videoBusy || transferring || music.state.value.isPlaying)
        },
        read = { readTrackTags(requireClient(), it) },
    )

    override val library: StateFlow<Library> = libraryFlow(scope, mediaIndex, tags, kinds)

    val updates = UpdateManager(app, scope, BuildConfig.UPDATE_API, BuildConfig.VERSION_NAME)

    /** De fotoback-up van de telefoon naar de eigen map. */
    val backup = BackupManager(app, scope, account, { client }, { mediaIndex.refresh() }) { item, entry ->
        // Meteen van het bestand op de telefoon, zodat de foto straks niet van de NAS gelezen hoeft te worden.
        images.storeSmall(entry, app.contentResolver.loadThumbnail(item.uri, Size(THUMB_SOURCE, THUMB_SOURCE), null))
    }

    override val playingHere: StateFlow<NasPath?> =
        music.state.map { it.current?.path }.stateIn(scope, SharingStarted.Eagerly, null)

    override val playing: Flow<NasPath?> = combine(music.state, cast.state) { here, tv ->
        if (tv.connected) tv.current?.path else here.current?.path
    }.distinctUntilChanged()

    override val hasBackup = true
    override val asksNotifications = true
    override val asksPin = true

    override fun isReadOnly(account: NasAccount): Boolean = account.isReadOnly()

    init {
        backup.start()
        mediaIndex.load(currentAccount.value)
        transferManager.resume()
        refreshIndexAfterUploads()
        keepTagsUpToDate()
        warmPhotos()
        scope.launch(Dispatchers.IO) { images.removeLeftovers() }
    }

    /** Nieuwe nummers aanmelden, en af en toe kijken of er nu wel gelezen mag worden. */
    private fun keepTagsUpToDate() {
        scope.launch(Dispatchers.IO) {
            mediaIndex.index.collect { index ->
                val account = currentAccount.value
                if (index != null && account != null) tags.update(account, index.items)
            }
        }
        scope.launch {
            transferManager.transfers.collect { list ->
                transferring = list.any { it.state == TransferState.RUNNING }
            }
        }
        scope.launch {
            while (true) {
                delay(30_000)
                tags.resume()
            }
        }
    }

    /** Miniaturen van alle foto's klaarzetten, zolang er iemand ingelogd is. */
    private fun warmPhotos() {
        val warmer = PhotoWarmer(images::isDone, images::fetch, ::mayReadCovers, { images.isLoading }, ::isCharging)
        scope.launch(Dispatchers.IO) {
            val photos = library
                .map { it.catalog.photos }
                .distinctUntilChanged { old, new -> old === new }
                .map { list -> list.map { it.entry } }
                .stateIn(this)
            // Uitloggen (of een ander account) breekt af; daarna begint het opnieuw.
            currentAccount.collectLatest { if (it != null) warmer.run(photos) }
        }
    }

    /** Nieuwe bestanden moeten ook op de hoofdschermen en in de overzichten komen. */
    private fun refreshIndexAfterUploads() {
        scope.launch {
            transferManager.transfers
                .map { list -> list.count { it.direction == TransferDirection.UPLOAD && it.state == TransferState.DONE } }
                .distinctUntilChanged()
                .scan(Pair(Int.MAX_VALUE, 0)) { previous, count -> previous.second to count }
                .drop(2)
                .collect { (before, now) -> if (now > before) mediaIndex.refresh() }
        }
    }

    /** Hoezen op de achtergrond halen mag onder dezelfde voorwaarden als muziekgegevens, en niet bij tv kijken. */
    private fun mayReadCovers(): Boolean {
        val busy = videoBusy || transferring || music.state.value.isPlaying || cast.state.value.isPlaying
        return client != null && tagPermit(app, true, busy) == TagPermit.ALL
    }

    private fun isCharging(): Boolean = app.getSystemService(BatteryManager::class.java).isCharging

    override fun requireClient(): NasClient =
        client ?: throw NasException(NasException.Reason.OTHER, "Je bent niet ingelogd.")

    /**
     * Test de login en één gedeelde map, en bewaart het account pas als dat lukt.
     * Hetzelfde account op een nieuw adres of wachtwoord behoudt alles; een ander account wist eerst.
     */
    override suspend fun signIn(account: NasAccount) {
        val candidate = NasClient(account, account.isReadOnly())
        try {
            withContext(Dispatchers.IO) { verifyLogin(candidate) }
        } catch (error: Throwable) {
            withContext(Dispatchers.IO) { candidate.close() }
            throw error
        }
        val previous = currentAccount.value
        if (previous != null && previous.user != account.user) signOut()
        withContext(Dispatchers.IO) {
            accountStore.save(account)
            val old = client
            client = candidate
            old?.close()
        }
        currentAccount.value = account
        backup.start()
        mediaIndex.refresh()
    }

    /** Stopt de overdrachten en wist alles van deze persoon. */
    suspend fun signOut() = withContext(Dispatchers.IO) {
        withContext(Dispatchers.Main) {
            cast.disconnect()
            music.stop()
        }
        transferManager.cancelAll()
        backup.stop()
        mediaIndex.clear()
        tags.clear()
        kinds.clear()
        uiPrefs.clearSearches()
        showShared.value = false
        val old = client
        client = null
        currentAccount.value = null
        // Eerst het account weg en dan pas het slot, en allebei voor het trage afmelden bij de NAS. Anders kan
        // iemand de app halverwege afbreken en met het oude account een nieuwe pincode kiezen.
        accountStore.clear()
        lock.clear()
        old?.close()
        progressStore.clear()
        clearCache()
    }

    /** Loopt door als het scherm dat erom vroeg verdwijnt. */
    override fun signOutNow() {
        scope.launch { signOut() }
    }

    override fun clearCacheNow() {
        scope.launch(Dispatchers.IO) { clearCache() }
    }

    private fun clearCache() {
        images.clear()
        coverPreviews.clear()
        openFile.clear()
    }
}
