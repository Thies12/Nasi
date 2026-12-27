package nl.nasi.app

import android.content.Context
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
import nl.nasi.app.data.media.createNasImageLoader
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.settings.AccountStore
import nl.nasi.app.data.settings.ProgressStore
import nl.nasi.app.data.settings.UiPrefs
import nl.nasi.app.data.transfer.OpenFile
import nl.nasi.app.data.transfer.TransferDirection
import nl.nasi.app.data.transfer.TransferManager
import nl.nasi.app.data.transfer.TransferState
import nl.nasi.app.data.update.UpdateManager
import nl.nasi.app.playback.MusicController

/** Alle onderdelen van de app op één plek. */
class AppContainer(context: Context) {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val accountStore = AccountStore(app)
    val progressStore = ProgressStore(app)
    val uiPrefs = UiPrefs(app)
    val music = MusicController(app)
    private val indexStore = IndexStore(app.filesDir)

    private val currentAccount = MutableStateFlow(accountStore.load())
    val account: StateFlow<NasAccount?> = currentAccount.asStateFlow()

    /** null als niemand ingelogd is. */
    @Volatile
    var client: NasClient? = currentAccount.value?.let { NasClient(it) }
        private set

    val transferManager = TransferManager(app) { client }
    val openFile = OpenFile(app) { client }
    val imageLoader: ImageLoader = createNasImageLoader(app) { client }
    val dataSourceFactory = NasDataSourceFactory { client }
    val mediaIndex = MediaIndexer(scope, indexStore) { client }

    val updates = UpdateManager(app, scope, BuildConfig.UPDATE_API, BuildConfig.VERSION_NAME)

    init {
        mediaIndex.load(currentAccount.value)
        transferManager.resume()
        refreshIndexAfterUploads()
    }

    /** Nieuwe bestanden moeten ook op Start en in de overzichten komen. */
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

    fun requireClient(): NasClient =
        client ?: throw NasException(NasException.Reason.OTHER, "Je bent niet ingelogd.")

    /**
     * Test de login en één gedeelde map, en bewaart het account pas als dat lukt.
     * Hetzelfde account op een nieuw adres of wachtwoord behoudt alles; een ander account wist eerst.
     */
    suspend fun signIn(account: NasAccount) {
        val candidate = NasClient(account)
        try {
            withContext(Dispatchers.IO) { verify(candidate) }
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

    /** Eén werkende gedeelde map is genoeg. */
    private fun verify(candidate: NasClient) {
        candidate.testLogin()
        val account = candidate.account
        try {
            candidate.checkShare(account.personalShare)
        } catch (error: NasException) {
            if (account.sharedShare.isBlank()) throw error
            runCatching { candidate.checkShare(account.sharedShare) }.getOrElse { throw error }
        }
    }

    /** Stopt de overdrachten en wist alles van deze persoon. */
    suspend fun signOut() = withContext(Dispatchers.IO) {
        withContext(Dispatchers.Main) { music.stop() }
        transferManager.cancelAll()
        mediaIndex.clear()
        val old = client
        client = null
        currentAccount.value = null
        old?.close()
        accountStore.clear()
        progressStore.clear()
        clearCache()
    }

    /** Loopt door als het scherm dat erom vroeg verdwijnt. */
    fun signOutNow() {
        scope.launch { signOut() }
    }

    fun clearCacheNow() {
        scope.launch(Dispatchers.IO) { clearCache() }
    }

    private fun clearCache() {
        imageLoader.memoryCache?.clear()
        imageLoader.diskCache?.clear()
        openFile.clear()
    }
}
