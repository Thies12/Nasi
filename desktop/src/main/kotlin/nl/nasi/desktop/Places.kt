package nl.nasi.desktop

import com.sun.jna.platform.win32.KnownFolders
import com.sun.jna.platform.win32.Shell32Util
import java.io.File

/** Waar Nasi op deze computer dingen neerzet. */
object Places {
    /** Alleen als geïnstalleerde uitgave; vanuit Gradle nooit. */
    val isRelease: Boolean =
        System.getProperty("jpackage.app-path") != null && System.getProperty("nasi.release") == "true"

    /** %LOCALAPPDATA%\Nasi; een testversie mag met -Dnasi.data ergens anders heen. */
    val data: File = System.getProperty("nasi.data")?.takeUnless { isRelease }?.let(::File)
        ?: File(System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"), "Nasi")

    val cache get() = File(data, "cache")

    /** Bestanden die even in een ander programma geopend zijn. */
    val opened get() = File(data, "open")

    val downloads: File
        get() = File(Shell32Util.getKnownFolderPath(KnownFolders.FOLDERID_Downloads), "Nasi")
}
