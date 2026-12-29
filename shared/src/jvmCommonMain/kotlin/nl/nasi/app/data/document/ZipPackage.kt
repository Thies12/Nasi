package nl.nasi.app.data.document

import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.StringReader
import java.util.Base64
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

private const val MAX_PART = 16 * 1024 * 1024
private const val MAX_TOTAL = 64 * 1024 * 1024
private const val MAX_IMAGE = 4 * 1024 * 1024
private const val MAX_ALL_IMAGES = 8 * 1024 * 1024

private val IMAGE_TYPES = mapOf(
    "png" to "image/png", "jpg" to "image/jpeg", "jpeg" to "image/jpeg",
    "gif" to "image/gif", "webp" to "image/webp", "bmp" to "image/bmp",
)

/**
 * Een office-bestand is een zip met xml. Hier zitten de grenzen tegen zipbommen: per onderdeel
 * en in totaal wordt geteld wat er werkelijk uitgepakt wordt.
 */
class ZipPackage(file: File) : Closeable {
    private val zip = try {
        ZipFile(file)
    } catch (error: IOException) {
        throw DocumentException("Dit bestand is beschadigd of beveiligd met een wachtwoord.", error)
    }
    private var total = 0
    private var images = 0

    /** Het onderdeel als xml, of null als het er niet is. */
    fun xml(name: String): Element? {
        val bytes = bytes(name, MAX_PART) ?: throwIfPresent(name)
        return bytes?.let(::parseXml)
    }

    fun requireXml(name: String): Element =
        xml(name) ?: throw DocumentException("Dit bestand is beschadigd of niet van deze soort.")

    /** Een plaatje als data-adres, of null als het ontbreekt, te groot is of niet getoond kan worden. */
    fun image(name: String): String? {
        val type = IMAGE_TYPES[name.substringAfterLast('.', "").lowercase()] ?: return null
        if (images >= MAX_ALL_IMAGES) return null
        val bytes = bytes(name, MAX_IMAGE) ?: return null
        if (images + bytes.size > MAX_ALL_IMAGES) return null
        images += bytes.size
        return "data:$type;base64," + Base64.getEncoder().encodeToString(bytes)
    }

    private fun throwIfPresent(name: String): ByteArray? {
        if (zip.getEntry(name) != null) throw DocumentException("Dit document is te groot om hier te tonen.")
        return null
    }

    /** Null als het onderdeel ontbreekt of groter is dan [max]. */
    private fun bytes(name: String, max: Int): ByteArray? {
        val entry = zip.getEntry(name) ?: return null
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        zip.getInputStream(entry).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_TOTAL) throw DocumentException("Dit document is te groot om hier te tonen.")
                if (output.size() + read > max) return null
                output.write(buffer, 0, read)
            }
        }
        return output.toByteArray()
    }

    override fun close() = zip.close()
}

/** Leest xml zonder DOCTYPE en zonder iets van buiten op te halen. */
private fun parseXml(bytes: ByteArray): Element {
    refuseDoctype(bytes)
    val factory = DocumentBuilderFactory.newInstance()
    factory.isNamespaceAware = true
    val builder = factory.newDocumentBuilder()
    builder.setEntityResolver { _, _ -> InputSource(StringReader("")) }
    return builder.parse(ByteArrayInputStream(bytes)).documentElement
}

// Android kent de parserinstelling "disallow-doctype-decl" niet, dus zelf kijken.
private fun refuseDoctype(bytes: ByteArray) {
    val utf16 = bytes.size > 1 &&
        ((bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) || (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()))
    val text = String(bytes, if (utf16) Charsets.UTF_16 else Charsets.ISO_8859_1)
    if ('\u0000' in text || text.contains("<!DOCTYPE") || text.contains("<!ENTITY")) {
        throw DocumentException("Dit document bevat onderdelen die niet veilig zijn.")
    }
}
