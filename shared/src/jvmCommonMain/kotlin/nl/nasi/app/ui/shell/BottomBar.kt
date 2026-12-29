package nl.nasi.app.ui.shell

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.lerp
import nl.nasi.app.ui.theme.lineColor
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.nasi.app.ui.common.motionAllowed
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.theme.Retro
import nl.nasi.app.ui.theme.LINE_CONTRAST
import nl.nasi.app.ui.theme.Tint
import nl.nasi.app.ui.theme.dimmed
import nl.nasi.app.ui.theme.readable

/** De grote knoppen onderaan. [route] is waar de tab begint. */
enum class Tab(val kind: HomeKind, val icon: ImageVector, val tint: Tint) {
    MUSIC(HomeKind.MUSIC, Icons.Rounded.MusicNote, Tint(Retro.Fuchsia, Retro.Cream, Retro.Mustard, Retro.Ink)),
    FILM(HomeKind.FILM, Icons.Rounded.Movie, Tint(Retro.Orange, Retro.Ink, Retro.Petrol, Retro.Cream)),
    PHOTOS(HomeKind.PHOTOS, Icons.Rounded.PhotoLibrary, Tint(Retro.Avocado, Retro.Cream, Retro.Sand, Retro.Ink)),
    FILES(HomeKind.FILES, Icons.Rounded.Folder, Tint(Retro.Petrol, Retro.Cream, Retro.Orange, Retro.Ink));

    val route: String get() = Routes.home(kind)
}

/** Bij welk tabblad een scherm hoort; null als het bij elk tabblad kan horen. */
fun tabOf(route: String?): Tab? = when (route) {
    Tab.MUSIC.route, Routes.MUSIC, Routes.ARTIST, Routes.ALBUM -> Tab.MUSIC
    Tab.FILM.route, Routes.SERIES -> Tab.FILM
    Tab.PHOTOS.route, Routes.PHOTO_FOLDER -> Tab.PHOTOS
    Tab.FILES.route, Routes.FILE_GROUP -> Tab.FILES
    else -> null
}

private val SHAPE = RoundedCornerShape(12.dp)
private val SIDE = 2.dp
private val EDGE = 4.dp
private val LINE_WIDTH = 28.dp
private val LINE_HEIGHT = 3.dp

@Composable
fun BottomBar(current: Tab, paint: BarPaint, onSelect: (Tab) -> Unit) {
    val amount = paint.amount
    val background = lerp(MaterialTheme.colorScheme.background, paint.tint.base, amount)
    val text = lerp(MaterialTheme.colorScheme.onSurface, paint.tint.on, amount)
    Column(Modifier.fillMaxWidth().background(background)) {
        // Alleen de ongekleurde balk heeft een dunne streep.
        val line = lineColor()
        HorizontalDivider(thickness = 1.dp, color = line.copy(alpha = line.alpha * (1f - amount)))
        Row(
            Modifier
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .then(accentLine(current, paint, background, text))
                .padding(vertical = EDGE),
        ) {
            Tab.entries.forEach { tab ->
                TabButton(tab, tab == current, text, background, Modifier.weight(1f)) { onSelect(tab) }
            }
        }
    }
}

/** Een klein lijntje onder het gekozen tabblad, dat bij wisselen meeschuift. */
@Composable
private fun accentLine(current: Tab, paint: BarPaint, background: Color, text: Color): Modifier {
    val motion = motionAllowed()
    val place = animateFloatAsState(
        current.ordinal.toFloat(),
        if (motion) spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow) else snap(),
        label = "plek",
    )
    val own by animateColorAsState(current.tint.base, if (motion) spring() else snap(), label = "lijn")
    val color = readable(lerp(own, paint.tint.second, paint.amount), background, text, LINE_CONTRAST)
    return Modifier.drawBehind {
        val wide = size.width / Tab.entries.size
        val from = if (layoutDirection == LayoutDirection.Rtl) Tab.entries.size - 1 - place.value else place.value
        val length = LINE_WIDTH.toPx()
        val thick = LINE_HEIGHT.toPx()
        drawRoundRect(
            color,
            Offset(from * wide + (wide - length) / 2, size.height - thick - 2.dp.toPx()),
            Size(length, thick),
            CornerRadius(thick / 2),
        )
    }
}

@Composable
private fun TabButton(
    tab: Tab,
    selected: Boolean,
    text: Color,
    background: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val color by animateColorAsState(
        if (selected) text else dimmed(text, background),
        if (motionAllowed()) spring(stiffness = Spring.StiffnessMediumLow) else snap(),
        label = "tabblad",
    )
    val scale = LocalDensity.current.fontScale
    val size = (13f * minOf(scale, 1.15f) / scale).sp
    Column(
        modifier
            .padding(horizontal = SIDE)
            .clip(SHAPE)
            .selectable(selected, interactionSource = null, indication = null, role = Role.Tab, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(tab.icon, null, Modifier.size(26.dp), tint = color)
        Text(
            tab.kind.label,
            color = color,
            fontSize = size,
            lineHeight = size * 1.3f,
            // Met vier tabbladen past "Bestanden" anders niet op een smalle telefoon.
            letterSpacing = 0.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}
