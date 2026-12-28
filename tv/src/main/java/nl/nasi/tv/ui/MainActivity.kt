package nl.nasi.tv.ui

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import nl.nasi.tv.Screen
import nl.nasi.tv.TvHub
import nl.nasi.tv.TvService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTurnScreenOn(true)
        TvService.start(this)
        showDemo(this, intent)
        setContent { TvApp() }
        onBackPressedDispatcher.addCallback(this) { stopAndClose() }
        lifecycleScope.launch { TvHub.finish.collect { finish() } }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                TvHub.ui.map { it.keepOn }.distinctUntilChanged().collect(::keepScreenOn)
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        showDemo(this, intent)
    }

    private fun keepScreenOn(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun playing(): Boolean {
        val screen = TvHub.ui.value.screen
        return screen == Screen.MUSIC || screen == Screen.VIDEO || screen == Screen.PHOTO
    }

    /** Terug: wat speelt stopt (de telefoon hoort het) en het scherm gaat dicht. */
    private fun stopAndClose() {
        if (playing()) TvHub.remote?.back()
        finish()
    }

    /** OK, links en rechts tijdens het afspelen; anders doet Android het gewone. */
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val remote = TvHub.remote
        if (remote == null || !playing()) return super.dispatchKeyEvent(event)
        val action: () -> Unit = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> remote::toggle
            KeyEvent.KEYCODE_DPAD_LEFT -> remote::left
            KeyEvent.KEYCODE_DPAD_RIGHT -> remote::right
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> ({})
            else -> return super.dispatchKeyEvent(event)
        }
        if (event.action == KeyEvent.ACTION_DOWN) {
            osdPressed()
            action()
        }
        return true
    }
}
