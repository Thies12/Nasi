package nl.nasi.app.data.nas

import com.hierynomus.smbj.session.Session
import com.hierynomus.smbj.share.DiskShare

/** Houdt één verbinding open, maakt hem pas als het nodig is en herstelt hem als hij kapot is. */
internal class SmbSessionHolder(private val account: NasAccount) {
    private var link: SmbLink? = null
    private var closed = false

    @Synchronized
    private fun current(): SmbLink {
        if (closed) throw NasException(NasException.Reason.OTHER, "Je bent niet ingelogd.")
        link?.let { if (it.isAlive) return it }
        link?.drop()
        link = null
        return SmbLink.open(account).also { link = it }
    }

    @Synchronized
    private fun discard(broken: SmbLink) {
        if (link !== broken) return
        link = null
        broken.drop()
    }

    /** Zie [SmbLink.serverId]; verbindt als dat nog niet gebeurd is. */
    fun serverId(): String? = current().serverId

    /** Voert [block] één keer uit. Nooit herhalen: geschikt voor schrijven. */
    fun <T> once(shareName: String, block: (DiskShare) -> T): T {
        val used = current()
        try {
            return block(used.share(shareName))
        } catch (error: Throwable) {
            val mapped = NasErrors.map(error)
            if (mapped.reason == NasException.Reason.INTERRUPTED) discard(used)
            throw mapped
        }
    }

    /** Als [once], maar probeert na een weggevallen verbinding nog één keer. Alleen voor lezen. */
    fun <T> retrying(shareName: String, block: (DiskShare) -> T): T = try {
        once(shareName, block)
    } catch (error: NasException) {
        if (error.reason != NasException.Reason.INTERRUPTED) throw error
        once(shareName, block)
    }

    /** Voor vragen die niet over één gedeelde map gaan. Sluit [block] niet de sessie. */
    fun <T> onSession(block: (Session) -> T): T = try {
        block(current().session)
    } catch (error: Throwable) {
        throw NasErrors.map(error)
    }

    /** Maakt de verbinding en logt in. */
    fun connect() {
        current()
    }

    @Synchronized
    fun close() {
        closed = true
        link?.logout()
        link = null
    }
}

/** smbj gebruikt backslashes. */
internal val NasPath.smbPath: String get() = path.replace('/', '\\')
