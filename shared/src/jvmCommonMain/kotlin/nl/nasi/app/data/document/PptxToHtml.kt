package nl.nasi.app.data.document

import org.w3c.dom.Element

private const val PRESENTATION = "ppt/presentation.xml"
private const val MAX_SLIDES = 200

/** Een dia, layout of master. */
private class Sheet(val root: Element, val relations: List<Relation>) {
    val tree: Element? = root.path("cSld", "spTree")

    /** Alle vormen die een plek voor iets zijn (titel, tekst, plaatje). */
    val placeholders: List<Element> = tree?.children().orEmpty().filter { placeholder(it) != null }
}

private class Deck(val zip: ZipPackage, val width: Double, val height: Double) {
    private val sheets = HashMap<String, Sheet?>()

    fun sheet(part: String?): Sheet? {
        if (part == null) return null
        return sheets.getOrPut(part) { zip.xml(part)?.let { Sheet(it, zip.relations(part)) } }
    }

    fun linked(sheet: Sheet?, type: String): String? = sheet?.relations?.firstOrNull { it.type.endsWith("/$type") }?.target
}

/** Alles wat bij het tekenen van een dia hoort. */
private class Slide(val deck: Deck, val own: Sheet, val layout: Sheet?, val master: Sheet?, val theme: PptxTheme)

internal fun pptxBody(zip: ZipPackage): String {
    val presentation = zip.requireXml(PRESENTATION)
    val size = presentation.child("sldSz")
    val width = (size?.long("cx") ?: 9_144_000L).coerceAtLeast(1).toDouble()
    val height = (size?.long("cy") ?: 6_858_000L).coerceAtLeast(1).toDouble()
    val deck = Deck(zip, width, height)
    val relations = zip.relations(PRESENTATION).associateBy { it.id }
    val parts = presentation.child("sldIdLst")?.children("sldId").orEmpty().mapNotNull { relations[it.relation()]?.target }
    val themes = HashMap<String?, PptxTheme>()
    val slides = parts.take(MAX_SLIDES).mapIndexed { index, part ->
        val own = deck.sheet(part) ?: return@mapIndexed ""
        val layout = deck.sheet(deck.linked(own, "slideLayout"))
        val master = deck.sheet(deck.linked(layout, "slideMaster"))
        val themePart = deck.linked(master, "theme")
        val theme = themes.getOrPut(themePart) { PptxTheme(themePart?.let(zip::xml)) }
        val slide = Slide(deck, own, layout, master, theme)
        slideHtml(index + 1, parts.size, width, height, background(slide), content(slide))
    }.joinToString("")
    val notice = if (parts.size > MAX_SLIDES) "<p class=\"count\">Alleen de eerste $MAX_SLIDES dia's worden getoond.</p>" else ""
    return slides + notice
}

private fun background(slide: Slide): String {
    for (sheet in listOfNotNull(slide.own, slide.layout, slide.master)) {
        val bg = sheet.root.path("cSld", "bg") ?: continue
        val properties = bg.child("bgPr")
        val color = slide.theme.color(properties?.child("solidFill"))
            ?: slide.theme.color(properties?.child("gradFill")?.child("gsLst")?.child("gs"))
            ?: slide.theme.color(bg.child("bgRef"))
        return color ?: "#ffffff"
    }
    return "#ffffff"
}

/** Eerst de versiering van master en layout, dan de dia zelf. */
private fun content(slide: Slide): String {
    val out = StringBuilder()
    val showMaster = slide.own.root.attr("showMasterSp") != "0"
    val showFromMaster = showMaster && slide.layout?.root?.attr("showMasterSp") != "0"
    listOfNotNull(slide.master.takeIf { showFromMaster }, slide.layout.takeIf { showMaster }).forEach { sheet ->
        sheet.tree?.children()?.filter { placeholder(it) == null }?.forEach { out.append(shape(slide, sheet, it, null)) }
    }
    slide.own.tree?.children()?.forEach { out.append(shape(slide, slide.own, it, null)) }
    return out.toString()
}

