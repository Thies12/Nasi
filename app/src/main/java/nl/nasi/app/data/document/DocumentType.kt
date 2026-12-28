package nl.nasi.app.data.document

/** De soorten documenten die Nasi zelf kan tonen. */
enum class DocumentType(vararg val extensions: String) {
    PDF("pdf"),
    TEXT("txt", "md", "log", "json", "xml", "srt"),
    CSV("csv"),
    DOCX("docx"),
    XLSX("xlsx"),
    PPTX("pptx"),
    ODT("odt"),
    ODS("ods"),
    ODP("odp");

    /** Waar als de opmaak nagemaakt is en dus kan afwijken. */
    val isOffice: Boolean get() = this != PDF && this != TEXT && this != CSV

    companion object {
        fun of(name: String): DocumentType? {
            val extension = name.substringAfterLast('.', "").lowercase()
            return entries.firstOrNull { extension in it.extensions }
        }
    }
}

/** Een document dat niet getoond kan worden, met uitleg in [message]. */
class DocumentException(message: String, cause: Throwable? = null) : Exception(message, cause)
