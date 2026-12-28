package nl.nasi.tv.play

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import nl.nasi.link.Item

/** De speler met een mediasessie, zodat de afspeeltoetsen van de afstandsbediening werken. */
@OptIn(UnstableApi::class)
class Playback(context: Context, allowed: (String) -> Boolean, listener: Player.Listener) {
    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(DataSource.Factory { GuardedSource(allowed) }))
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
            true,
        )
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .build()

    private val session = MediaSession.Builder(context, player).build()

    init {
        player.addListener(listener)
    }

    fun play(items: List<Item>, index: Int, positionMs: Long, paused: Boolean) {
        player.setMediaItems(items.map(::mediaItem), index, positionMs.coerceAtLeast(0))
        player.playWhenReady = !paused
        player.prepare()
    }

    private fun mediaItem(item: Item) = MediaItem.Builder()
        .setUri(item.url)
        .setMimeType(item.mime)
        .setMediaMetadata(
            MediaMetadata.Builder().setTitle(item.title).setArtist(item.artist).setAlbumTitle(item.album).build(),
        )
        .build()

    fun release() {
        session.release()
        player.release()
    }
}
