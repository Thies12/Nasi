package nl.nasi.app.ui.music

import nl.nasi.app.cast.CastManager
import nl.nasi.app.cast.CastState
import nl.nasi.app.data.nas.FileKind

private const val SKIP_MS = 10_000L

class CastSource(private val state: CastState, private val cast: CastManager) : PlayerSource {
    override val cover get() = state.current
    override val title get() = state.title
    override val artist get() = state.artist
    override val isPlaying get() = state.isPlaying
    override val error get() = state.message
    override val queue get() = if (state.kind == FileKind.AUDIO) state.queue else emptyList()
    override val index get() = state.index
    override val previousIndex get() = (state.index - 1).takeIf { it in queue.indices }
    override val nextIndex get() = (state.index + 1).takeIf { it in queue.indices }
    override val position get() = cast.position
    override val duration get() = cast.duration
    override val tv get() = state.deviceName?.let { TvInfo(it, state.volume, state.audioOnly, cast::setVolume) }
    override val skips get() = state.kind == FileKind.VIDEO
    override val playable get() = state.kind == FileKind.VIDEO || state.kind == FileKind.AUDIO

    override fun togglePlay() = cast.togglePlay()
    override fun previous() = if (skips) cast.seekTo(cast.position - SKIP_MS) else cast.previous()
    override fun next() = if (skips) cast.seekTo(cast.position + SKIP_MS) else cast.next()
    override fun seekTo(positionMs: Long) = cast.seekTo(positionMs)
    override fun playAt(index: Int) = cast.playAt(index)
}
