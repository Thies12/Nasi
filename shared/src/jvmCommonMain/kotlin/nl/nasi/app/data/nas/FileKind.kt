package nl.nasi.app.data.nas

enum class FileKind {
    FOLDER, IMAGE, VIDEO, AUDIO, DOCUMENT, OTHER;

    val isMedia: Boolean get() = this == IMAGE || this == VIDEO || this == AUDIO

    companion object {
        private val IMAGES = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif")
        private val VIDEOS = setOf(
            "mp4", "m4v", "mkv", "mov", "avi", "webm", "3gp", "ts", "mpg", "mpeg",
            "wmv", "flv", "mts", "m2ts",
        )
        private val AUDIOS = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "amr", "mid")
        private val DOCUMENTS = setOf(
            "pdf", "txt", "md", "rtf", "csv", "doc", "docx", "odt",
            "xls", "xlsx", "ods", "ppt", "pptx", "odp", "epub", "mobi", "azw", "azw3", "fb2", "cbz", "cbr",
            "pages", "html", "htm", "key", "numbers",
        )

        /** Soort op basis van de extensie; mappen bepaal je zelf met FOLDER. */
        fun fromName(name: String): FileKind = when (name.substringAfterLast('.', "").lowercase()) {
            in IMAGES -> IMAGE
            in VIDEOS -> VIDEO
            in AUDIOS -> AUDIO
            in DOCUMENTS -> DOCUMENT
            else -> OTHER
        }
    }
}
