package nl.nasi.app.data.document

private val HEX = Regex("[0-9a-fA-F]{6}")

/** Alles wat uit een document komt gaat hier doorheen. */
internal fun escapeHtml(text: String): String {
    val out = StringBuilder(text.length)
    for (char in text) {
        when (char) {
            '&' -> out.append("&amp;")
            '<' -> out.append("&lt;")
            '>' -> out.append("&gt;")
            '"' -> out.append("&quot;")
            '\'' -> out.append("&#39;")
            else -> out.append(char)
        }
    }
    return out.toString()
}

/** "#RRGGBB" of null; zo kan een document geen eigen css binnensmokkelen. */
internal fun cssColor(raw: String?): String? {
    val hex = raw?.removePrefix("#") ?: return null
    return if (HEX.matches(hex)) "#$hex" else null
}

/** Een getal voor in css, met een punt en hooguit drie cijfers erachter. */
internal fun cssNumber(value: Double): String = (Math.round(value * 1000) / 1000.0).toString()

private const val STYLE = """
body{margin:0;padding:12px;font-family:sans-serif;font-size:15px;line-height:1.45;overflow-wrap:break-word}
.paper{background:#fff;color:#1d1a16;border-radius:6px;padding:20px 16px;margin:0 auto 14px;max-width:820px;box-shadow:0 1px 4px rgba(0,0,0,.25)}
.wide{max-width:none;width:max-content;min-width:calc(100% - 32px)}
h1,h2,h3,h4,h5,h6{line-height:1.2;margin:.9em 0 .4em}
h1:first-child,h2:first-child{margin-top:0}
p{margin:0 0 .6em;min-height:1em}
ul,ol{margin:0 0 .6em;padding-left:1.6em}
li p{margin:0}
img{max-width:100%;height:auto}
table{border-collapse:collapse;margin:0 0 .8em}
td,th{border:1px solid #bbb;padding:4px 7px;vertical-align:top;text-align:left}
td p{margin:0}
th{background:#eee;font-weight:600;color:#444}
td.number{text-align:right;white-space:nowrap}
pre{white-space:pre-wrap;font-family:monospace;font-size:13px;margin:0}
.notice{color:#6a5d45;font-style:italic}
.slide{position:relative;overflow:hidden;background:#fff;color:#000;margin:0 0 6px;box-shadow:0 1px 4px rgba(0,0,0,.25);width:calc(100vw - 24px);line-height:1.2}
.box{position:absolute;box-sizing:border-box;display:flex;flex-direction:column;overflow:hidden}
.box p{margin:0;min-height:0}
.box h1,.box h2,.box h3,.box h4,.box h5,.box h6,.box ul,.box ol{margin:0;font-size:inherit}
.box img{width:100%;height:100%;max-width:none}
.box table{width:100%;height:100%;margin:0}
.count{text-align:center;font-size:12px;margin:0 0 14px;opacity:.7}
"""

/** Zet het gemaakte document in een pagina; het papier blijft wit, eromheen de kleuren van het thema. */
fun htmlPage(body: String, background: String, text: String): String = buildString {
    append("<!DOCTYPE html><html><head><meta charset=\"utf-8\">")
    append("<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; style-src 'unsafe-inline'; img-src data:\">")
    append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
    append("<style>").append(STYLE).append("body{background:").append(background).append(";color:").append(text)
    append("}</style></head><body>")
    append(body)
    append("</body></html>")
}
