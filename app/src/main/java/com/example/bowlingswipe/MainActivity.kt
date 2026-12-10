package com.example.bowlingswipe

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val prefs = getSharedPreferences("swipe", MODE_PRIVATE)
        val pad = (20 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad)
        }
        fun label(t: String) = TextView(this).apply { text = t; textSize = 16f; setPadding(0, pad, 0, 0) }
        fun slider(key: String, def: Int, max: Int, name: String) {
            val tv = label("$name: ${prefs.getInt(key, def)} ms").also { root.addView(it) }
            root.addView(SeekBar(this).apply {
                this.max = max; progress = prefs.getInt(key, def)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                        prefs.edit().putInt(key, p).apply(); tv.text = "$name: $p ms"
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            })
        }

        root.addView(TextView(this).apply { text = "Bowling Swipe"; textSize = 24f; gravity = Gravity.CENTER })
        root.addView(Button(this).apply {
            text = "1) فعّل الخدمة من Accessibility"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        slider("dur", 120, 500, "سرعة الزق (أقل = أسرع)")
        slider("hold", 80, 400, "مدة مسك الكورة قبل الزق")
        root.addView(CheckBox(this).apply {
            text = "اقفل الخط رأسي مستقيم"; isChecked = prefs.getBoolean("lock", true)
            setOnCheckedChangeListener { _, v -> prefs.edit().putBoolean("lock", v).apply() }
        })
        root.addView(label("الاستخدام: افتح Plato → هتلاقي A و B وزرار ✎ → حط A تحت الكورة و B فوق → اضغط ✎ ضغطة طويلة للخروج من التعديل → اضغط ▶ للسواب."))
        setContentView(ScrollView(this).apply { addView(root) })
    }
}
