package com.kingos.launcher

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class StoreActivity : Activity() {
    private val catalogUrl = "https://raw.githubusercontent.com/editsmom36-bot/Kingos/main/catalog.json"
    private var d = 1f
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var searchBox: EditText
    private lateinit var tabRow: LinearLayout
    private var apps = JSONArray()
    private var cat = ""
    private var scope = "store"
    private val tabs = mutableListOf<Pair<TextView, String>>()
    private val scopes = mutableListOf<Pair<TextView, String>>()
    private val iconCache = HashMap<String, Bitmap>()
    private val neon = intArrayOf(0xFF00F0FF.toInt(), 0xFFFF2BD6.toInt(), 0xFFB6FF3B.toInt())

    private fun dp(v: Int) = (v * d).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        d = resources.displayMetrics.density
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF05040D.toInt(), 0xFF140A33.toInt())
            )
            setPadding(dp(16), dp(44), dp(16), dp(12))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = ImageView(this)
        logo.setImageResource(R.drawable.ic_king)
        header.addView(logo, LinearLayout.LayoutParams(dp(36), dp(36)).apply { rightMargin = dp(10) })
        header.addView(TextView(this).apply {
            text = "KING STORE"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.15f
            setTextColor(neon[0])
            setShadowLayer(22f, 0f, 0f, neon[0])
        })
        root.addView(header)

        val searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        searchBox = EditText(this).apply {
            hint = "Buscar apps y juegos"
            setHintTextColor(0x88FFFFFF.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setSingleLine()
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            background = GradientDrawable().apply {
                setColor(0xFF1B1438.toInt())
                cornerRadius = 26 * d
                setStroke(dp(2), neon[0])
            }
            setPadding(dp(18), dp(11), dp(18), dp(11))
            setOnEditorActionListener { _, _, _ ->
                doSearch()
                true
            }
        }
        searchRow.addView(searchBox, LinearLayout.LayoutParams(0, -2, 1f))
        searchRow.addView(smallBtn("BUSCAR", neon[1]) { doSearch() }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) })
        root.addView(searchRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })

        val scopeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("EN KING STORE" to "store", "EN PLAY STORE" to "play").forEach { (label, key) ->
            val t = chip(label) {
                scope = key
                styleChips()
            }
            scopes.add(t to key)
            scopeRow.addView(t, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) })
        }
        root.addView(scopeRow, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) })

        tabRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("DESTACADOS" to "", "APPS" to "app", "JUEGOS" to "game").forEach { (label, key) ->
            val t = chip(label) {
                cat = key
                renderCatalog()
            }
            tabs.add(t to key)
            tabRow.addView(t, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) })
        }
        root.addView(tabRow, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })

        status = TextView(this).apply {
            text = "Cargando catálogo..."
            textSize = 13f
            setTextColor(0xFFB8B3D9.toInt())
            setPadding(0, dp(10), 0, dp(8))
        }
        root.addView(status)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        styleChips()
        loadCatalog()
    }

    private fun chip(label: String, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 11f
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.1f
        gravity = Gravity.CENTER
        setPadding(dp(14), dp(7), dp(14), dp(7))
        setOnClickListener { onClick() }
    }

    private fun styleChips() {
        for ((t, key) in scopes) paint(t, key == scope, neon[1])
        for ((t, key) in tabs) paint(t, key == cat, neon[0])
    }

    private fun paint(t: TextView, on: Boolean, color: Int) {
        t.setTextColor(if (on) 0xFF05040D.toInt() else 0xFFE9E6FF.toInt())
        t.background = GradientDrawable().apply {
            setColor(if (on) color else 0xFF1B1438.toInt())
            cornerRadius = 18 * d
        }
    }

    private fun smallBtn(label: String, color: Int, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 11f
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.1f
        gravity = Gravity.CENTER
        setTextColor(color)
        background = GradientDrawable().apply {
            setColor(0x00000000)
            cornerRadius = 18 * d
            setStroke(dp(2), color)
        }
        setPadding(dp(14), dp(8), dp(14), dp(8))
        setOnClickListener { onClick() }
    }

    // ---------- Logos ----------
    private fun loadIcon(url: String, view: ImageView) {
        val cached = iconCache[url]
        if (cached != null) {
            view.setImageBitmap(cached)
            return
        }
        Thread {
            try {
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 8000
                c.readTimeout = 8000
                val bmp = BitmapFactory.decodeStream(c.inputStream)
                if (bmp != null) {
                    iconCache[url] = bmp
                    runOnUiThread { view.setImageBitmap(bmp) }
                }
            } catch (e: Exception) {
            }
        }.start()
    }

    private fun iconFor(o: JSONObject): String {
        val icon = o.optString("icon", "")
        if (icon.isNotEmpty()) return icon
        val dom = o.optString("dom", "")
        if (dom.isNotEmpty()) return "https://www.google.com/s2/favicons?domain=" + dom + "&sz=128"
        return ""
    }

    private fun appRow(name: String, summary: String, iconUrl: String, color: Int, onView: () -> Unit): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(0xEE120D26.toInt())
                cornerRadius = 20 * d
                setStroke(dp(1), 0x33FFFFFF)
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        val box = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(0xFF1B1438.toInt())
                cornerRadius = 14 * d
                setStroke(dp(1), color)
            }
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
        }
        box.addView(TextView(this).apply {
            text = name.take(1).uppercase()
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(color)
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(-1, -1))
        val iv = ImageView(this)
        iv.scaleType = ImageView.ScaleType.CENTER_CROP
        box.addView(iv, FrameLayout.LayoutParams(-1, -1))
        if (iconUrl.isNotEmpty()) loadIcon(iconUrl, iv)
        row.addView(box, LinearLayout.LayoutParams(dp(56), dp(56)))

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
        }
        col.addView(TextView(this).apply {
            text = name
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFFFFFFF.toInt())
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        col.addView(TextView(this).apply {
            text = summary
            textSize = 12f
            setTextColor(0xFFB8B3D9.toInt())
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        })
        row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(smallBtn("VER", color) { onView() })
        return row
    }

    // ---------- Catálogo ----------
    private fun loadCatalog() {
        Thread {
            try {
                val c = URL(catalogUrl).openConnection() as HttpURLConnection
                c.connectTimeout = 8000
                c.readTimeout = 8000
                val txt = c.inputStream.bufferedReader().readText()
                val arr = JSONObject(txt).getJSONArray("apps")
                runOnUiThread {
                    apps = arr
                    renderCatalog()
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "No se pudo cargar el catálogo. Revisa tu internet." }
            }
        }.start()
    }

    private fun catalogRow(o: JSONObject, color: Int): LinearLayout {
        val play = o.optString("play", "")
        val name = o.optString("name", "App")
        return appRow(name, o.optString("desc", ""), iconFor(o), color) {
            if (play.isNotEmpty()) openApp(play) else searchPlay(name)
        }
    }

    private fun renderCatalog() {
        styleChips()
        tabRow.visibility = View.VISIBLE
        list.removeAllViews()
        var n = 0
        for (i in 0 until apps.length()) {
            val o = apps.getJSONObject(i)
            if (cat.isNotEmpty() && o.optString("cat", "app") != cat) continue
            list.addView(catalogRow(o, neon[n % 3]), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
            n++
        }
        status.text = if (n == 0) "No hay nada aquí todavía." else n.toString() + " apps · usa el buscador para encontrar más"
        list.addView(TextView(this).apply {
            text = "Las apps de la App Store de Apple solo funcionan en iPhone y no se pueden usar en Android."
            textSize = 11f
            setTextColor(0xFF8A85B5.toInt())
            setPadding(dp(4), dp(10), dp(4), dp(20))
        })
    }

    // ---------- Búsqueda ----------
    private fun doSearch() {
        val q = searchBox.text.toString().trim()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(searchBox.windowToken, 0)
        if (scope == "play") {
            searchPlay(q)
            return
        }
        if (q.isEmpty()) {
            renderCatalog()
            return
        }
        status.text = "Buscando..."
        Thread {
            var extra = JSONArray()
            try {
                val c = URL("https://search.f-droid.org/api/search_apps?q=" + Uri.encode(q)).openConnection() as HttpURLConnection
                c.connectTimeout = 10000
                c.readTimeout = 10000
                extra = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("apps")
            } catch (e: Exception) {
            }
            runOnUiThread { showResults(extra, q) }
        }.start()
    }

    private fun showResults(extra: JSONArray, q: String) {
        tabRow.visibility = View.GONE
        list.removeAllViews()
        var n = 0
        for (i in 0 until apps.length()) {
            val o = apps.getJSONObject(i)
            if (!o.optString("name", "").contains(q, ignoreCase = true)) continue
            list.addView(catalogRow(o, neon[n % 3]), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
            n++
        }
        for (i in 0 until extra.length()) {
            val o = extra.getJSONObject(i)
            val name = o.optString("name", "App")
            list.addView(
                appRow(name, o.optString("summary", ""), o.optString("icon", ""), neon[n % 3]) { searchPlay(name) },
                LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
            )
            n++
        }
        status.text = if (n == 0) "Sin resultados para \"" + q + "\". Prueba EN PLAY STORE." else n.toString() + " resultados para \"" + q + "\""
    }

    // ---------- Play Store ----------
    private fun openPlay(market: String, web: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(market)))
        } catch (e: Exception) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(web)))
        }
    }

    private fun searchPlay(text: String) {
        if (text.isBlank()) return
        val enc = Uri.encode(text.trim())
        openPlay("market://search?q=" + enc + "&c=apps", "https://play.google.com/store/search?q=" + enc + "&c=apps")
    }

    private fun openApp(pkg: String) {
        openPlay("market://details?id=" + pkg, "https://play.google.com/store/apps/details?id=" + pkg)
    }
}
