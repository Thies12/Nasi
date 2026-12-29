package nl.nasi.app

import android.app.Application
import androidx.compose.runtime.staticCompositionLocalOf
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader

/** Voor de schermen die alleen op de telefoon bestaan. */
val LocalApp = staticCompositionLocalOf<AppContainer> { error("Geen AppContainer") }

class NasiApp : Application(), SingletonImageLoader.Factory {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun newImageLoader(context: PlatformContext): ImageLoader = container.imageLoader
}
