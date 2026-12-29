package nl.nasi.app.ui.open

import nl.nasi.app.ui.common.isWide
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
import nl.nasi.app.data.library.isFilmFolder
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
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.home.KindMenuButton
import nl.nasi.app.ui.shell.Routes
import nl.nasi.app.ui.theme.Tint
import nl.nasi.app.ui.theme.tintFor

private const val LONG_FOLDER = 12

/** Een geopende map: een cd is een lijst met nummers; anders vegen door de bestanden met een grote knop eronder. */
@Composable
fun CarouselScreen(folder: NasPath, kind: HomeKind, start: NasPath? = null) {
    val tint = tintFor(folder)
    val actions = LocalActions.current
    val contents = folderContents(folder, kind)
    val arc = rememberPlayArc()
    BarIcons(tint.on)
    Box(Modifier.fillMaxSize().background(tint.base)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            // Bij een cd staan artiest en album al groot in de kop.
            val album = contents.files?.isNotEmpty() == true && contents.files.all { it.kind == FileKind.AUDIO }
            OpenTopBar(if (album) "" else contents.title, tint.on, actions::back) {
                // Een speaker alleen waar muziek staat.
                CastButton(tint = tint.on, speakers = contents.files.orEmpty().any { it.kind == FileKind.AUDIO })
                // Niet voor een filmmap: dat zou alle films in een keer verplaatsen.
                if (kind == HomeKind.FILM && !folder.isRoot && !isFilmFolder(folder.name)) KindMenuButton(folder, tint.on)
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
                files.all { it.kind == FileKind.AUDIO } -> AlbumPage(folder, contents.title, files, tint, arc)
                else -> Carousel(files, tint, arc, start)
            }
        }
        PlayArc(arc, tint.second)
    }
}

@Composable
private fun Carousel(files: List<NasEntry>, tint: Tint, arc: PlayArcState, start: NasPath?) {
    val actions = LocalActions.current
    val pager = rememberPagerState(files.indexOfFirst { it.path == start }.coerceAtLeast(0)) { files.size }
    val scope = rememberCoroutineScope()
    val current = pager.currentPage.coerceIn(files.indices)
    val entry = files[current]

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
                RoomyCards(files, pager, modifier) { open(it, false) }
            } else {
                Cards(files, pager, width * 0.16f, modifier) { open(it, false) }
            }
        }
        val details = @Composable { modifier: Modifier ->
            Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Details(entry, "${current + 1} van ${files.size}", tint)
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
        if (roomy) {
            // De hoes groot met de titel eronder.
            Column(Modifier.fillMaxSize()) {
                cards(Modifier.weight(1f).fillMaxWidth())
                details(Modifier.fillMaxWidth())
            }
        } else if (wide) {
            Row(Modifier.fillMaxSize()) {
                cards(Modifier.weight(1f).fillMaxSize())
                details(Modifier.weight(1f).fillMaxSize())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                cards(Modifier.weight(1f).fillMaxWidth())
                details(Modifier.fillMaxWidth())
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

/** Op een groot scherm staan er meer kaarten in beeld. */
@Composable
private fun RoomyCards(files: List<NasEntry>, pager: PagerState, modifier: Modifier, onOpen: (Int) -> Unit) {
    BoxWithConstraints(modifier) {
        Cards(files, pager, maxWidth * 0.25f, Modifier.fillMaxSize(), onOpen)
    }
}

private fun actionLabel(entry: NasEntry): String = when (entry.kind) {
    FileKind.AUDIO, FileKind.VIDEO -> "Afspelen"
    FileKind.IMAGE -> "Bekijken"
    else -> "Openen"
}

@Composable
private fun Details(entry: NasEntry, count: String, tint: Tint) {
    val date = entry.modified.takeIf { it > 0 }?.let(::formatDate)
    val info = listOfNotNull(date, entry.size.takeIf { it > 0 }?.let(::formatSize)).joinToString(" · ")
    Text(
        entry.name.substringBeforeLast('.'),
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