private fun placeholder(shape: Element): Element? =
    shape.children().firstOrNull { it.tag.startsWith("nv") }?.path("nvPr", "ph")

/** Titel en middentitel horen bij elkaar, net als de gewone tekstvlakken. */
private fun family(type: String?): String = when (type) {
    "title", "ctrTitle" -> "title"
    null, "body", "obj", "subTitle" -> "body"
    else -> type
}

private fun match(sheet: Sheet?, wanted: Element): Element? {
    val candidates = sheet?.placeholders ?: return null
    val index = wanted.attr("idx")
    if (index != null) candidates.firstOrNull { placeholder(it)?.attr("idx") == index }?.let { return it }
    return candidates.firstOrNull { family(placeholder(it)?.attr("type")) == family(wanted.attr("type")) }
}

/** Zet de maten van een groep om naar maten op de dia. */
private class Group(val x: Double, val y: Double, val scaleX: Double, val scaleY: Double) {
    fun apply(frame: Frame) = Frame(x + frame.x * scaleX, y + frame.y * scaleY, frame.width * scaleX, frame.height * scaleY)
}

private fun frameOf(transform: Element?): Frame? {
    val off = transform?.child("off") ?: return null
    val ext = transform.child("ext") ?: return null
    return Frame(
        off.long("x")?.toDouble() ?: return null,
        off.long("y")?.toDouble() ?: return null,
        ext.long("cx")?.toDouble() ?: return null,
        ext.long("cy")?.toDouble() ?: return null,
    )
}

private fun shape(slide: Slide, sheet: Sheet, element: Element, group: Group?, depth: Int = 0): String {
    if (element.tag == "grpSp") return groupShapes(slide, sheet, element, group, depth)
    if (element.tag == "AlternateContent") {
        val inner = element.child("Fallback") ?: element.child("Choice") ?: return ""
        return inner.children().joinToString("") { shape(slide, sheet, it, group, depth) }
    }
    val wanted = placeholder(element)
    val fromLayout = wanted?.let { match(slide.layout, it) }
    val fromMaster = wanted?.let { match(slide.master, it) }
    val own = frameOf(element.path("spPr", "xfrm") ?: element.child("xfrm"))
    var frame = own ?: frameOf(fromLayout?.path("spPr", "xfrm")) ?: frameOf(fromMaster?.path("spPr", "xfrm")) ?: return ""
    if (own != null && group != null) frame = group.apply(own)
    val deck = slide.deck
    return when (element.tag) {
        "pic" -> {
            val id = element.path("blipFill", "blip")?.relation("embed")
            val source = sheet.relations.firstOrNull { it.id == id }?.target?.let(deck.zip::image)
            val content = if (source == null) "<span class=\"notice\">[afbeelding]</span>" else "<img alt=\"Afbeelding\" src=\"$source\">"
            boxHtml(frame, deck.width, deck.height, "", content)
        }
        "graphicFrame" -> {
            val table = element.find("tbl") ?: return boxHtml(frame, deck.width, deck.height, "", "<span class=\"notice\">[grafiek]</span>")
            boxHtml(frame, deck.width, deck.height, "", table(slide, table))
        }
        "sp", "cxnSp" -> textShape(slide, element, frame, wanted, listOfNotNull(fromLayout, fromMaster))
        else -> ""
    }
}

private fun groupShapes(slide: Slide, sheet: Sheet, element: Element, parent: Group?, depth: Int): String {
    if (depth > 8) return ""
    val transform = element.path("grpSpPr", "xfrm")
    var frame = frameOf(transform)
    val childOff = transform?.child("chOff")
    val childExt = transform?.child("chExt")
    var group = parent
    if (frame != null && childOff != null && childExt != null) {
        if (parent != null) frame = parent.apply(frame)
        val scaleX = frame.width / (childExt.long("cx")?.takeIf { it > 0 }?.toDouble() ?: frame.width.coerceAtLeast(1.0))
        val scaleY = frame.height / (childExt.long("cy")?.takeIf { it > 0 }?.toDouble() ?: frame.height.coerceAtLeast(1.0))
        group = Group(
            frame.x - (childOff.long("x") ?: 0L) * scaleX,
            frame.y - (childOff.long("y") ?: 0L) * scaleY,
            scaleX,
            scaleY,
        )
    }
    return element.children().joinToString("") { shape(slide, sheet, it, group, depth + 1) }
}

