package nl.nasi.app.ui.home

import nl.nasi.app.ui.common.rightClick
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
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.motionAllowed

/** "12 nummers" */
internal fun countLabel(item: FolderItem): String = if (item.count == 1) "1 nummer" else "${item.count} nummers"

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

/** Tikken opent, lang indrukken toont de gewone maplijst. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.cardClick(item: FolderItem, touches: MutableInteractionSource, onClick: () -> Unit): Modifier {
    val actions = LocalActions.current
    val description = "${item.title}, ${countLabel(item)}"
    return combinedClickable(
        interactionSource = touches,
        indication = null,
        onClickLabel = "Openen",
        onClick = onClick,
        onLongClickLabel = "Als lijst",
        onLongClick = { actions.openFolder(item.path) },
    ).rightClick { actions.openFolder(item.path) }.semantics(mergeDescendants = true) { contentDescription = description }
}
