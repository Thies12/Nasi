package nl.nasi.app.ui.backup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.viewer.ZoomableImage

/** Een foto groot bekijken; tik om te sluiten. */
@Composable
internal fun PhotoPreview(photo: NasEntry, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            ZoomableImage(photo, isShown = true, onTap = onClose) {}
        }
    }
}
