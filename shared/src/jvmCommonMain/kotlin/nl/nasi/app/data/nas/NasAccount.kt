package nl.nasi.app.data.nas

data class HostPort(val host: String, val port: Int)

/** Inloggegevens van één persoon. Het wachtwoord komt nooit in logregels. */
data class NasAccount(
    val host: String,
    val port: Int = DEFAULT_PORT,
    val user: String,
    val password: String,
    val personalShare: String = "personal_folder",
    /** Leeg als er geen gezamenlijke map is. */
    val sharedShare: String = "",
) {
    val personalRoot: NasPath get() = NasPath(personalShare)
    val sharedRoot: NasPath?
        get() = if (sharedShare.isBlank() || sharedShare.equals(personalShare, ignoreCase = true)) null
        else NasPath(sharedShare)

    /** De mappen die de app toont. */
    val roots: List<NasPath> get() = listOfNotNull(personalRoot, sharedRoot)

    override fun toString(): String =
        "NasAccount(host=$host, port=$port, user=$user, personalShare=$personalShare, sharedShare=$sharedShare)"

    companion object {
        const val DEFAULT_PORT = 445

        /** Leest "192.168.1.20", "10.0.2.2:1445", "\\nas" of "smb://nas/...". */
        fun parseHost(input: String): HostPort {
            val address = input.trim()
                .replace('\\', '/')
                .replace(Regex("^smb:", RegexOption.IGNORE_CASE), "")
                .trimStart('/')
                .substringBefore('/')
                .substringAfterLast('@')
            return split(address)
        }

        private fun split(address: String): HostPort {
            val bracketed = address.startsWith("[")
            val single = address.count { it == ':' } == 1
            val host = when {
                bracketed -> address.substringAfter('[').substringBefore(']')
                single -> address.substringBefore(':')
                else -> address
            }
            val portText = when {
                bracketed -> address.substringAfter(']').removePrefix(":")
                single -> address.substringAfter(':')
                else -> ""
            }
            require(host.isNotBlank() && host.none { it.isWhitespace() }) { "Vul het adres van de NAS in." }
            return HostPort(host, parsePort(portText))
        }

        private fun parsePort(text: String): Int {
            if (text.isEmpty()) return DEFAULT_PORT
            val port = text.toIntOrNull()
            require(port != null && port in 1..65535) { "Het poortnummer klopt niet." }
            return port
        }
    }
}
