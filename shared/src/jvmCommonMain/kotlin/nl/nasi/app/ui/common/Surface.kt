package nl.nasi.app.ui.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties

/** Vegen aan de rand blijft hier van de app, niet van het systeem (terugveeg op Android). */
expect fun Modifier.ownGestures(): Modifier

/** Of het apparaat een waas over een laag kan leggen. */
expect val canBlur: Boolean

/** Een venster over het hele scherm, ook onder de balken van het systeem. */
expect fun fullScreenDialog(): DialogProperties
