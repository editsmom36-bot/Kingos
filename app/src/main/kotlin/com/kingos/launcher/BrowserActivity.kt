package com.kingos.launcher

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Typeface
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
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

class BrowserActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var bar: EditText
    private lateinit var progress: ProgressBar
    private var d = 1f
    private val home = "https://duckduckgo.com"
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

    private fun open(raw: String) {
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
        imm.hideSoftInputFromWindow(bar.windowToken, 0)
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        d = resources.displayMetrics.density

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF05040D.toInt(), 0xFF140A33.toInt())
            )
            setPadding(dp(8), dp(40), dp(8), dp(6))
        }

        bar = EditText(this).apply {
            hint = "Buscar o escribir dirección"
            setHintTextColor(0x88FFFFFF.toInt())
            setTextColor(0xFFFFFFFF.toInt())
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
                open(text.toString())
                true
            }
        }

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }

        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    if (url != null) bar.setText(url)
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progress.progress = newProgress
                    progress.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
                }
            }
            setDownloadListener { url, _, _, _, _ ->
                val dm = this@BrowserActivity.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val req = DownloadManager.Request(Uri.parse(url))
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalFilesDir(
                        this@BrowserActivity,
                        Environment.DIRECTORY_DOWNLOADS,
                        URLUtil.guessFileName(url, null, null)
                    )
                dm.enqueue(req)
                Toast.makeText(this@BrowserActivity, "Descargando...", Toast.LENGTH_SHORT).show()
            }
        }

        val tools = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0xEE120D26.toInt())
                cornerRadius = 24 * d
                setStroke(dp(2), pink)
            }
        }
        val w = LinearLayout.LayoutParams(0, -2, 1f)
        tools.addView(btn("◀", cyan) { if (web.canGoBack()) web.goBack() }, w)
        tools.addView(btn("▶", cyan) { if (web.canGoForward()) web.goForward() }, LinearLayout.LayoutParams(0, -2, 1f))
        tools.addView(btn("⟳", lime) { web.reload() }, LinearLayout.LayoutParams(0, -2, 1f))
        tools.addView(btn("🏠", pink) { web.loadUrl(home) }, LinearLayout.LayoutParams(0, -2, 1f))
        tools.addView(btn("✕", pink) { finish() }, LinearLayout.LayoutParams(0, -2, 1f))

        root.addView(bar)
        root.addView(progress, LinearLayout.LayoutParams(-1, dp(4)))
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(4) })
        root.addView(tools, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        setContentView(root)

        val link = intent?.data
        if (link != null) web.loadUrl(link.toString()) else web.loadUrl(home)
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
