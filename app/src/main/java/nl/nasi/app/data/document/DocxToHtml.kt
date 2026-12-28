package nl.nasi.app.data.document

import org.w3c.dom.Element

private const val DOCUMENT = "word/document.xml"

private class ParagraphStyle(val heading: Int?, val numbering: Element?)

private class ListItem(val level: Int, val ordered: Boolean)

private class Docx(
    val zip: ZipPackage,
    val relations: Map<String, Relation>,
    val styles: Map<String, ParagraphStyle>,
    /** numId en niveau naar "is genummerd". */
    val lists: Map<Pair<String, Int>, Boolean>,
)

internal fun docxBody(zip: ZipPackage): String {
    val body = zip.requireXml(DOCUMENT).child("body") ?: throw DocumentException("Dit document is leeg of beschadigd.")
    val docx = Docx(zip, zip.relations(DOCUMENT).associateBy { it.id }, paragraphStyles(zip), listKinds(zip))
    return "<div class=\"paper\">" + blocks(docx, body) + "</div>"
}

private fun paragraphStyles(zip: ZipPackage): Map<String, ParagraphStyle> {
    val styles = zip.xml("word/styles.xml")?.children("style").orEmpty()
    return styles.associate { style ->
        val id = style.attr("styleId").orEmpty()
        val name = style.child("name")?.attr("val").orEmpty().lowercase()
        val outline = style.path("pPr", "outlineLvl")?.int("val")
        val heading = when {
            name == "title" -> 1
            name.startsWith("heading ") -> name.removePrefix("heading ").toIntOrNull()
            outline != null && outline < 6 -> outline + 1
            else -> null
        }
        id to ParagraphStyle(heading?.coerceIn(1, 6), style.path("pPr", "numPr"))
    }
}

private fun listKinds(zip: ZipPackage): Map<Pair<String, Int>, Boolean> {
    val numbering = zip.xml("word/numbering.xml") ?: return emptyMap()
    val abstract = numbering.children("abstractNum").associate { list ->
        list.attr("abstractNumId") to list.children("lvl").associate {
            (it.int("ilvl") ?: 0) to (it.child("numFmt")?.attr("val") !in listOf("bullet", "none"))
        }
    }
    val result = HashMap<Pair<String, Int>, Boolean>()
    numbering.children("num").forEach { num ->
        val id = num.attr("numId") ?: return@forEach
        abstract[num.child("abstractNumId")?.attr("val")]?.forEach { (level, ordered) -> result[id to level] = ordered }
    }
    return result
}

/** Alinea's en tabellen onder elkaar; opeenvolgende lijstregels worden een (geneste) lijst. */
private fun blocks(docx: Docx, parent: Element): String {
    val out = StringBuilder()
    val open = ArrayList<String>()
    fun closeTo(depth: Int) {
        while (open.size > depth) out.append("</li></").append(open.removeAt(open.lastIndex)).append('>')
    }
    for (element in unwrap(parent)) {
        when (element.tag) {
            "p" -> {
                val style = docx.styles[element.path("pPr", "pStyle")?.attr("val")]
                val item = listItem(docx, element, style)
                if (item == null) {
                    closeTo(0)
                    out.append(paragraph(docx, element, style?.heading))
                } else {
                    val tag = if (item.ordered) "ol" else "ul"
                    closeTo(item.level + 1)
                    if (open.size == item.level + 1 && open.last() != tag) closeTo(item.level)
                    if (open.size == item.level + 1) out.append("</li><li>")
                    while (open.size < item.level + 1) {
                        out.append('<').append(tag).append("><li>")
                        open.add(tag)
                    }
                    out.append(paragraph(docx, element, null))
                }
            }
            "tbl" -> {
                closeTo(0)
                out.append(table(docx, element))
            }
        }
    }
    closeTo(0)
    return out.toString()
}

/** Kijkt door omhulsels zoals inhoudsbesturing en wijzigingen heen. */
private fun unwrap(parent: Element): List<Element> = parent.children().flatMap {
    when (it.tag) {
        "sdt" -> it.child("sdtContent")?.let(::unwrap).orEmpty()
        "customXml", "ins", "smartTag", "hyperlink", "fldSimple", "moveTo" -> unwrap(it)
        "AlternateContent" -> (it.child("Choice") ?: it.child("Fallback"))?.let(::unwrap).orEmpty()
        else -> listOf(it)
    }
}

