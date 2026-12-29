package nl.nasi.app.ui.shell

import android.net.Uri

internal actual fun encodePart(text: String): String = Uri.encode(text)
