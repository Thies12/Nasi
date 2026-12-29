package nl.nasi.desktop

import coil3.PlatformContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.Container
import nl.nasi.app.MediaIndexer
import nl.nasi.app.ScanSource
import nl.nasi.app.data.index.IndexStore
import nl.nasi.app.data.index.TagIndexer
import nl.nasi.app.data.index.TagPermit
import nl.nasi.app.data.index.TagStore
import nl.nasi.app.data.library.Library
import nl.nasi.app.data.media.CoverPreviews
import nl.nasi.app.data.media.NasImages
import nl.nasi.app.data.media.PhotoWarmer
import nl.nasi.app.data.media.VideoPictures
import nl.nasi.app.data.media.tags.readAudio
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.settings.AccountStore
import nl.nasi.app.data.settings.KindStore
import nl.nasi.app.data.settings.ProgressStore
import nl.nasi.app.data.settings.UiPrefs
import nl.nasi.app.libraryFlow
import nl.nasi.app.verifyLogin
import nl.nasi.desktop.mpv.Mpv
import nl.nasi.desktop.mpv.askMpv
import nl.nasi.desktop.music.DesktopMusic
import nl.nasi.desktop.video.FrameGrabber
import nl.nasi.desktop.update.DesktopUpdates
import nl.nasi.desktop.system.MediaKey
import nl.nasi.desktop.system.MediaKeys
import java.io.File

private const val UPDATE_API = "https://api.github.com/repos/Thies12/Nasi"

/** De enige NAS waarop een testversie iets mag zetten. */
private val TEST_NAS = setOf("127.0.0.1:1445", "localhost:1445")

/** Alle onderdelen van de Windows-app op een plek. */
class DesktopContainer : Container {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val data = Places.data.apply { mkdirs() }

    private fun prefs(name: String) = FilePrefs(File(data, "$name.json"))

    private val accountStore = AccountStore(prefs("account")) { WindowsPasswordBox() }
    override val progressStore = ProgressStore(prefs("progress"))
    override val uiPrefs = UiPrefs(prefs("ui"))
    override val kinds = KindStore(prefs("kinds"))
    val windowPrefs = prefs("window")

    private val currentAccount = MutableStateFlow(accountStore.load())
    override val account: StateFlow<NasAccount?> = currentAccount.asStateFlow()

    @Volatile
    var client: NasClient? = currentAccount.value?.let { NasClient(it, isReadOnly(it)) }
        private set

    override val transferManager = DesktopTransfers(scope, { Places.downloads }) { client }
    val opener = Opener(scope) { client }
    val updates = DesktopUpdates(
        scope, UPDATE_API, System.getProperty("nasi.version") ?: "0.0.0", prefs("updates"), File(data, "update"),
    )
    /** Sluit Nasi, om te kunnen installeren. */
    var quit: () -> Unit = {}
    override val images = NasImages(PlatformContext.INSTANCE, data, Places.cache.apply { mkdirs() }) { client }
    override val mediaIndex =
        MediaIndexer(scope, IndexStore(data)) { client?.let { ScanSource(it.account, it::list) } }
    override val showShared = MutableStateFlow(false)
    override val coverPreviews = CoverPreviews(images) { client != null }

    override val tags = TagIndexer(
        scope,
        TagStore(data),
        // Tijdens een video leest verder niemand mee.
        permit = { if (client == null || videoPlaying) TagPermit.NONE else TagPermit.ALL },
        read = { readAudio(requireClient(), it).tags },
    )

    override val library: StateFlow<Library> = libraryFlow(scope, mediaIndex, tags, kinds)

    /** Zonder libmpv speelt Nasi zelf niets af. */
    val music: DesktopMusic = DesktopMusic(
        scope, { client }, tags.tags, { tags.want(it) }, windowPrefs,
        active = { mediaKeys.listen(it) },
    )

    /** Waar zolang er een video openstaat; dan wacht al het andere lezen. */
    @Volatile var videoPlaying = false

