package nl.nasi.tv.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import coil3.ImageLoader
import nl.nasi.tv.TvUi

/** Volle kleur, links het cd-doosje, rechts wat er speelt. */
@Composable
fun MusicScreen(ui: TvUi, images: ImageLoader) {
    val base by animateColorAsState(hex(ui.colors.base, Color(0xFF104966)), tween(500), label = "kleur")
    val on = hex(ui.colors.on, Cream)
    val second = hex(ui.colors.second, Orange)
    Row(
        Modifier.fillMaxSize().background(base).padding(horizontal = vh(9f), vertical = vh(5f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(vh(12f)),
    ) {
        CdCase(ui, images, vh(56f), base, on, second)
        Column(Modifier.weight(1f)) { Info(ui, on, second, base) }
    }
}

@Composable
private fun Line(text: String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier, lines: Int = 1) {
    BasicText(text, modifier, style, maxLines = lines, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Info(ui: TvUi, on: Color, second: Color, base: Color) {
    Line(ui.title, title(8f, on), lines = 2)
    Spacer(Modifier.height(vh(2.5f)))
    Line(ui.artist, body(4.8f, on, bold = true))
    Line(ui.album, body(3.6f, on), Modifier.alpha(0.85f))
    Spacer(Modifier.height(vh(6f)))
    Progress(ui.positionMs, ui.durationMs, second, on)
    Spacer(Modifier.height(vh(3f)))
    Box(
        Modifier.alpha(if (ui.paused) 1f else 0f).clip(RoundedCornerShape(vh(5f))).background(on)
            .padding(horizontal = vh(2.6f), vertical = vh(1.2f)),
    ) { BasicText("Gepauzeerd", style = body(3f, base, bold = true)) }
    Spacer(Modifier.height(vh(3f)))
    val below = ui.message ?: if (ui.next.isEmpty()) "" else "Hierna: ${ui.next}"
    Line(below, body(3.2f, on), Modifier.alpha(0.85f))
}

/** Dunne voortgangsbalk met de tijden eronder. */
@Composable
fun Progress(positionMs: Long, durationMs: Long, fill: Color, on: Color) {
    val done = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    Box(
        Modifier.fillMaxWidth().height(vh(0.9f)).drawBehind {
            val round = CornerRadius(size.height / 2)
            drawRoundRect(on.copy(alpha = 0.25f), cornerRadius = round)
            drawRoundRect(fill, size = Size(size.width * done, size.height), cornerRadius = round)
        },
    )
    Spacer(Modifier.width(vh(1f)).height(vh(1.4f)))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        BasicText(clock(positionMs), style = body(2.8f, on))
        BasicText(if (durationMs > 0) clock(durationMs) else "", style = body(2.8f, on))
    }
}
