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
        root.addView(Ui.btn(a, "Otimizar agora", true) { optimize() })
        root.addView(Ui.tv(a, "Permissoes (toque uma vez em cada)", 13f, Ui.MUTED))
        root.addView(Ui.btn(a, "Janela flutuante (K)", false) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName)))
        })
        root.addView(Ui.btn(a, "Nao perturbe", false) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        })
        root.addView(Ui.btn(a, "Alterar brilho", false) {
            startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + packageName)))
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
        stats.text = "RAM em uso " + Optimizer.ramPct(this) + "% | " + Optimizer.temp(this) + " C | Bateria " + Optimizer.level(this) + "%"
        list.removeAllViews()
        val a = this
        for (pkg in Games.list(a)) {
            list.addView(Ui.tv(a, Games.label(a, pkg), 17f, Ui.WHITE))
            list.addView(Ui.btn(a, "Boost e jogar", true) { play(pkg) })
            list.addView(Ui.btn(a, "Remover", false) { Games.remove(a, pkg); refresh() })
        }
    }

    private fun optimize() {
        val n = Optimizer.cleanRam(this, null)
        Optimizer.clearCache(this)
        refresh()
        toast("Pedi para encerrar " + n + " apps em segundo plano")
    }

    private fun play(pkg: String) {
        Optimizer.cleanRam(this, pkg)
        Optimizer.clearCache(this)
        if (Settings.canDrawOverlays(this)) {
            val i = Intent(this, OverlayService::class.java).putExtra("pkg", pkg)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        } else toast("Permita a janela flutuante para ver o K")
        if (!Games.launch(this, pkg)) toast("Nao consegui abrir esse app")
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
            info?.text = "RAM " + Optimizer.ramPct(c) + "% | " + Optimizer.temp(c) + " C | Bat " + Optimizer.level(c) + "%"
            h.postDelayed(this, 1500)
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        pkg = i?.getStringExtra("pkg") ?: pkg
        startFg()
        if (bubble == null) build()
        return START_STICKY
    }

    private fun startFg() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(NotificationChannel("kn", "KN Booster", NotificationManager.IMPORTANCE_LOW))
        val nb = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "kn") else Notification.Builder(this)
        val n = nb.setContentTitle("KN Booster ativo").setSmallIcon(android.R.drawable.ic_menu_manage).build()
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
    }

    private fun type() =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun build() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val size = Ui.dp(this, 54)
        blp = WindowManager.LayoutParams(size, size, type(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            x = Ui.dp(this@OverlayService, 8); y = Ui.dp(this@OverlayService, 160)
        }
        val b = TextView(this).apply {
            text = "K"; gravity = Gravity.CENTER; textSize = 26f
            setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Ui.PURPLE, Ui.GREEN))
                .apply { shape = GradientDrawable.OVAL }
        }
        b.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0; var sy = 0; var tx = 0f; var ty = 0f; var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { sx = blp.x; sy = blp.y; tx = e.rawX; ty = e.rawY; moved = false }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (e.rawX - tx).toInt(); val dy = (e.rawY - ty).toInt()
                        if (Math.abs(dx) + Math.abs(dy) > 12) moved = true
                        if (moved) { blp.x = sx + dx; blp.y = sy + dy; wm.updateViewLayout(b, blp) }
                    }
                    MotionEvent.ACTION_UP -> if (!moved) toggle()
                }
                return true
            }
        })
        wm.addView(b, blp)
        bubble = b
    }

    private fun toggle() {
        panel?.let { wm.removeView(it); panel = null; h.removeCallbacks(tick); return }
        val c = this
        val p = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            val pd = Ui.dp(c, 12); setPadding(pd, pd, pd, pd)
            background = GradientDrawable().apply {
                setColor(0xF2150E21.toInt()); cornerRadius = Ui.dp(c, 16).toFloat()
                setStroke(Ui.dp(c, 1), Ui.PURPLE)
            }
        }
        val tvInfo = Ui.tv(c, "", 13f, Ui.GREEN)
        info = tvInfo
        p.addView(tvInfo)
        p.addView(Ui.btn(c, "Limpar RAM", false) {
            val n = Optimizer.cleanRam(c, pkg); toast("Pedi para encerrar " + n + " apps")
        })
        p.addView(Ui.btn(c, "Nao perturbe (liga/desliga)", false) {
            dndOn = !dndOn
            if (!Optimizer.dnd(c, dndOn)) { dndOn = false; toast("Permita 'Nao perturbe' no app KN Booster") }
        })
        p.addView(Ui.btn(c, "Brilho baixo (liga/desliga)", false) {
            if (savedBrightness < 0) {
                savedBrightness = Optimizer.getBrightness(c)
                if (!Optimizer.brightness(c, 40)) { savedBrightness = -1; toast("Permita alterar o brilho no app KN Booster") }
            } else { Optimizer.brightness(c, savedBrightness); savedBrightness = -1 }
        })
        p.addView(Ui.btn(c, "Voltar ao KN Booster", false) {
            startActivity(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        })
        p.addView(Ui.btn(c, "Fechar K", false) { stopSelf() })
        val lp = WindowManager.LayoutParams(Ui.dp(c, 260), WindowManager.LayoutParams.WRAP_CONTENT, type(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            x = blp.x + Ui.dp(c, 62); y = blp.y
        }
        wm.addView(p, lp)
        panel = p
        h.post(tick)
    }

    override fun onDestroy() {
        h.removeCallbacks(tick)
        panel?.let { wm.removeView(it) }
        bubble?.let { wm.removeView(it) }
        super.onDestroy()
    }
}
