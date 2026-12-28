package nl.nasi.app.ui.open

import androidx.compose.foundation.layout.fillMaxHeight
import nl.nasi.app.ui.common.isWide
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import nl.nasi.app.data.library.Track
import nl.nasi.app.data.library.trackOf
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.cast.CastButton
import nl.nasi.app.ui.common.ErrorMessage
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.formatDate
import nl.nasi.app.ui.common.formatSize
import nl.nasi.app.ui.common.formatTime
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.shell.Routes
import nl.nasi.app.ui.theme.Tint
import nl.nasi.app.ui.theme.tintFor

private const val LONG_FOLDER = 12

/** Een geopende map: vegen door de bestanden, met de titel en een grote knop eronder. */
@Composable
fun CarouselScreen(folder: NasPath, kind: HomeKind, start: NasPath? = null) {
    val tint = tintFor(folder)
    val actions = LocalActions.current
    val contents = folderContents(folder, kind)
    val arc = rememberPlayArc()
    BarIcons(tint.on)
    Box(Modifier.fillMaxSize().background(tint.base)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            OpenTopBar(contents.title, tint.on, actions::back) {
                CastButton(tint = tint.on)
                IconButton(onClick = { actions.openPage(Routes.folder(folder)) }) {
                    Icon(Icons.AutoMirrored.Rounded.List, "Als lijst", tint = tint.on)
                }
            }
            val files = contents.files
            when {
                contents.error != null -> Box(Modifier.background(MaterialTheme.colorScheme.background)) {
                    ErrorMessage(contents.error, onRetry = contents.retry)
                }
                files == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = tint.on)
                }
                files.isEmpty() -> Box(Modifier.background(MaterialTheme.colorScheme.background)) {
                    Message(Icons.Rounded.FolderOff, "Niets te zien", "In deze map staat niets om te tonen.")
                }
                else -> Carousel(files, tint, arc, start)
            }
        }
        PlayArc(arc, tint.second)
    }
}

@Composable
private fun Carousel(files: List<NasEntry>, tint: Tint, arc: PlayArcState, start: NasPath?) {
    val actions = LocalActions.current
    val tags by LocalContainer.current.tags.tags.collectAsStateWithLifecycle()
    val pager = rememberPagerState(files.indexOfFirst { it.path == start }.coerceAtLeast(0)) { files.size }
    val scope = rememberCoroutineScope()
    val current = pager.currentPage.coerceIn(files.indices)
    val entry = files[current]
    val tracks = remember(files, tags) {
        if (files.all { it.kind == FileKind.AUDIO }) files.map { trackOf(it, tags[it.path.toUriString()]) } else emptyList()
    }
    // Eén album betekent overal dezelfde hoes: dan helpt een nummerlijst.
    val oneAlbum = tracks.size > 1 && tracks.distinctBy { it.album }.size == 1

    val open: (Int, Boolean) -> Unit = { index, shuffle ->
        val chosen = files[index]
        when (chosen.kind) {
            FileKind.AUDIO -> arc.grow {
                val songs = files.filter { it.kind == FileKind.AUDIO }
                actions.playMusic(songs, songs.indexOf(chosen).coerceAtLeast(0), shuffle)
            }
            FileKind.VIDEO -> arc.grow { actions.open(chosen, files) }
            else -> actions.open(chosen, files)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        val roomy = wide && isWide(maxWidth, maxHeight)
        val width = if (wide) maxWidth / 2 else maxWidth
        val cards = @Composable { modifier: Modifier ->
            if (roomy) {
                RoomyCards(files, pager, oneAlbum, modifier) { open(it, false) }
            } else {
                Cards(files, pager, width * 0.16f, modifier) { open(it, false) }
            }
        }
        val details = @Composable { modifier: Modifier ->
            Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Details(entry, tracks.getOrNull(current), "${current + 1} van ${files.size}", tint)
                Buttons(entry, tint, onMain = { open(current, false) }, onShuffle = { open(current, true) })
                if (files.size > LONG_FOLDER) {
                    Slider(
                        value = current.toFloat(),
                        onValueChange = { scope.launch { pager.scrollToPage(it.roundToInt()) } },
                        valueRange = 0f..(files.size - 1).toFloat(),
                        modifier = Modifier.padding(horizontal = 24.dp).semantics { contentDescription = "Spring door de map" },
                        colors = SliderDefaults.colors(
                            thumbColor = tint.on,
                            activeTrackColor = tint.on,
                            inactiveTrackColor = tint.on.copy(alpha = 0.3f),
                        ),
                    )
                }
            }
        }
        val list = @Composable { modifier: Modifier ->
            TrackList(tracks, current, tint, modifier, grow = roomy) { scope.launch { pager.animateScrollToPage(it) } }
        }
        if (roomy) {
            // De hoes groot met de titel eronder; de nummers ernaast over de volle hoogte.
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1.2f).fillMaxSize()) {
                    cards(Modifier.weight(1f).fillMaxWidth())
                    details(Modifier.fillMaxWidth())
                }
                if (oneAlbum) list(Modifier.weight(1f).fillMaxHeight())
            }
        } else if (wide) {
            Row(Modifier.fillMaxSize()) {
                cards(Modifier.weight(1f).fillMaxSize())
                Column(Modifier.weight(1f).fillMaxSize()) {
                    if (oneAlbum) list(Modifier.weight(1f))
                    details(if (oneAlbum) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                cards(Modifier.weight(1f).fillMaxWidth())
                details(Modifier.fillMaxWidth())
                if (oneAlbum && this@BoxWithConstraints.maxHeight >= 560.dp) list(Modifier.weight(0.6f))
            }
        }
    }
}

