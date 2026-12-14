package com.kingos.launcher

import android.app.Activity
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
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
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import java.io.File
import kotlin.math.abs

private class Entry(
    val label: String,
    val cat: String,
    val info: ResolveInfo?,
    val run: () -> Unit,
    val icon: (Int) -> View
)

class MainActivity : Activity() {
    private var all = listOf<Entry>()
    private lateinit var search: EditText
    private lateinit var dock: LinearLayout
    private lateinit var pagerBox: FrameLayout
    private lateinit var dots: LinearLayout
    private lateinit var results: ScrollView
    private lateinit var lock: FrameLayout
    private lateinit var panel: FrameLayout
    private lateinit var bgView: ImageView
    private lateinit var bgDim: View
    private lateinit var batteryText: TextView
    private lateinit var batteryLive: TextView
    private var pages = listOf<View>()
    private var cur = 0
    private var cards = listOf<View>()
    private var locked = true
    private var torchOn = false
    private var downX = 0f
    private var downY = 0f
    private var lockY = 0f
    private var d = 1f

    private val cyan = 0xFF00F0FF.toInt()
    private val pink = 0xFFFF2BD6.toInt()
    private val lime = 0xFFB6FF3B.toInt()

    private val presets = listOf(
        intArrayOf(0xFF05040D.toInt(), 0xFF140A33.toInt()),
        intArrayOf(0xFF021B2B.toInt(), 0xFF0B5563.toInt()),
        intArrayOf(0xFF1A0525.toInt(), 0xFF7A1B5E.toInt()),
        intArrayOf(0xFF0A0A0A.toInt(), 0xFF2E2E2E.toInt()),
        intArrayOf(0xFF10002B.toInt(), 0xFF3C096C.toInt())
    )

