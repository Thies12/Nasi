package nl.nasi.app.playback

import nl.nasi.app.data.library.trackOf
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath

data class MusicState(
    /** null als er geen muziek klaarstaat. */
    val current: NasEntry? = null,
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    /** Wil afspelen, ook als het volgende nummer nog geladen wordt. */
    val wantsPlay: Boolean = false,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val queue: List<NasEntry> = emptyList(),
    val index: Int = 0,
    /** De echte buren in de wachtrij, ook met shuffle; null als er geen is. */
    val previousIndex: Int? = null,
    val nextIndex: Int? = null,
    val error: String? = null,
)

/** De bediening van [PlaybackService] vanuit de app. Alleen op de main thread gebruiken. */
class MusicController(context: Context) {
    private val app = context.applicationContext
    private var controller: MediaController? = null
    private var connecting = false
    private val waiting = mutableListOf<(MediaController) -> Unit>()

    private val current = MutableStateFlow(MusicState())
    val state: StateFlow<MusicState> = current.asStateFlow()

    val position: Long get() = controller?.currentPosition ?: 0L
    val duration: Long get() = controller?.duration?.coerceAtLeast(0) ?: 0L

    private fun withController(action: (MediaController) -> Unit) {
        controller?.let { return action(it) }
        waiting += action
        if (connecting) return
        connecting = true
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).setListener(object : MediaController.Listener {
            override fun onDisconnected(controller: MediaController) {
                this@MusicController.controller = null
                current.value = MusicState()
            }
        }).buildAsync()
        future.addListener({
            connecting = false
            val built = runCatching { future.get() }.getOrNull() ?: return@addListener waiting.clear()
            built.addListener(listener)
            controller = built
            waiting.forEach { it(built) }
            waiting.clear()
            publish(built)
        }, ContextCompat.getMainExecutor(app))
    }

    /** Koppelt aan muziek die al speelt. */
    fun connect() = withController { publish(it) }

    fun play(songs: List<NasEntry>, start: Int, shuffle: Boolean) = withController {
        if (songs.isEmpty()) return@withController
        it.shuffleModeEnabled = shuffle
        // Een wachtrij van duizenden nummers past niet door naar de speler: een stuk rond de start is genoeg.
        val from = (start - KEPT_BEFORE).coerceIn(0, maxOf(0, songs.size - MAX_QUEUE))
        val queue = when {
            songs.size <= MAX_QUEUE -> songs
            shuffle -> songs.shuffled().take(MAX_QUEUE)
            else -> songs.subList(from, from + MAX_QUEUE)
        }
        val first = if (shuffle) queue.indices.random()
        else (start - if (queue === songs) 0 else from).coerceIn(queue.indices)
        it.setMediaItems(queue.map(::toItem), first, 0)
        it.prepare()
        it.play()
    }

    /** Zet een wachtrij klaar op een plek, zonder te gaan spelen. */
    fun load(songs: List<NasEntry>, start: Int, position: Long) = withController {
        if (start !in songs.indices) return@withController
        val from = (start - KEPT_BEFORE).coerceIn(0, maxOf(0, songs.size - MAX_QUEUE))
        it.pause()
        it.setMediaItems(songs.drop(from).take(MAX_QUEUE).map(::toItem), start - from, position)
        it.prepare()
    }

    fun togglePlay() = withController {
        if (it.isPlaying) {
            it.pause()
        } else {
            // Na een fout opnieuw beginnen waar hij was.
            if (it.playbackState == Player.STATE_IDLE) it.prepare()
            if (it.playbackState == Player.STATE_ENDED) it.seekTo(0)
            it.play()
        }
    }

    fun pause() {
        controller?.pause()
    }

    fun next() = withController { it.seekToNext() }
    fun previous() = withController { it.seekToPrevious() }
    fun seekTo(position: Long) = withController { it.seekTo(position) }
    fun playAt(index: Int) = withController {
        it.seekTo(index, 0)
        it.prepare()
        it.play()
    }

    /** Zet de speler klaar op een plek, zonder te gaan spelen. */
    fun moveTo(index: Int, position: Long) = withController {
        if (index < it.mediaItemCount) it.seekTo(index, position)
        it.pause()
    }

    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun nextRepeatMode() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    /** Stopt en leegt de wachtrij (bij uitloggen). */
    fun stop() = withController {
        it.stop()
        it.clearMediaItems()
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = publish(player)
    }

    private fun publish(player: Player) {
        val queue = (0 until player.mediaItemCount).mapNotNull { toEntry(player.getMediaItemAt(it)) }
        val entry = player.currentMediaItem?.let(::toEntry)
        val metadata: MediaMetadata = player.mediaMetadata
        current.value = MusicState(
            current = entry,
            // Zonder gegevens in het bestand: uit de map en de naam.
            title = metadata.title?.toString() ?: entry?.let { trackOf(it, null).title }.orEmpty(),
            artist = metadata.artist?.toString() ?: entry?.let { trackOf(it, null).artist }.orEmpty(),
            isPlaying = player.isPlaying,
            wantsPlay = player.playWhenReady &&
                player.playbackState != Player.STATE_IDLE && player.playbackState != Player.STATE_ENDED &&
                player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE,
            shuffle = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            queue = queue,
            index = player.currentMediaItemIndex,
            previousIndex = player.previousMediaItemIndex.takeIf { it != C.INDEX_UNSET },
            nextIndex = player.nextMediaItemIndex.takeIf { it != C.INDEX_UNSET },
            error = player.playerError?.let(::describe),
        )
    }

    private fun describe(error: PlaybackException): String =
        if (error.errorCode in 2000..2999) NasException.Reason.INTERRUPTED.text
        else "Dit nummer kan niet afgespeeld worden."

    private fun toItem(entry: NasEntry): MediaItem {
        val extras = Bundle().apply {
            putLong(SIZE, entry.size)
            putLong(MODIFIED, entry.modified)
        }
        return MediaItem.Builder()
            .setMediaId(entry.path.toUriString())
            .setMediaMetadata(MediaMetadata.Builder().setExtras(extras).build())
            .build()
    }

    private fun toEntry(item: MediaItem): NasEntry? = runCatching {
        val extras = item.mediaMetadata.extras
        NasEntry(NasPath.parse(item.mediaId), false, extras?.getLong(SIZE) ?: 0, extras?.getLong(MODIFIED) ?: 0)
    }.getOrNull()

    private companion object {
        const val MAX_QUEUE = 500
        const val KEPT_BEFORE = 50
        const val SIZE = "size"
        const val MODIFIED = "modified"
    }
}
