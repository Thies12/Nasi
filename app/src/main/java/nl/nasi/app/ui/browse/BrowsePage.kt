package nl.nasi.app.ui.browse

import nl.nasi.app.ui.common.computed
import nl.nasi.app.ui.common.Loading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import nl.nasi.app.data.library.Catalog
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.NasiTopBar
import nl.nasi.app.ui.library.ShareFilter

/**
 * Wat er onder een chip staat. [source] is het stuk van het overzicht waar hij van afhangt. Met [sections]
 * staat de volgorde vast (tijdlijn); anders maakt [items] de lijst en kiest de gebruiker uit [sorts].
 * [items] en [sections] draaien buiten de main thread.
 */
class Chip(
    val label: String,
    val source: (Catalog) -> Any,
    val layout: ListLayout = ListLayout(),
    val sorts: List<Sort> = listOf(Sort.NAME, Sort.ADDED, Sort.OPENED),
    val sections: ((Catalog, NasAccount?, ShareFilter) -> List<Section>)? = null,
    /** Tegelbreedte te kiezen (foto's). */
    val resizable: Boolean = false,
    /** Wisselen tussen lijst en raster (bibliotheek). */
    val switchable: Boolean = false,
    val items: (Catalog, NasAccount?) -> List<UiItem> = { _, _ -> emptyList() },
)

private val TILE_SIZES = listOf(76, 112, 170)

fun ShareFilter.share(account: NasAccount?): String? = when (this) {
    ShareFilter.ALL -> null
    ShareFilter.PERSONAL -> account?.personalShare
    ShareFilter.SHARED -> account?.sharedShare
}

/** Video's, Foto's, Muziek en Bibliotheek: chips, filter, sorteren en een lange lijst. */
@Composable
fun BrowsePage(title: String, chips: List<Chip>, initial: Int = 0, back: Boolean = false) {
    val container = LocalContainer.current
    val scanning by container.mediaIndex.progress.collectAsStateWithLifecycle()
    var chip by rememberSaveable { mutableIntStateOf(initial.coerceIn(chips.indices)) }
    var filter by rememberSaveable { mutableStateOf(ShareFilter.ALL) }
    // Elke chip onthoudt zijn eigen plek.
    val holder = rememberSaveableStateHolder()

    Scaffold(topBar = { NasiTopBar(title, back = back, cast = true) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Chips(chips.map { it.label }, chip) { chip = it }
            if (scanning != null) LinearProgressIndicator(Modifier.fillMaxWidth())
            holder.SaveableStateProvider(chip) {
                Content(chips[chip], chip, filter, scanning != null) { filter = it }
            }
        }
    }
}

@Composable
fun Chips(chips: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        chips.forEachIndexed { index, label ->
            FilterChip(selected = index == selected, onClick = { onSelect(index) }, label = { Text(label) })
        }
    }
}

@Composable
private fun Content(chip: Chip, index: Int, filter: ShareFilter, scanning: Boolean, onFilter: (ShareFilter) -> Unit) {
    val container = LocalContainer.current
    val library by container.library.collectAsStateWithLifecycle()
    val account by container.account.collectAsStateWithLifecycle()
    val progress by container.progressStore.state.collectAsStateWithLifecycle()
    val hasShared = account?.sharedRoot != null
    var sort by rememberSaveable { mutableStateOf(chip.sorts.first()) }
    var size by rememberSaveable { mutableIntStateOf(1) }
    var grid by rememberSaveable { mutableStateOf(container.uiPrefs.libraryGrid) }
    var columns by remember { mutableIntStateOf(1) }
    var jumping by remember { mutableStateOf(false) }
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val catalog = library.catalog
    // Alleen bij "Laatst geopend" telt mee wat er geopend is.
    val recent = if (sort == Sort.OPENED) progress.recent else null
    val prepared = computed("chip$index", chip.source(catalog), filter, account, sort, recent) {
        chip.sections?.invoke(catalog, account, filter) ?: run {
            val share = filter.share(account)
            val items = chip.items(catalog, account).filter { share == null || it.folder?.share == share }
            arrange(items, sort, recent.orEmpty().map { it.path.toUriString() })
        }
    }
    val sections = prepared.orEmpty()
    val layout = when {
        chip.resizable -> chip.layout.copy(tile = TILE_SIZES[size].dp)
        chip.switchable -> if (grid) ListLayout(140.dp) else ListLayout()
        else -> chip.layout
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (hasShared) Choice(filter.label, ShareFilter.entries.map { it.label }) { onFilter(ShareFilter.entries[it]) }
        if (chip.sections == null) Choice(sort.label, chip.sorts.map { it.label }) { sort = chip.sorts[it] }
        Box(Modifier.weight(1f))
        if (chip.sections != null) {
            IconButton(onClick = { jumping = true }) { Icon(Icons.Rounded.CalendarMonth, "Spring naar maand") }
        }
        if (chip.resizable) {
            IconButton(onClick = { size = (size + 1) % TILE_SIZES.size }) {
                Icon(Icons.Rounded.PhotoSizeSelectLarge, "Grotere of kleinere tegels")
            }
        }
        if (chip.switchable) {
            IconButton(onClick = {
                grid = !grid
                container.uiPrefs.libraryGrid = grid
            }) {
                if (grid) Icon(Icons.AutoMirrored.Rounded.ViewList, "Toon als lijst")
                else Icon(Icons.Rounded.GridView, "Toon als raster")
            }
        }
    }
    // Alleen de allereerste keer; daarna blijft de vorige lijst staan tot de nieuwe klaar is.
    if (prepared == null) {
        Loading()
        return
    }
    if (sections.all { it.items.isEmpty() }) {
        val text = if (scanning) "Nasi zoekt nog verder." else "Trek op Start omlaag om opnieuw te zoeken."
        Message(Icons.Rounded.SearchOff, "Niets gevonden", text)
        return
    }
    SectionedList(sections, layout, state = state, onColumns = { columns = it })
    if (jumping) {
        JumpDialog(headerPositions(sections, columns, 0), onClose = { jumping = false }) {
            jumping = false
            scope.launch { state.scrollToItem(it) }
        }
    }
}

/** Per jaar de maanden naast elkaar, zodat meerdere jaren tegelijk in beeld staan. [places] zijn "Maart 2024". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JumpDialog(places: List<Pair<String, Int>>, onClose: () -> Unit, onJump: (Int) -> Unit) {
    val years = places.groupBy { it.first.substringAfterLast(' ') }.toList()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Spring naar") },
        text = {
            LazyColumn {
                items(years.size) { index ->
                    val (year, months) = years[index]
                    Text(year, style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        months.forEach { (label, position) ->
                            val short = if (label.startsWith("Maart")) "Mrt" else label.take(3)
                            TextButton(
                                onClick = { onJump(position) },
                                modifier = Modifier.semantics { contentDescription = label },
                            ) { Text(short) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Sluiten") } },
    )
}

/** Een knopje dat een keuzelijst opent. */
@Composable
private fun Choice(current: String, options: List<String>, onChoose: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Text(current)
            Icon(Icons.Rounded.ArrowDropDown, null)
        }
        DropdownMenu(open, { open = false }) {
            options.forEachIndexed { index, label ->
                DropdownMenuItem(text = { Text(label) }, onClick = {
                    open = false
                    onChoose(index)
                })
            }
        }
    }
}
