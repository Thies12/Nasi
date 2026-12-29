package nl.nasi.app.ui.transfers

import androidx.compose.foundation.lazy.rememberLazyListState
import nl.nasi.app.ui.common.WithScrollbar
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.transfer.Transfer
import nl.nasi.app.data.transfer.TransferState
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.NasiTopBar

private val GROUPS = listOf(
    "Bezig" to setOf(TransferState.RUNNING),
    "Wachtend" to setOf(TransferState.WAITING),
    "Mislukt" to setOf(TransferState.FAILED, TransferState.CANCELLED),
    "Klaar" to setOf(TransferState.DONE),
)

@Composable
fun TransfersScreen() {
    val manager = LocalContainer.current.transferManager
    val transfers by manager.transfers.collectAsStateWithLifecycle(emptyList())
    val finished = transfers.any { it.state != TransferState.RUNNING && it.state != TransferState.WAITING }

    Scaffold(
        topBar = {
            NasiTopBar("Overdracht", back = true) {
                if (finished) TextButton(onClick = manager::clearFinished) { Text("Lijst opschonen") }
            }
        },
    ) { padding ->
        if (transfers.isEmpty()) {
            Message(
                Icons.Rounded.SwapVert,
                "Niets onderweg",
                "Hier zie je je uploads en downloads. Downloads staan daarna in Downloads/Nasi.",
                Modifier.padding(padding),
            )
            return@Scaffold
        }
        val rows = rememberLazyListState()
        WithScrollbar(rows) { place ->
            LazyColumn(place.padding(padding).fillMaxSize(), state = rows, contentPadding = PaddingValues(bottom = 24.dp)) {
                GROUPS.forEach { (title, states) ->
                    section(title, transfers.filter { it.state in states }.asReversed()) { transfer ->
                        TransferRow(transfer, { manager.cancel(transfer.id) }, { manager.retry(transfer.id) })
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: String,
    transfers: List<Transfer>,
    row: @Composable (Transfer) -> Unit,
) {
    if (transfers.isEmpty()) return
    item(key = title) {
        Text(
            title,
            Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
    }
    items(transfers, key = { it.id }) { row(it) }
}