    /** Terwijl er een video openstaat gaan de mediatoetsen daarheen. */
    @Volatile var videoKeys: ((MediaKey) -> Unit)? = null

    private val mediaKeys: MediaKeys = MediaKeys { key -> videoKeys?.invoke(key) ?: musicKey(key) }

    override val playingHere: StateFlow<NasPath?> =
        music.state.map { it.current?.path }.stateIn(scope, SharingStarted.Eagerly, null)
    override val playing: Flow<NasPath?> = playingHere
    override val hasBackup = false
    override val asksNotifications = false
    override val asksPin = false

    init {
        if (Mpv.available) VideoPictures.grab = FrameGrabber { videoPlaying }::grab
        mediaIndex.load(currentAccount.value)
        warmPhotos()
        // Vanuit Gradle niet vanzelf het net op.
        if (Places.isRelease) updates.checkIfDue()
        // Wat er in de muziekbestanden staat, rustig op de achtergrond.
        scope.launch(Dispatchers.IO) {
            mediaIndex.index.collect { index ->
                val account = currentAccount.value
                if (index != null && account != null) tags.update(account, index.items)
            }
        }
        // Wat libmpv over zijn eigen bouw en licentie meldt, na te lezen in mpv.log.
        if (Mpv.available) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val report = askMpv()
                    val verdict = if (report.isLgpl) "LGPL-bouw" else "LET OP: dit is niet de meegeleverde LGPL-bouw"
                    File(data, "mpv.log").writeText((report.lines + verdict).joinToString("\n", postfix = "\n"))
                }
            }
        }
        scope.launch(Dispatchers.IO) {
            images.removeLeftovers()
            Opener.clean()
        }
    }

    /** Miniaturen van alle foto's klaarzetten, zolang er iemand ingelogd is. */
    private fun warmPhotos() {
        val warmer = PhotoWarmer(images::isDone, images::fetch, { client != null }, { images.isLoading }, { true })
        scope.launch(Dispatchers.IO) {
            // Even wachten: eerst het venster en wat in beeld is.
            delay(2_000)
            val photos = library
                .map { it.catalog.photos }
                .distinctUntilChanged { old, new -> old === new }
                .map { list -> list.map { it.entry } }
                .stateIn(this)
            currentAccount.collectLatest { if (it != null) warmer.run(photos) }
        }
    }

    private fun musicKey(key: MediaKey) = when (key) {
        MediaKey.PLAY_PAUSE -> music.togglePlay()
        MediaKey.NEXT -> music.next()
        MediaKey.PREVIOUS -> music.previous()
        MediaKey.STOP -> music.pause()
    }

    /** Bij afsluiten. */
    fun close() {
        mediaKeys.listen(false)
        music.close()
        Opener.clean()
    }

    override fun requireClient(): NasClient =
        client ?: throw NasException(NasException.Reason.OTHER, "Je bent niet ingelogd.")

    override fun isReadOnly(account: NasAccount): Boolean =
        !Places.isRelease && "${account.host}:${account.port}" !in TEST_NAS

    override suspend fun signIn(account: NasAccount) {
        val candidate = NasClient(account, isReadOnly(account))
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
        mediaIndex.refresh()
    }

    private suspend fun signOut() = withContext(Dispatchers.IO) {
        music.stop()
        transferManager.cancelAll()
        opener.dismiss()
        mediaIndex.clear()
        tags.clear()
        kinds.clear()
        uiPrefs.clearSearches()
        showShared.value = false
        val old = client
        client = null
        currentAccount.value = null
        old?.close()
        accountStore.clear()
        progressStore.clear()
        clearCache()
    }

    override fun signOutNow() {
        scope.launch { signOut() }
    }

    override fun clearCacheNow() {
        scope.launch(Dispatchers.IO) { clearCache() }
    }

    private fun clearCache() {
        images.clear()
        coverPreviews.clear()
        Opener.clean()
    }
}
