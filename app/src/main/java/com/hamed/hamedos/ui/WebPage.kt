package com.hamed.hamedos.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.HttpAuthHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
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
class WebViewHolder(private val name: String, private val logger: (String) -> Unit) {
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
            // Must fill its slot: with the default wrap-content size the page's
            // full-height layout (terminal, desktop) collapses to 0 px = blank screen.
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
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
            webViewClient = LocalOnlyClient(endpoint, { logger("[$name] $it") }) { v ->
                if (name == "desktop") {
                    // Report what the desktop viewer shows, to diagnose blank screens.
                    for (delayMs in longArrayOf(5000, 15000)) v.postDelayed({ probeDesktop(v) }, delayMs)
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                    if (message.messageLevel() != ConsoleMessage.MessageLevel.LOG &&
                        message.messageLevel() != ConsoleMessage.MessageLevel.DEBUG
                    ) {
                        logger("[$name] js ${message.messageLevel()}: ${message.message()} (${message.sourceId()}:${message.lineNumber()})")
                    }
                    return true
                }
            }
            logger("[$name] opening ${endpoint.url.substringBefore("&password")}")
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

    /**
     * The terminal text in logical (typing) order, wrapped lines joined.
     * Android then draws it with proper Arabic shaping and right-to-left lines,
     * which the web terminal (xterm.js) cannot do.
     */
    fun readScreen(maxLines: Int = 600, onResult: (String) -> Unit) {
        val js = """
            (function(){
              var t = window.term; if (!t) return '';
              var b = t.buffer.active, out = [], cur = null;
              var start = Math.max(0, b.length - $maxLines);
              for (var i = start; i < b.length; i++) {
                var l = b.getLine(i); if (!l) continue;
                var s = l.translateToString(true);
                if (l.isWrapped && cur !== null) { cur += s; } else { if (cur !== null) out.push(cur); cur = s; }
              }
              if (cur !== null) out.push(cur);
              return out.join('\n');
            })()
        """.trimIndent()
        val v = view ?: return onResult("")
        v.evaluateJavascript(js) { raw ->
            val text = try { org.json.JSONArray("[$raw]").optString(0, "") } catch (_: Exception) { "" }
            onResult(text)
        }
    }

    private fun probeDesktop(v: WebView) {
        val js = """
            (function(){
              var st = document.getElementById('noVNC_status');
              var c = document.querySelector('#noVNC_container canvas') || document.querySelector('canvas');
              var conn = document.documentElement.className;
              return JSON.stringify({
                status: st ? st.textContent : null,
                classes: conn,
                canvas: c ? (c.width + 'x' + c.height + ' shown ' + c.clientWidth + 'x' + c.clientHeight) : 'none',
                window: innerWidth + 'x' + innerHeight + ' dpr ' + devicePixelRatio
              });
            })()
        """.trimIndent()
        v.evaluateJavascript(js) { r -> logger("[$name] viewer state $r") }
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
private class LocalOnlyClient(
    private val endpoint: WebEndpoint,
    private val log: (String) -> Unit,
    private val onLoaded: (WebView) -> Unit = {},
) : WebViewClient() {
    private var authAttempts = 0

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        if (request.url.host == "127.0.0.1") return false
        // A link tapped in the terminal: open it in the phone's browser, never in here.
        val scheme = request.url.scheme
        if (scheme == "https" || scheme == "http") {
            log("opening link in browser: ${request.url.host}")
            openInBrowser(view.context, request.url.toString())
        }
        return true
    }

    override fun onReceivedHttpAuthRequest(view: WebView, handler: HttpAuthHandler, host: String, realm: String) {
        // WebView may report the host with or without the port.
        val local = host == "127.0.0.1" || host.startsWith("127.0.0.1:") || host == "localhost"
        if (local && endpoint.user != null && endpoint.password != null && authAttempts < 3) {
            authAttempts++
            handler.proceed(endpoint.user, endpoint.password)
        } else {
            log("auth refused for host=$host realm=$realm")
            handler.cancel()
        }
    }

    override fun onPageFinished(view: WebView, url: String) {
        log("page loaded")
        onLoaded(view)
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        log("load error ${error.errorCode} ${error.description} ${request.url.path}")
    }

    override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
        log("HTTP ${response.statusCode} ${request.url.path}")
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

/** Opens an http(s) link in the phone's default browser. */
fun openInBrowser(context: Context, url: String) {
    if (!(url.startsWith("https://") || url.startsWith("http://"))) return
    try {
        context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}

/** Text currently on the phone's clipboard (for the terminal's Paste key). */
fun clipboardText(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    val clip = cm.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}
