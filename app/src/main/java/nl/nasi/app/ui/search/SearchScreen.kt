package nl.nasi.app.ui.search

import nl.nasi.app.ui.browse.UiItem
import nl.nasi.app.data.nas.NasAccount
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import nl.nasi.app.data.library.ResultType
import nl.nasi.app.data.library.SearchDoc
import nl.nasi.app.data.library.SearchIndex
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.browse.Chips
import nl.nasi.app.ui.browse.ItemRow
import nl.nasi.app.ui.browse.ListLayout
import nl.nasi.app.ui.browse.Section
import nl.nasi.app.ui.browse.SectionedList
import nl.nasi.app.ui.browse.SongLineAbove
import nl.nasi.app.ui.browse.follow
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.BackButton
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.NasiTopBar
import nl.nasi.app.ui.common.displayName
import nl.nasi.app.ui.shell.HomeTopBar
import nl.nasi.app.ui.shell.Routes
import nl.nasi.app.ui.shell.rootFor
import nl.nasi.app.ui.shell.shareFor

private enum class Filter(val label: String, val types: Set<ResultType>) {
    ALL("Alles", ResultType.entries.toSet()),
    MUSIC("Muziek", setOf(ResultType.ARTIST, ResultType.ALBUM, ResultType.SONG)),
    FILM("Film", setOf(ResultType.SERIES, ResultType.VIDEO)),
    PHOTOS("Foto's", setOf(ResultType.PHOTO, ResultType.HOME_VIDEO)),
    FILES("Bestanden", setOf(ResultType.DOCUMENT)),
    FOLDERS("Mappen", setOf(ResultType.FOLDER)),
}

private val GROUPS = mapOf(
    ResultType.ARTIST to "Artiesten",
    ResultType.ALBUM to "Albums",
    ResultType.SONG to "Nummers",
    ResultType.SERIES to "Series",
    ResultType.VIDEO to "Films en afleveringen",
    ResultType.HOME_VIDEO to "Eigen video's",
    ResultType.PHOTO to "Foto's",
    ResultType.FOLDER to "Mappen",
    ResultType.DOCUMENT to "Bestanden",
)

private const val PER_GROUP = 4
private const val MAX_SHOWN = 500

/** Zoeken in de gekozen gedeelde map, of alleen in [within] en wat eronder zit. */
@Composable
fun SearchScreen(within: NasPath?) {
    val container = LocalContainer.current
    val library by container.library.collectAsStateWithLifecycle()
    val scanning by container.mediaIndex.progress.collectAsStateWithLifecycle()
    val account by container.account.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<Found?>(null) }
    val shared by container.showShared.collectAsStateWithLifecycle()
    val share = account?.shareFor(shared)
    val other = account?.takeIf { it.sharedRoot != null }?.rootFor(!shared)
    LaunchedEffect(query, filter, library, account, share) {
        delay(150)
        val chosen = Filter.entries[filter]
        // Zoeken, groeperen en de regels maken: allemaal buiten de main thread.
        results = withContext(Dispatchers.Default) {
            fun hits(search: SearchIndex) = search.search(query, within).filter { it.type in chosen.types }
            if (within != null || share == null) {
                group(query, chosen, hits(library.search), account)
            } else {
                val elsewhere = other?.let { hits(library.forShare(it.share).search).size } ?: 0
                group(query, chosen, hits(library.forShare(share).search), account, share, elsewhere)
            }
        }
    }
    val title = if (within == null) "Zoeken" else "Zoeken in ${within.displayName(account)}"
    Scaffold(
        topBar = {
            // Overal zoeken gebeurt in één share: de schakelaar staat erbij.
            if (within == null) HomeTopBar(search = false) else NasiTopBar(title, back = true, search = false)
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // In een map zoeken heeft de pijl al in de bovenbalk.
                if (within == null) Box(Modifier.padding(start = 4.dp)) { BackButton() }
                SearchField(query, Modifier.weight(1f)) { query = it }
            }
            if (query.isBlank()) {
                if (within == null) BeforeTyping { query = it }
                else Message(Icons.Rounded.Search, "Zoek in deze map", "Ook in de mappen eronder.")
                return@Column
            }
            Chips(Filter.entries.map { it.label }, filter) { filter = it }
            val found = results ?: return@Column
            // Alleen een telling die bij deze zoekopdracht en share hoort.
            if (within == null && found.elsewhere > 0 && found.query == query && found.share == share && other != null) {
                TextButton(
                    onClick = { container.showShared.value = !shared },
                    modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp),
                ) { Text("Ook ${found.elsewhere} in ${other.displayName(account)}") }
            }
            if (found.best == null) {
                if (found.query == query) {
                    if (scanning != null) {
                        Message(Icons.Rounded.SearchOff, "Nog even", "Je bestanden worden opgehaald.")
                    } else {
                        Message(Icons.Rounded.SearchOff, "Niets gevonden", "Probeer minder woorden, of een ander filter.")
                    }
                }
                return@Column
            }
            Results(found, query) { type -> filter = Filter.entries.indexOfFirst { type in it.types && it != Filter.ALL } }
        }
    }
}

