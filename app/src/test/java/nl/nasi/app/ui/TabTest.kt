package nl.nasi.app.ui

import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.shell.Routes
import nl.nasi.app.ui.shell.Tab
import nl.nasi.app.ui.shell.tabOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TabTest {
    @Test fun fourTabsInOrder() {
        assertEquals(listOf("Muziek", "Film", "Foto's", "Bestanden"), Tab.entries.map { it.kind.label })
        assertEquals(HomeKind.entries.toList(), Tab.entries.map { it.kind })
    }

    @Test fun everyScreenBelongsToItsTab() {
        Tab.entries.forEach { assertEquals(it, tabOf(it.route)) }
        assertEquals(Tab.PHOTOS, tabOf(Routes.PHOTO_FOLDER))
        assertEquals(Tab.FILES, tabOf(Routes.FILE_GROUP))
        assertNull(tabOf(Routes.BACKUP))
        assertNull(tabOf(null))
    }
}
