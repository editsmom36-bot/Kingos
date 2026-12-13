package com.kingos.launcher

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView

class KingAppsActivity : Activity() {
    private val cyan = 0xFF00F0FF.toInt()
    private val pink = 0xFFFF2BD6.toInt()
    private val lime = 0xFFB6FF3B.toInt()
    private var d = 1f
    private val handler = Handler(Looper.getMainLooper())

    private var a = ""
    private var op = ""
    private var x = ""
    private var fresh = false
    private lateinit var display: TextView

    private var running = false
    private var startAt = 0L
    private var elapsed = 0L
    private lateinit var swText: TextView
    private val tick = object : Runnable {
        override fun run() {
            val extra = if (running) System.currentTimeMillis() - startAt else 0L
            swText.text = fmtTime(elapsed + extra)
            handler.postDelayed(this, 100)
        }
    }

    private fun dp(v: Int) = (v * d).toInt()

    private fun outlined(label: String, color: Int, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 13f
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.12f
        gravity = Gravity.CENTER
        setTextColor(color)
        background = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            cornerRadius = 22 * d
            setStroke(dp(2), color)
        }
        setPadding(dp(18), dp(10), dp(18), dp(10))
        setOnClickListener { onClick() }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        d = resources.displayMetrics.density
        val which = intent.getStringExtra("app") ?: "calc"
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF05040D.toInt(), 0xFF140A33.toInt())
            )
            setPadding(dp(18), dp(48), dp(18), dp(18))
        }
        val title = when (which) {
            "notes" -> "NOTAS"
            "clock" -> "RELOJ"
            else -> "CALCULADORA"
        }
        root.addView(TextView(this).apply {
            text = title
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.2f
            setTextColor(cyan)
            setShadowLayer(22f, 0f, 0f, cyan)
        })
        when (which) {
            "notes" -> buildNotes(root)
            "clock" -> buildClock(root)
            else -> buildCalc(root)
        }
        setContentView(root)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(tick)
    }

    // ---------- Calculadora ----------
    private fun buildCalc(root: LinearLayout) {
        display = TextView(this).apply {
            text = "0"
            textSize = 44f
            setTextColor(Color.WHITE)
            gravity = Gravity.END or Gravity.BOTTOM
            setPadding(0, dp(24), dp(6), dp(16))
            maxLines = 2
        }
        root.addView(display, LinearLayout.LayoutParams(-1, 0, 1f))
        val keys = listOf(
            "C", "±", "%", "÷",
            "7", "8", "9", "×",
            "4", "5", "6", "−",
            "1", "2", "3", "+",
            "0", ".", "⌫", "="
        )
        for (r in 0 until 5) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (c in 0 until 4) {
                val k = keys[r * 4 + c]
                val isOp = "÷×−+=".contains(k)
                val btn = TextView(this).apply {
                    text = k
                    textSize = 22f
                    gravity = Gravity.CENTER
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(if (isOp) 0xFF05040D.toInt() else Color.WHITE)
                    background = GradientDrawable().apply {
                        setColor(if (isOp) cyan else 0xFF1B1438.toInt())
                        cornerRadius = 20 * d
                        if (!isOp) setStroke(dp(1), 0x44FFFFFF)
                    }
                    setOnClickListener { press(k) }
                }
                row.addView(btn, LinearLayout.LayoutParams(0, dp(64), 1f).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                })
            }
            root.addView(row)
        }
    }

    private fun fmt(r: Double): String {
        if (r == Math.floor(r) && Math.abs(r) < 1e12) return r.toLong().toString()
        return String.format("%.8f", r).trimEnd('0').trimEnd('.')
    }

    private fun neg(s: String): String = s.toDoubleOrNull()?.let { fmt(-it) } ?: s

    private fun pct(s: String): String = s.toDoubleOrNull()?.let { fmt(it / 100) } ?: s

    private fun calc() {
        val p = a.toDoubleOrNull()
        val q = x.toDoubleOrNull()
        if (p == null || q == null) return
        val r: Double? = when (op) {
            "+" -> p + q
            "−" -> p - q
            "×" -> p * q
            "÷" -> if (q == 0.0) null else p / q
            else -> null
        }
        a = if (r == null) "Error" else fmt(r)
        x = ""
        op = ""
    }

    private fun press(k: String) {
        if (k == "." || (k.length == 1 && k[0].isDigit())) {
            if (fresh) {
                a = ""
                fresh = false
            }
            if (op.isNotEmpty()) x += k else a += k
        } else {
            when (k) {
                "C" -> {
                    a = ""
                    op = ""
                    x = ""
                }
                "⌫" -> if (op.isNotEmpty()) x = x.dropLast(1) else a = a.dropLast(1)
                "±" -> if (op.isNotEmpty()) x = neg(x) else a = neg(a)
                "%" -> if (op.isNotEmpty()) x = pct(x) else a = pct(a)
                "=" -> if (op.isNotEmpty() && x.isNotEmpty()) {
                    calc()
                    fresh = true
                }
                else -> {
                    if (op.isNotEmpty() && x.isNotEmpty()) calc()
                    if (a.isNotEmpty() && a != "Error") op = k
                }
            }
        }
        val t = a + (if (op.isNotEmpty()) " " + op + " " else "") + x
        display.text = if (t.isEmpty()) "0" else t
    }

    // ---------- Notas ----------
    private fun buildNotes(root: LinearLayout) {
        val sp = getSharedPreferences("kingos", Context.MODE_PRIVATE)
        val et = EditText(this).apply {
            hint = "Escribe aquí. Se guarda sola."
            setHintTextColor(0x88FFFFFF.toInt())
            setTextColor(Color.WHITE)
            textSize = 17f
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            background = GradientDrawable().apply {
                setColor(0xFF120D26.toInt())
                cornerRadius = 20 * d
                setStroke(dp(2), cyan)
            }
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setText(sp.getString("note", ""))
        }
        et.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                sp.edit().putString("note", s.toString()).apply()
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        root.addView(et, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(14) })
    }

    // ---------- Reloj y cronómetro ----------
    private fun fmtTime(ms: Long): String {
        val m = ms / 60000
        val s = (ms % 60000) / 1000
        val t = (ms % 1000) / 100
        return String.format("%02d:%02d.%d", m, s, t)
    }

    private fun buildClock(root: LinearLayout) {
        root.addView(TextClock(this).apply {
            format12Hour = "h:mm:ss"
            format24Hour = "HH:mm:ss"
            textSize = 60f
            gravity = Gravity.CENTER
            setTextColor(cyan)
            setShadowLayer(26f, 0f, 0f, cyan)
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(40) })
        swText = TextView(this).apply {
            text = "00:00.0"
            textSize = 40f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
        }
        root.addView(swText, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(30) })
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val go = outlined("INICIAR", lime) { }
        go.setOnClickListener {
            if (running) {
                elapsed += System.currentTimeMillis() - startAt
                running = false
                go.text = "INICIAR"
            } else {
                startAt = System.currentTimeMillis()
                running = true
                go.text = "PAUSAR"
            }
        }
        val reset = outlined("REINICIAR", pink) {
            elapsed = 0L
            running = false
            go.text = "INICIAR"
        }
        row.addView(go, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(12) })
        row.addView(reset, LinearLayout.LayoutParams(-2, -2))
        root.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(24) })
        handler.post(tick)
    }
}
