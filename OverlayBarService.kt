package com.cherokee.launcher

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.cherokee.launcher.data.Prefs
import android.widget.LinearLayout
import android.widget.TextView

/** Keeps the Home/Media/Comfort/Nav bar on top of other apps so they feel "inside" the frame. */
class OverlayBarService : Service() {
    private var wm: WindowManager? = null
    private var bar: LinearLayout? = null
    private var handle: TextView? = null
    private var collapsed = false
    var shown = false
    private var barH = 0
    private var dim: View? = null
    private val tick = android.os.Handler(android.os.Looper.getMainLooper())
    private val dimTick = object : Runnable { override fun run() { updateDim(); tick.postDelayed(this, 60000L) } }
    private var handleLp: WindowManager.LayoutParams? = null
    private val cells = LinkedHashMap<String, LinearLayout>()

    private val tabs = listOf(
        Triple("Home", "Home", "\u2302"),
        Triple("Media", "Media", "\u266A"),
        Triple("Comfort", "Comfort", "\u2744"),
        Triple("Nav", "Nav", "\u25B2"),
        Triple("CarPlay", "CarPlay", "\u25B6"),
        Triple("Vehicle", "Vehicle", "\uD83D\uDE97"),
        Triple("Obd", "OBD", "\u23F2"),
        Triple("Apps", "Apps", "\u25A6")
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        val manager = getSystemService(WINDOW_SERVICE) as WindowManager
        wm = manager
        val density = resources.displayMetrics.density
        barH = (58 * density).toInt()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(0xFF0D0F18.toInt())
            visibility = View.GONE
        }
        for ((name, label, glyph) in tabs) {
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setOnClickListener { openTab(name) }
            }
            cell.addView(TextView(this).apply {
                text = glyph; textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            })
            cell.addView(TextView(this).apply {
                text = label; textSize = 11f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            })
            row.addView(cell, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            cells[name] = cell
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            barH,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM
        try { manager.addView(row, lp); bar = row } catch (e: Exception) { stopSelf() }

        // Small handle: hide/show the bar so nothing at the bottom of an app is ever covered.
        val h = TextView(this).apply {
            text = "\u25BC"; textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setBackgroundColor(0xCC0D0F18.toInt())
            visibility = View.GONE
            setOnClickListener { collapsed = !collapsed; applyState() }
        }
        val hl = WindowManager.LayoutParams(
            (64 * density).toInt(), (26 * density).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        hl.gravity = Gravity.BOTTOM or Gravity.END
        hl.x = (12 * density).toInt()
        hl.y = barH
        try { manager.addView(h, hl); handle = h; handleLp = hl } catch (e: Exception) { }
        dimTick.run()
        refresh()
    }

    private var dimLp: WindowManager.LayoutParams? = null

    /**
     * Night dim. Android blocks touches that pass through an overlay more opaque than 0.8, so the dim
     * window exists only while dimming is active and its window alpha is capped at 0.65.
     */
    fun updateDim() {
        val on = Prefs.get(this, "night_dim") == "1"
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val night = hour >= 19 || hour < 6
        val pct = (Prefs.get(this, "night_level")?.toIntOrNull() ?: 45).coerceIn(10, 65)
        val manager = wm ?: return
        if (!(on && night)) {
            dim?.let { runCatching { manager.removeView(it) } }
            dim = null; dimLp = null
            return
        }
        val alpha = pct / 100f
        val existing = dim
        if (existing == null) {
            val v = View(this).apply { setBackgroundColor(Color.BLACK) }
            val l = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            l.alpha = alpha
            try { manager.addView(v, l); dim = v; dimLp = l } catch (e: Exception) { }
        } else {
            dimLp?.let { it.alpha = alpha; runCatching { manager.updateViewLayout(existing, it) } }
        }
    }

    private fun findByLabel(label: String): String? {
        val pm = packageManager
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(q, 0)
            .firstOrNull { it.loadLabel(pm).toString().equals(label, true) }
            ?.activityInfo?.packageName
    }

    private fun openTab(name: String) {
        current = name
        refresh()
        val key = when (name) {
            "Media" -> "media"
            "Comfort" -> "comfort"
            "Nav" -> "nav"
            "CarPlay" -> "carplay"
            else -> null
        }
        if (key != null) {
            val pkg = Prefs.get(this, key) ?: if (key == "comfort") findByLabel("AirCondition") else null
            val launch = pkg?.let { packageManager.getLaunchIntentForPackage(it) }
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launch)
                return
            }
        }
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("tab", name)
        )
    }

    fun applyState() {
        bar?.visibility = if (shown && !collapsed) View.VISIBLE else View.GONE
        handle?.visibility = if (shown) View.VISIBLE else View.GONE
        handle?.text = if (collapsed) "\u25B2" else "\u25BC"
        handleLp?.y = if (collapsed) 0 else barH
        handle?.let { h -> handleLp?.let { runCatching { wm?.updateViewLayout(h, it) } } }
    }

    private fun refresh() {
        for ((name, cell) in cells) cell.setBackgroundColor(if (name == current) 0xFF2F7CF0.toInt() else Color.TRANSPARENT)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        tick.removeCallbacks(dimTick)
        dim?.let { runCatching { wm?.removeView(it) } }
        handle?.let { runCatching { wm?.removeView(it) } }
        bar?.let { runCatching { wm?.removeView(it) } }
        bar = null
        instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile private var instance: OverlayBarService? = null
        @Volatile var current: String = "Home"

        fun applyDim() { instance?.updateDim() }

        fun setVisible(visible: Boolean) {
            instance?.let { it.shown = visible; it.applyState() }
        }
        fun markCurrent(name: String) {
            current = name
            instance?.refresh()
        }
    }
}
