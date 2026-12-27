package nl.nasi.app.ui.video

import android.content.Context
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import nl.nasi.app.AppContainer
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath

private const val SEEK_MS = 10_000L
private const val SAVE_EVERY_MS = 3_000L

/** De videospeler; blijft bestaan als je het apparaat draait. */
@OptIn(UnstableApi::class)
class VideoViewModel(context: Context, private val container: AppContainer, private val path: NasPath) : ViewModel() {
    private val failure = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = failure.asStateFlow()

    private val playing = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = playing.asStateFlow()

    val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext)
        .setMediaSourceFactory(DefaultMediaSourceFactory(container.dataSourceFactory))
        .setSeekBackIncrementMs(SEEK_MS)
        .setSeekForwardIncrementMs(SEEK_MS)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
            true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    init {
        container.music.pause()
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                failure.value = describe(error)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing.value = isPlaying
                container.videoBusy = isPlaying
                if (!isPlaying) save()
            }
        })
        player.setMediaItem(MediaItem.fromUri(path.toUriString()), container.progressStore.position(path))
        player.prepare()
        player.play()
        viewModelScope.launch {
            while (isActive) {
                delay(SAVE_EVERY_MS)
                if (player.isPlaying) save()
            }
        }
    }

    private fun describe(error: PlaybackException): String = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> NasException.Reason.NOT_FOUND.text
        in 2000..2999 -> NasException.Reason.INTERRUPTED.text
        else -> "Deze video kan op dit apparaat niet afgespeeld worden."
    }

    fun retry() {
        failure.value = null
        player.prepare()
        player.play()
    }

    private var onTv = false

    /** De tv neemt het over: hier pauzeren en de plek niet meer zelf bewaren. */
    fun toTv(): Long {
        val at = player.currentPosition
        if (!onTv) pause()
        onTv = true
        return at
    }

    /** Verder op de telefoon waar de tv was. */
    fun backFromTv(position: Long?) {
        if (!onTv) return
        onTv = false
        if (position != null) player.seekTo(position)
        player.play()
    }

    fun pause() {
        player.pause()
        save()
    }

    private fun save() {
        if (onTv) return
        val duration = player.duration
        if (duration == C.TIME_UNSET || duration <= 0) return
        container.progressStore.savePosition(path, player.currentPosition, duration)
    }

    override fun onCleared() {
        save()
        container.videoBusy = false
        player.release()
    }
}