private class Group(val type: ResultType, val section: Section, val more: Boolean)

/** Wat er op het scherm komt voor [query]; [best] is null als er niets is. */
private class Found(
    val query: String,
    val best: UiItem?,
    val groups: List<Group>,
    val share: String?,
    /** Zoveel treffers staan er in de andere gedeelde map. */
    val elsewhere: Int,
)

private fun group(
    query: String,
    chosen: Filter,
    found: List<SearchDoc>,
    account: NasAccount?,
    share: String? = null,
    elsewhere: Int = 0,
): Found {
    val best = found.firstOrNull() ?: return Found(query, null, emptyList(), share, elsewhere)
    // Het beste resultaat staat al bovenaan.
    val rest = found.drop(1).groupBy { it.type }
    val limit = if (chosen == Filter.ALL) PER_GROUP else MAX_SHOWN
    val groups = ResultType.entries.mapNotNull { type ->
        val group = rest[type] ?: return@mapNotNull null
        val section = Section(GROUPS.getValue(type), group.take(limit).map { resultItem(it, account) })
        Group(type, section, chosen == Filter.ALL && group.size > PER_GROUP)
    }
    val top = resultItem(best, account).let { it.copy(key = "best:" + it.key) }
    return Found(query, top, groups, share, elsewhere)
}

@Composable
private fun SearchField(query: String, modifier: Modifier, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        placeholder = { Text("Titel, artiest, map…") },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = if (query.isEmpty()) null else ({
            IconButton(onClick = { onChange("") }) { Icon(Icons.Rounded.Close, "Wissen") }
        }),
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
    )
}

@Composable
private fun Results(found: Found, query: String, showAll: (ResultType) -> Unit) {
    val container = LocalContainer.current
    val actions = LocalActions.current
    val best = found.best ?: return
    // Een aangetikt resultaat onthoudt waarnaar gezocht is.
    val remember = { container.uiPrefs.addSearch(query) }
    SectionedList(
        sections = emptyList(),
        layout = ListLayout(),
        extra = {
            item(key = "bestHeader") { Label("Beste resultaat") }
            item(key = best.key) {
                ItemRow(best, Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    remember()
                    actions.follow(best.target)
                }
            }
            found.groups.forEach { group ->
                val type = group.type
                val section = group.section
                item(key = "g:$type") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label(section.header!!, Modifier.weight(1f))
                        if (group.more) {
                            TextButton(onClick = { showAll(type) }) { Text("Alles tonen") }
                        }
                    }
                }
                items(section.items.size, key = { section.items[it].key }) { index ->
                    val item = section.items[index]
                    if (index > 0) SongLineAbove(item)
                    ItemRow(item) {
                        remember()
                        actions.follow(item.target)
                    }
                }
            }
        },
    )
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp), style = MaterialTheme.typography.titleMedium)
}
