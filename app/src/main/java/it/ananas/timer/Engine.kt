package it.ananas.timer

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Collega le regole ([Rules]) al telefono: legge e salva lo stato nelle preferenze,
 * legge gli orologi e i permessi, e mette in coda i messaggi da notificare.
 */
object Engine {
    /** Un avviso più vecchio di così non viene più notificato (era per un momento passato). */
    private const val ALERT_MAX_AGE = 2 * Rules.MIN

    private fun prefs(c: Context): SharedPreferences =
        c.getSharedPreferences("ananas", Context.MODE_PRIVATE)

    fun now(c: Context): Clock = Clock(
        System.currentTimeMillis(),
        SystemClock.elapsedRealtime(),
        try {
            Settings.Global.getInt(c.contentResolver, Settings.Global.BOOT_COUNT)
        } catch (_: Exception) {
            -1
        }
    )

    private fun dayKey(now: Long) = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))

    fun load(c: Context): State {
        val p = prefs(c)
        return State(
            phase = Phase.of(p.getString("phase", null)),
            t0 = p.getLong("t0", 0), end = p.getLong("end", 0),
            b0 = p.getLong("b0", p.getLong("t0", 0)), paid = p.getInt("paid", 0),
            n = p.getInt("n", 0), tot = p.getInt("tot", 0), bon = p.getInt("bon", 0),
            big = p.getInt("big", 0), day = p.getString("day", "") ?: "",
            lockUntil = p.getLong("lockUntil", 0), lockWhy = p.getString("lockWhy", "") ?: "",
            refWall = p.getLong("refWall", 0), refElapsed = p.getLong("refElapsed", 0),
            refBoot = p.getInt("refBoot", -1),
        )
    }

    /** Salva solo se qualcosa è cambiato. [sync] = scrittura immediata (azioni dell'utente). */
    private fun save(c: Context, before: State, s: State, sync: Boolean = false) {
        if (s == before) return
        val e = prefs(c).edit()
            .putString("phase", s.phase.key).putLong("t0", s.t0).putLong("end", s.end)
            .putLong("b0", s.b0).putInt("paid", s.paid)
            .putInt("n", s.n).putInt("tot", s.tot).putInt("bon", s.bon)
            .putInt("big", s.big).putString("day", s.day)
            .putLong("lockUntil", s.lockUntil).putString("lockWhy", s.lockWhy)
            .putLong("refWall", s.refWall).putLong("refElapsed", s.refElapsed)
            .putInt("refBoot", s.refBoot)
        if (sync) e.commit() else e.apply()
    }

    // ---- Messaggi ----
    // Ogni messaggio va in una coda che legge solo il servizio (notifica con suono/vibrazione)
    // e diventa anche "l'ultimo messaggio", che la schermata principale mostra come banner.

    private fun post(c: Context, msgs: List<String>, now: Long) {
        if (msgs.isEmpty()) return
        val p = prefs(c)
        val queue = p.getString("pending", "").orEmpty()
        p.edit()
            .putString("pending", (listOf(queue).filter { it.isNotEmpty() } + msgs).joinToString("\n"))
            .putLong("pendingAt", now)
            .putString("lastMsg", msgs.last())
            .putInt("msgSeq", p.getInt("msgSeq", 0) + 1)
            .apply()
    }

    /** Toglie dalla coda gli avvisi da notificare. */
    @Synchronized
    fun drainAlerts(c: Context): List<String> {
        val p = prefs(c)
        val queue = p.getString("pending", "").orEmpty()
        if (queue.isEmpty()) return emptyList()
        val fresh = System.currentTimeMillis() - p.getLong("pendingAt", 0) < ALERT_MAX_AGE
        p.edit().remove("pending").apply()
        return if (fresh) queue.split("\n") else emptyList()
    }

    /** Numero progressivo e testo dell'ultimo messaggio. */
    fun lastMessage(c: Context): Pair<Int, String> {
        val p = prefs(c)
        return p.getInt("msgSeq", 0) to p.getString("lastMsg", "").orEmpty()
    }

    // ---- App da bloccare ----

    fun blockedApps(c: Context): Set<String> =
        (prefs(c).getStringSet("apps", emptySet()) ?: emptySet()) - Protected.packages(c)

    fun setBlockedApps(c: Context, apps: Set<String>) {
        prefs(c).edit().putStringSet("apps", HashSet(apps - Protected.packages(c))).apply()
    }

    // ---- Azioni ----

    /** Fa avanzare lo stato fino ad adesso e lo restituisce. */
    @Synchronized
    fun step(c: Context): State {
        val ck = now(c)
        val s = load(c)
        val permsOk = s.phase == Phase.IDLE || Perms.ready(c)
        val r = Rules.advance(s, ck, dayKey(ck.wall), permsOk)
        save(c, s, r.state, sync = r.state.lockUntil != s.lockUntil)
        post(c, r.msgs, ck.wall)
        return r.state
    }

    @Synchronized
    fun startBlock(c: Context): Boolean {
        val s = step(c)
        val ck = now(c)
        val next = Rules.startBlock(s, ck, dayKey(ck.wall)) ?: return false
        save(c, s, next, sync = true)
        return true
    }

    @Synchronized
    fun takeBreak(c: Context): String? {
        val s = step(c)
        val r = Rules.takeBreak(s, System.currentTimeMillis()) ?: return null
        save(c, s, r.state, sync = true)
        return r.msgs.firstOrNull()
    }

    @Synchronized
    fun reactivate(c: Context): Boolean {
        val s = step(c)
        val next = Rules.reactivate(s, System.currentTimeMillis()) ?: return false
        save(c, s, next, sync = true)
        return true
    }

    @Synchronized
    fun stop(c: Context) {
        val s = load(c)
        save(c, s, Rules.stop(s), sync = true)
    }

    @Synchronized
    fun reset(c: Context) {
        val s = load(c)
        save(c, s, Rules.reset(s, dayKey(System.currentTimeMillis())), sync = true)
    }
}
