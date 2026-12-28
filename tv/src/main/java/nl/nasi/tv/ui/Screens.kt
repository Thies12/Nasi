package nl.nasi.tv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import nl.nasi.tv.R
import nl.nasi.tv.Screen
import nl.nasi.tv.TvHub
import nl.nasi.tv.TvUi
import nl.nasi.tv.play.phoneImageLoader

@Composable
fun TvApp() {
    val ui by TvHub.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val images = remember { phoneImageLoader(context.applicationContext) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Ink)) {
        CompositionLocalProvider(LocalVh provides maxHeight / 100) {
            when (ui.screen) {
                Screen.IDLE -> IdleScreen(ui.deviceName)
                Screen.PAIR -> PairScreen(ui.code)
                Screen.MUSIC -> MusicScreen(ui, images)
                Screen.VIDEO -> VideoScreen(ui)
                Screen.PHOTO -> PhotoScreen(ui, images)
            }
        }
    }
}

/** Crèmekleurig ruitjespapier, met alles in het midden en 5% rand. */
@Composable
private fun Paper(content: @Composable () -> Unit) {
    val step = vh(5f)
    Column(
        Modifier
            .fillMaxSize()
            .background(Cream)
            .drawBehind {
                val line = Ink.copy(alpha = 0.07f)
                val gap = step.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(line, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                    x += gap
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                    y += gap
                }
            }
            .padding(vh(5f)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) { content() }
}

@Composable
private fun IdleScreen(deviceName: String) = Paper {
    Image(painterResource(R.drawable.ic_nasi), null, Modifier.size(vh(26f)))
    Spacer(Modifier.height(vh(3f)))
    BasicText("Nasi TV", style = title(12f, Ink))
    BasicText("Kies iets in de Nasi-app op je telefoon.", style = body(3.6f, Ink))
    if (deviceName.isNotEmpty()) {
        Spacer(Modifier.height(vh(3f)))
        BasicText("Deze tv heet: Nasi op $deviceName", style = body(2.8f, Ink.copy(alpha = 0.7f)))
    }
}

@Composable
private fun PairScreen(code: String) = Paper {
    BasicText("Koppelen met je telefoon", style = title(6f, Ink))
    Spacer(Modifier.height(vh(4f)))
    BasicText(
        code.chunked(3).joinToString(" "),
        style = title(22f, Ink).copy(fontFeatureSettings = "tnum, lnum"),
    )
    Spacer(Modifier.height(vh(4f)))
    BasicText("Typ deze code op je telefoon", style = body(4.4f, Ink).copy(textAlign = TextAlign.Center))
}

@Composable
private fun PhotoScreen(ui: TvUi, images: coil3.ImageLoader) {
    Box(Modifier.fillMaxSize().background(Color(0xFF15110B))) {
        AsyncImage(ui.photo, ui.title, images, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    }
}
