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
                text = glyph; textSize = 26f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            })
            cell.addView(TextView(this).apply {
                text = label; textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            })
            row.addView(cell, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            cells[name] = cell
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            (84 * density).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM
        try { manager.addView(row, lp); bar = row } catch (e: Exception) { stopSelf() }
        refresh()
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

    private fun refresh() {
        for ((name, cell) in cells) cell.setBackgroundColor(if (name == current) 0xFF2F7CF0.toInt() else Color.TRANSPARENT)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        bar?.let { runCatching { wm?.removeView(it) } }
        bar = null
        instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile private var instance: OverlayBarService? = null
        @Volatile var current: String = "Home"

        fun setVisible(visible: Boolean) {
            instance?.bar?.visibility = if (visible) View.VISIBLE else View.GONE
        }
        fun markCurrent(name: String) {
            current = name
            instance?.refresh()
        }
    }
}
