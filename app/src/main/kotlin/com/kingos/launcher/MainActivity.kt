package com.kingos.launcher

import android.app.Activity
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView

class MainActivity : Activity() {
    private var all = listOf<ResolveInfo>()
    private var shown = listOf<ResolveInfo>()
    private lateinit var grid: GridView
    private lateinit var search: EditText
    private lateinit var favRow: LinearLayout
    private var cards = listOf<View>()
    private var d = 1f

    private val cyan = 0xFF00F0FF.toInt()
    private val pink = 0xFFFF2BD6.toInt()
    private val lime = 0xFFB6FF3B.toInt()
    private val neon get() = intArrayOf(cyan, pink, lime)

    private fun dp(v: Int) = (v * d).toInt()

    private fun card(color: Int): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            setColor(0xEE120D26.toInt())
            cornerRadius = 28 * d
            setStroke(dp(2), color)
        }
        elevation = 12 * d
        setPadding(dp(16), dp(14), dp(16), dp(14))
    }

    private fun circle(info: ResolveInfo, size: Int, color: Int): ImageView = ImageView(this).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFF1B1438.toInt())
            setStroke(dp(2), color)
        }
        setImageDrawable(info.loadIcon(packageManager))
        setPadding(dp(9), dp(9), dp(9), dp(9))
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
        layoutParams = LinearLayout.LayoutParams(size, size)
    }

    private fun launch(info: ResolveInfo) {
        packageManager.getLaunchIntentForPackage(info.activityInfo.packageName)?.let { startActivity(it) }
    }

    private val adapter = object : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(p: Int) = shown[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(p: Int, v: View?, parent: ViewGroup): View {
            val info = shown[p]
            val box = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, dp(8))
            }
            box.addView(circle(info, dp(58), neon[p % 3]))
            box.addView(TextView(this@MainActivity).apply {
                text = info.loadLabel(packageManager)
                textSize = 11f
                setTextColor(0xFFE9E6FF.toInt())
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setPadding(0, dp(5), 0, 0)
            })
            return box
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
            setPadding(dp(14), dp(48), dp(14), dp(16))
        }

        // Tarjeta 1: reloj
        val c1 = card(cyan)
        c1.addView(TextView(this).apply {
            text = "K I N G O S"
            textSize = 11f
            setTextColor(pink)
            typeface = Typeface.DEFAULT_BOLD
        })
        c1.addView(TextClock(this).apply {
            format12Hour = "h:mm"; format24Hour = "HH:mm"
            textSize = 58f
            setTextColor(cyan)
            setShadowLayer(26f, 0f, 0f, cyan)
        })
        c1.addView(TextClock(this).apply {
            format12Hour = "EEEE d MMMM"; format24Hour = "EEEE d MMMM"
            textSize = 16f
            setTextColor(0xFFB8B3D9.toInt())
        })
        c1.addView(TextView(this).apply {
            text = "🛍  Tienda KingOS"
            textSize = 14f
            setTextColor(0xFF05040D.toInt())
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { setColor(pink); cornerRadius = 22 * d }
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setOnClickListener { startActivity(Intent(this@MainActivity, StoreActivity::class.java)) }
        }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) })

        // Tarjeta 2: favoritos
        val c2 = card(pink)
        favRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        c2.addView(favRow)

        // Tarjeta 3: todas las apps
        val c3 = card(lime)
        search = EditText(this).apply {
            hint = "Buscar en KingOS"
            setHintTextColor(0x88FFFFFF.toInt())
            setTextColor(Color.WHITE)
            setSingleLine()
            background = GradientDrawable().apply {
                setColor(0xFF1B1438.toInt())
                cornerRadius = 24 * d
                setStroke(dp(1), 0x66FFFFFF)
            }
            setPadding(dp(16), dp(10), dp(16), dp(10))
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) = filter(s.toString())
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        grid = GridView(this).apply {
            numColumns = 4
            this.adapter = this@MainActivity.adapter
            setSelector(ColorDrawable(Color.TRANSPARENT))
            setOnItemClickListener { _, _, p, _ -> launch(shown[p]) }
            setOnItemLongClickListener { _, _, p, _ ->
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + shown[p].activityInfo.packageName)))
                true
            }
        }
        c3.addView(search)
        c3.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(8) })

        root.addView(c1)
        root.addView(c2, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
        root.addView(c3, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(14) })
        cards = listOf(c1, c2, c3)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        all = packageManager.queryIntentActivities(i, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }
        filter(search.text.toString())
        fillFavorites()
        cards.forEachIndexed { n, c ->
            c.alpha = 0f
            c.translationY = 40 * d
            c.animate().alpha(1f).translationY(0f).setStartDelay(n * 90L).setDuration(350).start()
        }
    }

    private fun fillFavorites() {
        favRow.removeAllViews()
        val wanted = listOf(
            listOf("teléfono", "phone", "llamadas"),
            listOf("mensajes", "messages"),
            listOf("chrome", "navegador", "browser"),
            listOf("cámara", "camera")
        )
        var n = 0
        for (keys in wanted) {
            val app = all.firstOrNull { r ->
                val l = r.loadLabel(packageManager).toString().lowercase()
                keys.any { l.contains(it) }
            } ?: continue
            val v = circle(app, dp(62), neon[n % 3])
            (v.layoutParams as LinearLayout.LayoutParams).setMargins(dp(10), 0, dp(10), 0)
            v.setOnClickListener { launch(app) }
            favRow.addView(v)
            n++
        }
        if (n == 0) {
            favRow.addView(TextView(this).apply {
                text = "Tus favoritos aparecerán aquí"
                setTextColor(0xFFB8B3D9.toInt())
            })
        }
    }

    private fun filter(q: String) {
        shown = all.filter { it.loadLabel(packageManager).toString().contains(q, ignoreCase = true) }
        adapter.notifyDataSetChanged()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        search.setText("")
        grid.smoothScrollToPosition(0)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {}
}
