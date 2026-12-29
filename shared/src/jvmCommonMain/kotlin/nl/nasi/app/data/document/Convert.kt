package nl.nasi.app.data.document

import java.io.File

private const val MAX_OFFICE_FILE = 50L * 1024 * 1024

/**
 * Maakt van een bestand (geen pdf) de inhoud van een webpagina; zie [htmlPage].
 * Leest van de schijf, dus niet op de main thread aanroepen.
 */
fun documentBody(file: File, type: DocumentType): String = when (type) {
    DocumentType.PDF -> throw IllegalArgumentException("Een pdf wordt niet omgezet.")
    DocumentType.TEXT -> textBody(file)
    DocumentType.CSV -> csvBody(file)
    else -> officeBody(file, type)
}

private fun officeBody(file: File, type: DocumentType): String {
    if (file.length() > MAX_OFFICE_FILE) throw DocumentException("Dit document is te groot om hier te tonen.")
    return ZipPackage(file).use { zip ->
        when (type) {
            DocumentType.DOCX -> docxBody(zip)
            DocumentType.XLSX -> xlsxBody(zip)
            DocumentType.PPTX -> pptxBody(zip)
            DocumentType.ODT -> odtBody(zip)
            DocumentType.ODS -> odsBody(zip)
            DocumentType.ODP -> odpBody(zip)
            else -> throw IllegalArgumentException("Geen office-bestand.")
        }
    }
}
