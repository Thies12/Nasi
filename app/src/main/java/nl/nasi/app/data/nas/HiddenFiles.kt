package nl.nasi.app.data.nas

/** Bestanden die de app nooit toont. */
internal object HiddenFiles {
    private const val HIDDEN = 0x2L
    private const val SYSTEM = 0x4L

    fun isHidden(name: String, attributes: Long): Boolean =
        name.startsWith(".") || name.startsWith("@") || name.startsWith("#") ||
            name.equals("Thumbs.db", ignoreCase = true) ||
            name.equals("desktop.ini", ignoreCase = true) ||
            attributes and (HIDDEN or SYSTEM) != 0L
}
