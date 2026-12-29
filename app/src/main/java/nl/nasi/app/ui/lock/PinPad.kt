package nl.nasi.app.ui.lock

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.lock.PIN_LENGTH
import nl.nasi.app.ui.theme.thinBorder

/** Vier bolletjes; laten zien hoeveel cijfers er staan, nooit welke. */
@Composable
fun PinDots(filled: Int) {
    val ink = MaterialTheme.colorScheme.primary
    Row(
        Modifier.clearAndSetSemantics {
            contentDescription = "$filled van $PIN_LENGTH cijfers ingevuld"
            liveRegion = LiveRegionMode.Polite
        },
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        repeat(PIN_LENGTH) { index ->
            val fill = if (index < filled) Modifier.background(ink, CircleShape) else Modifier
            Box(Modifier.size(18.dp).then(fill).border(BorderStroke(2.dp, ink), CircleShape))
        }
    }
}

/** Het cijferblok van drie bij vier; linksonder de vingerafdruk als die er is. */
@Composable
fun PinPad(
    keySize: Dp,
    enabled: Boolean,
    onDigit: (Char) -> Unit,
    onErase: () -> Unit,
    onFingerprint: (() -> Unit)?,
) {
    val gap = if (keySize < 76.dp) 8.dp else 12.dp
    Column(verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = Alignment.CenterHorizontally) {
        listOf("123", "456", "789").forEach { row ->
            KeyRow(keySize) { row.forEach { DigitKey(it, keySize, enabled, onDigit) } }
        }
        KeyRow(keySize) {
            if (onFingerprint == null) {
                Spacer(Modifier.size(keySize))
            } else {
                PinKey(keySize, true, onFingerprint) {
                    Icon(Icons.Rounded.Fingerprint, "Openen met vingerafdruk of gezicht", Modifier.size(32.dp))
                }
            }
            DigitKey('0', keySize, enabled, onDigit)
            PinKey(keySize, enabled, onErase) {
                Icon(Icons.AutoMirrored.Rounded.Backspace, "Laatste cijfer wissen")
            }
        }
    }
}

@Composable
private fun KeyRow(keySize: Dp, content: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(keySize / 4)) { content() }
}

@Composable
private fun DigitKey(digit: Char, keySize: Dp, enabled: Boolean, onDigit: (Char) -> Unit) {
    PinKey(keySize, enabled, { onDigit(digit) }) {
        Text(digit.toString(), style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
private fun PinKey(keySize: Dp, enabled: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val view = LocalView.current
    Surface(
        onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onClick()
        },
        modifier = Modifier.size(keySize).alpha(if (enabled) 1f else 0.4f),
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = thinBorder(),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}
