package com.example.bowlingswipe

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val bg = 0xFF0F1115.toInt()
    private val card = 0xFF181B22.toInt()
    private val accent = 0xFF3D5AFE.toInt()
    private val muted = 0xFF9AA0AE.toInt()
    private val good = 0xFF00C853.toInt()
    private val bad = 0xFFFF5252.toInt()

    private lateinit var statusDot: View
    private lateinit var statusText: TextView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun label(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun newCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(card, 18)
        setPadding(dp(18), dp(18), dp(18), dp(18))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) }
    }

    private fun button(t: String, filled: Boolean, onClick: () -> Unit) = Button(this).apply {
        text = t
        isAllCaps = false
        textSize = 15f
        setTextColor(Color.WHITE)
        stateListAnimator = null
        background = if (filled) rounded(accent, 14) else rounded(0xFF262A34.toInt(), 14)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(52)
        ).apply { topMargin = dp(12) }
        setOnClickListener { onClick() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        val prefs = getSharedPreferences("swipe", MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(28), dp(18), dp(28))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        root.addView(label("Bowling Swipe", 28f, Color.WHITE, true))
        root.addView(label("سواب مستقيم بضغطة واحدة", 14f, muted))

        // ----- status card -----
        val status = newCard()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        statusDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(10) }
        }
        statusText = label("", 16f, Color.WHITE, true)
        row.addView(statusDot)
        row.addView(statusText)
        status.addView(row)
        status.addView(button("فتح إعدادات Accessibility", true) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(status)

        // ----- settings card -----
        val settings = newCard()
        settings.addView(label("الإعدادات", 18f, Color.WHITE, true))

        val speedLabel = label("", 14f, muted).apply { setPadding(0, dp(16), 0, 0) }
        fun refreshSpeed(ms: Int) { speedLabel.text = "سرعة السواب: $ms ms  (أقل = أسرع)" }
        val initial = prefs.getInt("dur", 100).coerceIn(30, 400)
        refreshSpeed(initial)
        settings.addView(speedLabel)
        settings.addView(SeekBar(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            max = 370
            progress = initial - 30
            progressTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                    val ms = p + 30
                    prefs.edit().putInt("dur", ms).apply()
                    refreshSpeed(ms)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })

        settings.addView(Switch(this).apply {
            text = "قفل الخط رأسي مستقيم"
            textSize = 15f
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("lock", true)
            setPadding(0, dp(18), 0, 0)
            setOnCheckedChangeListener { _, v -> prefs.edit().putBoolean("lock", v).apply() }
        })

        settings.addView(button("إعادة ضبط النقطتين", false) {
            prefs.edit().putLong("reset", System.currentTimeMillis()).apply()
            Toast.makeText(this, "تمت إعادة الضبط", Toast.LENGTH_SHORT).show()
        })
        root.addView(settings)

        // ----- how to -----
        val how = newCard()
        how.addView(label("طريقة الاستخدام", 18f, Color.WHITE, true))
        val steps = "١) فعّل الخدمة من الزرار اللي فوق.\n" +
            "٢) افتح Plato وادخل لعبة البولينج.\n" +
            "٣) هتلاقي نقطة خضرا (البداية) وحمرا (النهاية) وزرار أزرق.\n" +
            "٤) اسحب النقطة الخضرا على مكان الكورة بالظبط، والحمرا فوق.\n" +
            "٥) اضغط ✓ عشان تخرج من التعديل.\n" +
            "٦) كل ما تضغط على السهم ↑ هيعمل سواب واحد سريع من الخضرا للحمرا.\n\n" +
            "ضغطة طويلة على الزرار الأزرق = رجوع لوضع التعديل.\n" +
            "لو الكورة مش بتتحرك: تأكد إن الخضرا فوق الكورة فعلاً، وجرّب تغيّر السرعة بين 60 و250 ms."
        how.addView(label(steps, 14f, muted).apply { setLineSpacing(0f, 1.3f); setPadding(0, dp(10), 0, 0) })
        root.addView(how)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(bg)
            addView(root)
        })
    }

    override fun onResume() {
        super.onResume()
        val on = isServiceEnabled()
        statusText.text = if (on) "الخدمة شغالة ✓" else "الخدمة مش مفعّلة"
        statusDot.background = rounded(if (on) good else bad, 6)
    }

    private fun isServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any { it.startsWith("$packageName/") }
    }
}
