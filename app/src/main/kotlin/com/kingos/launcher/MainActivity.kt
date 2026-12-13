package com.kingos.launcher

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import kotlin.math.abs

class MainActivity : Activity() {
    private var all = listOf<ResolveInfo>()
    private var shown = listOf<ResolveInfo>()
    private lateinit var grid: GridView
    private lateinit var search: EditText
    private lateinit var favRow: LinearLayout
    private lateinit var lock: FrameLayout
    private lateinit var panel: FrameLayout
    private lateinit var batteryText: TextView
    private var cards = listOf<View>()
    private val chips = mutableListOf<Pair<TextView, String>>()
    private var filterCat = "all"
    private var locked = true
    private var torchOn = false
    private var downY = 0f
    private var lockY = 0f
    private var d = 1f

    private val cyan = 0xFF00F0FF.toInt()
    private val pink = 0xFFFF2BD6.toInt()
    private val lime = 0xFFB6FF3B.toInt()
    private val neon get() = intArrayOf(cyan, pink, lime)

    private fun dp(v: Int) = (v * d).toInt()

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            locked = true
            showLock()
        }
    }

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

    private fun pill(label: String, color: Int, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 13f
        setTextColor(0xFF05040D.toInt())
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        background = GradientDrawable().apply { setColor(color); cornerRadius = 22 * d }
        setPadding(dp(10), dp(8), dp(10), dp(8))
        setOnClickListener { onClick() }
    }

    private fun launch(info: ResolveInfo) {
        packageManager.getLaunchIntentForPackage(info.activityInfo.packageName)?.let { startActivity(it) }
    }

    private fun catOf(r: ResolveInfo): String {
        val ai = r.activityInfo.applicationInfo
        return when (ai.category) {
            ApplicationInfo.CATEGORY_GAME -> "game"
            ApplicationInfo.CATEGORY_SOCIAL -> "social"
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE -> "media"
            ApplicationInfo.CATEGORY_PRODUCTIVITY, ApplicationInfo.CATEGORY_MAPS, ApplicationInfo.CATEGORY_NEWS -> "tools"
            else -> if ((ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0) "tools" else "other"
        }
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

        // Tarjeta 1: reloj y accesos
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
        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        btnRow.addView(pill("🛍 King Store", pink) { startActivity(Intent(this, StoreActivity::class.java)) },
            LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(6) })
        btnRow.addView(pill("🌐 King Web", cyan) { startActivity(Intent(this, BrowserActivity::class.java)) },
            LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(6) })
        btnRow.addView(pill("⚡ Panel", lime) { showPanel() }, LinearLayout.LayoutParams(-2, -2))
        c1.addView(btnRow, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) })

        // Tarjeta 2: favoritos
        val c2 = card(pink)
        favRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        c2.addView(favRow)

        // Tarjeta 3: apps por categorías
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
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Todas" to "all", "Juegos" to "game", "Social" to "social", "Media" to "media", "Útiles" to "tools", "Otras" to "other")
            .forEach { (label, key) ->
                val t = TextView(this).apply {
                    text = label
                    textSize = 13f
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(dp(14), dp(6), dp(14), dp(6))
                    setOnClickListener {
                        filterCat = key
                        filter(search.text.toString())
                    }
                }
                chips.add(t to key)
                chipRow.addView(t, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(6) })
            }
        val chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(chipRow)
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
        c3.addView(chipScroll, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        c3.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(6) })

        root.addView(c1)
        root.addView(c2, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
        root.addView(c3, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(14) })
        cards = listOf(c1, c2, c3)

        panel = buildPanel()
        lock = buildLock()
        val frame = FrameLayout(this)
        frame.addView(root, FrameLayout.LayoutParams(-1, -1))
        frame.addView(panel, FrameLayout.LayoutParams(-1, -1))
        frame.addView(lock, FrameLayout.LayoutParams(-1, -1))
        setContentView(frame)

        val f = IntentFilter(Intent.ACTION_SCREEN_OFF)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenOff, f, Context.RECEIVER_EXPORTED)
        else registerReceiver(screenOff, f)
        styleChips()
    }

    // ---------- Pantalla de bloqueo de KingOS ----------
    private fun buildLock(): FrameLayout {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(120), dp(20), dp(60))
        }
        col.addView(TextView(this).apply {
            text = "K I N G O S"
            textSize = 14f
            setTextColor(pink)
            typeface = Typeface.DEFAULT_BOLD
        })
        col.addView(TextClock(this).apply {
            format12Hour = "h:mm"; format24Hour = "HH:mm"
            textSize = 96f
            setTextColor(cyan)
            setShadowLayer(34f, 0f, 0f, cyan)
        })
        col.addView(TextClock(this).apply {
            format12Hour = "EEEE d MMMM"; format24Hour = "EEEE d MMMM"
            textSize = 18f
            setTextColor(0xFFB8B3D9.toInt())
        })
        col.addView(View(this), LinearLayout.LayoutParams(-1, 0, 1f))
        col.addView(TextView(this).apply {
            text = "↑  Desliza hacia arriba para entrar"
            textSize = 16f
            setTextColor(lime)
            typeface = Typeface.DEFAULT_BOLD
        })
        return FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF05040D.toInt(), 0xFF1E0B4B.toInt())
            )
            addView(col, FrameLayout.LayoutParams(-1, -1))
            setOnTouchListener { _, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> lockY = e.rawY
                    MotionEvent.ACTION_UP -> {
                        if (lockY - e.rawY > dp(80) || abs(e.rawY - lockY) < dp(10)) unlock()
                    }
                }
                true
            }
        }
    }

    private fun showLock() {
        lock.animate().cancel()
        lock.translationY = 0f
        lock.visibility = View.VISIBLE
        panel.visibility = View.GONE
    }

    private fun unlock() {
        lock.animate().translationY(-lock.height.toFloat()).setDuration(260).withEndAction {
            lock.visibility = View.GONE
            locked = false
        }.start()
    }

    // ---------- Centro de control de KingOS ----------
    private fun go(action: String) {
        try {
            startActivity(Intent(action))
            hidePanel()
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun tile(icon: String, label: String, color: Int, action: (TextView) -> Unit): TextView = TextView(this).apply {
        text = icon + "\n" + label
        textSize = 16f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(10), dp(22), dp(10), dp(22))
        background = GradientDrawable().apply {
            setColor(0xFF1B1438.toInt())
            cornerRadius = 24 * d
            setStroke(dp(2), color)
        }
        setOnClickListener { action(this) }
    }

    private fun toggleTorch(t: TextView) {
        try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            torchOn = !torchOn
            cm.setTorchMode(cm.cameraIdList[0], torchOn)
            t.alpha = if (torchOn) 1f else 0.7f
            t.setTextColor(if (torchOn) lime else Color.WHITE)
        } catch (e: Exception) {
            torchOn = false
        }
    }

    private fun buildPanel(): FrameLayout {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(52), dp(18), dp(24))
        }
        col.addView(TextView(this).apply {
            text = "CENTRO DE CONTROL"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
            setShadowLayer(22f, 0f, 0f, cyan)
        })
        batteryText = TextView(this).apply {
            textSize = 15f
            setTextColor(0xFFB8B3D9.toInt())
            setPadding(0, dp(6), 0, dp(14))
        }
        col.addView(batteryText)
        val tiles = listOf(
            tile("📶", "Internet", cyan) {
                if (Build.VERSION.SDK_INT >= 29) go(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                else go(Settings.ACTION_WIRELESS_SETTINGS)
            },
            tile("🔵", "Bluetooth", pink) { go(Settings.ACTION_BLUETOOTH_SETTINGS) },
            tile("🔦", "Linterna", lime) { t -> toggleTorch(t) },
            tile("✈", "Modo avión", cyan) { go(Settings.ACTION_AIRPLANE_MODE_SETTINGS) },
            tile("🔊", "Volumen", pink) {
                if (Build.VERSION.SDK_INT >= 29) go(Settings.Panel.ACTION_VOLUME)
                else go(Settings.ACTION_SOUND_SETTINGS)
            },
            tile("☀", "Pantalla", lime) { go(Settings.ACTION_DISPLAY_SETTINGS) },
            tile("🔋", "Batería", cyan) { go(Settings.ACTION_BATTERY_SAVER_SETTINGS) },
            tile("⚙", "Ajustes", pink) { go(Settings.ACTION_SETTINGS) }
        )
        for (i in tiles.indices step 2) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(tiles[i], LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6); bottomMargin = dp(12) })
            if (i + 1 < tiles.size) {
                row.addView(tiles[i + 1], LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6); bottomMargin = dp(12) })
            }
            col.addView(row)
        }
        col.addView(pill("Cerrar  ✕", pink) { hidePanel() }, LinearLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(8)
        })
        return FrameLayout(this).apply {
            setBackgroundColor(0xF5070512.toInt())
            visibility = View.GONE
            isClickable = true
            addView(col, FrameLayout.LayoutParams(-1, -1))
        }
    }

    private fun showPanel() {
        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        batteryText.text = "🔋 " + pct + "%   ·   desliza hacia arriba para cerrar"
        panel.animate().cancel()
        panel.alpha = 0f
        panel.translationY = -dp(40).toFloat()
        panel.visibility = View.VISIBLE
        panel.animate().alpha(1f).translationY(0f).setDuration(220).start()
    }

    private fun hidePanel() {
        panel.animate().alpha(0f).setDuration(180).withEndAction { panel.visibility = View.GONE }.start()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.action) {
            MotionEvent.ACTION_DOWN -> downY = ev.y
            MotionEvent.ACTION_UP -> {
                val dy = ev.y - downY
                if (lock.visibility != View.VISIBLE) {
                    if (panel.visibility != View.VISIBLE && downY < dp(200) && dy > dp(90)) showPanel()
                    else if (panel.visibility == View.VISIBLE && dy < -dp(90)) hidePanel()
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    // ---------- Apps ----------
    override fun onResume() {
        super.onResume()
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        all = packageManager.queryIntentActivities(i, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }
        filter(search.text.toString())
        fillFavorites()
        if (locked) showLock()
        cards.forEachIndexed { n, c ->
            c.alpha = 0f
            c.translationY = 40 * d
            c.animate().alpha(1f).translationY(0f).setStartDelay(n * 90L).setDuration(350).start()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(screenOff)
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

    private fun styleChips() {
        for ((t, key) in chips) {
            val on = key == filterCat
            t.setTextColor(if (on) 0xFF05040D.toInt() else 0xFFE9E6FF.toInt())
            t.background = GradientDrawable().apply {
                setColor(if (on) lime else 0xFF1B1438.toInt())
                cornerRadius = 18 * d
            }
        }
    }

    private fun filter(q: String) {
        styleChips()
        shown = all.filter {
            it.loadLabel(packageManager).toString().contains(q, ignoreCase = true) &&
                (filterCat == "all" || catOf(it) == filterCat)
        }
        adapter.notifyDataSetChanged()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        search.setText("")
        grid.smoothScrollToPosition(0)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (panel.visibility == View.VISIBLE) hidePanel()
    }
}
