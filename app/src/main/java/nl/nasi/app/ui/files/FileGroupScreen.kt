package nl.nasi.app.ui.files

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.library.FileGroup
import nl.nasi.app.data.library.fileGroups
import nl.nasi.app.ui.browse.Choice
import nl.nasi.app.ui.browse.ListLayout
import nl.nasi.app.ui.browse.SectionedList
import nl.nasi.app.ui.browse.Sort
import nl.nasi.app.ui.common.Loading
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.PageTitle
import nl.nasi.app.ui.common.computed
import nl.nasi.app.ui.shell.HomeTopBar
import nl.nasi.app.ui.shell.currentShare

private val SORTS = listOf(Sort.NAME to "A-Z", Sort.ADDED to "Nieuwst", Sort.OPENED to "Laatst geopend")

/** Alle bestanden van één groep in de gekozen share, met sorteren en zoeken in deze lijst. */
@Composable
fun FileGroupScreen(group: FileGroup) {
    val container = LocalContainer.current
    val library by container.library.collectAsStateWithLifecycle()
    val account by container.account.collectAsStateWithLifecycle()
    val progress by container.progressStore.state.collectAsStateWithLifecycle()
    val share = currentShare() ?: return
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(Sort.NAME) }
    val files = computed("group-$share", library.catalog.documents) {
        fileGroups(library.forShare(share).catalog.documents)[group].orEmpty()
    }
    // Alleen bij "Laatst geopend" telt mee wat er geopend is.
    val recent = if (sort == Sort.OPENED) progress.recent else null
    val sections = files?.let {
        computed("list-$share", it, query, sort, recent) {
            fileList(it, query, sort, recent.orEmpty().map { entry -> entry.path.toUriString() }, account)
        }
    }

    Scaffold(topBar = { HomeTopBar(speakers = false, back = true) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            PageTitle(group.label)
            FilterField(query) { query = it }
            Choice(SORTS.first { it.first == sort }.second, SORTS.map { it.second }) { sort = SORTS[it].first }
            when {
                sections == null -> Loading()
                sections.all { it.items.isEmpty() } -> Message(Icons.Rounded.SearchOff, "Niets gevonden", "Er staat hier niets dat past.")
                else -> SectionedList(sections, ListLayout())
            }
        }
    }
}

@Composable
private fun FilterField(query: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        placeholder = { Text("Zoek in deze lijst") },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = if (query.isEmpty()) null else ({
            IconButton(onClick = { onChange("") }) { Icon(Icons.Rounded.Close, "Wissen") }
        }),
        singleLine = true,
        shape = MaterialTheme.shapes.large,
    )
}
