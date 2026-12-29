package nl.nasi.app.data.document

internal fun odtBody(zip: ZipPackage): String {
    val content = zip.requireXml("content.xml")
    val styles = OdfStyles(listOfNotNull(zip.xml("styles.xml"), content))
    val text = content.path("body", "text") ?: throw DocumentException("Dit document is leeg of beschadigd.")
    return "<div class=\"paper\">" + OdfText(zip, styles).blocks(text) + "</div>"
}
