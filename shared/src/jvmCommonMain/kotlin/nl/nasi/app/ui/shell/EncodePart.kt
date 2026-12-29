package nl.nasi.app.ui.shell

/** Maakt [text] veilig als waarde in een route; de navigatie haalt de codering er weer af. */
internal expect fun encodePart(text: String): String
