package nl.nasi.app.data.index

import java.io.File
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Schrijft eerst een kladbestand en wisselt dat in één keer om, zodat nooit een half bestand overblijft. */
internal fun writeAtomically(target: File, write: (OutputStream) -> Unit) {
    target.parentFile?.mkdirs()
    val draft = File(target.parentFile, "${target.name}.tmp")
    draft.outputStream().buffered().use(write)
    Files.move(draft.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
}

internal fun writeAtomically(target: File, text: String) =
    writeAtomically(target) { it.write(text.toByteArray()) }
