package com.example.bowlingswipe

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class SwipeService : AccessibilityService() {

    private lateinit var wm: WindowManager
    private lateinit var prefs: SharedPreferences
    private lateinit var lineView: LineView
    private lateinit var handleA: TextView
    private lateinit var handleB: TextView
    private lateinit var fab: TextView

    private var ax = 0f; private var ay = 0f
    private var bx = 0f; private var by = 0f
    private var editMode = false
    private val main = Handler(Looper.getMainLooper())
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onServiceConnected() {
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences("swipe", MODE_PRIVATE)

        val dm = resources.displayMetrics
        ax = prefs.getFloat("ax", dm.widthPixels / 2f)
        ay = prefs.getFloat("ay", dm.heightPixels * 0.70f)
        bx = prefs.getFloat("bx", dm.widthPixels / 2f)
        by = prefs.getFloat("by", dm.heightPixels * 0.30f)

        lineView = LineView(this)
        wm.addView(lineView, params(-1, -1, touchable = false))

        handleA = makeHandle("A", 0xFF2E7D32.toInt())
        handleB = makeHandle("B", 0xFFC62828.toInt())
        wm.addView(handleA, params(dp(48), dp(48), true).also { place(it, ax, ay) })
        wm.addView(handleB, params(dp(48), dp(48), true).also { place(it, bx, by) })
        attachDrag(handleA, isA = true)
        attachDrag(handleB, isA = false)

        fab = makeHandle("▶", 0xCC1565C0.toInt(), dp(60))
        val fp = params(dp(60), dp(60), true)
        fp.x = prefs.getInt("fx", dm.widthPixels - dp(80))
        fp.y = prefs.getInt("fy", dm.heightPixels / 2)
        wm.addView(fab, fp)
        attachFab(fp)

        setEdit(true)
        Toast.makeText(this, "وضع التعديل: اسحب A و B، وضغطة طويلة على ▶ للخروج", Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        listOf<View>(lineView, handleA, handleB, fab).forEach { runCatching { wm.removeView(it) } }
        super.onDestroy()
    }

    // ---------- Overlay helpers ----------

    private fun params(w: Int, h: Int, touchable: Boolean) = WindowManager.LayoutParams(
        w, h,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    private fun place(p: WindowManager.LayoutParams, cx: Float, cy: Float) {
        p.x = (cx - p.width / 2f).toInt(); p.y = (cy - p.height / 2f).toInt()
    }

    private fun makeHandle(text: String, color: Int, size: Int = dp(48)) = TextView(this).apply {
        this.text = text; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 16f
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
    }

    private fun moveHandle(v: View, cx: Float, cy: Float) {
        val p = v.layoutParams as WindowManager.LayoutParams
        place(p, cx, cy); wm.updateViewLayout(v, p)
    }

    private fun attachDrag(v: View, isA: Boolean) {
        v.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_MOVE) {
                val x = e.rawX; val y = e.rawY
                if (isA) { ax = x; ay = y } else { bx = x; by = y }
                if (prefs.getBoolean("lock", true)) {          // يخلي الخط رأسي مستقيم
                    if (isA) { bx = ax; moveHandle(handleB, bx, by) }
                    else { ax = bx; moveHandle(handleA, ax, ay) }
                }
                moveHandle(v, if (isA) ax else bx, if (isA) ay else by)
                lineView.invalidate()
            } else if (e.actionMasked == MotionEvent.ACTION_UP) {
                prefs.edit().putFloat("ax", ax).putFloat("ay", ay)
                    .putFloat("bx", bx).putFloat("by", by).apply()
            }
            true
        }
    }

    private fun setEdit(on: Boolean) {
        editMode = on
        val vis = if (on) View.VISIBLE else View.GONE
        handleA.visibility = vis; handleB.visibility = vis; lineView.visibility = vis
        fab.text = if (on) "✎" else "▶"
    }

    private fun attachFab(fp: WindowManager.LayoutParams) {
        var dx = 0f; var dy = 0f; var sx = 0; var sy = 0
        var moved = false; var longDone = false
        val longPress = Runnable { longDone = true; setEdit(!editMode) }
        fab.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dx = e.rawX; dy = e.rawY; sx = fp.x; sy = fp.y
                    moved = false; longDone = false
                    main.postDelayed(longPress, 600)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(e.rawX - dx) > dp(8) || abs(e.rawY - dy) > dp(8)) {
                        moved = true; main.removeCallbacks(longPress)
                    }
                    if (moved) {
                        fp.x = sx + (e.rawX - dx).toInt(); fp.y = sy + (e.rawY - dy).toInt()
                        wm.updateViewLayout(fab, fp)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    main.removeCallbacks(longPress)
                    if (moved) prefs.edit().putInt("fx", fp.x).putInt("fy", fp.y).apply()
                    else if (!longDone) { if (editMode) setEdit(false) else doSwipe() }
                }
            }
            true
        }
    }

    // ---------- The swipe ----------

    private fun doSwipe() {
        val hold = prefs.getInt("hold", 80).toLong()      // مدة "مسك" الكورة قبل الزق
        val dur = prefs.getInt("dur", 120).toLong().coerceAtLeast(1) // سرعة السواب (أقل = أسرع)

        // 1) مسك الكورة عند النقطة A
        val holdPath = Path().apply { moveTo(ax, ay) }
        val s1 = GestureDescription.StrokeDescription(holdPath, 0, maxOf(hold, 1L), true)
        dispatchGesture(GestureDescription.Builder().addStroke(s1).build(),
            object : GestureResultCallback() {
                override fun onCompleted(g: GestureDescription?) {
                    // 2) زق في خط مستقيم من A إلى B
                    val pushPath = Path().apply { moveTo(ax, ay); lineTo(bx, by) }
                    val s2 = s1.continueStroke(pushPath, 0, dur, false)
                    dispatchGesture(GestureDescription.Builder().addStroke(s2).build(), null, null)
                }
            }, null)
    }

    // ---------- Line drawing ----------

    inner class LineView(ctx: Context) : View(ctx) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFC107.toInt(); strokeWidth = dp(4).toFloat(); style = Paint.Style.STROKE
        }
        override fun onDraw(c: Canvas) { c.drawLine(ax, ay, bx, by, paint) }
    }
}
