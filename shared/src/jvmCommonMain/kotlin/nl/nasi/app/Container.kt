package nl.nasi.app

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import nl.nasi.app.data.index.TagIndexer
import nl.nasi.app.data.library.Library
import nl.nasi.app.data.media.CoverPreviews
import nl.nasi.app.data.media.NasImages
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.settings.KindStore
import nl.nasi.app.data.settings.ProgressStore
import nl.nasi.app.data.settings.UiPrefs
import nl.nasi.app.data.transfer.Transfer

/** Wat de schermen van de rest van de app nodig hebben; telefoon en Windows vullen dit elk zelf in. */
interface Container {
    val account: StateFlow<NasAccount?>
    /** De schakelaar bovenaan: uit is je eigen map, aan de gezamenlijke. */
    val showShared: MutableStateFlow<Boolean>
    val library: StateFlow<Library>
    val mediaIndex: MediaIndexer
    val progressStore: ProgressStore
    val uiPrefs: UiPrefs
    val kinds: KindStore
    val tags: TagIndexer
    val images: NasImages
    val coverPreviews: CoverPreviews
    val transferManager: Transfers

    /** Het nummer dat op dit apparaat klaarstaat. */
    val playingHere: StateFlow<NasPath?>
    /** Wat nu speelt, op de tv of hier. */
    val playing: Flow<NasPath?>

    /** Of dit apparaat een fotoback-up heeft. */
    val hasBackup: Boolean

    /** Of na het instellen nog om meldingen gevraagd wordt. */
    val asksNotifications: Boolean

    /** Of de instelhulp op dit apparaat een pincode laat kiezen. */
    val asksPin: Boolean

    fun requireClient(): NasClient

    /** Waar als deze versie op deze NAS alleen mag kijken. */
    fun isReadOnly(account: NasAccount): Boolean

    suspend fun signIn(account: NasAccount)
    fun signOutNow()
    fun clearCacheNow()
}

/** Downloads en uploads. */
interface Transfers {
    val transfers: Flow<List<Transfer>>
    fun enqueueDownloads(entries: List<NasEntry>)
    fun cancel(id: String)
    fun retry(id: String)
    fun clearFinished()
}
