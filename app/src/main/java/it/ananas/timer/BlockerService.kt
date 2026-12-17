package it.ananas.timer

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Guarda quale app passa in primo piano. Se è nella lista e siamo in un blocco,
 * torna alla Home e mostra la schermata "App bloccata".
 */
class BlockerService : AccessibilityService() {

    private var lastKick = 0L
    private var lastPkg = ""

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return

        val s = Engine.load(this)
        if (!Engine.isBlocking(s)) return
        if (pkg !in Engine.blockedApps(this)) return

        val t = SystemClock.elapsedRealtime()
        if (pkg == lastPkg && t - lastKick < 700) return
        lastKick = t; lastPkg = pkg

        performGlobalAction(GLOBAL_ACTION_HOME)
        startActivity(
            Intent(this, BlockedActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
    }

    override fun onInterrupt() {}

    companion object {
        fun isEnabled(c: Context): Boolean {
            val list = Settings.Secure.getString(
                c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return list.split(':').any { it.startsWith(c.packageName + "/") }
        }
    }
}
