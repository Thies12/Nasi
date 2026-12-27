package nl.nasi.app.data.library

import nl.nasi.app.data.nas.NasEntry
import java.util.Calendar
import java.util.GregorianCalendar

private val STAMP = Regex(
    """(?<!\d)(20\d\d)[-_.]?(0[1-9]|1[0-2])[-_.]?(0[1-9]|[12]\d|3[01])(?:[-_ .T]?([01]\d|2[0-3])([0-5]\d)([0-5]\d))?(?!\d)""",
)
private val CAMERA = Regex(
    """^(VID|PXL|IMG|MOV|DSC|MVI|GOPR|GX)[-_ ]?\d{3,}|^20\d{6}[-_]\d{6}|^WhatsApp (Video|Image)""",
    RegexOption.IGNORE_CASE,
)

/** Of dit een naam is zoals een telefoon of camera die geeft. */
fun isCameraName(name: String): Boolean = CAMERA.containsMatchIn(name)

/** Het moment uit een naam als "IMG_20240312_101500.jpg", of null. */
fun dateFromName(name: String): Long? {
    val match = STAMP.find(name) ?: return null
    val (year, month, day, hour, minute, second) = match.destructured
    val calendar = GregorianCalendar(year.toInt(), month.toInt() - 1, day.toInt(), 12, 0)
    if (calendar.get(Calendar.DAY_OF_MONTH) != day.toInt()) return null
    if (hour.isNotEmpty()) {
        calendar.set(Calendar.HOUR_OF_DAY, hour.toInt())
        calendar.set(Calendar.MINUTE, minute.toInt())
        calendar.set(Calendar.SECOND, second.toInt())
    }
    return calendar.timeInMillis
}

/** Wanneer een foto of video gemaakt is: uit de naam als dat kan, anders de wijzigingsdatum. */
fun takenAt(entry: NasEntry): Long = dateFromName(entry.name) ?: entry.modified
