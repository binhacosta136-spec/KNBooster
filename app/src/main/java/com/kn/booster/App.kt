package com.kn.booster

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

object Ui {
    const val BG = 0xFF09050F.toInt()
    const val CARD = 0xFF150E21.toInt()
    const val LINE = 0xFF2C1E40.toInt()
    const val PURPLE = 0xFF8B3DFF.toInt()
    const val GREEN = 0xFF2EE66B.toInt()
    const val MUTED = 0xFF9A8BB0.toInt()
    const val WHITE = 0xFFF3ECFF.toInt()

    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    fun tv(c: Context, t: String, size: Float, color: Int) = TextView(c).apply {
        text = t; textSize = size; setTextColor(color)
        setPadding(0, dp(c, 10), 0, dp(c, 2))
    }

    fun btn(c: Context, t: String, primary: Boolean, onClick: () -> Unit) = Button(c).apply {
        text = t; isAllCaps = false; textSize = 15f; typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (primary) 0xFF06110A.toInt() else WHITE)
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            if (primary) intArrayOf(PURPLE, GREEN) else intArrayOf(CARD, CARD)
        ).apply {
            cornerRadius = dp(c, 14).toFloat()
            if (!primary) setStroke(dp(c, 1), LINE)
        }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(c, 8) }
        setOnClickListener { onClick() }
    }
}

object Optimizer {
    fun ramPct(c: Context): Int {
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return (100 - mi.availMem * 100 / mi.totalMem).toInt()
    }

    fun cleanRam(c: Context, keep: String?): Int {
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        var n = 0
        for (a in c.packageManager.getInstalledApplications(0)) {
            if (a.packageName == c.packageName || a.packageName == keep) continue
            if ((a.flags and ApplicationInfo.FLAG_SYSTEM) != 0) continue
            am.killBackgroundProcesses(a.packageName)
            n++
        }
        return n
    }

    private fun bat(c: Context): Intent? =
        c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

    fun temp(c: Context): Float =
        (bat(c)?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f

    fun level(c: Context): Int {
        val i = bat(c)
        val l = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val s = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        return l * 100 / s
    }

    fun clearCache(c: Context) { c.cacheDir.deleteRecursively() }

    fun dnd(c: Context, on: Boolean): Boolean {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) return false
        nm.setInterruptionFilter(
            if (on) NotificationManager.INTERRUPTION_FILTER_ALARMS
            else NotificationManager.INTERRUPTION_FILTER_ALL
        )
        return true
    }

    fun getBrightness(c: Context): Int =
        Settings.System.getInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)

    fun brightness(c: Context, v: Int): Boolean {
        if (!Settings.System.canWrite(c)) return false
        Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS, v)
        return true
    }
}

object Games {
    private fun p(c: Context) = c.getSharedPreferences("kn", 0)

    fun list(c: Context): List<String> =
        p(c).getStringSet("g", emptySet())!!.toList().sorted()

    fun add(c: Context, pkg: String) {
        val s = p(c).getStringSet("g", emptySet())!!.toMutableSet()
        s.add(pkg)
        p(c).edit().putStringSet("g", s).apply()
    }

    fun remove(c: Context, pkg: String) {
        val s = p(c).getStringSet("g", emptySet())!!.toMutableSet()
        s.remove(pkg)
        p(c).edit().putStringSet("g", s).apply()
    }

    fun label(c: Context, pkg: String): String = try {
        val pm = c.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) { pkg }

    fun launch(c: Context, pkg: String): Boolean {
        val i = c.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        c.startActivity(i)
        return true
    }
}

class MainActivity : Activity() {
    private lateinit var stats: TextView
    private lateinit var list: LinearLayout

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Ui.BG
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        val a = this
        val sv = ScrollView(a).apply { setBackgroundColor(Ui.BG) }
        val root = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(a, 16), Ui.dp(a, 40), Ui.dp(a, 16), Ui.dp(a, 24))
        }
        sv.addView(root)
        root.addView(Ui.tv(a, "KN Booster", 28f, Ui.GREEN))
        stats = Ui.tv(a, "", 14f, Ui.MUTED)
        root.addView(stats)
        root.addView(Ui.btn(a, "⚡ Otimizar agora", true) { optimize() })
        root.addView(Ui.tv(a, "Permissões (toque uma vez em cada)", 13f, Ui.MUTED))
        root.addView(Ui.btn(a, "Janela flutuante (K)", false) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        root.addView(Ui.btn(a, "Não perturbe", false) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        })
        root.addView(Ui.btn(a, "Alterar brilho", false) {
            startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
        })
        root.addView(Ui.tv(a, "Meus jogos", 13f, Ui.MUTED))
        root.addView(Ui.btn(a, "+ Adicionar jogo", false) { addGame() })
        list = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)
        setContentView(sv)
    }

    override fun onResume() { super.onResume(); refresh() }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun refresh() {
        stats.text = "RAM em uso ${Optimizer.ramPct(this)}% • ${Optimizer.temp(this)}°C • Bateria ${Optimizer.level(this)}%"
        list.removeAllViews()
        val a = this
        for (pkg in Games.list(a)) {
            list.addView(Ui.tv(a, Games.label(a, pkg), 17f, Ui.WHITE))
            list.addView(Ui.btn(a, "⚡ Boost e jogar", true) { play(pkg) })
            list.addView(Ui.btn(a, "Remover", false) { Games.remove(a, pkg); refresh() })
        }
    }

    private fun optimize() {
        val n = Optimizer.cleanRam(this, null)
        Optimizer.clearCache(this)
        refresh()
        toast("Pedi para encerrar $n apps em segundo plano")
    }

    private fun play(pkg: String) {
        Optimizer.cleanRam(this, pkg)
        Optimizer.clearCache(this)
        if (Settings.canDrawOverlays(this)) {
            val i = Intent(this, OverlayService::class.java).putExtra("pkg", pkg)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        } else toast("Permita a janela flutuante para ver o K")
        if (!Games.launch(this, pkg)) toast("Não consegui abrir esse app")
    }

    private fun addGame() {
        val pm = packageManager
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(q, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        AlertDialog.Builder(this).setTitle("Adicionar jogo")
            .setItems(apps.map { it.second }.toTypedArray()) { _, i ->
                Games.add(this, apps[i].first); refresh()
            }.show()
    }
}

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var blp: WindowManager.LayoutParams
    private var bubble: TextView? = null
    private var panel: LinearLayout? = null
    private var info: TextView? = null
    private var pkg: String? = null
    private var savedBrightness = -1
    private var dndOn = false
    private val h = Handler(Looper.getMainLooper())

    private val tick = object : Runnable {
        override fun run() {
            val c = this@OverlayService
            info?.text = "RAM ${Optimizer.ramPct(c)}% • ${Optimizer.temp(c)}
