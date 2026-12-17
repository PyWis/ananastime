package it.ananas.timer

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import android.provider.Settings

/** Permessi necessari e lettura dell'app in primo piano (senza Accessibilità). */
object Perms {

    fun hasUsage(c: Context): Boolean {
        val ops = c.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlay(c: Context): Boolean = Settings.canDrawOverlays(c)

    fun ready(c: Context): Boolean = hasUsage(c) && hasOverlay(c)
}

/** Segue gli eventi di utilizzo per sapere quale app è aperta adesso. */
class ForegroundWatcher(private val c: Context) {
    private val usm = c.getSystemService(UsageStatsManager::class.java)
    private var since = System.currentTimeMillis() - 60 * 60_000L
    var current: String? = null
        private set

    fun poll(): String? {
        val now = System.currentTimeMillis()
        val events = try {
            usm?.queryEvents(since, now)
        } catch (e: Exception) {
            null
        } ?: return current
        val ev = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            @Suppress("DEPRECATION")
            if (ev.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                current = ev.packageName
            }
        }
        // un piccolo margine per non perdere eventi registrati in ritardo
        since = now - 2_000L
        return current
    }
}