private fun listItem(docx: Docx, paragraph: Element, style: ParagraphStyle?): ListItem? {
    val own = paragraph.path("pPr", "numPr")
    val id = own?.child("numId")?.attr("val") ?: style?.numbering?.child("numId")?.attr("val") ?: return null
    if (id == "0" || style?.heading != null) return null
    val level = (own?.child("ilvl")?.int("val") ?: style?.numbering?.child("ilvl")?.int("val") ?: 0).coerceIn(0, 8)
    return ListItem(level, docx.lists[id to level] ?: false)
}

private fun paragraph(docx: Docx, paragraph: Element, heading: Int?): String {
    val align = when (paragraph.path("pPr", "jc")?.attr("val")) {
        "center" -> "center"
        "right", "end" -> "right"
        "both" -> "justify"
        else -> null
    }
    val tag = if (heading == null) "p" else "h$heading"
    val style = if (align == null) "" else " style=\"text-align:$align\""
    val content = unwrap(paragraph).filter { it.tag == "r" }.joinToString("") { run(docx, it) }
    return "<$tag$style>$content</$tag>"
}

private fun isOn(properties: Element, name: String): Boolean {
    val element = properties.child(name) ?: return false
    return element.attr("val") !in listOf("0", "false", "none")
}

private fun run(docx: Docx, run: Element): String {
    val content = StringBuilder()
    for (part in unwrap(run)) {
        when (part.tag) {
            "t" -> content.append(escapeHtml(part.textContent))
            "tab" -> content.append("&emsp;")
            "br", "cr" -> content.append("<br>")
            "noBreakHyphen" -> content.append('-')
            "drawing", "pict", "object" -> content.append(picture(docx, part))
        }
    }
    val properties = run.child("rPr")
    if (content.isEmpty() || properties == null) return content.toString()
    val css = StringBuilder()
    if (isOn(properties, "b")) css.append("font-weight:bold;")
    if (isOn(properties, "i")) css.append("font-style:italic;")
    val lines = listOfNotNull("underline".takeIf { isOn(properties, "u") }, "line-through".takeIf { isOn(properties, "strike") })
    if (lines.isNotEmpty()) css.append("text-decoration:").append(lines.joinToString(" ")).append(';')
    cssColor(properties.child("color")?.attr("val"))?.let { css.append("color:").append(it).append(';') }
    when (properties.child("vertAlign")?.attr("val")) {
        "superscript" -> css.append("vertical-align:super;font-size:75%;")
        "subscript" -> css.append("vertical-align:sub;font-size:75%;")
    }
    return if (css.isEmpty()) content.toString() else "<span style=\"$css\">$content</span>"
}

private fun picture(docx: Docx, drawing: Element): String {
    val id = drawing.find("blip")?.relation("embed") ?: drawing.find("imagedata")?.relation() ?: return ""
    val source = docx.relations[id]?.target?.let(docx.zip::image) ?: return "<span class=\"notice\">[afbeelding]</span>"
    // 9525 EMU is een beeldpunt.
    val width = drawing.find("extent")?.long("cx")?.let { it / 9525 }
    val style = if (width == null) "" else " style=\"width:${width}px\""
    return "<img alt=\"Afbeelding\" src=\"$source\"$style>"
}

private fun table(docx: Docx, table: Element): String = buildString {
    append("<table>")
    for (row in unwrap(table).filter { it.tag == "tr" }) {
        append("<tr>")
        for (cell in unwrap(row).filter { it.tag == "tc" }) {
            val properties = cell.child("tcPr")
            append("<td")
            properties?.child("gridSpan")?.int("val")?.let { append(" colspan=\"").append(it.coerceIn(1, 100)).append('"') }
            cssColor(properties?.child("shd")?.attr("fill"))?.let { append(" style=\"background:").append(it).append('"') }
            append('>').append(blocks(docx, cell)).append("</td>")
        }
        append("</tr>")
    }
    append("</table>")
}
