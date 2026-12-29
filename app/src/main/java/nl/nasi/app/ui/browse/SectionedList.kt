package nl.nasi.app.ui.browse

import nl.nasi.app.ui.common.isWide
import androidx.compose.runtime.remember
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import nl.nasi.app.ui.theme.SongDivider

/** Seint als iemand het tabblad waar hij al is nog eens aantikt. */
val LocalScrollTop = compositionLocalOf<Flow<Unit>> { emptyFlow() }

/**
 * Regels onder elkaar, of tegels van minstens [tile] breed. [edge] is de ruimte naast de tegels en [gap] die
 * ertussen; zonder [gap] hangt die af van [titles].
 */
data class ListLayout(
    val tile: Dp? = null,
    val ratio: Float = 1f,
    val titles: Boolean = true,
    val edge: Dp = 12.dp,
    val gap: Dp? = null,
)

/** De plek (in de lijst) van elk kopje, om erheen te springen. [before] is wat er boven de groepen staat. */
fun headerPositions(sections: List<Section>, columns: Int, before: Int): List<Pair<String, Int>> {
    var at = before
    return sections.map { section ->
        val here = section.label to at
        at += (if (section.header != null) 1 else 0) + (section.items.size + columns - 1) / columns
        here
    }
}

/** Zoals [headerPositions], maar met een label per regel: dat van het eerste ding erop. */
fun rowPositions(sections: List<Section>, columns: Int, before: Int, label: (UiItem) -> String): List<Pair<String, Int>> {
    var at = before
    return sections.flatMap { section ->
        if (section.header != null) at++
        (section.items.indices step columns).map { label(section.items[it]) to at++ }
    }
}

/** Lange lijst met kopjes die blijven staan en een schuifbalk met letter of datum. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SectionedList(
    sections: List<Section>,
    layout: ListLayout,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    top: List<@Composable () -> Unit> = emptyList(),
    extra: LazyListScope.() -> Unit = {},
    /** Wat de schuifbalk per regel toont, als er geen kopjes zijn die dat doen. */
    scrollLabel: ((UiItem) -> String)? = null,
    /** Een eigen tegel in plaats van [ItemTile]. */
    cell: (@Composable (UiItem, Modifier) -> Unit)? = null,
) {
    val scrollTop = LocalScrollTop.current
    LaunchedEffect(scrollTop, state) { scrollTop.collect { state.animateScrollToItem(0) } }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val gap = layout.gap ?: if (layout.titles) 12.dp else 4.dp
        // Op een breed scherm mogen de tegels wat groter.
        val tile = layout.tile?.let { if (isWide(maxWidth, maxHeight)) it * 1.2f else it }
        val columns = tile?.let { ((maxWidth - layout.edge * 2 + gap) / (it + gap)).toInt().coerceAtLeast(2) } ?: 1
        val positions = remember(sections, columns, top.size) {
            if (scrollLabel == null) headerPositions(sections, columns, top.size)
            else rowPositions(sections, columns, top.size, scrollLabel)
        }
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            top.forEachIndexed { index, content -> item(key = "top$index") { content() } }
            sections.forEach { section ->
                if (section.header != null) stickyHeader(key = "h:${section.header}") { Header(section.header) }
                if (layout.tile == null) {
                    items(section.items.size, key = { section.items[it].key }) { index ->
                        val item = section.items[index]
                        if (index > 0) SongLineAbove(item)
                        ItemRow(item)
                    }
                } else {
                    // Niet vooraf in rijen knippen: dat zou elk item meteen maken.
                    val count = section.items.size
                    fun row(index: Int) = section.items.subList(index * columns, minOf((index + 1) * columns, count))
                    items((count + columns - 1) / columns, key = { section.items[it * columns].key }) { index ->
                        val cells = row(index)
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = layout.edge, vertical = gap / 2),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            cells.forEach {
                                if (cell != null) cell(it, Modifier.weight(1f))
                                else ItemTile(it, layout.ratio, Modifier.weight(1f), layout.titles)
                            }
                            repeat(columns - cells.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            extra()
        }
        FastScroller(state, { at -> positions.lastOrNull { it.second <= at }?.first.orEmpty() }, Modifier.align(Alignment.TopEnd))
    }
}

/** Tussen nummers een lijntje, uitgelijnd met de titel; andere regels krijgen niets. */
@Composable
fun SongLineAbove(item: UiItem) {
    if (!item.key.startsWith("song:")) return
    // Zonder plaatje begint de titel vooraan.
    SongDivider(MaterialTheme.colorScheme.onSurface, start = if (item.cover == null) 16.dp else 88.dp)
}

@Composable
private fun Header(text: String) {
    Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Text(
            text,
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
    }
}
