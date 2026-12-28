package nl.nasi.app.data.document

import org.w3c.dom.Element
import org.w3c.dom.Node

/** Kleine hulpjes om door xml te lopen, op de naam zonder voorvoegsel. */

internal val Node.tag: String get() = localName ?: nodeName.substringAfter(':')

internal fun Element.children(): List<Element> {
    val found = ArrayList<Element>()
    var node = firstChild
    while (node != null) {
        if (node is Element) found.add(node)
        node = node.nextSibling
    }
    return found
}

internal fun Element.children(name: String): List<Element> = children().filter { it.tag == name }

internal fun Element.child(name: String): Element? = children().firstOrNull { it.tag == name }

/** Volgt een rij namen naar beneden, bijvoorbeeld path("pPr", "jc"). */
internal fun Element.path(vararg names: String): Element? =
    names.fold(this as Element?) { element, name -> element?.child(name) }

/** Het eerste onderdeel met deze naam, hoe diep ook. */
internal fun Element.find(name: String): Element? {
    for (child in children()) {
        if (child.tag == name) return child
        child.find(name)?.let { return it }
    }
    return null
}

/** Kenmerk op naam; zonder voorvoegsel gaat voor (p:sldId heeft zowel id als r:id). */
internal fun Element.attr(name: String): String? {
    val all = attributes
    var prefixed: String? = null
    for (index in 0 until all.length) {
        val attribute = all.item(index)
        if (attribute.tag != name) continue
        if (':' !in attribute.nodeName) return attribute.nodeValue
        prefixed = attribute.nodeValue
    }
    return prefixed
}

/** Verwijzing naar een ander onderdeel (r:id, r:embed). */
internal fun Element.relation(name: String = "id"): String? {
    val all = attributes
    for (index in 0 until all.length) {
        val attribute = all.item(index)
        if (attribute.tag == name && attribute.namespaceURI?.contains("relationships") == true) return attribute.nodeValue
    }
    return null
}

internal fun Element.int(name: String): Int? = attr(name)?.toIntOrNull()

internal fun Element.long(name: String): Long? = attr(name)?.toLongOrNull()

/** Een verwijzing uit een .rels-bestand. [target] is de volledige naam in de zip. */
internal data class Relation(val id: String, val type: String, val target: String)

/** De verwijzingen van een onderdeel, bijvoorbeeld van "ppt/slides/slide1.xml". */
internal fun ZipPackage.relations(part: String): List<Relation> {
    val folder = part.substringBeforeLast('/', "")
    val file = part.substringAfterLast('/')
    val name = (if (folder.isEmpty()) "" else "$folder/") + "_rels/$file.rels"
    val root = xml(name) ?: return emptyList()
    return root.children("Relationship").filter { it.attr("TargetMode") != "External" }.map {
        Relation(it.attr("Id").orEmpty(), it.attr("Type").orEmpty(), resolvePart(folder, it.attr("Target").orEmpty()))
    }
}

internal fun resolvePart(folder: String, target: String): String {
    if (target.startsWith("/")) return target.removePrefix("/")
    val parts = ArrayList(folder.split('/').filter { it.isNotEmpty() })
    target.split('/').forEach {
        when (it) {
            ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
            ".", "" -> Unit
            else -> parts.add(it)
        }
    }
    return parts.joinToString("/")
}
