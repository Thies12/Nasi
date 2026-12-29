package nl.nasi.desktop.video

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import nl.nasi.app.data.library.Episode
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.BackHandler
import nl.nasi.app.ui.common.ErrorMessage
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.open.OpenTopBar
import nl.nasi.app.ui.theme.Retro
import nl.nasi.desktop.DesktopContainer
import nl.nasi.desktop.system.DesktopKeys
import nl.nasi.desktop.system.LocalFullscreen
import nl.nasi.desktop.system.MediaKey
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import java.awt.Cursor
import java.awt.Point
import java.awt.Toolkit
import java.awt.image.BufferedImage

private const val HIDE_AFTER_MS = 3_000L
private const val VOLUME_STEP = 0.05f

/** Een onzichtbare aanwijzer, voor als de knoppen weg zijn. */
private val HIDDEN_POINTER: PointerIcon by lazy {
    val empty = BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)
    PointerIcon(Toolkit.getDefaultToolkit().createCustomCursor(empty, Point(0, 0), "leeg"))
}

/** De volgende aflevering van de serie waar [path] in staat. */
private fun nextAfter(container: DesktopContainer, path: NasPath): Episode? =
    container.library.value.catalog.series.firstNotNullOfOrNull { series ->
        val at = series.episodes.indexOfFirst { it.entry.path == path }
        if (at < 0) null else series.episodes.getOrNull(at + 1)
    }

/** Video in het venster van Nasi, met eigen bediening. [onNext] opent de volgende aflevering. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DesktopVideoScreen(container: DesktopContainer, path: NasPath, onNext: (NasEntry) -> Unit) {
    val actions = LocalActions.current
    val fullscreen = LocalFullscreen.current
    val scope = rememberCoroutineScope()
    val video = remember(path) {
        container.music.pause()
        container.videoPlaying = true
        DesktopVideo(path, { container.client }, container.progressStore, container.windowPrefs, scope)
    }
    val state by video.state.collectAsStateWithLifecycle()
    val next = remember(path) { nextAfter(container, path) }
    var shown by remember { mutableStateOf(true) }
    var moves by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var over by remember { mutableStateOf(false) }
    val touch = {
        shown = true
        moves += 1
    }
    DisposableEffect(video) {
        container.videoKeys = { key ->
            when (key) {
                MediaKey.PLAY_PAUSE -> video.togglePlay()
                MediaKey.STOP -> video.pause()
                MediaKey.NEXT -> video.skip(SKIP_MS)
                MediaKey.PREVIOUS -> video.skip(-SKIP_MS)
            }
        }
        val remove = DesktopKeys.add { key ->
            when (key) {
                Key.Spacebar -> video.togglePlay()
                Key.DirectionLeft -> video.skip(-SKIP_MS)
                Key.DirectionRight -> video.skip(SKIP_MS)
                Key.DirectionUp -> video.setVolume(video.state.value.volume + VOLUME_STEP)
                Key.DirectionDown -> video.setVolume(video.state.value.volume - VOLUME_STEP)
                Key.F -> fullscreen.toggle()
                else -> return@add false
            }
            touch()
            true
        }
        onDispose {
            remove()
            container.videoKeys = null
            container.videoPlaying = false
            video.close()
            container.tags.resume()
        }
    }
    // Ondertiteling schuift omhoog zolang de bediening onderaan staat.
    LaunchedEffect(shown, state.subtitles) { video.liftSubtitles(shown) }
    // Esc en terug: eerst uit volledig scherm.
    BackHandler(enabled = fullscreen.on) { fullscreen.leave() }
    DisposableEffect(Unit) { onDispose { fullscreen.leaveIfOurs() } }
    LaunchedEffect(shown, moves, state.playing, menu, over) {
        if (!state.playing) shown = true
        else if (shown && !menu && !over) {
            delay(HIDE_AFTER_MS)
            shown = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerHoverIcon(if (shown) PointerIcon.Default else HIDDEN_POINTER)
            .pointerInput(Unit) {
                var last = Offset.Unspecified
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val at = event.changes.first().position
                        if (event.type == PointerEventType.Move && at != last) touch()
                        last = at
                    }
                }
            },
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { video.surface.resize(it.width, it.height) }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            video.togglePlay()
                            touch()
                        },
                        onDoubleTap = { fullscreen.toggle() },
                    )
                },
        ) {
            // Gelezen zodat elk nieuw beeld opnieuw getekend wordt.
            video.frame
            drawIntoCanvas { canvas ->
                video.surface.withImage { image ->
                    val scale = minOf(size.width / image.width, size.height / image.height)
                    val w = image.width * scale
                    val h = image.height * scale
                    val target = Rect.makeXYWH((size.width - w) / 2, (size.height - h) / 2, w, h)
                    val from = Rect.makeWH(image.width.toFloat(), image.height.toFloat())
                    canvas.nativeCanvas.drawImageRect(image, from, target, SamplingMode.LINEAR, null, true)
                }
            }
        }
        val error = state.error
        if (error != null) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                ErrorMessage(error, onRetry = video::retry)
                OpenTopBar(path.name, MaterialTheme.colorScheme.onBackground, actions::back)
            }
        } else {
            VideoControls(
                video,
                state,
                path.name,
                next?.let { episode -> { onNext(episode.entry) } },
                shown,
                fullscreen.on,
                onBack = actions::back,
                onFullscreen = fullscreen::toggle,
                onMenu = { menu = it },
                onOver = { over = it },
                onTouch = touch,
            )
        }
        if (state.ended && next != null && error == null) {
            NextCard(next, Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 140.dp)) {
                onNext(next.entry)
            }
        }
    }
}
