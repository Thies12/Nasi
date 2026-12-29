package nl.nasi.app.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.lock.PIN_LENGTH
import nl.nasi.app.ui.wizard.ErrorText
import nl.nasi.app.ui.wizard.StepTitle

/** Lager dan dit (telefoon op zijn kant) staat het cijferblok rechts. */
private val LOW = 480.dp

/**
 * Titel, bolletjes, foutmelding en cijferblok. Geeft de code door bij het vierde cijfer; een nieuwe [round]
 * maakt de bolletjes weer leeg. [embedded] is voor binnen een pagina die zelf al schuift.
 */
@Composable
fun PinEntry(
    title: String,
    text: String,
    error: String?,
    round: Int,
    enabled: Boolean,
    onPin: (String) -> Unit,
    embedded: Boolean = false,
    onFingerprint: (() -> Unit)? = null,
    footer: @Composable () -> Unit = {},
) {
    // Bewust alleen in het geheugen: een pincode hoort niet in de bewaarde schermtoestand.
    var digits by remember(round) { mutableStateOf("") }
    val top: @Composable () -> Unit = {
        StepTitle(title, text, centered = true)
        PinDots(digits.length)
        Box(Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.Center) { ErrorText(error) }
    }
    val pad: @Composable (Dp) -> Unit = { keySize ->
        PinPad(
            keySize = keySize,
            enabled = enabled,
            onDigit = { digit ->
                if (digits.length < PIN_LENGTH) {
                    digits += digit
                    if (digits.length == PIN_LENGTH) onPin(digits)
                }
            },
            onErase = { if (digits.length < PIN_LENGTH) digits = digits.dropLast(1) },
            onFingerprint = onFingerprint,
        )
    }
    if (embedded) {
        Centered(Modifier.fillMaxWidth()) {
            top()
            pad(76.dp)
            footer()
        }
    } else {
        FullScreen(top, pad, footer)
    }
}

@Composable
private fun FullScreen(top: @Composable () -> Unit, pad: @Composable (Dp) -> Unit, footer: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        val height = maxHeight
        if (height < LOW) {
            Row(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                Half(height) {
                    top()
                    footer()
                }
                Half(height) { pad(64.dp) }
            }
        } else {
            Scrolling(Modifier.widthIn(max = 420.dp).fillMaxWidth(), height) {
                top()
                pad(if (height < 640.dp) 64.dp else 76.dp)
                footer()
            }
        }
    }
}

@Composable
private fun RowScope.Half(height: Dp, content: @Composable ColumnScope.() -> Unit) =
    Scrolling(Modifier.weight(1f), height, content)

/** Gecentreerd, en schuiven als het met grote letters niet past. */
@Composable
private fun Scrolling(modifier: Modifier, height: Dp, content: @Composable ColumnScope.() -> Unit) {
    Centered(modifier.verticalScroll(rememberScrollState()).heightIn(min = height).padding(16.dp), content)
}

@Composable
private fun Centered(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}
