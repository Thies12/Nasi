package nl.nasi.app.ui.video

import android.view.View
import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.ErrorMessage
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.SystemBars

/** Video op het hele scherm; de knoppen van Media3 verdwijnen vanzelf. */
@OptIn(UnstableApi::class)
@Composable
fun VideoScreen(path: NasPath) {
    val container = LocalContainer.current
    val context = LocalContext.current
    val actions = LocalActions.current
    val model = viewModel { VideoViewModel(context, container, path) }
    val error by model.error.collectAsStateWithLifecycle()
    val playing by model.isPlaying.collectAsStateWithLifecycle()
    var controls by remember { mutableStateOf(false) }
    SystemBars(hidden = true)
    // Draaien herstart de activiteit ook; dan moet de video gewoon doorlopen.
    val activity = LocalActivity.current
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (activity?.isChangingConfigurations != true) model.pause() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    player = model.player
                    setShowSubtitleButton(true)
                    setShowNextButton(false)
                    setShowPreviousButton(false)
                    setControllerVisibilityListener(
                        PlayerView.ControllerVisibilityListener { controls = it == View.VISIBLE },
                    )
                    // Eerst tonen, dan verdwijnt de titelbalk samen met de knoppen.
                    showController()
                }
            },
            update = { it.keepScreenOn = playing },
            onRelease = { it.player = null },
            modifier = Modifier.fillMaxSize(),
        )
        if (error != null) {
            ErrorMessage(error!!, Modifier.background(Color.Black.copy(alpha = 0.85f)), model::retry)
        }
        if (controls || error != null) {
            Row(
                Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.5f)).statusBarsPadding().padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = actions::back) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Terug", tint = Color.White)
                }
                Text(path.name, Modifier.padding(horizontal = 8.dp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
