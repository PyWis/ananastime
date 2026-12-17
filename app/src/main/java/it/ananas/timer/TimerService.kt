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
import android.util.Log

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
            val s = Engine.step(c)
            // gli avvisi li manda solo il servizio, così arrivano sempre con suono/vibrazione
            Engine.drainAlerts(c).forEach { alert(it) }
            if (s.phase == Phase.IDLE) {
                c.stopForeground(Service.STOP_FOREGROUND_REMOVE)
                c.stopSelf()
                return
            }
            checkForeground(s)
            val key = "${s.phase}|${s.t0}|${s.n}|${Rules.bonusCapped(s)}"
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
    private fun checkForeground(s: State) {
        if (!Rules.isBlocking(s, System.currentTimeMillis())) return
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
        } catch (e: Exception) {
            // Succede se il telefono vieta di aprire schermate dal background
            // (es. Xiaomi senza "Mostra finestre pop-up in background")
            Log.w("Ananas", "Impossibile mostrare la schermata di blocco", e)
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

    private fun ongoing(s: State): Notification {
        val now = System.currentTimeMillis()
        val b = Notification.Builder(this, CH_ON)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(Rules.label(s, now) + " · " + "🍍".repeat(minOf(s.n, Rules.GOAL)))
            .setContentText(ongoingText(s))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp())
            .setShowWhen(true)
            .setUsesChronometer(true)
        if (s.phase == Phase.OVER) {
            b.setWhen(s.t0).setChronometerCountDown(false)
        } else {
            b.setWhen(s.end).setChronometerCountDown(true)
        }
        return b.build()
    }

    private fun ongoingText(s: State): String = when {
        s.phase == Phase.OVER && Rules.bonusCapped(s) -> "Bonus finiti: apri Ananas e premi «Riattiva bonus»"
        s.phase == Phase.OVER -> "App ancora bloccate: +1 ananas ogni 20 minuti (max ${Rules.MAX_BONUS})"
        else -> Rules.hint(s, System.currentTimeMillis())
    }

    private fun alert(msg: String) {
        val n = Notification.Builder(this, CH_AL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Ananas")
            .setContentText(msg)
            .setStyle(Notification.BigTextStyle().bigText(msg))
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
