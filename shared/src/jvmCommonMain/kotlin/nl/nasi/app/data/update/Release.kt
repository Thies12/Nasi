package nl.nasi.app.data.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Een uitgave op GitHub met de bijbehorende bestanden. */
data class Release(
    val version: AppVersion,
    val notes: String,
    val fileUrl: String,
    val checksumUrl: String,
    val size: Long,
)

object ReleaseParser {
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Asset(val name: String = "", val browser_download_url: String = "", val size: Long = 0)

    @Serializable
    private data class Body(
        val tag_name: String = "",
        val body: String? = null,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<Asset> = emptyList(),
    )

    /** De uitgave met de APK; null als dit geen bruikbare uitgave is. Andere bestanden doen niet mee. */
    fun parse(text: String): Release? {
        val body = runCatching { json.decodeFromString<Body>(text) }.getOrNull() ?: return null
        return release(body) { "Nasi-$it.apk" }
    }

    /**
     * De nieuwste uitgave uit de lijst met een installatiebestand voor Windows. Een uitgave zonder die
     * bestanden telt voor Windows niet mee.
     */
    fun parseWindows(text: String): Release? {
        val all = runCatching { json.decodeFromString<List<Body>>(text) }.getOrNull() ?: return null
        return all.mapNotNull { body -> release(body) { "Nasi-Windows-$it.exe" } }.maxByOrNull { it.version }
    }

    private fun release(body: Body, fileName: (AppVersion) -> String): Release? {
        if (body.draft || body.prerelease) return null
        val version = AppVersion.parse(body.tag_name) ?: return null
        val name = fileName(version)
        val file = body.assets.firstOrNull { it.name == name } ?: return null
        val checksum = body.assets.firstOrNull { it.name == "$name.sha256" } ?: return null
        return Release(version, body.body.orEmpty(), file.browser_download_url, checksum.browser_download_url, file.size)
    }
}
