package nl.nasi.tv.ui

import android.view.LayoutInflater
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import nl.nasi.tv.R
import nl.nasi.tv.TvHub
import nl.nasi.tv.TvUi

private const val OSD_MS = 4_000L

/** Telt de drukken op de afstandsbediening; elke druk toont de balk weer. */
private val presses = mutableIntStateOf(0)

fun osdPressed() {
    presses.intValue++
}

/** Het beeld schermvullend, met een balk die na een paar tellen verdwijnt. */
@Composable
fun VideoScreen(ui: TvUi) {
    val player by TvHub.player.collectAsStateWithLifecycle()
    var visible by remember { mutableStateOf(true) }
    val pressed by presses
    LaunchedEffect(pressed, ui.paused, ui.title) {
        visible = true
        if (!ui.paused) {
            delay(OSD_MS)
            visible = false
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { LayoutInflater.from(it).inflate(R.layout.video, null) as PlayerView },
            update = { it.player = player },
            onRelease = { it.player = null },
            modifier = Modifier.fillMaxSize(),
        )
        if (visible || ui.message != null) Bar(ui, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun Bar(ui: TvUi, modifier: Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
            .padding(horizontal = vh(9f), vertical = vh(5f)),
    ) {
        BasicText(ui.title, style = title(5f, Cream), maxLines = 1, overflow = TextOverflow.Ellipsis)
        ui.message?.let { BasicText(it, style = body(3.2f, Cream)) }
        Box(Modifier.padding(top = vh(2f))) { Column { Progress(ui.positionMs, ui.durationMs, Orange, Cream) } }
    }
}
