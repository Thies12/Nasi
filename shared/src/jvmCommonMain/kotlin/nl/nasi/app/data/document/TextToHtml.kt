package nl.nasi.app.data.document

import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

private const val MAX_TEXT = 2 * 1024 * 1024
private const val CUT_NOTICE = "<p class=\"notice\">Alleen het begin wordt getoond; het bestand is groter dan 2 MB.</p>"

private class Text(val value: String, val cut: Boolean)

internal fun textBody(file: File): String {
    val text = read(file)
    return "<div class=\"paper\"><pre>" + escapeHtml(text.value) + "</pre>" + (if (text.cut) CUT_NOTICE else "") + "</div>"
}

internal fun csvBody(file: File): String {
    val text = read(file)
    val rows = parseCsv(text.value, separatorOf(text.value), MAX_ROWS + 1)
    val sheet = rows.take(MAX_ROWS).mapIndexed { index, row ->
        SheetRow(index + 1, row.take(MAX_COLUMNS).mapIndexed { column, value -> column to SheetCell(value) }.toMap())
    }
    return sheetHtml(null, sheet, rows.size > MAX_ROWS) + (if (text.cut) CUT_NOTICE else "")
}

/** UTF-8, en anders Windows-1252 zoals oude Windows-bestanden. */
private fun read(file: File): Text {
    val buffer = ByteArray(MAX_TEXT)
    var length = 0
    file.inputStream().use { input ->
        while (length < buffer.size) {
            val read = input.read(buffer, length, buffer.size - length)
            if (read < 0) break
            length += read
        }
    }
    val cut = file.length() > length
    return Text(decode(buffer.copyOf(length), cut).removePrefix("\uFEFF"), cut)
}

private fun decode(bytes: ByteArray, cut: Boolean): String {
    if (bytes.size > 1 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) return String(bytes, Charsets.UTF_16)
    if (bytes.size > 1 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) return String(bytes, Charsets.UTF_16)
    var end = bytes.size
    if (cut) {
        // Niet midden in een teken stoppen.
        while (end > 0 && bytes[end - 1].toInt() and 0xC0 == 0x80) end--
        if (end > 0 && bytes[end - 1].toInt() and 0xC0 == 0xC0) end--
    }
    return try {
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes, 0, end)).toString()
    } catch (_: CharacterCodingException) {
        String(bytes, Charset.forName("windows-1252"))
    }
}

private fun separatorOf(text: String): Char {
    val first = text.lineSequence().firstOrNull().orEmpty()
    return listOf(';', ',', '\t').maxBy { separator -> first.count { it == separator } }
}

private fun parseCsv(text: String, separator: Char, maxRows: Int): List<List<String>> {
    val rows = ArrayList<List<String>>()
    var row = ArrayList<String>()
    val field = StringBuilder()
    var quoted = false
    var index = 0
    while (index < text.length && rows.size < maxRows) {
        val char = text[index]
        when {
            quoted && char == '"' && text.getOrNull(index + 1) == '"' -> {
                field.append('"')
                index++
            }
            char == '"' && (quoted || field.isEmpty()) -> quoted = !quoted
            quoted -> field.append(char)
            char == separator -> {
                row.add(field.toString())
                field.clear()
            }
            char == '\n' -> {
                row.add(field.toString())
                field.clear()
                rows.add(row)
                row = ArrayList()
            }
            char != '\r' -> field.append(char)
        }
        index++
    }
    if (rows.size < maxRows && (field.isNotEmpty() || row.isNotEmpty())) {
        row.add(field.toString())
        rows.add(row)
    }
    return rows
}
