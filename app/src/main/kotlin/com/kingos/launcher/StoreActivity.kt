package com.kingos.launcher

import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class StoreActivity : Activity() {
    private val catalogUrl = "https://raw.githubusercontent.com/editsmom36-bot/Kingos/main/catalog.json"
    private var d = 1f
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private var dlId = -1L
    private var apps = JSONArray()
    private var cat = ""
    private val pills = mutableListOf<Pair<TextView, String>>()
    private val neon = intArrayOf(0xFF00F0FF.toInt(), 0xFFFF2BD6.toInt(), 0xFFB6FF3B.toInt())

    private fun dp(v: Int) = (v * d).toInt()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val id = i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id != dlId) return
            val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val uri = dm.getUriForDownloadedFile(id)
            if (uri == null) {
                toast("No se pudo descargar")
                return
            }
            startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        d = resources.displayMetrics.density
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF05040D.toInt(), 0xFF140A33.toInt())
            )
            setPadding(dp(16), dp(48), dp(16), dp(16))
        }
        root.addView(TextView(this).apply {
            text = "TIENDA KINGOS"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(neon[0])
            setShadowLayer(24f, 0f, 0f, neon[0])
        })

        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Todo" to "", "Apps" to "app", "Juegos" to "game").forEach { (label, key) ->
            val t = TextView(this).apply {
                text = label
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(18), dp(8), dp(18), dp(8))
                setOnClickListener {
                    cat = key
                    render()
                }
            }
            pills.add(t to key)
            tabs.addView(t, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) })
        }
        root.addView(tabs, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(12) })

        status = TextView(this).apply {
            text = "Cargando catálogo..."
            textSize = 15f
            setTextColor(0xFFB8B3D9.toInt())
            setPadding(0, dp(10), 0, dp(8))
        }
        root.addView(status)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        styleTabs()

        val f = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, Context.RECEIVER_EXPORTED)
        else registerReceiver(receiver, f)
        load()
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(receiver)
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    private fun load() {
        Thread {
            try {
                val c = URL(catalogUrl).openConnection() as HttpURLConnection
                c.connectTimeout = 8000
                c.readTimeout = 8000
                val txt = c.inputStream.bufferedReader().readText()
                val arr = JSONObject(txt).getJSONArray("apps")
                runOnUiThread {
                    apps = arr
                    render()
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "No se pudo cargar la tienda. Revisa tu internet y que catalog.json exista en tu repositorio." }
            }
        }.start()
    }

    private fun styleTabs() {
        for ((t, key) in pills) {
            val on = key == cat
            t.setTextColor(if (on) 0xFF05040D.toInt() else 0xFFE9E6FF.toInt())
            t.background = GradientDrawable().apply {
                setColor(if (on) neon[0] else 0xFF1B1438.toInt())
                cornerRadius = 20 * d
            }
        }
    }

    private fun render() {
        styleTabs()
        list.removeAllViews()
        var n = 0
        for (i in 0 until apps.length()) {
            val o = apps.getJSONObject(i)
            if (cat.isNotEmpty() && o.optString("cat", "app") != cat) continue
            val color = neon[n % 3]
            n++
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    setColor(0xEE120D26.toInt())
                    cornerRadius = 24 * d
                    setStroke(dp(2), color)
                }
                setPadding(dp(16), dp(14), dp(16), dp(14))
            }
            card.addView(TextView(this).apply {
                text = o.optString("name", "App")
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(0xFFFFFFFF.toInt())
            })
            card.addView(TextView(this).apply {
                text = o.optString("desc", "")
                textSize = 14f
                setTextColor(0xFFB8B3D9.toInt())
                setPadding(0, dp(4), 0, dp(10))
            })
            val url = o.optString("apk", "")
            card.addView(TextView(this).apply {
                text = "Instalar"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(0xFF05040D.toInt())
                background = GradientDrawable().apply { setColor(color); cornerRadius = 20 * d }
                setPadding(dp(20), dp(8), dp(20), dp(8))
                setOnClickListener { install(url) }
            }, LinearLayout.LayoutParams(-2, -2))
            list.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        }
        status.text = if (n == 0) "No hay nada aquí todavía." else "$n disponibles"
    }

    private fun install(url: String) {
        if (url.isEmpty()) {
            toast("No tiene enlace de descarga")
            return
        }
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            toast("Activa el permiso para instalar desde KingOS y vuelve a tocar Instalar")
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val req = DownloadManager.Request(Uri.parse(url))
            .setTitle("KingOS Tienda")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, "app" + System.currentTimeMillis() + ".apk")
        dlId = dm.enqueue(req)
        toast("Descargando...")
    }
}
