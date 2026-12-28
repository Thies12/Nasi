package nl.nasi.app.ui.backup

import nl.nasi.app.ui.theme.thinBorder
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.theme.Retro
import nl.nasi.app.ui.theme.Tint
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val calmTint = Tint(Retro.Petrol, Retro.Cream, Retro.Orange, Retro.Ink)
internal val askTint = Tint(Retro.Orange, Retro.Ink, Retro.Petrol, Retro.Cream)
internal val quietTint = Tint(Retro.Mustard, Retro.Ink, Retro.Royal, Retro.Cream)

/** Een kleurvlak met een dikke rand; met [onClick] is het een grote knop. */
@Composable
internal fun Panel(
    tint: Tint,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val outer = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
    val border = thinBorder()
    val inner: @Composable () -> Unit = {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
    if (onClick == null) {
        Surface(outer, MaterialTheme.shapes.large, tint.base, tint.on, border = border, content = inner)
    } else {
        Surface(onClick, outer, shape = MaterialTheme.shapes.large, color = tint.base, contentColor = tint.on,
            border = border, content = inner)
    }
}

internal fun photos(count: Int): String = if (count == 1) "1 foto" else "$count foto's"

private val MOMENT = DateTimeFormatter.ofPattern("d MMMM 'om' HH:mm", Locale.forLanguageTag("nl-NL"))
private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

/** "vandaag om 21:00", "morgen om 21:00" of "3 maart om 21:00". */
internal fun formatMoment(millis: Long): String {
    val moment = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val today = LocalDate.now()
    return when (moment.toLocalDate()) {
        today -> "vandaag om ${CLOCK.format(moment)}"
        today.plusDays(1) -> "morgen om ${CLOCK.format(moment)}"
        today.minusDays(1) -> "gisteren om ${CLOCK.format(moment)}"
        else -> MOMENT.format(moment)
    }
}
