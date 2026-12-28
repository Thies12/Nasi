package nl.nasi.app.data.document

internal const val MAX_ROWS = 2000
internal const val MAX_COLUMNS = 200

internal data class SheetCell(val text: String, val number: Boolean = false)

/** [number] is het rijnummer vanaf 1; [cells] op kolom vanaf 0. */
internal data class SheetRow(val number: Int, val cells: Map<Int, SheetCell>)

/** 0 wordt A, 26 wordt AA. */
internal fun columnName(index: Int): String {
    var rest = index
    var name = ""
    while (rest >= 0) {
        name = ('A' + rest % 26) + name
        rest = rest / 26 - 1
    }
    return name
}

/** Een tabblad als tabel met kolomletters en rijnummers. */
internal fun sheetHtml(name: String?, rows: List<SheetRow>, truncated: Boolean): String = buildString {
    append("<div class=\"paper wide\">")
    if (name != null) append("<h2>").append(escapeHtml(name)).append("</h2>")
    val columns = rows.maxOfOrNull { row -> (row.cells.keys.maxOrNull() ?: -1) + 1 } ?: 0
    if (columns == 0) {
        append("<p class=\"notice\">Dit blad is leeg.</p>")
    } else {
        append("<table><tr><th></th>")
        for (column in 0 until columns) append("<th>").append(columnName(column)).append("</th>")
        append("</tr>")
        rows.forEach { row ->
            append("<tr><th>").append(row.number).append("</th>")
            for (column in 0 until columns) {
                val cell = row.cells[column]
                append(if (cell?.number == true) "<td class=\"number\">" else "<td>")
                if (cell != null) append(escapeHtml(cell.text))
                append("</td>")
            }
            append("</tr>")
        }
        append("</table>")
    }
    if (truncated) append("<p class=\"notice\">Alleen de eerste $MAX_ROWS rijen worden getoond.</p>")
    append("</div>")
}
