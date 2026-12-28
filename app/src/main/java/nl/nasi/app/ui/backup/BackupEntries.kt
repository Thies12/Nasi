package nl.nasi.app.ui.backup

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.backup.BackupStatus
import nl.nasi.app.data.nas.isReadOnly
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.shell.Routes

/** De rij bovenaan in Instellingen. */
@Composable
fun BackupSettingsRow() {
    val container = LocalContainer.current
    val actions = LocalActions.current
    val data by container.backup.data.collectAsStateWithLifecycle()
    val account by container.account.collectAsStateWithLifecycle()
    val asking = data.withStatus(BackupStatus.ASK).size
    val status = when {
        account?.isReadOnly() == true -> "Uit: deze testversie kan alleen kijken"
        asking > 0 -> "${photos(asking)} om te bekijken"
        !data.settings.enabled -> "Uit"
        data.settings.lastRun == 0L -> "Aan, nog geen back-up gemaakt"
        else -> "Aan, laatste back-up ${formatMoment(data.settings.lastRun)}"
    }
    ListItem(
        headlineContent = { Text("Fotoback-up") },
        supportingContent = { Text(status) },
        leadingContent = { Icon(Icons.Rounded.Backup, null) },
        modifier = Modifier.clickable { actions.openPage(Routes.BACKUP) },
    )
}

/** Valt op, en staat er alleen als er iets te bekijken is. */
@Composable
fun BackupReviewCard() {
    val actions = LocalActions.current
    val data by LocalContainer.current.backup.data.collectAsStateWithLifecycle()
    val asking = data.withStatus(BackupStatus.ASK).size
    if (asking == 0) return
    Panel(askTint, onClick = { actions.openPage(Routes.BACKUP_REVIEW) }) {
        Text("${photos(asking)} om te bekijken", style = MaterialTheme.typography.titleLarge)
        Text("Van je telefoon verwijderd. Mogen ze ook van de NAS weg?")
    }
}
