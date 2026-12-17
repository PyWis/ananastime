package it.ananas.timer

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Regole del sistema Ananas:
 *  - Blocco 30 min (app bloccate) -> +1 ananas
 *  - Pausa 5 min (app sbloccate)
 *  - Con 5 ananas la pausa diventa uno sblocco lungo da 30 min (si spendono 5 ananas)
 *  - Se finito il blocco non fai pausa e continui, ogni 20 min prendi 1 ananas bonus
 *    (le bonus contano anche per arrivare a 5)
 */
object Engine {
    const val MIN = 60_000L
    const val BLOCK = 30 * MIN
    const val PAUSE = 5 * MIN
    const val BIG = 30 * MIN
    const val BONUS = 20 * MIN
    const val GOAL = 5

    const val IDLE = "idle"
    const val BLOCKED = "block"
    const val OVER = "over"
    const val PAUSED = "pause"
    const val LONG = "big"

    class State(
        var phase: String = IDLE,
        var t0: Long = 0,
        var end: Long = 0,
        var n: Int = 0,
        var tot: Int = 0,
        var bon: Int = 0,
        var big: Int = 0,
        var paid: Int = 0,
        var day: String = ""
    )

    private fun prefs(c: Context) = c.getSharedPreferences("ananas", Context.MODE_PRIVATE)

    fun load(c: Context): State {
        val p = prefs(c)
        return State(
            p.getString("phase", IDLE) ?: IDLE,
            p.getLong("t0", 0), p.getLong("end", 0),
            p.getInt("n", 0), p.getInt("tot", 0), p.getInt("bon", 0),
            p.getInt("big", 0), p.getInt("paid", 0),
            p.getString("day", "") ?: ""
        )
    }

    private fun save(c: Context, s: State) {
        prefs(c).edit()
            .putString("phase", s.phase).putLong("t0", s.t0).putLong("end", s.end)
            .putInt("n", s.n).putInt("tot", s.tot).putInt("bon", s.bon)
            .putInt("big", s.big).putInt("paid", s.paid).putString("day", s.day)
            .commit()
    }

    fun blockedApps(c: Context): Set<String> =
        HashSet(prefs(c).getStringSet("apps", emptySet()) ?: emptySet())

    fun setBlockedApps(c: Context, apps: Set<String>) {
        prefs(c).edit().putStringSet("apps", HashSet(apps)).commit()
    }

    private fun dayKey(now: Long) = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))

    private fun award(s: State, k: Int, bonus: Boolean) {
        s.n += k; s.tot += k
        if (bonus) s.bon += k
    }

    /** Le app sono bloccate adesso? Calcolato solo dagli orari, quindi è sempre giusto. */
    fun isBlocking(s: State, now: Long = System.currentTimeMillis()): Boolean = when (s.phase) {
        BLOCKED, OVER -> true
        PAUSED, LONG -> now >= s.end
        else -> false
    }

    /**
     * Fa avanzare lo stato fino ad adesso (anche se l'app è rimasta chiusa)
     * e restituisce i messaggi da mostrare all'utente.
     */
    @Synchronized
    fun step(c: Context, now: Long = System.currentTimeMillis()): List<String> {
        val s = load(c)
        val msgs = mutableListOf<String>()
        val today = dayKey(now)
        if (s.day != today) { s.tot = 0; s.bon = 0; s.big = 0; s.day = today }

        var guard = 0
        while (guard++ < 50) {
            if (s.phase == BLOCKED && now >= s.end) {
                award(s, 1, false)
                s.phase = OVER; s.t0 = s.end; s.end = 0; s.paid = 0
                msgs += if (s.n >= GOAL) "Hai $GOAL ananas! Prendi lo sblocco lungo o continua per i bonus"
                else "+1 ananas! Fai la pausa da 5 minuti o continua per i bonus"
                continue
            }
            if ((s.phase == PAUSED || s.phase == LONG) && now >= s.end) {
                val e = s.end
                s.phase = BLOCKED; s.t0 = e; s.end = e + BLOCK; s.paid = 0
                msgs += "Pausa finita: le app sono di nuovo bloccate"
                continue
            }
            break
        }
        if (s.phase == OVER) {
            val k = ((now - s.t0) / BONUS).toInt()
            if (k > s.paid) {
                award(s, k - s.paid, true); s.paid = k
                msgs += "Ananas bonus! Hai continuato altri 20 minuti"
            }
        }
        save(c, s)
        return msgs
    }

    @Synchronized
    fun startBlock(c: Context, now: Long = System.currentTimeMillis()) {
        val s = load(c)
        if (s.day.isEmpty()) s.day = dayKey(now)
        s.phase = BLOCKED; s.t0 = now; s.end = now + BLOCK; s.paid = 0
        save(c, s)
    }

    @Synchronized
    fun takeBreak(c: Context, now: Long = System.currentTimeMillis()): String? {
        step(c, now)
        val s = load(c)
        if (s.phase != OVER) return null
        val msg: String
        if (s.n >= GOAL) {
            s.n -= GOAL; s.big++
            s.phase = LONG; s.end = now + BIG
            msg = "Sblocco lungo: 30 minuti liberi!"
        } else {
            s.phase = PAUSED; s.end = now + PAUSE
            msg = "Pausa: app sbloccate per 5 minuti"
        }
        s.t0 = now; s.paid = 0
        save(c, s)
        return msg
    }

    @Synchronized
    fun stop(c: Context) {
        val s = load(c)
        s.phase = IDLE; s.t0 = 0; s.end = 0; s.paid = 0
        save(c, s)
    }

    @Synchronized
    fun reset(c: Context) {
        save(c, State(day = dayKey(System.currentTimeMillis())))
    }

    fun label(phase: String) = when (phase) {
        BLOCKED -> "Blocco"
        OVER -> "Tempo extra"
        PAUSED -> "Pausa"
        LONG -> "Sblocco lungo"
        else -> "Pronto"
    }

    fun hint(phase: String) = when (phase) {
        BLOCKED -> "App bloccate: resta concentrato"
        OVER -> "App ancora bloccate: +1 ananas ogni 20 minuti"
        PAUSED -> "App sbloccate per 5 minuti"
        LONG -> "30 minuti liberi, te li sei guadagnati"
        else -> "Premi Inizia per bloccare le app per 30 minuti"
    }

    /** Testo grande del timer. */
    fun clock(s: State, now: Long = System.currentTimeMillis()): String = when (s.phase) {
        IDLE -> fmt(BLOCK)
        OVER -> "+" + fmt(now - s.t0)
        else -> fmt(s.end - now)
    }

    fun nextBonusIn(s: State, now: Long = System.currentTimeMillis()): Long =
        BONUS - ((now - s.t0) % BONUS)

    fun fmt(ms: Long): String {
        val sec = (maxOf(0L, ms) + 999) / 1000
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val ss = sec % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, ss)
        else String.format(Locale.US, "%02d:%02d", m, ss)
    }
}