@Composable
private fun Cards(files: List<NasEntry>, pager: PagerState, side: Dp, modifier: Modifier, onOpen: (Int) -> Unit) {
    val library by LocalContainer.current.library.collectAsStateWithLifecycle()
    HorizontalPager(
        state = pager,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = side),
        pageSpacing = 16.dp,
        beyondViewportPageCount = 1,
    ) { page ->
        val entry = files[page]
        CarouselCard(
            entry,
            label = entry.path.extension.uppercase().ifEmpty { "?" },
            onClickLabel = actionLabel(entry),
            poster = library.catalog.posters[entry.path],
            modifier = Modifier.padding(vertical = 16.dp).graphicsLayer {
                val off = pager.currentPage - page + pager.currentPageOffsetFraction
                val far = abs(off).coerceAtMost(1f)
                scaleX = 1f - 0.18f * far
                scaleY = 1f - 0.18f * far
                rotationZ = -off.coerceIn(-1f, 1f) * 7f
            },
        ) { onOpen(page) }
    }
}

/** Met een lijst ernaast vult de hoes de hoogte; zonder lijst staan er meer kaarten in beeld. */
@Composable
private fun RoomyCards(
    files: List<NasEntry>,
    pager: PagerState,
    listed: Boolean,
    modifier: Modifier,
    onOpen: (Int) -> Unit,
) {
    BoxWithConstraints(modifier) {
        val page = if (listed) minOf(maxHeight - 32.dp, maxWidth * 0.76f) else maxWidth * 0.5f
        val faded = if (listed) Modifier.fadedSides() else Modifier
        Cards(files, pager, (maxWidth - page) / 2, Modifier.fillMaxSize().then(faded), onOpen)
    }
}

/** De buren lopen aan de randen weg in plaats van hard afgesneden te worden. */
private fun Modifier.fadedSides(): Modifier = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        val stops = arrayOf(0f to Color.Transparent, 0.14f to Color.Black, 0.86f to Color.Black, 1f to Color.Transparent)
        drawRect(Brush.horizontalGradient(*stops), blendMode = BlendMode.DstIn)
    }

private fun actionLabel(entry: NasEntry): String = when (entry.kind) {
    FileKind.AUDIO, FileKind.VIDEO -> "Afspelen"
    FileKind.IMAGE -> "Bekijken"
    else -> "Openen"
}

@Composable
private fun Details(entry: NasEntry, track: Track?, count: String, tint: Tint) {
    val date = entry.modified.takeIf { it > 0 }?.let(::formatDate)
    val info = if (track != null) {
        listOfNotNull(track.artist, track.durationMs?.let(::formatTime))
    } else {
        listOfNotNull(date, entry.size.takeIf { it > 0 }?.let(::formatSize))
    }.joinToString(" · ")
    Text(
        track?.title ?: entry.name.substringBeforeLast('.'),
        Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        color = tint.on,
        style = MaterialTheme.typography.headlineLarge,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    if (info.isNotEmpty()) Text(info, color = tint.on, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(count, color = tint.on, style = MaterialTheme.typography.labelLarge)
}

/** De grote ronde knop met het woord eronder; bij muziek shuffle ernaast. */
@Composable
private fun Buttons(entry: NasEntry, tint: Tint, onMain: () -> Unit, onShuffle: () -> Unit) {
    val label = actionLabel(entry)
    val music = entry.kind == FileKind.AUDIO
    Row(
        Modifier.padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Even breed als de shuffleknop, zodat de grote knop in het midden blijft.
        if (music) Box(Modifier.size(56.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FilledIconButton(
                onClick = onMain,
                modifier = Modifier.size(76.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = tint.on, contentColor = tint.base),
            ) {
                val icon = when (entry.kind) {
                    FileKind.AUDIO, FileKind.VIDEO -> Icons.Rounded.PlayArrow
                    FileKind.IMAGE -> Icons.Rounded.Visibility
                    else -> Icons.AutoMirrored.Rounded.OpenInNew
                }
                Icon(icon, label, Modifier.size(40.dp))
            }
            Text(label, color = tint.on, style = MaterialTheme.typography.labelLarge)
        }
        if (music) {
            IconButton(onClick = onShuffle, Modifier.size(56.dp)) {
                Icon(Icons.Rounded.Shuffle, "Shuffle afspelen", Modifier.size(32.dp), tint = tint.on)
            }
        }
    }
}
