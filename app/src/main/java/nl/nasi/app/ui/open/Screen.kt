package nl.nasi.app.ui.open

import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import nl.nasi.app.ui.theme.isNasiDark

/** Onwaar als iemand animaties op het apparaat heeft uitgezet. */
@Composable
fun motionOn(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}

/** Eigen bovenbalk van een schermvullend scherm: terug, titel en knoppen. */
@Composable
fun OpenTopBar(title: String, color: Color, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Terug", tint = color) }
        Text(
            title,
            Modifier.weight(1f).padding(horizontal = 8.dp).semantics { heading() },
            color = color,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}

/** [darkStatus] is null als een scherm alleen iets over de onderste balk zegt. */
private class BarWish(val darkStatus: Boolean?, val darkNavigation: Boolean)

/** De laatste wens telt, ook als tijdens een overgang twee schermen tegelijk bestaan. */
private val barWishes = mutableListOf<BarWish>()

/** Donkere of lichte pictogrammen in de balken van Android, passend bij de tekstkleur [on] van het scherm. */
@Composable
fun BarIcons(on: Color) {
    val dark = on.luminance() < 0.5f
    BarWishEffect(dark, dark)
}

/** Alleen de onderste balk van Android, voor een gekleurd vlak onderaan. */
@Composable
fun NavIcons(on: Color) = BarWishEffect(null, on.luminance() < 0.5f)

@Composable
private fun BarWishEffect(darkStatus: Boolean?, darkNavigation: Boolean) {
    val activity = LocalActivity.current ?: return
    val view = LocalView.current
    val themeDark = isNasiDark()
    DisposableEffect(darkStatus, darkNavigation, themeDark) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        fun apply() {
            controller.isAppearanceLightStatusBars = barWishes.lastOrNull { it.darkStatus != null }?.darkStatus ?: !themeDark
            controller.isAppearanceLightNavigationBars = barWishes.lastOrNull()?.darkNavigation ?: !themeDark
        }
        val wish = BarWish(darkStatus, darkNavigation)
        barWishes.add(wish)
        apply()
        onDispose {
            barWishes.remove(wish)
            apply()
        }
    }
}
