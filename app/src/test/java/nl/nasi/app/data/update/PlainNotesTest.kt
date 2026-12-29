package nl.nasi.app.data.update

import org.junit.Assert.assertEquals
import org.junit.Test

class PlainNotesTest {
    @Test fun marksDisappearAndTextStays() {
        assertEquals(
            "Nieuw\n• Foto's als tabblad, zie de uitleg.\n• Snel en stil",
            plainNotes("## Nieuw\r\n- **Foto's** als tabblad, zie [de uitleg](https://example.com/a_b).\r\n* _Snel_ en `stil`\r\n"),
        )
    }

    @Test fun ordinaryTextIsLeftAlone() {
        val text = "Bestand IMG_2024_01.jpg en 3 * 4 blijven zo."
        assertEquals(text, plainNotes(text))
    }
}
