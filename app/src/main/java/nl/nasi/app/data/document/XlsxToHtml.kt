package nl.nasi.app.data.document

import org.w3c.dom.Element
import java.math.BigDecimal
import java.math.MathContext
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DUTCH_SYMBOLS = DecimalFormatSymbols(Locale.forLanguageTag("nl-NL"))
private val BUILT_IN = mapOf(
    1 to "0", 2 to "0.00", 3 to "#,##0", 4 to "#,##0.00", 9 to "0%", 10 to "0.00%",
    14 to "d-m-yyyy", 15 to "d-mmm-yy", 16 to "d-mmm", 17 to "mmm-yy", 18 to "h:mm", 19 to "h:mm:ss",
    20 to "h:mm", 21 to "h:mm:ss", 22 to "d-m-yyyy h:mm", 44 to "€ #,##0.00", 45 to "mm:ss", 46 to "h:mm:ss", 47 to "mm:ss",
)

private class Book(val shared: List<String>, val formats: List<String?>, val date1904: Boolean)

internal fun xlsxBody(zip: ZipPackage): String {
    val workbook = zip.requireXml("xl/workbook.xml")
    val relations = zip.relations("xl/workbook.xml").associateBy { it.id }
    val date1904 = workbook.child("workbookPr")?.attr("date1904") in listOf("1", "true")
    val book = Book(sharedStrings(zip), cellFormats(zip), date1904)
    val sheets = workbook.child("sheets")?.children("sheet").orEmpty()
    return sheets.joinToString("") { sheet ->
        val part = relations[sheet.relation()]?.target
        val root = part?.let(zip::xml)
        if (root == null) "" else sheet(sheet.attr("name").orEmpty(), root, book)
    }
}

/** Alle tekst van een si of is, ook in stukjes; de uitspraakhulp (rPh) niet. */
private fun richText(element: Element): String = element.children().joinToString("") {
    when (it.tag) {
        "t" -> it.textContent
        "r" -> it.child("t")?.textContent.orEmpty()
        else -> ""
    }
}

private fun sharedStrings(zip: ZipPackage): List<String> =
    zip.xml("xl/sharedStrings.xml")?.children("si")?.map(::richText).orEmpty()

/** Per celstijl de getalopmaak. */
private fun cellFormats(zip: ZipPackage): List<String?> {
    val styles = zip.xml("xl/styles.xml") ?: return emptyList()
    val custom = styles.child("numFmts")?.children("numFmt").orEmpty()
        .associate { it.int("numFmtId") to it.attr("formatCode") }
    return styles.child("cellXfs")?.children("xf").orEmpty().map {
        val id = it.int("numFmtId") ?: 0
        custom[id] ?: BUILT_IN[id]
    }
}

private fun sheet(name: String, root: Element, book: Book): String {
    val rows = ArrayList<SheetRow>()
    var truncated = false
    var number = 0
    for (row in root.child("sheetData")?.children("row").orEmpty()) {
        number = row.int("r") ?: (number + 1)
        if (rows.size >= MAX_ROWS) {
            truncated = true
            break
        }
        val cells = HashMap<Int, SheetCell>()
        var column = -1
        for (cell in row.children("c")) {
            column = columnIndex(cell.attr("r")) ?: (column + 1)
            if (column >= MAX_COLUMNS) break
            cellValue(cell, book)?.let { cells[column] = it }
        }
        if (cells.isNotEmpty()) rows.add(SheetRow(number, cells))
    }
    return sheetHtml(name, rows, truncated)
}

/** "C12" geeft 2. */
private fun columnIndex(reference: String?): Int? {
    val letters = reference?.takeWhile { it in 'A'..'Z' }.orEmpty()
    if (letters.isEmpty() || letters.length > 3) return null
    return letters.fold(0) { sum, letter -> sum * 26 + (letter - 'A' + 1) } - 1
}

private fun cellValue(cell: Element, book: Book): SheetCell? {
    val type = cell.attr("t")
    if (type == "inlineStr") return cell.child("is")?.let { SheetCell(richText(it)) }
    val value = cell.child("v")?.textContent ?: return null
    return when (type) {
        "s" -> book.shared.getOrNull(value.trim().toIntOrNull() ?: -1)?.let { SheetCell(it) }
        "b" -> SheetCell(if (value == "1") "WAAR" else "ONWAAR")
        "str", "e", "d" -> SheetCell(value)
        else -> {
            val format = book.formats.getOrNull(cell.int("s") ?: 0)
            SheetCell(formatNumber(value, format, book.date1904), number = true)
        }
    }
}

private fun formatNumber(raw: String, format: String?, date1904: Boolean): String {
    val value = raw.trim().toDoubleOrNull() ?: return raw
    if (!value.isFinite()) return raw
    // Zonder tekst tussen aanhalingstekens en [kleur] blijven alleen de opmaaktekens over.
    val codes = format?.substringBefore(';')?.replace(Regex("\"[^\"]*\"|\\[[^\\]]*]|\\\\."), "")?.lowercase().orEmpty()
    if (codes.any { it in "ydhs" } || codes.contains("mm")) return formatDateTime(value, codes, date1904) ?: raw
    val percent = '%' in codes
    if ('0' !in codes && '#' !in codes) {
        return BigDecimal(value).round(MathContext(10)).stripTrailingZeros().toPlainString().replace('.', ',')
    }
    val decimals = codes.substringAfter('.', "").takeWhile { it == '0' || it == '#' }.length.coerceAtMost(10)
    val pattern = (if (codes.contains("#,#")) "#,##0" else "0") + if (decimals > 0) "." + "0".repeat(decimals) else ""
    val text = DecimalFormat(pattern, DUTCH_SYMBOLS).format(if (percent) value * 100 else value)
    return when {
        percent -> "$text%"
        '€' in format.orEmpty() -> "€ $text"
        else -> text
    }
}

/** Excel telt dagen; de breuk is de tijd. */
private fun formatDateTime(value: Double, codes: String, date1904: Boolean): String? {
    if (value < 0 || value > 2_958_465) return null
    val start = if (date1904) LocalDateTime.of(1904, 1, 1, 0, 0) else LocalDateTime.of(1899, 12, 30, 0, 0)
    val moment = start.plusSeconds(Math.round(value * 86_400))
    val date = 'y' in codes || 'd' in codes
    val time = 'h' in codes || 's' in codes
    val pattern = when {
        date && time -> "dd-MM-yyyy HH:mm"
        time -> if ('h' in codes) "HH:mm" else "mm:ss"
        else -> "dd-MM-yyyy"
    }
    return DateTimeFormatter.ofPattern(pattern).format(moment)
}
