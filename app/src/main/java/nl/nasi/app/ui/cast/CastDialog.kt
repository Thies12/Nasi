package nl.nasi.app.ui.cast

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.R
import nl.nasi.app.cast.CastState
import nl.nasi.app.cast.CastTarget
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.theme.Retro

/** Vel van onderen: kies een tv of speaker, of bedien wat er speelt. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastDialog(speakers: Boolean = true, onDismiss: () -> Unit) {
    val cast = LocalContainer.current.cast
    val state by cast.state.collectAsStateWithLifecycle()
    if (!state.connected) {
        DisposableEffect(Unit) {
            cast.scan(true, speakers)
            onDispose { cast.scan(false) }
        }
    }
    val tint = castTint(state)
    ModalBottomSheet(
        onDismissRequest = {
            cast.cancelPairing()
            onDismiss()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (state.connected) tint.base else MaterialTheme.colorScheme.background,
        contentColor = if (state.connected) tint.on else MaterialTheme.colorScheme.onBackground,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                heading(state, speakers),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
            if (state.connected) {
                CastControls(state, tint)
                OutlinedButton(
                    onClick = {
                        cast.disconnect()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = tint.on),
                ) { Text("Stoppen met casten") }
            } else {
                val pairing = state.pairing
                if (pairing != null) PairingPanel(pairing) else Targets(state, speakers)
            }
        }
    }
}

private fun heading(state: CastState, speakers: Boolean): String = when {
    state.connected && state.kind == null -> "Verbonden met ${state.deviceName}"
    state.connected -> "Speelt op ${state.deviceName}"
    state.connecting != null -> "Verbinden met ${state.connecting}…"
    state.pairing != null -> "Koppelen met Nasi op ${state.pairing.name}"
    speakers -> "Casten"
    else -> "Afspelen op tv"
}

/** De tv's, en daaronder apart de speakers als dat zin heeft. */
@Composable
private fun Targets(state: CastState, speakers: Boolean) {
    val busy = state.connecting != null
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    else state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    val (audio, screens) = state.targets.partition { it.speaker }
    screens.forEachIndexed { index, target -> TargetRow(target, index, busy) }
    if (speakers && audio.isNotEmpty()) {
        Text(
            "Speakers (alleen muziek)",
            Modifier.padding(top = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        audio.forEachIndexed { index, target -> TargetRow(target, screens.size + index, busy) }
    }
    if (screens.isEmpty() && (!speakers || audio.isEmpty()) && !busy) {
        val what = if (speakers) "de tv of speaker" else "de tv"
        Text("Zoeken naar apparaten… Zet $what aan, op dezelfde wifi als je telefoon.")
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

/** Een grote gekleurde rij per apparaat; tijdens het verbinden niet aan te tikken. */
@Composable
private fun TargetRow(target: CastTarget, index: Int, busy: Boolean) {
    val cast = LocalContainer.current.cast
    val tint = Retro.tints[index % Retro.tints.size]
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tint.base)
            .border(1.dp, Retro.Ink.copy(alpha = 0.4f), shape)
            .clickable(enabled = !busy, onClickLabel = "Verbinden") { cast.connect(target.id) }
            .alpha(if (busy) 0.5f else 1f)
            .heightIn(min = 72.dp)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Een tv met Nasi TV herken je aan de N.
        if (target.nasi) Image(painterResource(R.drawable.ic_nasi), null, Modifier.size(32.dp))
        else Icon(if (target.speaker) Icons.Rounded.Speaker else Icons.Rounded.Tv, null, Modifier.size(32.dp), tint = tint.on)
        Text(target.name, Modifier.padding(start = 16.dp), color = tint.on, style = MaterialTheme.typography.titleLarge)
    }
}
