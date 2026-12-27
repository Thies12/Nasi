package nl.nasi.app.ui.library

/** Alles, of alleen één van de twee gedeelde mappen. */
enum class ShareFilter(val label: String) {
    ALL("Alles"), PERSONAL("Mijn map"), SHARED("Gezamenlijk");
}
