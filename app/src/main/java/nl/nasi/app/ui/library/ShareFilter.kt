package nl.nasi.app.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry

enum class ShareFilter(val label: String) {
    ALL("Alles"), PERSONAL("Mijn map"), SHARED("Gezamenlijk");

    fun apply(entries: List<NasEntry>, account: NasAccount?): List<NasEntry> = when (this) {
        ALL -> entries
        PERSONAL -> entries.filter { it.path.share == account?.personalShare }
        SHARED -> entries.filter { it.path.share == account?.sharedShare }
    }
}

@Composable
fun FilterChips(selected: ShareFilter, onSelect: (ShareFilter) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShareFilter.entries.forEach { filter ->
            FilterChip(selected = filter == selected, onClick = { onSelect(filter) }, label = { Text(filter.label) })
        }
    }
}
