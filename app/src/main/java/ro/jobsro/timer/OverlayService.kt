package ro.jobsro.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.WindowManager
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.sin

// ---------------- CONFIG ----------------
private const val TIMEZONE = "Europe/Bucharest"    // fusul orar al programului de pe site
private val BEEP_AT = intArrayOf(60)               // alerta (sunet + vibratie) cu atatea secunde inainte; ex: intArrayOf(600, 60) ; intArrayOf() = fara

private val GREEN = intArrayOf(28, 120, 58)        // > 10 min
private val ORANGE = intArrayOf(194, 88, 10)       // 5 min -> 1 min
private val RED_DARK = intArrayOf(112, 12, 18)     // sub 1 min palpaie intre cele doua rosii
private val RED_LIGHT = intArrayOf(212, 32, 42)

private val SCHEDULE = """
00:05 CTF
00:35 Solo Unique
01:05 Santa Hunt
01:35 Defend Tower
02:05 Survival
02:35 Battle Arena Score
03:00 Guild Boss
03:25 Guild Survival
03:45 Styria Clash
04:00 Arena
04:25 Party Arena
05:00 Zealot
06:05 CTF
07:05 Survival
08:00 Arena
09:05 Battle Arena Score
10:05 Solo Unique
11:05 Santa Hunt
12:05 Defend Tower
13:05 Styria Clash
14:00 Zealot
15:00 Party Arena
16:05 CTF
17:05 Santa Hunt
18:05 Survival
19:05 CTF
19:33 Solo Unique
19:50 Santa Hunt
20:06 Defend Tower
20:25 Survival
20:40 Battle Arena Score
21:00 Guild Boss
21:25 Guild Survival
21:45 Styria Clash
22:00 Arena
22:25 Party Arena
23:00 Zealot
""".trimIndent()
// ----------------------------------------

private val EVENTS: List<Triple<Int, Int, String>> = SCHEDULE.lines()
    .map { it.trim() }
    .filter { it.isNotEmpty() }
    .map { line ->
        val hhmm = line.substring(0, 5).split(":")
        Triple(hhmm[0].toInt(), hhmm[1].toInt(), line.substring(6))
    }

private fun rgb(a: IntArray) = Color.rgb(a[0], a[1], a[2])

private fun lerp(a: IntArray, b: IntArray, t: Double) = Color.rgb(
    (a[0] + (b[0] - a[0]) * t).toInt(),
    (a[1] + (b[1] - a[1]) * t).toInt(),
    (a[2] + (b[2] - a[2]) * t).toInt()
)

private fun bgFor(left: Long): Int = when {
    left > 600 -> rgb(GREEN)                                   // peste 10 min: verde
    left > 300 -> lerp(GREEN, ORANGE, (600 - left) / 300.0)    // 10 -> 5 min: trece lin spre portocaliu
    left > 60 -> rgb(ORANGE)                                   // 5 -> 1 min: portocaliu
    else -> {                                                  // sub 1 min: rosu palpaie, 1 sec
        val p = (1 + sin(2 * PI * (System.currentTimeMillis() % 1000) / 1000.0)) / 2
        lerp(RED_DARK, RED_LIGHT, p)
    }
}

class OverlayService : Service() {

    companion object {
        @Volatile
        var running = false
        private const val CHANNEL = "jobsro_timer"
        const val ACTION_STOP = "ro.jobsro.timer.STOP"
    }

    private lateinit var wm: WindowManager
    private var view: OverlayView? = null
    private val handler = Handler(Looper.getMainLooper())
    private val zone = ZoneId.of(TIMEZONE)
    private val beeped = HashSet<String>()
    private val hhmm = DateTimeFormatter.ofPattern("HH:mm")

    private val tick = object : Runnable {
        override fun run() {
            val now = ZonedDateTime.now(zone)
            var best: ZonedDateTime? = null
            var bestName = ""
            for ((h, m, name) in EVENTS) {
                var t = now.toLocalDate().atTime(h, m).atZone(zone)
                if (!t.isAfter(now)) t = t.plusDays(1)
                if (best == null || t.isBefore(best)) {
                    best = t
                    bestName = name
                }
            }
            val target = best ?: return
            val left = Duration.between(now, target).seconds
            val hh = left / 3600
            val mm = (left % 3600) / 60
            val ss = left % 60
            val txt = if (hh > 0) String.format("%dh %02dm %02ds", hh, mm, ss) else String.format("%02dm %02ds", mm, ss)

            view?.setState(bestName, "${target.format(hhmm)} | $txt", bgFor(left))

            for (sec in BEEP_AT) {
                if (left <= sec && beeped.add("${target.toEpochSecond()}-$sec")) alert()
            }
            if (beeped.size > 200) beeped.clear()

            handler.postDelayed(this, if (left <= 60) 40L else 500L)   // mai des cand palpaie, ca sa fie fluid
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {          // buton "Opreste" din notificare
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(1, buildNotification())
        running = true
        if (view == null) createOverlay()
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tick)
        view?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        view = null
        super.onDestroy()
    }

    private fun createOverlay() {
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val prefs = getSharedPreferences("pos", MODE_PRIVATE)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = prefs.getInt("x", 40)
        lp.y = prefs.getInt("y", 140)
        val v = OverlayView(
            this, lp, wm,
            onClose = { stopSelf() },
            onMoved = { x, y -> prefs.edit().putInt("x", x).putInt("y", y).apply() }
        )
        wm.addView(v, lp)
        view = v
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "JOB SRO Timer", NotificationManager.IMPORTANCE_LOW))
        val stopPi = PendingIntent.getService(
            this, 1,
            Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
            "Opreste",
            stopPi
        ).build()
        return Notification.Builder(this, CHANNEL)
            .setContentTitle("JOB SRO Timer")
            .setContentText("Ruleaza. Apasa Opreste ca sa inchizi (sau X pe fereastra).")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .addAction(stopAction)
            .setOngoing(true)
            .build()
    }

    private fun alert() {
        try {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90).startTone(ToneGenerator.TONE_PROP_BEEP, 300)
        } catch (_: Exception) {}
        try {
            getSystemService(Vibrator::class.java)
                .vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {}
    }
}
