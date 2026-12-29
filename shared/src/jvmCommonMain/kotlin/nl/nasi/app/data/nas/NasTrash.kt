package nl.nasi.app.data.nas

/** De prullenbak van Nasi. Alleen wat hierin staat mag echt verwijderd worden. */
object NasTrash {
    /** De punt vooraan zorgt dat de app de map niet toont. */
    const val FOLDER = ".nasi-prullenbak"

    /** Waar als [path] een bestand binnen een prullenbakmap is, zonder omwegen als "..". */
    fun contains(path: NasPath): Boolean {
        val parts = path.path.split('/')
        return parts.all { NasPath.isValidName(it) } && FOLDER in parts.dropLast(1)
    }
}
