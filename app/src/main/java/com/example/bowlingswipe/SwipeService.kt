package com.example.bowlingswipe

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import kotlin.math.abs

class SwipeService : AccessibilityService() {

    private lateinit var wm: WindowManager
    private lateinit var prefs: SharedPreferences
    private lateinit var lineView: LineView
    private lateinit var markerA: MarkerView
    private lateinit var markerB: MarkerView
    private lateinit var fab: FabView
    private lateinit var fabParams: WindowManager.LayoutParams

    private var ax = 0f
    private var ay = 0f
    private var bx = 0f
    private var by = 0f
    private var editMode = true
    private var created = false
    private val main = Handler(Looper.getMainLooper())

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "reset" && created) main.post { resetPoints() }
    }

    private fun dpf(v: Float) = v * resources.displayMetrics.density
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (created) return
        created = true

        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences("swipe", MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        loadPoints(false)

        val dm = resources.displayMetrics
        val size = dp(56)

        lineView = LineView(this)
        wm.addView(lineView, params(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, false))

        markerA = MarkerView(this, true)
        markerB = MarkerView(this, false)
        wm.addView(markerA, params(size, size, true).also { place(it, ax, ay) })
        wm.addView(markerB, params(size, size, true).also { place(it, bx, by) })
        attachDrag(markerA, true)
        attachDrag(markerB, false)

        fabParams = params(dp(72), dp(72), true).apply {
            x = prefs.getInt("fx", dm.widthPixels - dp(90))
            y = prefs.getInt("fy", dm.heightPixels / 2)
        }
        fab = FabView(this)
        wm.addView(fab, fabParams)
        attachFab()

        setEdit(true)
        toast("وضع التعديل: حط النقطة الخضرا على الكورة والحمرا فوق، وبعدين اضغط ✓")
    }

    override fun onDestroy() {
        if (created) {
            prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
            listOf<View>(lineView, markerA, markerB, fab).forEach { runCatching { wm.removeView(it) } }
            created = false
        }
        super.onDestroy()
    }

    // ---------------- points ----------------

    private fun loadPoints(forceDefault: Boolean) {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat()
        val h = dm.heightPixels.toFloat()
        if (forceDefault) {
            prefs.edit().remove("ax").remove("ay").remove("bx").remove("by").apply()
        }
        ax = prefs.getFloat("ax", w / 2f)
        ay = prefs.getFloat("ay", h * 0.75f)
        bx = prefs.getFloat("bx", w / 2f)
        by = prefs.getFloat("by", h * 0.25f)
    }

    private fun resetPoints() {
        loadPoints(true)
        moveMarker(markerA, ax, ay)
        moveMarker(markerB, bx, by)
        lineView.invalidate()
    }

    private fun savePoints() {
        prefs.edit().putFloat("ax", ax).putFloat("ay", ay).putFloat("bx", bx).putFloat("by", by).apply()
    }

    // ---------------- overlay helpers ----------------

    private fun params(w: Int, h: Int, touchable: Boolean): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val p = WindowManager.LayoutParams(
            w, h, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT
        )
        p.gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 30) {
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= 28) {
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        return p
    }

    private fun place(p: WindowManager.LayoutParams, cx: Float, cy: Float) {
        p.x = (cx - p.width / 2f).toInt()
        p.y = (cy - p.height / 2f).toInt()
    }

    private fun moveMarker(v: View, cx: Float, cy: Float) {
        val p = v.layoutParams as WindowManager.LayoutParams
        place(p, cx, cy)
        wm.updateViewLayout(v, p)
    }

    private fun attachDrag(v: View, isA: Boolean) {
        v.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_MOVE) {
                if (isA) { ax = e.rawX; ay = e.rawY } else { bx = e.rawX; by = e.rawY }
                if (prefs.getBoolean("lock", true)) {
                    if (isA) { bx = ax; moveMarker(markerB, bx, by) }
                    else { ax = bx; moveMarker(markerA, ax, ay) }
                }
                if (isA) moveMarker(markerA, ax, ay) else moveMarker(markerB, bx, by)
                lineView.invalidate()
            } else if (e.actionMasked == MotionEvent.ACTION_UP) {
                savePoints()
            }
            true
        }
    }

    private fun setEdit(on: Boolean) {
        editMode = on
        val vis = if (on) View.VISIBLE else View.GONE
        markerA.visibility = vis
        markerB.visibility = vis
        lineView.visibility = vis
        fab.editing = on
    }

    private fun attachFab() {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        var longDone = false
        val longPress = Runnable { longDone = true; setEdit(!editMode) }

        fab.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = fabParams.x; startY = fabParams.y
                    moved = false; longDone = false
                    main.postDelayed(longPress, 600)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(e.rawX - downX) > dp(8) || abs(e.rawY - downY) > dp(8)) {
                        moved = true
                        main.removeCallbacks(longPress)
                    }
                    if (moved) {
                        fabParams.x = startX + (e.rawX - downX).toInt()
                        fabParams.y = startY + (e.rawY - downY).toInt()
                        wm.updateViewLayout(fab, fabParams)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    main.removeCallbacks(longPress)
                    if (moved) {
                        prefs.edit().putInt("fx", fabParams.x).putInt("fy", fabParams.y).apply()
                    } else if (!longDone) {
                        pulse()
                        if (editMode) setEdit(false) else doSwipe()
                    }
                }
                MotionEvent.ACTION_CANCEL -> main.removeCallbacks(longPress)
            }
            true
        }
    }

    private fun pulse() {
        fab.animate().scaleX(0.85f).scaleY(0.85f).setDuration(70).withEndAction {
            fab.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
        }.start()
    }

    // ---------------- the swipe: one quick straight stroke A -> B ----------------

    private fun doSwipe() {
        val dur = prefs.getInt("dur", 100).toLong().coerceIn(30L, 600L)
        val path = Path().apply {
            moveTo(ax, ay)
            lineTo(bx, by)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, dur))
            .build()
        val accepted = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCancelled(g: GestureDescription?) {
                toast("السواب اتلغى")
            }
        }, null)
        if (!accepted) toast("النظام رفض السواب")
    }

    // ---------------- custom views ----------------

    inner class LineView(ctx: Context) : View(ctx) {
        private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpf(10f)
            color = 0x4400E5FF
            strokeCap = Paint.Cap.ROUND
        }
        private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpf(3f)
            color = 0xFFFFFFFF.toInt()
            strokeCap = Paint.Cap.ROUND
            pathEffect = DashPathEffect(floatArrayOf(dpf(14f), dpf(10f)), 0f)
        }

        override fun onDraw(c: Canvas) {
            c.drawLine(ax, ay, bx, by, glow)
            c.drawLine(ax, ay, bx, by, core)
        }
    }

    inner class MarkerView(ctx: Context, private val start: Boolean) : View(ctx) {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (start) 0xCC00C853.toInt() else 0xCCFF3D00.toInt()
        }
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpf(3f)
            color = 0xFFFFFFFF.toInt()
        }
        private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpf(3.5f)
            color = 0xFFFFFFFF.toInt()
            strokeCap = Paint.Cap.ROUND
        }
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }

        override fun onDraw(c: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val r = minOf(cx, cy) - dpf(4f)
            c.drawCircle(cx, cy, r, fill)
            c.drawCircle(cx, cy, r, ring)
            if (start) {
                c.drawCircle(cx, cy, dpf(5f), dot)
            } else {
                val d = dpf(9f)
                c.drawLine(cx - d, cy + d * 0.5f, cx, cy - d * 0.5f, glyph)
                c.drawLine(cx + d, cy + d * 0.5f, cx, cy - d * 0.5f, glyph)
            }
        }
    }

    inner class FabView(ctx: Context) : View(ctx) {
        var editing: Boolean = true
            set(value) {
                field = value
                invalidate()
            }

        private val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF3D5AFE.toInt()
            setShadowLayer(dpf(6f), 0f, dpf(2f), 0x66000000)
        }
        private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpf(2f)
            color = 0x55FFFFFF
        }
        private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpf(4f)
            color = 0xFFFFFFFF.toInt()
            strokeCap = Paint.Cap.ROUND
        }

        init {
            setLayerType(LAYER_TYPE_SOFTWARE, null)
        }

        override fun onDraw(c: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val r = minOf(cx, cy) - dpf(10f)
            c.drawCircle(cx, cy, r, body)
            c.drawCircle(cx, cy, r - dpf(2f), edge)
            val d = dpf(10f)
            if (editing) {
                c.drawLine(cx - d, cy, cx - d / 3f, cy + d * 0.8f, glyph)
                c.drawLine(cx - d / 3f, cy + d * 0.8f, cx + d, cy - d * 0.7f, glyph)
            } else {
                c.drawLine(cx, cy + d, cx, cy - d, glyph)
                c.drawLine(cx - d * 0.8f, cy - d * 0.2f, cx, cy - d, glyph)
                c.drawLine(cx + d * 0.8f, cy - d * 0.2f, cx, cy - d, glyph)
            }
        }
    }
}
