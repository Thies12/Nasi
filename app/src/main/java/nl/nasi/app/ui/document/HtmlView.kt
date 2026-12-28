package nl.nasi.app.ui.document

import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import nl.nasi.app.data.document.htmlPage

private fun Color.hex(): String = "#%06X".format(toArgb() and 0xFFFFFF)

/** Toont een omgezet document: zonder JavaScript, zonder netwerk en zonder toegang tot bestanden. */
@Composable
fun HtmlView(body: String, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.background
    val text = MaterialTheme.colorScheme.onBackground
    val page = remember(body, background, text) { htmlPage(body, background.hex(), text.hex()) }
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.lockDown()
                webViewClient = object : WebViewClient() {
                    // Links worden niet gevolgd.
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
                }
            }
        },
        modifier = modifier,
        update = { view ->
            view.setBackgroundColor(background.toArgb())
            // Alleen opnieuw laden als er iets veranderd is, anders springt de pagina naar boven.
            if (view.tag !== page) {
                view.tag = page
                view.loadDataWithBaseURL(null, page, "text/html", "utf-8", null)
            }
        },
        onRelease = WebView::destroy,
    )
}

private fun WebSettings.lockDown() {
    javaScriptEnabled = false
    blockNetworkLoads = true
    allowFileAccess = false
    allowContentAccess = false
    setSupportZoom(true)
    builtInZoomControls = true
    displayZoomControls = false
    useWideViewPort = true
    loadWithOverviewMode = true
    // Kleine letters op een dia niet groter maken dan ze horen te zijn.
    minimumFontSize = 1
    minimumLogicalFontSize = 1
}
