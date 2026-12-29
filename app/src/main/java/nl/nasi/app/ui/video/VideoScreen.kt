package nl.nasi.app.ui.video

import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import nl.nasi.app.ui.open.OpenTopBar

/** Video op het hele scherm, met eigen bediening over het beeld. */
@OptIn(UnstableApi::class)
@Composable
fun VideoScreen(path: NasPath) {
    val container = LocalContainer.current
    val context = LocalContext.current
    val actions = LocalActions.current
    val model = viewModel { VideoViewModel(context, container, path) }
    val error by model.error.collectAsStateWithLifecycle()
    val playing by model.isPlaying.collectAsStateWithLifecycle()
    val cast = container.cast
    val casting by cast.state.collectAsStateWithLifecycle()
    // Op een speaker is niets te zien: dan speelt de video gewoon hier.
    val onTv = casting.connected && !casting.audioOnly
    LaunchedEffect(onTv) {
        if (onTv) {
            cast.playVideo(path, model.toTv())
        } else {
            model.backFromTv(cast.videoEnd?.takeIf { it.first == path }?.second)
        }
    }
    SystemBars(hidden = !onTv)
    // Draaien herstart de activiteit ook; dan moet de video gewoon doorlopen.
    val activity = LocalActivity.current
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (activity?.isChangingConfigurations != true) model.pause() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    player = model.player
                    useController = false
                }
            },
            update = { it.keepScreenOn = playing },
            onRelease = { it.player = null },
            modifier = Modifier.fillMaxSize(),
        )
        when {
            onTv -> VideoOnTv(casting, actions::back)
            error != null -> {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
                    ErrorMessage(error!!, onRetry = model::retry)
                    OpenTopBar(path.name, MaterialTheme.colorScheme.onBackground, actions::back)
                }
            }
            else -> VideoControls(model.player, path.name, actions::back)
        }
    }
}
