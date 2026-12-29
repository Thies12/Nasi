package nl.nasi.app.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WindowsReleaseTest {
    private fun asset(name: String) = """{"name":"$name","browser_download_url":"https://voorbeeld/$name","size":10}"""

    private fun release(version: String, vararg names: String, extra: String = "") =
        """{"tag_name":"v$version","body":"uitleg"$extra,"assets":[${names.joinToString(",") { asset(it) }}]}"""

    private fun android(version: String) = arrayOf("Nasi-$version.apk", "Nasi-$version.apk.sha256")

    private fun windows(version: String) =
        arrayOf("Nasi-Windows-$version.exe", "Nasi-Windows-$version.exe.sha256")

    @Test
    fun aReleaseWithBothKeepsTheAndroidUpdateWorking() {
        val text = release("1.5.0", *windows("1.5.0"), *android("1.5.0"))
        assertEquals("https://voorbeeld/Nasi-1.5.0.apk", ReleaseParser.parse(text)!!.fileUrl)
        assertEquals("https://voorbeeld/Nasi-Windows-1.5.0.exe", ReleaseParser.parseWindows("[$text]")!!.fileUrl)
    }

    @Test
    fun aReleaseWithoutWindowsFilesIsNotOfferedOnWindows() {
        assertNull(ReleaseParser.parseWindows("[${release("1.6.0", *android("1.6.0"))}]"))
    }

    @Test
    fun theNewestReleaseWithWindowsFilesWins() {
        val list = "[${release("1.7.0", *android("1.7.0"))},${release("1.5.0", *windows("1.5.0"))}," +
            "${release("1.6.0", *windows("1.6.0"))}]"
        assertEquals(AppVersion(1, 6, 0), ReleaseParser.parseWindows(list)!!.version)
    }

    @Test
    fun draftsPreReleasesAndMissingChecksumsDoNotCount() {
        val list = "[${release("2.0.0", *windows("2.0.0"), extra = ",\"draft\":true")}," +
            "${release("1.9.0", *windows("1.9.0"), extra = ",\"prerelease\":true")}," +
            "${release("1.8.0", "Nasi-Windows-1.8.0.exe")}]"
        assertNull(ReleaseParser.parseWindows(list))
        assertNull(ReleaseParser.parseWindows("geen json"))
    }

    @Test
    fun aWindowsOnlyReleaseHasNothingForAndroid() {
        assertNull(ReleaseParser.parse(release("1.5.1", *windows("1.5.1"))))
    }
}
