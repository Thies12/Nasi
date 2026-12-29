package nl.nasi.app.cast

import android.content.Context
import androidx.mediarouter.media.MediaControlIntent
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.CastMediaControlIntent

/** Een tv om op af te spelen; [nasi] is er een met Nasi TV, [speaker] is een Sonos en kan alleen muziek. */
data class CastTarget(val id: String, val name: String, val nasi: Boolean = false, val speaker: Boolean = false)

/** Zoekt Chromecasts. Een apparaat kiezen start vanzelf een Cast-sessie. */
class CastDevices(context: Context, private val onChanged: (List<CastTarget>) -> Unit) {
    private val router = MediaRouter.getInstance(context)
    private val selector = MediaRouteSelector.Builder()
        .addControlCategory(CastMediaControlIntent.categoryForCast(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID))
        .addControlCategory(MediaControlIntent.CATEGORY_REMOTE_PLAYBACK)
        .build()

    private val callback = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = publish()
        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = publish()
        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = publish()
    }

    /** Alleen zoeken terwijl de keuzelijst open staat. */
    fun scan(active: Boolean) {
        if (!active) return router.removeCallback(callback)
        router.addCallback(selector, callback, MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN)
        publish()
    }

    /** Onwaar als de tv niet meer te vinden is. */
    fun select(id: String): Boolean {
        val route = router.routes.firstOrNull { it.id == id } ?: return false
        // Na een mislukte of beëindigde sessie staat hij soms nog gekozen; opnieuw kiezen doet dan niets.
        if (route.isSelected) router.unselect(MediaRouter.UNSELECT_REASON_STOPPED)
        router.selectRoute(route)
        return true
    }

    private fun publish() {
        val found = router.routes.filter { !it.isDefault && it.matchesSelector(selector) }
        onChanged(found.map { CastTarget(it.id, it.name) })
    }
}
