package nl.nasi.app.data.document

import org.w3c.dom.Element

internal fun odsBody(zip: ZipPackage): String {
    val spreadsheet = zip.requireXml("content.xml").path("body", "spreadsheet")
        ?: throw DocumentException("Dit document is leeg of beschadigd.")
    return spreadsheet.children("table").joinToString("") { sheet(it) }
}

private fun sheet(table: Element): String {
    val rows = ArrayList<SheetRow>()
    var truncated = false
    var number = 1
    for (row in tableRows(table)) {
        val repeated = (row.int("number-rows-repeated") ?: 1).coerceIn(1, 1_100_000)
        val cells = rowCells(row)
        // Lege rijen worden vaak tot het einde van het blad herhaald; die alleen tellen.
        if (cells.isNotEmpty()) {
            for (step in 0 until repeated) {
                if (rows.size >= MAX_ROWS) {
                    truncated = true
                    break
                }
                rows.add(SheetRow(number + step, cells))
            }
        }
        if (truncated) break
        number += repeated
    }
    return sheetHtml(table.attr("name").orEmpty(), rows, truncated)
}

/** De getoonde tekst staat al opgemaakt in het bestand. */
private fun rowCells(row: Element): Map<Int, SheetCell> {
    val cells = HashMap<Int, SheetCell>()
    var column = 0
    for (cell in row.children()) {
        if (cell.tag != "table-cell" && cell.tag != "covered-table-cell") continue
        val repeated = (cell.int("number-columns-repeated") ?: 1).coerceIn(1, 20_000)
        val text = cell.children("p").joinToString("\n") { it.textContent }
        if (text.isNotEmpty()) {
            val number = cell.attr("value-type") in listOf("float", "percentage", "currency", "date", "time")
            for (step in 0 until repeated) {
                if (column + step >= MAX_COLUMNS) break
                cells[column + step] = SheetCell(text, number)
            }
        }
        column += repeated
        if (column >= MAX_COLUMNS) break
    }
    return cells
}
