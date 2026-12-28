package nl.nasi.app.ui.document

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import nl.nasi.app.data.document.DocumentType
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.NasiTopBar

/** Waar als Nasi dit zelf kan tonen. */
fun canShowDocument(name: String): Boolean = DocumentType.of(name) != null

@Composable
fun DocumentScreen(path: NasPath) {
    val container = LocalContainer.current
    val actions = LocalActions.current
    val context = LocalContext.current
    val model = viewModel(key = "document:${path.toUriString()}") { DocumentViewModel(container, path) }
    val state by model.state.collectAsStateWithLifecycle()
    val entry by model.entry.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var opening by remember { mutableStateOf(false) }

    val openElsewhere: () -> Unit = {
        if (!opening) {
            opening = true
            scope.launch {
                val problem = try {
                    context.startActivity(model.externalIntent())
                    null
                } catch (_: ActivityNotFoundException) {
                    "Geen app gevonden die dit bestand kan openen."
                } catch (error: NasException) {
                    error.message
                }
                opening = false
                if (problem != null) snackbar.showSnackbar(problem)
            }
        }
    }
    val ready = state !is DocumentState.Loading && !opening

    Scaffold(
        topBar = {
            NasiTopBar(path.name, back = true, menu = false) {
                IconButton(onClick = { entry?.let { actions.download(listOf(it)) } }, enabled = entry != null) {
                    Icon(Icons.Rounded.Download, "Downloaden")
                }
                IconButton(onClick = openElsewhere, enabled = ready) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Openen in andere app")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val area = Modifier.fillMaxSize().padding(padding)
        when (val now = state) {
            is DocumentState.Loading -> Progress(now.percent, area)
            is DocumentState.Pdf -> PdfView(now.pages, area)
            is DocumentState.Page -> Column(area) {
                HtmlView(now.body, Modifier.weight(1f).fillMaxWidth())
                if (now.simplified) SimplifiedNotice(ready, openElsewhere)
            }
            is DocumentState.Failed -> Failed(now.message, model::load, openElsewhere, area)
        }
    }
}

@Composable
private fun Progress(percent: Int?, modifier: Modifier) {
    Column(modifier, Arrangement.Center, Alignment.CenterHorizontally) {
        CircularProgressIndicator()
        Text(if (percent == null) "Openen…" else "Openen… $percent%", Modifier.padding(16.dp))
    }
}

@Composable
private fun Failed(message: String, onRetry: () -> Unit, onElsewhere: () -> Unit, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Message(Icons.Rounded.Description, "Dat lukte niet", message, Modifier.weight(1f), "Opnieuw proberen", onRetry)
        TextButton(onClick = onElsewhere, Modifier.padding(bottom = 16.dp).heightIn(min = 48.dp)) {
            Text("Openen in andere app")
        }
    }
}

@Composable
private fun SimplifiedNotice(enabled: Boolean, onElsewhere: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Vereenvoudigde weergave. Opmaak kan afwijken.",
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onElsewhere, Modifier.heightIn(min = 48.dp), enabled = enabled) {
            Text("Openen in andere app")
        }
    }
}
