package nl.nasi.app.data.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class NasAccountTest {
    @Test fun parsesHosts() {
        assertEquals(HostPort("192.168.1.20", 445), NasAccount.parseHost(" 192.168.1.20 "))
        assertEquals(HostPort("10.0.2.2", 1445), NasAccount.parseHost("10.0.2.2:1445"))
        assertEquals(HostPort("nas", 445), NasAccount.parseHost("\\\\nas"))
        assertEquals(HostPort("nas", 445), NasAccount.parseHost("\\\\nas\\personal_folder"))
        assertEquals(HostPort("nas.local", 445), NasAccount.parseHost("smb://nas.local/share"))
        assertEquals(HostPort("nas", 1445), NasAccount.parseHost("SMB://jan@nas:1445/"))
        assertEquals(HostPort("fe80::1", 1445), NasAccount.parseHost("[fe80::1]:1445"))
        assertEquals(HostPort("fd7a::2", 445), NasAccount.parseHost("fd7a::2"))
    }

    @Test fun rejectsBadHosts() {
        for (input in listOf("", "smb://", "nas:abc", "nas:0", "nas:70000", "mijn nas")) {
            assertThrows(input, IllegalArgumentException::class.java) { NasAccount.parseHost(input) }
        }
    }

    @Test fun sameShareIsShownOnce() {
        val account = NasAccount("nas", user = "jan", password = "x", sharedShare = "PERSONAL_FOLDER")
        assertEquals(listOf(account.personalRoot), account.roots)
        assertEquals(2, account.copy(sharedShare = "samen").roots.size)
    }

    @Test fun passwordStaysOutOfToString() {
        val account = NasAccount("nas", user = "jan", password = "heelgeheim")
        assertFalse(account.toString().contains("heelgeheim"))
        assertEquals("", account.sharedShare)
        assertEquals(listOf(account.personalRoot), account.roots)
        assertEquals("personal_folder", account.personalShare)
    }
}
