package nl.nasi.app.cast

import android.content.Context
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.cast.CastPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import java.net.InetAddress

// De hele wachtrij gaat in één bericht naar de tv en dat mag niet groter dan 64 kB zijn.
private const val MAX_QUEUE = 60
private const val TARGET_GONE = "Deze tv is niet meer gevonden. Zet hem aan en probeer opnieuw."

/** Een gewone Chromecast, via de Cast-bibliotheek. Alleen op de main thread gebruiken. */
@OptIn(UnstableApi::class)
class ChromecastLink(
    private val app: Context,
    private val events: TvEvents,
    private val onTargets: (List<CastTarget>) -> Unit,
) : TvLink {
    private var cast: CastContext? = null
    private var player: CastPlayer? = null
    private var devices: CastDevices? = null
    private var media: RemoteMediaClient? = null

    override val position: Long get() = player?.currentPosition?.coerceAtLeast(0) ?: 0
    override val duration: Long get() = player?.duration?.coerceAtLeast(0) ?: 0
    override val maxQueue = MAX_QUEUE
    override val peer: InetAddress? = null

    /** Zonder Google Play-services gebeurt er niets. */
    fun start() {
        val play = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(app)
        if (play != ConnectionResult.SUCCESS) return
        // Gaat er iets mis, dan zijn er gewoon geen Chromecasts.
        runCatching {
            CastContext.getSharedInstance(app, ContextCompat.getMainExecutor(app)).addOnSuccessListener { context ->
                runCatching {
                    player = CastPlayer(context).apply { addListener(playerListener) }
                    context.sessionManager.addSessionManagerListener(sessionListener, CastSession::class.java)
                    devices = CastDevices(app, onTargets)
                    cast = context
                    // Was er al een sessie, dan komt daar geen melding meer van.
                    context.sessionManager.currentCastSession?.takeIf { it.isConnected }?.let(::connected)
                }
            }
        }
    }

    fun scan(active: Boolean) {
        devices?.scan(active)
    }

    /** Loopt er al een sessie, dan is die meteen verbonden; [begin] toont "Verbinden met ...". */
    fun connect(id: String, begin: () -> Unit) {
        cast?.sessionManager?.currentCastSession?.takeIf { it.isConnected }?.let { return connected(it) }
        begin()
        if (devices?.select(id) != true) events.connectFailed(this, TARGET_GONE)
    }

    override fun forget() = Unit

    override fun send(queue: TvQueue) {
        player?.setMediaItems(queue.items, queue.index, queue.positionMs)
    }

    override fun togglePlay() {
        player?.let { if (it.playWhenReady && it.playbackState != Player.STATE_IDLE) it.pause() else it.play() }
    }

    override fun seekTo(positionMs: Long) {
        player?.seekTo(positionMs)
    }

    override fun next() {
        player?.seekToNext()
    }

    override fun previous() {
        player?.seekToPrevious()
    }

    override fun playAt(index: Int) {
        player?.seekTo(index, 0)
    }

    override fun setVolume(volume: Float) {
        runCatching { cast?.sessionManager?.currentCastSession?.volume = volume.toDouble() }
    }

    override fun stopMedia() {
        player?.stop()
    }

    override fun disconnect() {
        cast?.sessionManager?.endCurrentSession(true)
    }

    private fun connected(session: CastSession) {
        val name = session.castDevice?.friendlyName ?: "de tv"
        media?.unregisterCallback(mediaCallback)
        media = session.remoteMediaClient?.also { it.registerCallback(mediaCallback) }
        events.connected(this, name, session.volume.toFloat())
    }

    private fun ended() {
        media?.unregisterCallback(mediaCallback)
        media = null
        events.ended(this)
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val metadata = player.currentMediaItem?.mediaMetadata
            this@ChromecastLink.events.played(
                this@ChromecastLink,
                player.currentMediaItemIndex,
                player.mediaItemCount,
                metadata?.title?.toString(),
                metadata?.artist?.toString(),
                player.playWhenReady && player.playbackState != Player.STATE_IDLE,
            )
        }
    }

    private val mediaCallback = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() {
            val status = media?.mediaStatus ?: return
            val ids = listOfNotNull(status.mediaInfo?.contentId) + status.queueItems.mapNotNull { it.media?.contentId }
            val busy = status.playerState == MediaStatus.PLAYER_STATE_LOADING ||
                status.idleReason == MediaStatus.IDLE_REASON_ERROR
            events.arrived(this@ChromecastLink, ids, busy)
            val failed = status.playerState == MediaStatus.PLAYER_STATE_IDLE &&
                status.idleReason == MediaStatus.IDLE_REASON_ERROR
            if (failed) events.cannotPlay(this@ChromecastLink)
        }
    }

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarting(session: CastSession) {
            events.connecting(this@ChromecastLink, session.castDevice?.friendlyName ?: "de tv")
        }
        override fun onSessionStarted(session: CastSession, sessionId: String) = connected(session)
        override fun onSessionStartFailed(session: CastSession, error: Int) {
            events.connectFailed(this@ChromecastLink)
        }
        override fun onSessionEnding(session: CastSession) = events.ending(this@ChromecastLink)
        override fun onSessionEnded(session: CastSession, error: Int) = ended()
        override fun onSessionResuming(session: CastSession, sessionId: String) = Unit
        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) = Unit
        override fun onSessionResumeFailed(session: CastSession, error: Int) = ended()
        override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
    }
}
