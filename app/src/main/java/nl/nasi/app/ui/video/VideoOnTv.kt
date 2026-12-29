package nl.nasi.app.ui.video

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import nl.nasi.app.cast.CastState
import nl.nasi.app.ui.cast.CastButton
import nl.nasi.app.ui.cast.castTint
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.music.CastSource
import nl.nasi.app.ui.music.PlayerPage
import nl.nasi.app.ui.music.TV_RATIO
import nl.nasi.app.ui.music.TvFrame
import nl.nasi.app.ui.music.lockedSwipe
import nl.nasi.app.ui.open.OpenTopBar

/** De video speelt op de tv: dezelfde speler, met een beeld uit de film in een tv. */
@Composable
fun VideoOnTv(state: CastState, onBack: () -> Unit) {
    val cast = LocalContainer.current.cast
    val tint = castTint(state)
    PlayerPage(
        CastSource(state, cast),
        tint,
        header = { OpenTopBar("Op de tv", tint.on, onBack) { CastButton(tint = tint.on, speakers = false) } },
        onClose = onBack,
        extra = {
            OutlinedButton(
                onClick = cast::disconnect,
                modifier = Modifier.heightIn(min = 52.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = tint.on),
            ) { Text("Op telefoon afspelen") }
        },
    ) { modifier, down ->
        Box(modifier.lockedSwipe(null, down).padding(16.dp), contentAlignment = Alignment.Center) {
            val frame = Modifier.widthIn(max = 640.dp).aspectRatio(TV_RATIO)
            TvFrame(state.current, frame.semantics { contentDescription = "Beeld uit de film" })
        }
    }
}
