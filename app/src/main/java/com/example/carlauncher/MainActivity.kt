package com.example.carlauncher

import android.app.Activity
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.*
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {
    private lateinit var content: FrameLayout
    private lateinit var clock: TextView
    private val h = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            clock.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            h.postDelayed(this, 10_000)
        }
    }

    private fun Int.dp() = (this * resources.displayMetrics.density).toInt()
    private fun bg(c: Int, r: Int = 24) = GradientDrawable().apply { setColor(c); cornerRadius = r.dp().toFloat() }
    private fun tv(t: String, sp: Float, c: Int = Color.WHITE) =
        TextView(this).apply { text = t; textSize = sp; setTextColor(c); gravity = Gravity.CENTER }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply { setBackgroundColor(Color.BLACK) }

        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.parseColor("#14141A")); setPadding(0, 16.dp(), 0, 16.dp())
        }
        clock = tv("--:--", 18f).apply { typeface = android.graphics.Typeface.DEFAULT_BOLD }
        dock.addView(clock)
        dock.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        fun btn(icon: String, color: String, action: () -> Unit) = tv(icon, 26f).apply {
            background = bg(Color.parseColor(color), 16)
            setOnClickListener { action() }
            dock.addView(this, LinearLayout.LayoutParams(60.dp(), 60.dp()).apply { setMargins(0, 8.dp(), 0, 8.dp()) })
        }
        btn("🗺️", "#2E7D32") { openNav() }
        btn("🎵", "#E53935") { openMusic() }
        btn("📞", "#43A047") { startActivity(Intent(Intent.ACTION_DIAL)) }
        btn("▦", "#3A3A44") { showApps() }
        btn("⌂", "#1E88E5") { showHome() }
        dock.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        content = FrameLayout(this)
        root.addView(dock, LinearLayout.LayoutParams(96.dp(), -1))
        root.addView(content, LinearLayout.LayoutParams(0, -1, 1f))
        setContentView(root)
        showHome()
    }

    override fun onResume() { super.onResume(); hideBars(); h.post(tick) }
    override fun onPause() { super.onPause(); h.removeCallbacks(tick) }
    override fun onNewIntent(i: Intent?) { super.onNewIntent(i); showHome() }
    @Deprecated("launcher") override fun onBackPressed() {}

    @Suppress("DEPRECATION")
    private fun hideBars() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }

    private fun setContent(v: View) { content.removeAllViews(); content.addView(v) }

    // ---------- Home dashboard ----------
    private fun showHome() {
        val row = LinearLayout(this).apply { setPadding(12.dp(), 12.dp(), 12.dp(), 12.dp()) }
        fun lp(w: Float) = LinearLayout.LayoutParams(0, -1, w).apply { setMargins(8.dp(), 8.dp(), 8.dp(), 8.dp()) }

        val map = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#1E3A5F"), Color.parseColor("#0D1B2A"))).apply { cornerRadius = 24.dp().toFloat() }
            setOnClickListener { openNav() }
            addView(tv("🧭", 56f)); addView(tv("Навигация", 24f)); addView(tv("Нажмите, чтобы открыть карту", 14f, Color.GRAY))
        }

        val music = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = bg(Color.parseColor("#2A1216")); setPadding(12.dp(), 12.dp(), 12.dp(), 12.dp())
            addView(tv("🎵", 56f)); addView(tv("Музыка", 22f))
            val ctl = LinearLayout(this@MainActivity).apply { gravity = Gravity.CENTER }
            fun c(s: String, k: Int) = tv(s, 30f).apply { setOnClickListener { mediaKey(k) } }
                .also { ctl.addView(it, LinearLayout.LayoutParams(0, 64.dp(), 1f)) }
            c("⏮", KeyEvent.KEYCODE_MEDIA_PREVIOUS); c("⏯", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); c("⏭", KeyEvent.KEYCODE_MEDIA_NEXT)
            addView(ctl, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16.dp() })
        }

        val sugg = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = bg(Color.parseColor("#1B1B22")); setPadding(16.dp(), 16.dp(), 16.dp(), 16.dp())
            addView(tv("Предложения", 18f, Color.GRAY).apply { gravity = Gravity.START })
            apps().take(4).forEach { ri ->
                val r = LinearLayout(this@MainActivity).apply { gravity = Gravity.CENTER_VERTICAL; setOnClickListener { launch(ri) } }
                r.addView(icon(ri, 44), LinearLayout.LayoutParams(44.dp(), 44.dp()))
                r.addView(tv(ri.loadLabel(packageManager).toString(), 16f).apply { gravity = Gravity.START; setPadding(12.dp(), 0, 0, 0); maxLines = 1 })
                addView(r, LinearLayout.LayoutParams(-1, 0, 1f))
            }
        }
        row.addView(map, lp(2f)); row.addView(music, lp(1f)); row.addView(sugg, lp(1.2f))
        setContent(row)
    }

    // ---------- App grid ----------
    private fun showApps() {
        val list = apps()
        val grid = GridView(this).apply {
            numColumns = 6; verticalSpacing = 16.dp(); setPadding(24.dp(), 24.dp(), 24.dp(), 24.dp())
            selector = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
            adapter = object : BaseAdapter() {
                override fun getCount() = list.size
                override fun getItem(p: Int) = list[p]
                override fun getItemId(p: Int) = p.toLong()
                override fun getView(p: Int, v: View?, g: ViewGroup?): View {
                    val ri = list[p]
                    return LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                        addView(icon(ri, 72), LinearLayout.LayoutParams(72.dp(), 72.dp()))
                        addView(tv(ri.loadLabel(packageManager).toString(), 13f).apply { maxLines = 1; setPadding(0, 6.dp(), 0, 0) })
                        setOnClickListener { launch(ri) }
                    }
                }
            }
        }
        setContent(grid)
    }

    // ---------- helpers ----------
    private fun apps(): List<ResolveInfo> =
        packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }

    private fun icon(ri: ResolveInfo, size: Int) = ImageView(this).apply {
        setImageDrawable(ri.loadIcon(packageManager))
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, size * 0.22f * resources.displayMetrics.density) }
        }
        clipToOutline = true
    }

    private fun launch(ri: ResolveInfo) {
        packageManager.getLaunchIntentForPackage(ri.activityInfo.packageName)?.let { startActivity(it) }
    }
    private fun openNav() = try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0"))) } catch (_: Exception) {}
    private fun openMusic() = try {
        startActivity(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC))
    } catch (_: Exception) {}
    private fun mediaKey(code: Int) {
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }
}
