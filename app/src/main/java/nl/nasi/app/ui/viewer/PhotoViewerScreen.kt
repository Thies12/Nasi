package nl.nasi.app.ui.viewer

import nl.nasi.app.ui.cast.CastButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.ErrorMessage
import nl.nasi.app.ui.common.Loading
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Origin
import nl.nasi.app.ui.common.SystemBars

@Composable
fun PhotoViewerScreen(path: NasPath, origin: Origin) {
    val container = LocalContainer.current
    val actions = LocalActions.current
    val model = viewModel { PhotoViewerViewModel(container, path, origin) }
    val state by model.state.collectAsStateWithLifecycle()
    var bars by rememberSaveable { mutableStateOf(true) }
    SystemBars(hidden = !bars)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val photos = state.photos
        when {
            state.error != null -> ErrorMessage(state.error!!, onRetry = model::load)
            photos == null -> Loading()
            else -> Photos(photos, state.start, bars) { bars = !bars }
        }
        if (photos == null) {
            IconButton(onClick = actions::back, Modifier.statusBarsPadding().padding(4.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Terug", tint = Color.White)
            }
        }
    }
}

@Composable
private fun Photos(photos: List<NasEntry>, start: Int, bars: Boolean, onTap: () -> Unit) {
    val pager = rememberPagerState(initialPage = start) { photos.size }
    var zoomed by remember { mutableStateOf(false) }
    // Op de tv staat steeds de foto die hier in beeld is.
    val cast = LocalContainer.current.cast
    val casting by cast.state.collectAsStateWithLifecycle()
    LaunchedEffect(casting.connected, pager.currentPage) {
        if (casting.connected) cast.showPhoto(photos[pager.currentPage])
    }
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            // De buren alvast laden.
            beyondViewportPageCount = 1,
            userScrollEnabled = !zoomed,
            key = { photos[it].path.toUriString() },
        ) { page ->
            ZoomableImage(photos[page], isShown = page == pager.currentPage, onTap = onTap) { zoomed = it }
        }
        AnimatedVisibility(bars, Modifier.align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
            ViewerBar(photos[pager.currentPage], "${pager.currentPage + 1} van ${photos.size}")
        }
    }
}

@Composable
private fun ViewerBar(photo: NasEntry, count: String) {
    val actions = LocalActions.current
    Row(
        Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.6f)).statusBarsPadding().padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = actions::back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Terug", tint = Color.White) }
        Text(
            "$count · ${photo.name}",
            Modifier.weight(1f).padding(horizontal = 8.dp),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        CastButton(tint = Color.White)
        IconButton(onClick = { actions.download(listOf(photo)) }) {
            Icon(Icons.Rounded.Download, "Downloaden", tint = Color.White)
        }
    }
}
