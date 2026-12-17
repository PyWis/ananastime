package it.ananas.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock

/**
 * Tiene il timer vivo in background: notifica fissa con il conto alla rovescia
 * e un avviso (suono/vibrazione) a ogni cambio di fase o ananas bonus.
 */
class TimerService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastKey = ""

    private val tick = object : Runnable {
        override fun run() {
            val c = this@TimerService
            Engine.step(c).forEach { alert(it) }
            val s = Engine.load(c)
            if (s.phase == Engine.IDLE) {
                c.stopForeground(Service.STOP_FOREGROUND_REMOVE)
                c.stopSelf()
                return
            }
            checkForeground(s)
            val key = "${s.phase}|${s.t0}|${s.n}"
            if (key != lastKey) {
                lastKey = key
                nm().notify(ONGOING_ID, ongoing(s))
            }
            handler.postDelayed(this, 1000)
        }
    }

    private var watcher: ForegroundWatcher? = null
    private var lastKick = 0L
    private var lastKickPkg = ""

    /** Se l'app aperta è nella lista e siamo in blocco, mostra la schermata "App bloccata". */
    private fun checkForeground(s: Engine.State) {
        if (!Engine.isBlocking(s) || !Perms.hasUsage(this)) return
        val w = watcher ?: ForegroundWatcher(this).also { watcher = it }
        val pkg = w.poll() ?: return
        if (pkg == packageName || pkg !in Engine.blockedApps(this)) return
        val t = SystemClock.elapsedRealtime()
        if (pkg == lastKickPkg && t - lastKick < 1500) return
        lastKick = t; lastKickPkg = pkg
        try {
            startActivity(
                Intent(this, BlockedActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
        } catch (_: Exception) {
        }
    }

    override fun onCreate() {
        super.onCreate()
        val nm = nm()
        nm.createNotificationChannel(
            NotificationChannel(CH_ON, "Timer in corso", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_AL, "Avvisi Ananas", NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 150, 300)
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val n = ongoing(Engine.load(this))
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ONGOING_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ONGOING_ID, n)
        }
        lastKey = ""
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun nm() = getSystemService(NotificationManager::class.java)

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun ongoing(s: Engine.State): Notification {
        val b = Notification.Builder(this, CH_ON)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(Engine.label(s.phase) + " · " + "🍍".repeat(minOf(s.n, Engine.GOAL)))
            .setContentText(Engine.hint(s.phase))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp())
            .setShowWhen(true)
            .setUsesChronometer(true)
        if (s.phase == Engine.OVER) {
            b.setWhen(s.t0).setChronometerCountDown(false)
        } else {
            b.setWhen(s.end).setChronometerCountDown(true)
        }
        return b.build()
    }

    private fun alert(msg: String) {
        val n = Notification.Builder(this, CH_AL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Ananas")
            .setContentText(msg)
            .setAutoCancel(true)
            .setContentIntent(openApp())
            .build()
        nm().notify(ALERT_ID, n)
    }

    companion object {
        private const val CH_ON = "ongoing"
        private const val CH_AL = "alerts"
        private const val ONGOING_ID = 1
        private const val ALERT_ID = 2

        fun start(c: Context) {
            c.startForegroundService(Intent(c, TimerService::class.java))
        }
    }
}
