package com.kingos.launcher

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

private const val BASE = "https://kingweb.local/"

private const val START_HTML = """<!doctype html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<style>
body{margin:0;min-height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;background:linear-gradient(#05040d,#1e0b4b);font-family:sans-serif;color:#fff}
h1{letter-spacing:8px;font-size:30px;margin:8px 0 26px;color:#00f0ff;text-shadow:0 0 18px #00f0ff}
form{width:86%;max-width:420px}
input{width:100%;box-sizing:border-box;padding:14px 20px;border-radius:28px;border:2px solid #00f0ff;background:#120d26;color:#fff;font-size:16px;outline:none}
.g{display:grid;grid-template-columns:repeat(4,1fr);gap:14px;margin-top:36px;width:86%;max-width:420px}
.g a{text-decoration:none;color:#e9e6ff;text-align:center;font-size:12px}
.g i{display:block;margin:0 auto 6px;width:52px;height:52px;border-radius:26px;border:2px solid;line-height:52px;font-style:normal;font-size:20px;font-weight:bold;background:#120d26}
small{margin-top:40px;color:#8a85b5;letter-spacing:3px;font-size:10px}
</style></head><body>
<svg width="78" height="78" viewBox="0 0 24 24" fill="#00f0ff"><path d="M5,16L3,6l5.5,4L12,4l3.5,6L21,6l-2,10H5zM19,19c0,0.6-0.4,1-1,1H6c-0.6,0-1-0.4-1-1v-1h14v1z"/></svg>
<h1>KING WEB</h1>
<form action="https://duckduckgo.com/" method="get"><input name="q" placeholder="Buscar con King Web" autocomplete="off"></form>
<div class="g">
<a href="https://www.youtube.com"><i style="border-color:#ff2bd6;color:#ff2bd6">Y</i>YouTube</a>
<a href="https://es.wikipedia.org"><i style="border-color:#00f0ff;color:#00f0ff">W</i>Wikipedia</a>
<a href="https://www.google.com"><i style="border-color:#b6ff3b;color:#b6ff3b">G</i>Google</a>
<a href="https://www.facebook.com"><i style="border-color:#ff2bd6;color:#ff2bd6">F</i>Facebook</a>
</div>
<small>KINGOS</small>
</body></html>"""

class BrowserActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var addressBar: EditText
    private lateinit var loadBar: ProgressBar
    private var d = 1f
    private val cyan = 0xFF00F0FF.toInt()
    private val pink = 0xFFFF2BD6.toInt()
    private val lime = 0xFFB6FF3B.toInt()

    private fun dp(v: Int) = (v * d).toInt()

    private fun btn(label: String, color: Int, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 20f
        setTextColor(color)
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(10), dp(8), dp(10))
        setOnClickListener { onClick() }
    }

    private fun startPage() {
        web.loadDataWithBaseURL(BASE, START_HTML, "text/html", "UTF-8", null)
    }

    private fun openUrl(raw: String) {
        val t = raw.trim()
        if (t.isEmpty()) return
        val url = when {
            t.startsWith("http://") || t.startsWith("https://") -> t
            t.contains(" ") || !t.contains(".") -> "https://duckduckgo.com/?q=" + Uri.encode(t)
            else -> "https://" + t
        }
        web.loadUrl(url)
        web.requestFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(addressBar.windowToken, 0)
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        d = resources.displayMetrics.density
        val act = this

        val root = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF05040D.toInt(), 0xFF140A33.toInt())
            )
            setPadding(dp(8), dp(40), dp(8), dp(6))
        }

        addressBar = EditText(act).apply {
            hint = "Buscar con King Web o escribir dirección"
            setHintTextColor(0x88FFFFFF.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 15f
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            background = GradientDrawable().apply {
                setColor(0xFF1B1438.toInt())
                cornerRadius = 24 * d
                setStroke(dp(2), cyan)
            }
            setPadding(dp(16), dp(10), dp(16), dp(10))
            setOnEditorActionListener { _, _, _ ->
                act.openUrl(text.toString())
                true
            }
        }
        val logo = ImageView(act)
        logo.setImageResource(R.drawable.ic_king)
        logo.setPadding(dp(4), dp(4), dp(8), dp(4))
        val top = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(logo, LinearLayout.LayoutParams(dp(40), dp(40)))
        top.addView(addressBar, LinearLayout.LayoutParams(0, -2, 1f))

        loadBar = ProgressBar(act, null, android.R.attr.progressBarStyleHorizontal)
        loadBar.max = 100
        loadBar.visibility = View.GONE

        val client = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (url != null) addressBar.setText(if (url.startsWith(BASE)) "" else url)
            }
        }
        val chrome = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                loadBar.progress = newProgress
                loadBar.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
            }
        }

        web = WebView(act)
        web.setBackgroundColor(0xFF05040D.toInt())
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = client
        web.webChromeClient = chrome
        web.setDownloadListener { url, _, _, _, _ ->
            val dm = act.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val req = DownloadManager.Request(Uri.parse(url))
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(
                    act,
                    Environment.DIRECTORY_DOWNLOADS,
                    URLUtil.guessFileName(url, null, null)
                )
            dm.enqueue(req)
            Toast.makeText(act, "Descargando...", Toast.LENGTH_SHORT).show()
        }

        val tools = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0xEE120D26.toInt())
                cornerRadius = 24 * d
                setStroke(dp(2), pink)
            }
        }
        tools.addView(btn("◀", cyan) { if (web.canGoBack()) web.goBack() }, LinearLayout.LayoutParams(0, -2, 1f))
        tools.addView(btn("▶", cyan) { if (web.canGoForward()) web.goForward() }, LinearLayout.LayoutParams(0, -2, 1f))
        tools.addView(btn("⟳", lime) { web.reload() }, LinearLayout.LayoutParams(0, -2, 1f))
        tools.addView(btn("⌂", pink) { startPage() }, LinearLayout.LayoutParams(0, -2, 1f))
        tools.addView(btn("✕", pink) { finish() }, LinearLayout.LayoutParams(0, -2, 1f))

        root.addView(top)
        root.addView(loadBar, LinearLayout.LayoutParams(-1, dp(4)))
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(4) })
        root.addView(tools, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        setContentView(root)

        val link = intent?.data
        if (link != null) web.loadUrl(link.toString()) else startPage()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.let { web.loadUrl(it.toString()) }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else finish()
    }
}
