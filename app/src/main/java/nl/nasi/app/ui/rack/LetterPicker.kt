package nl.nasi.app.ui.rack

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.Thumbnail
import nl.nasi.app.ui.shell.Routes

private val PANEL_WIDTH = 380.dp
private val PANEL_HIGH = 560.dp
private val PANEL_LEAST = 360.dp

/** Letter of naam kiezen: op de telefoon van onderen, op een breed scherm een paneel bij de knop. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LetterPicker(
    items: List<RackItem>,
    letters: List<Char>,
    current: Char,
    film: Boolean,
    big: Boolean,
    corner: Offset,
    onClose: () -> Unit,
    onPick: (Int) -> Unit,
) {
    val content = @Composable { modifier: Modifier ->
        PickerContent(items, letters, current, film, big, modifier, onClose, onPick)
    }
    if (big) {
        CornerPanel(corner, onClose, content)
    } else {
        ModalBottomSheet(
            onDismissRequest = onClose,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            content(Modifier.imePadding())
        }
    }
}

/** Een eigen venster, zodat de bak eronder niet reageert en terug eerst het paneel sluit. */
@Composable
private fun CornerPanel(corner: Offset, onClose: () -> Unit, content: @Composable (Modifier) -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        var origin by remember { mutableStateOf(Offset.Zero) }
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { onClose() } }
                .safeDrawingPadding()
                .imePadding(),
        ) {
            BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionOnScreen() }) {
                // Bij weinig hoogte (toetsenbord) schuift het paneel omhoog.
                val lowest = with(LocalDensity.current) { (maxHeight - PANEL_LEAST).toPx() }
                Surface(
                    Modifier
                        .offset {
                            val x = (corner.x - origin.x).coerceAtLeast(0f)
                            val y = (corner.y - origin.y).coerceAtMost(lowest).coerceAtLeast(0f)
                            IntOffset(x.roundToInt(), y.roundToInt())
                        }
                        .width(PANEL_WIDTH)
                        .heightIn(max = minOf(maxHeight, PANEL_HIGH))
                        // Tikken in het paneel sluit het niet.
                        .pointerInput(Unit) { detectTapGestures { } },
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.background,
                    shadowElevation = 8.dp,
                ) {
                    content(Modifier.padding(top = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun PickerContent(
    items: List<RackItem>,
    letters: List<Char>,
    current: Char,
    film: Boolean,
    big: Boolean,
    modifier: Modifier,
    onClose: () -> Unit,
    onPick: (Int) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val search = remember(items) { RackSearch(items.map { listOf(it.title, it.jump, it.subtitle, it.detail) }) }
    val found = remember(search, query) { search.find(query) }
    val first = remember(letters) { firstPerLetter(letters) }
    val keyboard = LocalSoftwareKeyboardController.current
    val pick = { index: Int ->
        keyboard?.hide()
        onPick(index)
    }
    // De letters zijn zo hoog als nodig; bij typen blijft het blad hoog, zodat het veld niet verspringt.
    val height = if (!big && query.isNotBlank()) Modifier.fillMaxHeight(0.9f) else Modifier
    Column(height.then(modifier).fillMaxWidth()) {
        NameField(query, film, onChange = { query = it }) { found.firstOrNull()?.let(pick) }
        val rest = Modifier.weight(1f, fill = false).fillMaxWidth()
        when {
            query.isBlank() -> LetterGrid(first, current, rest, pick)
            found.isEmpty() -> NotInRack(rest, onClose)
            else -> Found(items, found, rest, pick)
        }
    }
}

@Composable
private fun NameField(query: String, film: Boolean, onChange: (String) -> Unit, onSearch: () -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        placeholder = { Text(if (film) "Typ een film of serie" else "Typ een artiest of album", maxLines = 1) },
        trailingIcon = if (query.isEmpty()) null else ({
            IconButton(onClick = { onChange("") }) { Icon(Icons.Rounded.Close, "Wissen") }
        }),
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
    )
}

@Composable
private fun LetterGrid(first: Map<Char, Int>, current: Char, modifier: Modifier, onPick: (Int) -> Unit) {
    LazyVerticalGrid(GridCells.Adaptive(52.dp), modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        items(PICK_LETTERS) { letter ->
            val index = first[letter]
            val here = letter == current
            val colors = MaterialTheme.colorScheme
            val color = when {
                here -> colors.onPrimary
                index == null -> colors.onSurface.copy(alpha = 0.3f)
                else -> colors.onSurface
            }
            Box(
                Modifier
                    .padding(2.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (here) colors.primary else colors.surfaceContainerHigh.copy(alpha = if (index == null) 0f else 1f))
                    .clickable(enabled = index != null) { index?.let(onPick) }
                    .semantics { selected = here },
                contentAlignment = Alignment.Center,
            ) {
                Text("$letter", color = color, style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}

@Composable
private fun Found(items: List<RackItem>, found: List<Int>, modifier: Modifier, onPick: (Int) -> Unit) {
    LazyColumn(modifier.padding(top = 8.dp)) {
        items(found, key = { items[it].key }) { index ->
            val item = items[index]
            Row(
                Modifier.fillMaxWidth().clickable { onPick(index) }.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val cover = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp))
                if (item.cover != null) Thumbnail(item.cover, cover)
                else Box(cover.background(MaterialTheme.colorScheme.surfaceContainerHigh))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val under = listOf(item.subtitle, item.detail).filter { it.isNotEmpty() }.joinToString(" · ")
                    Text(under, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun NotInRack(modifier: Modifier, onClose: () -> Unit) {
    val actions = LocalActions.current
    Column(modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Niets gevonden in deze bak.")
        OutlinedButton(
            onClick = {
                onClose()
                actions.openPage(Routes.SEARCH_ALL)
            },
            modifier = Modifier.padding(top = 12.dp).heightIn(min = 48.dp),
        ) { Text("Zoek in alles") }
    }
}
