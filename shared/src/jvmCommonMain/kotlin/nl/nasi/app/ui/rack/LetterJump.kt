package nl.nasi.app.ui.rack

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.launch
import nl.nasi.app.ui.open.motionOn
import nl.nasi.app.ui.theme.thinBorder

/** Zo ver ervoor begint het zichtbare stukje bladeren. */
private const val RUN_UP = 6
private const val JUMP_MS = 450

/** Knop met de letter waar je nu bent; opent het kiezen van een letter of naam. */
@Composable
fun LetterJump(
    items: List<RackItem>,
    position: Animatable<Float, AnimationVector1D>,
    film: Boolean,
    big: Boolean,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var corner by remember { mutableStateOf(Offset.Zero) }
    val scope = rememberCoroutineScope()
    val motion = motionOn()
    val letters = remember(items) { items.map { letterOf(it.jump) } }
    // Verandert alleen als je bij een andere letter komt, niet bij elk beeldje.
    val letter by remember(letters, position) { derivedStateOf { letters[position.value.roundToInt().mod(letters.size)] } }
    LetterButton(letter, modifier.onGloballyPositioned { corner = it.positionOnScreen() }) { open = true }
    if (open) {
        LetterPicker(items, letters, letter, film, big, corner, onClose = { open = false }) { index ->
            open = false
            scope.launch { position.jumpTo(index, items.size, motion) }
        }
    }
}

/** Ver weg: eerst springen tot vlak ervoor, dan het laatste stuk zichtbaar bladeren. */
private suspend fun Animatable<Float, AnimationVector1D>.jumpTo(index: Int, count: Int, motion: Boolean) {
    val target = nearestPlace(value, index, count, loops = places(count).first < 0).toFloat()
    if (!motion) return snapTo(target)
    val distance = target - value
    if (abs(distance) > RUN_UP) snapTo(target - sign(distance) * RUN_UP)
    animateTo(target, tween(JUMP_MS, easing = FastOutSlowInEasing))
}

@Composable
private fun LetterButton(letter: Char, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).semantics {
            contentDescription = "Kies een letter of typ een naam, nu bij $letter"
        },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = thinBorder(),
    ) {
        Row(
            Modifier.padding(start = 20.dp, end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("$letter", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.headlineSmall)
            Icon(Icons.Rounded.ExpandMore, null)
        }
    }
}
