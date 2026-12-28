package nl.nasi.app.data.backup

import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.nas.NasTrash
import java.util.Calendar
import java.util.GregorianCalendar

/** "Foto's/Telefoon" in de eigen map. */
fun backupRoot(share: String): NasPath = NasPath(share).child("Foto's").child("Telefoon")

/** De map van de maand waarin de foto gemaakt is: JJJJ/MM. */
fun monthFolder(share: String, taken: Long): NasPath {
    val date = GregorianCalendar().apply { timeInMillis = taken }
    return backupRoot(share)
        .child("%04d".format(date.get(Calendar.YEAR)))
        .child("%02d".format(date.get(Calendar.MONTH) + 1))
}

/** Waar [path] in de prullenbak komt: met dezelfde submappen als nu. */
fun trashPlace(path: NasPath): NasPath {
    val root = backupRoot(path.share)
    val relative = path.path.removePrefix(root.path + "/")
    return relative.split('/').fold(root.child(NasTrash.FOLDER)) { folder, part -> folder.child(part) }
}
