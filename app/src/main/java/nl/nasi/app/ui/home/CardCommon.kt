package nl.nasi.app.ui.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.motionAllowed

/** "12 nummers", afhankelijk van wat er in de map zit. */
internal fun countLabel(item: FolderItem): String {
    val (one, many) = when {
        item.files.all { it.kind == FileKind.AUDIO } -> "nummer" to "nummers"
        item.files.all { it.kind == FileKind.VIDEO } -> "video" to "video's"
        item.files.all { it.kind == FileKind.IMAGE } -> "foto" to "foto's"
        else -> "bestand" to "bestanden"
    }
    return "${item.count} ${if (item.count == 1) one else many}"
}

/** Van 0 (rust) naar 1 (ingedrukt), met een verende beweging. */
@Composable
internal fun pressLift(touches: MutableInteractionSource, name: String): Float {
    val pressed by touches.collectIsPressedAsState()
    val lift by animateFloatAsState(
        if (pressed) 1f else 0f,
        if (motionAllowed()) spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow) else snap(),
        label = name,
    )
    return lift
}

/** Tikken opent, lang indrukken doet [onLongClick] of toont de gewone maplijst. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.cardClick(
    item: FolderItem,
    touches: MutableInteractionSource,
    longClickLabel: String,
    onLongClick: (() -> Unit)?,
    onClick: () -> Unit,
): Modifier {
    val actions = LocalActions.current
    val description = "${item.title}, ${countLabel(item)}"
    return combinedClickable(
        interactionSource = touches,
        indication = null,
        onClickLabel = "Openen",
        onClick = onClick,
        onLongClickLabel = longClickLabel,
        onLongClick = onLongClick ?: { actions.openFolder(item.path) },
    ).semantics(mergeDescendants = true) { contentDescription = description }
}
