package nl.nasi.app.data.nas

/** Ontbrekende mappen maken, van boven naar beneden. */
internal class NasFolders(private val session: SmbSessionHolder) {
    fun create(path: NasPath) {
        if (path.isRoot) return
        val parts = path.path.split('/')
        if (!parts.all { NasPath.isValidName(it) }) {
            throw NasException(NasException.Reason.OTHER, "Deze naam kan niet.")
        }
        parts.indices.forEach { make(NasPath(path.share, parts.take(it + 1).joinToString("/"))) }
    }

    private fun make(folder: NasPath) {
        if (session.retrying(folder.share) { it.folderExists(folder.smbPath) }) return
        try {
            session.once(folder.share) { it.mkdir(folder.smbPath) }
        } catch (error: NasException) {
            // Intussen door iemand anders gemaakt is ook goed.
            if (NasErrors.statusCode(error) != NasErrors.STATUS_NAME_COLLISION) throw error
            if (!session.retrying(folder.share) { it.folderExists(folder.smbPath) }) throw error
        }
    }
}
