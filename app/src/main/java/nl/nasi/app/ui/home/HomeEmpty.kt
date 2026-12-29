package nl.nasi.app.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.displayName
import nl.nasi.app.ui.shell.rootFor

/** Tijdens de allereerste keer zoeken, als er nog niets is. */
@Composable
fun Fetching() {
    Text(
        "Je bestanden worden opgehaald.",
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun ScanError(error: String) {
    val container = LocalContainer.current
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(error, color = MaterialTheme.colorScheme.error)
        TextButton(onClick = { container.mediaIndex.refresh() }) { Text("Opnieuw proberen") }
    }
}

/** Zolang er nog niets gevonden is, kun je meteen de mappen in. */
@Composable
fun RootButtons() {
    val container = LocalContainer.current
    val account by container.account.collectAsStateWithLifecycle()
    val shared by container.showShared.collectAsStateWithLifecycle()
    val actions = LocalActions.current
    val root = account?.rootFor(shared) ?: return
    OutlinedButton(onClick = { actions.openFolder(root) }, Modifier.fillMaxWidth().padding(16.dp)) {
        Text(root.displayName(account))
    }
}

/** Niets te zien: uploaden kan meteen. */
@Composable
fun HomeEmpty(modifier: Modifier = Modifier) {
    val container = LocalContainer.current
    val actions = LocalActions.current
    val account by container.account.collectAsStateWithLifecycle()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val target = account?.personalRoot ?: return@rememberLauncherForActivityResult
        if (uris.isNotEmpty()) {
            container.transferManager.enqueueUploads(uris, target)
            actions.showTransfers()
        }
    }
    Message(
        Icons.Rounded.CloudUpload,
        "Nog niets te zien",
        "Zet foto's, video's of muziek op de NAS. Trek omlaag om opnieuw te zoeken.",
        modifier,
        button = "Uploaden naar Mijn map",
        onButton = { pick.launch(arrayOf("*/*")) },
    )
}