private fun textShape(slide: Slide, element: Element, frame: Frame, wanted: Element?, bases: List<Element>): String {
    val deck = slide.deck
    val properties = element.child("spPr")
    val chain = listOfNotNull(properties) + bases.mapNotNull { it.child("spPr") }
    val css = StringBuilder()
    val noFill = properties?.child("noFill") != null
    val fill = chain.firstNotNullOfOrNull { slide.theme.color(it.child("solidFill")) }
        ?: slide.theme.color(element.path("style", "fillRef"))
    if (!noFill && fill != null) css.append("background:").append(fill).append(';')
    val line = properties?.child("ln")
    val lineColor = slide.theme.color(line?.child("solidFill"))
        ?: if (line?.child("noFill") == null) slide.theme.color(element.path("style", "lnRef")) else null
    if (lineColor != null) {
        val thickness = slideSize((line?.long("w") ?: 9_525L) / deck.width)
        css.append("border:").append(thickness).append(" solid ").append(lineColor).append(';')
    }
    when (properties?.child("prstGeom")?.attr("prst")) {
        "ellipse" -> css.append("border-radius:50%;")
        "roundRect" -> css.append("border-radius:").append(slideSize(frame.height.coerceAtMost(frame.width) * 0.16 / deck.width)).append(';')
    }
    val body = element.child("txBody")
    var content = ""
    if (body != null && body.textContent.isNotBlank()) {
        val anchor = (listOf(element) + bases).firstNotNullOfOrNull { it.path("txBody", "bodyPr")?.attr("anchor") }
        css.append(
            when (anchor) {
                "ctr" -> "justify-content:center;"
                "b" -> "justify-content:flex-end;"
                else -> ""
            },
        )
        css.append("padding:").append(slideSize(45_720 / deck.width)).append(' ').append(slideSize(91_440 / deck.width)).append(';')
        // Tekst op een gekleurde vorm krijgt de lettertypekleur van de vormstijl.
        val color = slide.theme.color(element.path("style", "fontRef")) ?: cssColor(slide.theme.scheme("tx1"))
        if (color != null) css.append("color:").append(color).append(';')
        val kind = wanted?.let { family(it.attr("type")) }
        val masterStyle = slide.master?.root?.path(
            "txStyles",
            when (kind) {
                "title" -> "titleStyle"
                "body" -> "bodyStyle"
                else -> "otherStyle"
            },
        )
        val inherited = (listOf(element) + bases).mapNotNull { it.path("txBody", "lstStyle") } + listOfNotNull(masterStyle)
        val bullets = kind == "body" && wanted?.attr("type") != "subTitle"
        content = PptxText(slide.theme, deck.width, inherited, bullets).html(body)
    }
    if (content.isEmpty() && css.isEmpty()) return ""
    return boxHtml(frame, deck.width, deck.height, css.toString(), content)
}

private fun table(slide: Slide, table: Element): String {
    val text = PptxText(slide.theme, slide.deck.width, emptyList(), bullets = false)
    return "<table>" + table.children("tr").joinToString("") { row ->
        "<tr>" + row.children("tc").filter { it.attr("hMerge") == null && it.attr("vMerge") == null }.joinToString("") { cell ->
            val span = cell.int("gridSpan")?.coerceIn(1, 100) ?: 1
            val attribute = if (span > 1) " colspan=\"$span\"" else ""
            val fill = slide.theme.color(cell.path("tcPr", "solidFill"))
            val style = if (fill == null) "" else " style=\"background:$fill\""
            "<td$attribute$style>${cell.child("txBody")?.let(text::html).orEmpty()}</td>"
        } + "</tr>"
    } + "</table>"
}
