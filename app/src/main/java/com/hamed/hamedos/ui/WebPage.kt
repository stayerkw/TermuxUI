package com.hamed.hamedos.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.ViewGroup
import android.webkit.HttpAuthHandler
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.hamed.hamedos.runtime.WebEndpoint
import org.json.JSONObject

/** The Activity context (WebView needs it for the keyboard and text selection). */
val LocalHostContext = staticCompositionLocalOf<Context?> { null }

/**
 * Keeps one WebView alive per page, so leaving the Terminal or Desktop screen and
 * coming back does not reload it (the Linux session itself lives in tmux/XFCE).
 */
class WebViewHolder {
    private var view: WebView? = null
    private var loadedUrl: String? = null

    @SuppressLint("SetJavaScriptEnabled")
    fun obtain(context: Context, endpoint: WebEndpoint): WebView {
        val existing = view
        if (existing != null && loadedUrl == endpoint.url) {
            (existing.parent as? ViewGroup)?.removeView(existing)
            return existing
        }
        destroy()
        val web = WebView(context).apply {
            setBackgroundColor(Color.parseColor("#0B1014"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.setSupportZoom(false)
            settings.builtInZoomControls = false
            settings.textZoom = 100
            isFocusable = true
            isFocusableInTouchMode = true
            webViewClient = LocalOnlyClient(endpoint)
            loadUrl(endpoint.url)
        }
        view = web
        loadedUrl = endpoint.url
        return web
    }

    /** Types text / control keys into the web terminal (xterm.js in ttyd). */
    fun sendToTerminal(data: String) {
        val quoted = JSONObject.quote(data)
        view?.evaluateJavascript(
            """
            (function(d){
              var t = window.term;
              if (t && typeof t.input === 'function') { t.input(d, true); t.focus(); return 'input'; }
              if (t && t._core && t._core.coreService) { t._core.coreService.triggerDataEvent(d, true); t.focus(); return 'core'; }
              return 'none';
            })($quoted)
            """.trimIndent(),
            null,
        )
    }

    fun reload() { view?.reload() }

    fun destroy() {
        view?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            it.stopLoading()
            it.destroy()
        }
        view = null
        loadedUrl = null
    }
}

/** Only our own 127.0.0.1 pages may load; credentials are given only to them. */
private class LocalOnlyClient(private val endpoint: WebEndpoint) : WebViewClient() {
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
        request.url.host != "127.0.0.1"

    override fun onReceivedHttpAuthRequest(view: WebView, handler: HttpAuthHandler, host: String, realm: String) {
        if (host == "127.0.0.1" && endpoint.user != null && endpoint.password != null) {
            handler.proceed(endpoint.user, endpoint.password)
        } else {
            handler.cancel()
        }
    }
}

@Composable
fun LocalWebPage(
    endpoint: WebEndpoint,
    holder: WebViewHolder,
    hostContext: Context,
    modifier: Modifier = Modifier,
) {
    // A new address (new session) creates a new view; the same address reuses it.
    key(endpoint.url) {
        AndroidView(
            factory = { holder.obtain(hostContext, endpoint) },
            modifier = modifier,
        )
    }
}