    private fun dp(v: Int) = (v * d).toInt()

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            locked = true
            showLock()
        }
    }

    private val batteryRx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
            if (lvl >= 0) {
                val pct = lvl * 100 / scale
                batteryLive.text = if (charging) "$pct% ⚡" else "$pct%"
            }
        }
    }

    // ---------- Piezas visuales ----------
    private fun card(color: Int): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            setColor(0xCC120D26.toInt())
            cornerRadius = 26 * d
            setStroke(dp(2), color)
        }
        elevation = 10 * d
        setPadding(dp(14), dp(12), dp(14), dp(12))
    }

    private fun tileFrame(size: Int, stroke: Int): FrameLayout = FrameLayout(this).apply {
        background = GradientDrawable().apply {
            setColor(0xFF1B1438.toInt())
            cornerRadius = size * 0.24f
            if (stroke != 0) setStroke(dp(2), stroke)
        }
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
        layoutParams = LinearLayout.LayoutParams(size, size)
    }

    private fun appIcon(info: ResolveInfo, size: Int): View {
        val f = tileFrame(size, 0)
        val raw = info.loadIcon(packageManager)
        var dr = raw
        if (Build.VERSION.SDK_INT >= 26 && raw is AdaptiveIconDrawable) {
            val bg = raw.background
            val fg = raw.foreground
            if (bg != null && fg != null) dr = LayerDrawable(arrayOf(bg, fg))
        }
        val iv = ImageView(this)
        iv.setImageDrawable(dr)
        iv.scaleType = ImageView.ScaleType.FIT_CENTER
        f.addView(iv, FrameLayout.LayoutParams(-1, -1))
        return f
    }

    private fun crownIcon(size: Int, color: Int): View {
        val f = tileFrame(size, color)
        val iv = ImageView(this)
        iv.setImageResource(R.drawable.ic_king)
        iv.setColorFilter(color)
        iv.setPadding(dp(13), dp(13), dp(13), dp(13))
        f.addView(iv, FrameLayout.LayoutParams(-1, -1))
        return f
    }

    private fun glyphIcon(size: Int, glyph: String, color: Int): View {
        val f = tileFrame(size, color)
        f.addView(TextView(this).apply {
            text = glyph
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(color)
            setShadowLayer(14f, 0f, 0f, color)
        }, FrameLayout.LayoutParams(-1, -1))
        return f
    }

    private fun pill(label: String, color: Int, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 11f
        setTextColor(color)
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.12f
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            cornerRadius = 22 * d
            setStroke(dp(2), color)
        }
        setPadding(dp(12), dp(8), dp(12), dp(8))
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

    private fun openKing(which: String) {
        startActivity(Intent(this, KingAppsActivity::class.java).putExtra("app", which))
    }

    // ---------- Cuadrícula alineada y secciones ----------
    private fun cell(e: Entry): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(8), 0, dp(8))
        }
        box.addView(e.icon(dp(60)))
        box.addView(TextView(this).apply {
            text = e.label
            textSize = 11f
            setTextColor(0xFFE9E6FF.toInt())
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding(dp(2), dp(6), dp(2), 0)
        })
        box.setOnClickListener { e.run() }
        box.setOnLongClickListener {
            val info = e.info
            if (info != null) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + info.activityInfo.packageName)))
            }
            true
        }
        return box
    }

    private fun gridOf(list: List<Entry>): LinearLayout {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var i = 0
        while (i < list.size) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (j in 0 until 4) {
                val idx = i + j
                if (idx < list.size) row.addView(cell(list[idx]), LinearLayout.LayoutParams(0, -2, 1f))
                else row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
            }
            col.addView(row)
            i += 4
        }
        return col
    }

    private fun buildWidgets(): LinearLayout {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val a = card(cyan)
        a.addView(TextView(this).apply {
            text = "KINGOS"
            textSize = 11f
            letterSpacing = 0.3f
            setTextColor(pink)
            typeface = Typeface.DEFAULT_BOLD
        })
        a.addView(TextClock(this).apply {
            format12Hour = "h:mm"; format24Hour = "HH:mm"
            textSize = 42f
            setTextColor(cyan)
            setShadowLayer(22f, 0f, 0f, cyan)
        })
        a.addView(View(this), LinearLayout.LayoutParams(-1, 0, 1f))
        a.addView(pill("PANEL", lime) { showPanel() })
        val b = card(pink)
        b.addView(TextClock(this).apply {
            format12Hour = "EEEE"; format24Hour = "EEEE"
            setAllCaps(true)
            textSize = 12f
            letterSpacing = 0.15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(pink)
        })
        b.addView(TextClock(this).apply {
            format12Hour = "d"; format24Hour = "d"
            textSize = 56f
            setTextColor(Color.WHITE)
        })
        b.addView(TextClock(this).apply {
            format12Hour = "MMMM"; format24Hour = "MMMM"
            textSize = 15f
            setTextColor(0xFFB8B3D9.toInt())
        })
        row.addView(a, LinearLayout.LayoutParams(0, dp(160), 1f).apply { rightMargin = dp(6) })
        row.addView(b, LinearLayout.LayoutParams(0, dp(160), 1f).apply { leftMargin = dp(6) })
        return row
    }

    private fun buildPages() {
        pagerBox.removeAllViews()
        val king = all.filter { it.cat == "king" }
        val defs = mutableListOf<Pair<String, List<Entry>>>()
        defs.add("" to (king + all.filter { it.cat == "tools" }))
        for ((title, key) in listOf("JUEGOS" to "game", "SOCIAL" to "social", "MEDIA" to "media", "OTRAS" to "other")) {
            val l = all.filter { it.cat == key }
            if (l.isNotEmpty()) defs.add(title to l)
        }
        val built = mutableListOf<View>()
        defs.forEachIndexed { idx, (title, entries) ->
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, 0, 0, dp(8))
            }
            if (idx == 0) {
                col.addView(buildWidgets())
            } else {
                col.addView(TextView(this).apply {
                    text = title
                    textSize = 13f
                    letterSpacing = 0.3f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(pink)
                    setPadding(dp(8), dp(4), 0, dp(6))
                })
            }
            col.addView(gridOf(entries), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
            val sv = ScrollView(this)
            sv.isVerticalScrollBarEnabled = false
            sv.addView(col)
            pagerBox.addView(sv, FrameLayout.LayoutParams(-1, -1))
            built.add(sv)
        }
        pages = built
        if (cur >= pages.size) cur = 0
        buildDots()
        pagerBox.post { setPage(cur, false) }
    }

    private fun buildDots() {
        dots.removeAllViews()
        for (i in pages.indices) {
            val v = View(this)
            v.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
            }
            dots.addView(v, LinearLayout.LayoutParams(dp(7), dp(7)).apply { setMargins(dp(4), 0, dp(4), 0) })
        }
    }

    private fun setPage(i: Int, animate: Boolean) {
        if (pages.isEmpty()) return
        cur = i.coerceIn(0, pages.size - 1)
        val w = pagerBox.width.toFloat()
        pages.forEachIndexed { idx, v ->
            val x = (idx - cur) * w
            if (animate) {
                v.animate().translationX(x).setDuration(240).start()
            } else {
                v.animate().cancel()
                v.translationX = x
            }
        }
        for (k in 0 until dots.childCount) dots.getChildAt(k).alpha = if (k == cur) 1f else 0.35f
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        d = resources.displayMetrics.density

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(18), dp(14), dp(14))
        }

        // Barra de estado propia
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(8), dp(10))
        }
        statusRow.addView(TextClock(this).apply {
            format12Hour = "h:mm"; format24Hour = "HH:mm"
            textSize = 14f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(0, -2, 1f))
        statusRow.addView(TextView(this).apply {
            text = "KINGOS"
            textSize = 11f
            letterSpacing = 0.3f
            setTextColor(pink)
            typeface = Typeface.DEFAULT_BOLD
        })
        batteryLive = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.WHITE)
            gravity = Gravity.END
        }
        statusRow.addView(batteryLive, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(statusRow)

        pagerBox = FrameLayout(this)
        pagerBox.clipChildren = true
        results = ScrollView(this)
        results.visibility = View.GONE
        dots = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        search = EditText(this).apply {
            hint = "Buscar"
            setHintTextColor(0x88FFFFFF.toInt())
            setTextColor(Color.WHITE)
            setSingleLine()
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0xCC120D26.toInt())
                cornerRadius = 24 * d
                setStroke(dp(1), 0x55FFFFFF)
            }
            setPadding(dp(16), dp(9), dp(16), dp(9))
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) = filter(s.toString())
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0xCC120D26.toInt())
                cornerRadius = 30 * d
                setStroke(dp(1), 0x44FFFFFF)
            }
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }

        root.addView(pagerBox, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(results, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(dots, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6); bottomMargin = dp(6) })
        root.addView(search, LinearLayout.LayoutParams(-1, -2).apply { leftMargin = dp(40); rightMargin = dp(40) })
        root.addView(dock, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        cards = listOf(pagerBox, dock)

        bgView = ImageView(this)
        bgView.scaleType = ImageView.ScaleType.CENTER_CROP
        bgDim = View(this)
        bgDim.setBackgroundColor(0x99000000.toInt())
        bgDim.visibility = View.GONE

        panel = buildPanel()
        lock = buildLock()
        val frame = FrameLayout(this)
        frame.addView(bgView, FrameLayout.LayoutParams(-1, -1))
        frame.addView(bgDim, FrameLayout.LayoutParams(-1, -1))
        frame.addView(root, FrameLayout.LayoutParams(-1, -1))
        frame.addView(panel, FrameLayout.LayoutParams(-1, -1))
        frame.addView(lock, FrameLayout.LayoutParams(-1, -1))
        setContentView(frame)
        applyBackground()

        val f = IntentFilter(Intent.ACTION_SCREEN_OFF)
        val fb = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenOff, f, Context.RECEIVER_EXPORTED)
            registerReceiver(batteryRx, fb, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(screenOff, f)
            registerReceiver(batteryRx, fb)
        }
    }

    // ---------- Fondo de pantalla ----------
    private fun prefs() = getSharedPreferences("kingos", Context.MODE_PRIVATE)

    private fun applyBackground() {
        val choice = prefs().getString("bg", "p0") ?: "p0"
        bgDim.visibility = View.GONE
        if (choice == "photo") {
            val f = File(filesDir, "bg.jpg")
            if (f.exists()) {
                val bmp = BitmapFactory.decodeFile(f.path)
                if (bmp != null) {
                    bgView.setImageBitmap(bmp)
                    bgDim.visibility = View.VISIBLE
                    return
                }
            }
        }
        val idx = (choice.removePrefix("p").toIntOrNull() ?: 0).coerceIn(0, presets.size - 1)
        bgView.setImageDrawable(GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, presets[idx]))
    }

    private fun cycleBg() {
        val choice = prefs().getString("bg", "p0") ?: "p0"
        val cur = if (choice == "photo") -1 else (choice.removePrefix("p").toIntOrNull() ?: 0)
        val next = (cur + 1) % presets.size
        prefs().edit().putString("bg", "p" + next).apply()
        applyBackground()
    }

    private fun pickPhoto() {
        hidePanel()
        startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 7)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 7 && resultCode == RESULT_OK) {
            val uri = data?.data
            if (uri != null) savePhoto(uri)
        }
    }

    private fun savePhoto(uri: Uri) {
        try {
            val opts = BitmapFactory.Options()
            opts.inJustDecodeBounds = true
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            while (opts.outWidth / sample > 1600 || opts.outHeight / sample > 2400) sample *= 2
            val o2 = BitmapFactory.Options()
            o2.inSampleSize = sample
            val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) }
            if (bmp == null) {
                toast("No se pudo usar esa imagen")
                return
            }
            File(filesDir, "bg.jpg").outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            prefs().edit().putString("bg", "photo").apply()
            applyBackground()
            toast("Fondo cambiado")
        } catch (e: Exception) {
            toast("No se pudo usar esa imagen")
        }
    }

    // ---------- Pantalla principal (launcher predeterminado) ----------
    private fun requestHome() {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                if (rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                    toast("KingOS ya es tu pantalla principal")
                } else {
                    startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 8)
                }
                return
            }
        }
        go(Settings.ACTION_HOME_SETTINGS)
    }

    private fun askHomeOnce() {
        if (prefs().getBoolean("askedHome", false)) return
        prefs().edit().putBoolean("askedHome", true).apply()
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 8)
            }
        }
    }

    // ---------- Pantalla de bloqueo de KingOS ----------
    private fun buildLock(): FrameLayout {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(120), dp(20), dp(60))
        }
        val crown = ImageView(this)
        crown.setImageResource(R.drawable.ic_king)
        col.addView(crown, LinearLayout.LayoutParams(dp(44), dp(44)))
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
            text = "DESLIZA HACIA ARRIBA"
            textSize = 13f
            letterSpacing = 0.2f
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
            askHomeOnce()
        }.start()
    }

    // ---------- Panel de control ----------
    private fun go(action: String) {
        try {
            startActivity(Intent(action))
            hidePanel()
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun tile(label: String, color: Int, action: (TextView) -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 13f
        letterSpacing = 0.12f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(18), dp(24), dp(18), dp(24))
        background = GradientDrawable().apply {
            setColor(0xFF120D26.toInt())
            cornerRadius = 18 * d
            setStroke(dp(1), color)
        }
        setOnClickListener { action(this) }
    }

    private fun toggleTorch(t: TextView) {
        try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            torchOn = !torchOn
            cm.setTorchMode(cm.cameraIdList[0], torchOn)
            t.setTextColor(if (torchOn) lime else Color.WHITE)
        } catch (e: Exception) {
            torchOn = false
        }
    }

    private fun buildPanel(): FrameLayout {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(40), dp(18), dp(30))
        }
        col.addView(TextView(this).apply {
            text = "PANEL"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.25f
            setTextColor(cyan)
            setShadowLayer(22f, 0f, 0f, cyan)
        })
        batteryText = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFFB8B3D9.toInt())
            setPadding(0, dp(6), 0, dp(14))
        }
        col.addView(batteryText)
        val tiles = listOf(
            tile("INTERNET", cyan) {
                if (Build.VERSION.SDK_INT >= 29) go(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                else go(Settings.ACTION_WIRELESS_SETTINGS)
            },
            tile("BLUETOOTH", pink) { go(Settings.ACTION_BLUETOOTH_SETTINGS) },
            tile("LINTERNA", lime) { t -> toggleTorch(t) },
            tile("MODO AVIÓN", cyan) { go(Settings.ACTION_AIRPLANE_MODE_SETTINGS) },
            tile("VOLUMEN", pink) {
                if (Build.VERSION.SDK_INT >= 29) go(Settings.Panel.ACTION_VOLUME)
                else go(Settings.ACTION_SOUND_SETTINGS)
            },
            tile("PANTALLA", lime) { go(Settings.ACTION_DISPLAY_SETTINGS) },
            tile("CAMBIAR FONDO", cyan) { cycleBg() },
            tile("FOTO DE FONDO", pink) { pickPhoto() },
            tile("HACER PRINCIPAL", lime) { requestHome() },
            tile("BATERÍA", cyan) { go(Settings.ACTION_BATTERY_SAVER_SETTINGS) },
            tile("AJUSTES", pink) { go(Settings.ACTION_SETTINGS) },
            tile("APPS", lime) { go(Settings.ACTION_APPLICATION_SETTINGS) }
        )
        for (i in tiles.indices step 2) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(tiles[i], LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6); bottomMargin = dp(12) })
            if (i + 1 < tiles.size) {
                row.addView(tiles[i + 1], LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6); bottomMargin = dp(12) })
            }
            col.addView(row)
        }
        col.addView(pill("CERRAR", pink) { hidePanel() }, LinearLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(6)
        })
        val scroll = ScrollView(this)
        scroll.addView(col)
        return FrameLayout(this).apply {
            setBackgroundColor(0xF5070512.toInt())
            visibility = View.GONE
            isClickable = true
            addView(scroll, FrameLayout.LayoutParams(-1, -1))
        }
    }

    private fun showPanel() {
        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        batteryText.text = "Batería " + pct + "%"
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
            MotionEvent.ACTION_DOWN -> {
                downY = ev.y
                downX = ev.x
            }
            MotionEvent.ACTION_UP -> {
                val dy = ev.y - downY
                val dx = ev.x - downX
                if (lock.visibility != View.VISIBLE) {
                    if (panel.visibility != View.VISIBLE && downY < dp(200) && dy > dp(90) && abs(dy) > abs(dx)) {
                        showPanel()
                    } else if (panel.visibility == View.VISIBLE && dy < -dp(140)) {
                        hidePanel()
                    } else if (panel.visibility != View.VISIBLE && pagerBox.visibility == View.VISIBLE &&
                        abs(dx) > dp(80) && abs(dx) > abs(dy) * 1.5f && downY > dp(60)) {
                        if (dx < 0) setPage(cur + 1, true) else setPage(cur - 1, true)
                    }
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    // ---------- Apps ----------
    private fun buildEntries() {
        val own = listOf(
            Entry("King Store", "king", null, { startActivity(Intent(this, StoreActivity::class.java)) }, { s -> crownIcon(s, pink) }),
            Entry("King Web", "king", null, { startActivity(Intent(this, BrowserActivity::class.java)) }, { s -> crownIcon(s, cyan) }),
            Entry("Calculadora", "king", null, { openKing("calc") }, { s -> glyphIcon(s, "÷", lime) }),
            Entry("Notas", "king", null, { openKing("notes") }, { s -> glyphIcon(s, "≡", pink) }),
            Entry("Reloj", "king", null, { openKing("clock") }, { s -> glyphIcon(s, "◔", cyan) })
        )
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installed = packageManager.queryIntentActivities(i, 0)
            .filter { it.activityInfo.packageName != packageName }
            .map { r ->
                Entry(r.loadLabel(packageManager).toString(), catOf(r), r, { launch(r) }, { s -> appIcon(r, s) })
            }
            .sortedBy { it.label.lowercase() }
        all = own + installed
    }

    private fun fillDock() {
        dock.removeAllViews()
        val wanted = listOf(
            listOf("teléfono", "phone", "llamadas"),
            listOf("mensajes", "messages"),
            listOf("chrome", "navegador", "browser"),
            listOf("cámara", "camera")
        )
        val picked = mutableListOf<Entry>()
        for (keys in wanted) {
            val e = all.firstOrNull { it.info != null && keys.any { k -> it.label.lowercase().contains(k) } } ?: continue
            picked.add(e)
        }
        if (picked.size < 4) {
            picked.addAll(all.filter { it.cat == "king" }.take(4 - picked.size))
        }
        for (e in picked) {
            val cell = LinearLayout(this).apply { gravity = Gravity.CENTER }
            cell.addView(e.icon(dp(58)))
            cell.setOnClickListener { e.run() }
            dock.addView(cell, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }

    private fun filter(q: String) {
        if (q.isEmpty()) {
            results.visibility = View.GONE
            pagerBox.visibility = View.VISIBLE
            dots.visibility = View.VISIBLE
            return
        }
        pagerBox.visibility = View.GONE
        dots.visibility = View.GONE
        results.visibility = View.VISIBLE
        results.removeAllViews()
        results.addView(gridOf(all.filter { it.label.contains(q, ignoreCase = true) }))
    }

    override fun onResume() {
        super.onResume()
        buildEntries()
        buildPages()
        filter(search.text.toString())
        fillDock()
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
        unregisterReceiver(batteryRx)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        search.setText("")
        setPage(0, true)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (panel.visibility == View.VISIBLE) hidePanel()
        else if (search.text.isNotEmpty()) search.setText("")
        else setPage(0, true)
    }
}
