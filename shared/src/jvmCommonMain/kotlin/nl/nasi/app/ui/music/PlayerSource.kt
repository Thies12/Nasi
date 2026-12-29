package nl.nasi.app.ui.music

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.playback.MusicPlayer
import nl.nasi.app.playback.MusicState

/** Shuffle en herhalen; alleen bij muziek op de telefoon. */
data class PlayModes(val shuffle: Boolean, val repeatMode: Int, val toggleShuffle: () -> Unit, val nextRepeat: () -> Unit)

/** De tv of speaker waarop het speelt. */
data class TvInfo(val deviceName: String, val volume: Float, val speaker: Boolean, val setVolume: (Float) -> Unit)

/** Een eigen volumeschuif; alleen waar het apparaat er zelf geen knoppen voor heeft. */
data class VolumeControl(val level: Float, val set: (Float) -> Unit)

/** Wat de speler nodig heeft, of het nu op de telefoon of op de tv speelt. */
interface PlayerSource {
    val cover: NasEntry?
    val title: String
    val artist: String
    val isPlaying: Boolean

    /** Ook waar tijdens het laden van het volgende nummer. */
    val wantsPlay: Boolean get() = isPlaying
    val error: String?
    val queue: List<NasEntry>
    val index: Int
    val previousIndex: Int?
    val nextIndex: Int?
    val position: Long
    val duration: Long
    val modes: PlayModes? get() = null
    val tv: TvInfo? get() = null
    val volume: VolumeControl? get() = null

    /** Video: 10 seconden terug en vooruit in plaats van vorige en volgende. */
    val skips: Boolean get() = false

    /** Onwaar als er niets af te spelen valt (een foto op de tv). */
    val playable: Boolean get() = true

    fun togglePlay()
    fun previous()
    fun next()
    fun seekTo(positionMs: Long)
    fun playAt(index: Int)
}

class MusicSource(
    private val state: MusicState,
    private val music: MusicPlayer,
    override val volume: VolumeControl? = null,
) : PlayerSource {
    override val cover get() = state.current
    override val title get() = state.title
    override val artist get() = state.artist
    override val isPlaying get() = state.isPlaying
    override val wantsPlay get() = state.wantsPlay
    override val error get() = state.error
    override val queue get() = state.queue
    override val index get() = state.index
    override val previousIndex get() = state.previousIndex
    override val nextIndex get() = state.nextIndex
    override val position get() = music.position
    override val duration get() = music.duration
    override val modes get() = PlayModes(state.shuffle, state.repeatMode, music::toggleShuffle, music::nextRepeatMode)

    override fun togglePlay() = music.togglePlay()
    override fun previous() = music.previous()
    override fun next() = music.next()
    override fun seekTo(positionMs: Long) = music.seekTo(positionMs)
    override fun playAt(index: Int) = music.playAt(index)
}
