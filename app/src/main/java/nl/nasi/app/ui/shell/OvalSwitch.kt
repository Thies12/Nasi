package nl.nasi.app.ui.shell

import nl.nasi.app.ui.theme.thinBorder
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.nasi.app.ui.common.motionAllowed

/** Een helft van de ovale schakelaar. */
class SwitchHalf(val label: String, val icon: ImageVector)

/** Ovaal met twee helften en een kleurvlak dat naar de gekozen kant schuift. */
@Composable
fun OvalSwitch(
    left: SwitchHalf,
    right: SwitchHalf,
    rightSelected: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier.height(52.dp).clip(CircleShape).border(thinBorder(), CircleShape),
    ) {
        val half = maxWidth / 2
        val offset by animateDpAsState(
            if (rightSelected) half else 0.dp,
            if (motionAllowed()) spring(dampingRatio = 0.75f, stiffness = 500f) else snap(),
            label = "schakelaar",
        )
        Box(
            Modifier.offset(x = offset).width(half).fillMaxHeight().padding(4.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Row(Modifier.fillMaxSize()) {
            Half(left, !rightSelected, Modifier.weight(1f)) { onChange(false) }
            Half(right, rightSelected, Modifier.weight(1f)) { onChange(true) }
        }
    }
}

@Composable
private fun Half(half: SwitchHalf, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color: Color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val scale = LocalDensity.current.fontScale
    val size = (10f * minOf(scale, 1.15f) / scale).sp
    Column(
        modifier.fillMaxHeight().selectable(selected, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(half.icon, null, Modifier.size(22.dp), tint = color)
        Text(half.label, color = color, fontSize = size, lineHeight = size * 1.2f, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
