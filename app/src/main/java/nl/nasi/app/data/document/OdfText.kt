package nl.nasi.app.data.document

import org.w3c.dom.Element
import org.w3c.dom.Node

/** Zet de tekst van OpenDocument (alinea's, lijsten, tabellen, plaatjes) om; ook voor dia's. */
internal class OdfText(private val zip: ZipPackage, private val styles: OdfStyles) {

    fun blocks(parent: Element, listStyle: String? = null): String = parent.children().joinToString("") { element ->
        when (element.tag) {
            "h" -> paragraph(element, "h${(element.int("outline-level") ?: 1).coerceIn(1, 6)}")
            "p" -> paragraph(element, "p")
            "list" -> list(element, element.attr("style-name") ?: listStyle)
            "table" -> table(element)
            "frame" -> frame(element)
            "section", "text-box", "index-body", "table-of-content" -> blocks(element, listStyle)
            else -> ""
        }
    }

    private fun paragraph(element: Element, tag: String): String {
        val name = element.attr("style-name")
        val css = styles.alignCss(name) + styles.textCss("paragraph", name)
        val style = if (css.isEmpty()) "" else " style=\"$css\""
        return "<$tag$style>${inline(element)}</$tag>"
    }

    private fun inline(parent: Element): String {
        val out = StringBuilder()
        var node = parent.firstChild
        while (node != null) {
            if (node.nodeType == Node.TEXT_NODE || node.nodeType == Node.CDATA_SECTION_NODE) {
                out.append(escapeHtml(node.nodeValue.orEmpty()))
            } else if (node is Element) {
                out.append(inlineElement(node))
            }
            node = node.nextSibling
        }
        return out.toString()
    }

    private fun inlineElement(element: Element): String = when (element.tag) {
        "span" -> {
            val css = styles.textCss("text", element.attr("style-name"))
            if (css.isEmpty()) inline(element) else "<span style=\"$css\">${inline(element)}</span>"
        }
        "s" -> "&nbsp;".repeat((element.int("c") ?: 1).coerceIn(1, 100))
        "tab" -> "&emsp;"
        "line-break" -> "<br>"
        "frame" -> frame(element)
        "note", "annotation" -> ""
        else -> inline(element)
    }

    private fun list(list: Element, style: String?): String {
        val tag = if (styles.isNumbered(style)) "ol" else "ul"
        val items = list.children().filter { it.tag == "list-item" || it.tag == "list-header" }
        return "<$tag>" + items.joinToString("") { "<li>${blocks(it, style)}</li>" } + "</$tag>"
    }

    fun table(table: Element): String = "<table>" + tableRows(table).joinToString("") { row ->
        "<tr>" + row.children("table-cell").joinToString("") { cell ->
            val span = cell.int("number-columns-spanned")?.coerceIn(1, 100) ?: 1
            val attribute = if (span > 1) " colspan=\"$span\"" else ""
            "<td$attribute>${blocks(cell)}</td>"
        } + "</tr>"
    } + "</table>"

    fun frame(frame: Element): String {
        val image = frame.child("image")
        if (image != null) {
            val source = image.attr("href")?.let { zip.image(it.removePrefix("./")) }
                ?: return "<span class=\"notice\">[afbeelding]</span>"
            return "<img alt=\"Afbeelding\" src=\"$source\">"
        }
        return frame.children().joinToString("") {
            when (it.tag) {
                "text-box" -> blocks(it)
                "table" -> table(it)
                else -> ""
            }
        }
    }
}

/** Rijen, ook die in kopregels en groepen zitten. */
internal fun tableRows(table: Element): List<Element> = table.children().flatMap {
    when (it.tag) {
        "table-row" -> listOf(it)
        "table-header-rows", "table-row-group", "table-rows" -> tableRows(it)
        else -> emptyList()
    }
}
