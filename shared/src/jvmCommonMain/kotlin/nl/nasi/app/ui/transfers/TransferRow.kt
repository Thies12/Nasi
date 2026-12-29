package nl.nasi.app.ui.transfers

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.transfer.Transfer
import nl.nasi.app.data.transfer.TransferDirection
import nl.nasi.app.data.transfer.TransferState
import nl.nasi.app.ui.common.formatSize

private fun Transfer.status(): String = when (state) {
    TransferState.WAITING -> error?.let { "$it We proberen het zo weer." } ?: "Wacht op zijn beurt"
    TransferState.RUNNING ->
        if (total > 0) "${formatSize(bytes)} van ${formatSize(total)}" else formatSize(bytes)
    TransferState.DONE -> if (total >= 0) "Klaar · ${formatSize(total)}" else "Klaar"
    TransferState.FAILED -> error ?: "Mislukt"
    TransferState.CANCELLED -> "Geannuleerd"
}

@Composable
fun TransferRow(transfer: Transfer, onCancel: () -> Unit, onRetry: () -> Unit) {
    val upload = transfer.direction == TransferDirection.UPLOAD
    ListItem(
        leadingContent = {
            Icon(
                if (upload) Icons.Rounded.Upload else Icons.Rounded.Download,
                if (upload) "Upload" else "Download",
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        headlineContent = { Text(transfer.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Column {
                val failed = transfer.state == TransferState.FAILED
                Text(
                    transfer.status(),
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (transfer.state == TransferState.RUNNING) Progress(transfer)
            }
        },
        trailingContent = {
            when (transfer.state) {
                TransferState.WAITING, TransferState.RUNNING ->
                    IconButton(onClick = onCancel) { Icon(Icons.Rounded.Close, "${transfer.name} annuleren") }
                TransferState.FAILED, TransferState.CANCELLED ->
                    IconButton(onClick = onRetry) { Icon(Icons.Rounded.Refresh, "${transfer.name} opnieuw proberen") }
                TransferState.DONE -> Unit
            }
        },
    )
}

@Composable
private fun Progress(transfer: Transfer) {
    val modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    if (transfer.total > 0) {
        LinearProgressIndicator(
            progress = { transfer.bytes / transfer.total.toFloat() },
            modifier = modifier,
            drawStopIndicator = {},
        )
    } else {
        LinearProgressIndicator(modifier)
    }
}
