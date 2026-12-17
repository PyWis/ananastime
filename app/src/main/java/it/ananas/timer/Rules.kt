package it.ananas.timer

import kotlin.math.abs

/** Fasi del timer. [key] è il valore salvato nelle preferenze (compatibile con le versioni precedenti). */
enum class Phase(val key: String) {
    IDLE("idle"), BLOCKED("block"), OVER("over"), PAUSED("pause"), LONG("big");

    companion object {
        fun of(key: String?): Phase = entries.firstOrNull { it.key == key } ?: IDLE
    }
}

/** Stato completo dell'app. Immutabile: le regole restituiscono sempre una copia nuova. */
data class State(
    val phase: Phase = Phase.IDLE,
    /** Inizio della fase. In OVER è l'istante in cui è finito il blocco. */
    val t0: Long = 0,
    /** Fine della fase (BLOCKED, PAUSED, LONG). */
    val end: Long = 0,
    /** In OVER: da quando si contano le ananas bonus (si sposta con "Riattiva bonus"). */
    val b0: Long = 0,
    /** Ananas bonus già date dall'ultima attivazione. */
    val paid: Int = 0,
    /** Ananas da spendere per lo sblocco lungo. */
    val n: Int = 0,
    val tot: Int = 0,
    val bon: Int = 0,
    val big: Int = 0,
    val day: String = "",
    /** Fino a quando Ananas è ferma dopo un imbroglio (0 = non ferma). */
    val lockUntil: Long = 0,
    val lockWhy: String = "",
    /** Riferimento per accorgersi se l'orologio viene spostato. */
    val refWall: Long = 0,
    val refElapsed: Long = 0,
    val refBoot: Int = -1,
)

/** Gli orologi del telefono letti nello stesso istante. */
data class Clock(
    /** Ora di sistema (si può cambiare dalle impostazioni). */
    val wall: Long,
    /** Tempo trascorso dall'accensione (non si può cambiare). */
    val elapsed: Long,
    /** Numero di accensioni del telefono (-1 se non disponibile). */
    val boot: Int,
)

data class Result(val state: State, val msgs: List<String> = emptyList())

/**
 * Regole del sistema Ananas, senza dipendenze da Android (così si possono testare):
 *  - Blocco 30 min (app bloccate) -> +1 ananas
 *  - Pausa 5 min (app sbloccate)
 *  - Con 5 ananas la pausa diventa uno sblocco lungo da 30 min (si spendono 5 ananas)
 *  - Se finito il blocco non fai pausa e continui, ogni 20 min prendi 1 ananas bonus,
 *    al massimo 3; poi bisogna premere "Riattiva bonus" per guadagnarne altre
 *  - Se Ananas si accorge di un imbroglio (orologio spostato, permesso tolto)
 *    si ferma per 72 ore e lascia libere le app
 */
object Rules {
    const val MIN = 60_000L
    const val HOUR = 60 * MIN
    const val BLOCK = 30 * MIN
    const val PAUSE = 5 * MIN
    const val BIG = 30 * MIN
    const val BONUS = 20 * MIN
    const val GOAL = 5
    const val MAX_BONUS = 3
    const val LOCK = 72 * HOUR
    const val CLOCK_TOLERANCE = 3 * MIN

    const val WHY_CLOCK = "hai spostato l'orologio"
    const val WHY_PERMS = "hai tolto un permesso"

    fun isLocked(s: State, now: Long) = now < s.lockUntil

    /** Le app sono bloccate adesso? */
    fun isBlocking(s: State, now: Long): Boolean = when (s.phase) {
        Phase.BLOCKED, Phase.OVER -> true
        Phase.PAUSED, Phase.LONG -> now >= s.end
        Phase.IDLE -> false
    }

    /** In tempo extra sono già state prese tutte le ananas bonus possibili. */
    fun bonusCapped(s: State) = s.phase == Phase.OVER && s.paid >= MAX_BONUS

    fun anchor(s: State, c: Clock) = s.copy(refWall = c.wall, refElapsed = c.elapsed, refBoot = c.boot)

    /** true se l'ora di sistema non corrisponde al tempo realmente trascorso. */
    fun clockTampered(s: State, c: Clock): Boolean {
        if (s.refWall == 0L || c.boot < 0 || s.refBoot != c.boot) return false
        val expected = s.refWall + (c.elapsed - s.refElapsed)
        return abs(c.wall - expected) > CLOCK_TOLERANCE
    }

    fun punish(s: State, c: Clock, why: String): Result = Result(
        anchor(
            s.copy(
                phase = Phase.IDLE, t0 = 0, end = 0, b0 = 0, paid = 0,
                lockUntil = c.wall + LOCK, lockWhy = why
            ), c
        ),
        listOf("Imbroglio: $why. Ananas si ferma per 72 ore e le app sono libere")
    )

    /**
     * Fa avanzare lo stato fino ad adesso (anche se l'app è rimasta chiusa).
     * [permsOk] dice se i permessi necessari al blocco sono ancora concessi.
     */
    fun advance(s0: State, c: Clock, today: String, permsOk: Boolean): Result {
        val now = c.wall
        var s = s0
        val msgs = mutableListOf<String>()

        val watched = s.phase != Phase.IDLE || isLocked(s, now)
        if (watched && clockTampered(s, c)) return punish(s, c, WHY_CLOCK)
        if (s.phase != Phase.IDLE && !permsOk) return punish(s, c, WHY_PERMS)
        // dopo un riavvio (o la prima volta) il riferimento va ripreso
        if (watched && (s.refWall == 0L || s.refBoot != c.boot)) s = anchor(s, c)

        if (s.lockUntil != 0L && !isLocked(s, now)) {
            s = s.copy(lockUntil = 0, lockWhy = "")
            msgs += "Sono passate le 72 ore: Ananas è di nuovo disponibile"
        }

        if (s.day != today) s = s.copy(tot = 0, bon = 0, big = 0, day = today)

        var guard = 0
        while (guard++ < 50) {
            if (s.phase == Phase.BLOCKED && now >= s.end) {
                s = s.copy(
                    phase = Phase.OVER, t0 = s.end, b0 = s.end, end = 0, paid = 0,
                    n = s.n + 1, tot = s.tot + 1
                )
                msgs += if (s.n >= GOAL) "Hai $GOAL ananas! Prendi lo sblocco lungo o continua per i bonus"
                else "+1 ananas! Fai la pausa da 5 minuti o continua per i bonus"
                continue
            }
            if ((s.phase == Phase.PAUSED || s.phase == Phase.LONG) && now >= s.end) {
                val e = s.end
                s = s.copy(phase = Phase.BLOCKED, t0 = e, end = e + BLOCK, b0 = 0, paid = 0)
                msgs += "Pausa finita: le app sono di nuovo bloccate"
                continue
            }
            break
        }

        if (s.phase == Phase.OVER) {
            val k = minOf(((now - s.b0) / BONUS).toInt(), MAX_BONUS)
            if (k > s.paid) {
                val add = k - s.paid
                s = s.copy(paid = k, n = s.n + add, tot = s.tot + add, bon = s.bon + add)
                msgs += if (k >= MAX_BONUS)
                    "Hai preso $MAX_BONUS ananas bonus: premi «Riattiva bonus» per continuare a guadagnarne"
                else "Ananas bonus! Hai continuato altri 20 minuti"
            }
        }
        return Result(s, msgs)
    }

    fun startBlock(s: State, c: Clock, today: String): State? {
        if (isLocked(s, c.wall)) return null
        val now = c.wall
        return anchor(
            s.copy(
                phase = Phase.BLOCKED, t0 = now, end = now + BLOCK, b0 = 0, paid = 0,
                day = s.day.ifEmpty { today }
            ), c
        )
    }

    /** Pausa (o sblocco lungo con 5 ananas). Va chiamata dopo [advance]. */
    fun takeBreak(s: State, now: Long): Result? {
        if (s.phase != Phase.OVER) return null
        return if (s.n >= GOAL) Result(
            s.copy(n = s.n - GOAL, big = s.big + 1, phase = Phase.LONG, t0 = now, end = now + BIG, b0 = 0, paid = 0),
            listOf("Sblocco lungo: 30 minuti liberi!")
        ) else Result(
            s.copy(phase = Phase.PAUSED, t0 = now, end = now + PAUSE, b0 = 0, paid = 0),
            listOf("Pausa: app sbloccate per 5 minuti")
        )
    }

    /** Dopo 3 bonus ricomincia a contare: altre 3 ananas possibili. */
    fun reactivate(s: State, now: Long): State? =
        if (bonusCapped(s)) s.copy(b0 = now, paid = 0) else null

    /** Interrompe (o termina) la sessione. Le ananas già prese restano. */
    fun stop(s: State): State = s.copy(phase = Phase.IDLE, t0 = 0, end = 0, b0 = 0, paid = 0)

    /** Azzera ananas e statistiche, ma non toglie l'eventuale fermo di 72 ore. */
    fun reset(s: State, today: String): State = State(
        day = today, lockUntil = s.lockUntil, lockWhy = s.lockWhy,
        refWall = s.refWall, refElapsed = s.refElapsed, refBoot = s.refBoot
    )

    fun label(s: State, now: Long) = if (isLocked(s, now)) "Ferma per imbroglio" else when (s.phase) {
        Phase.BLOCKED -> "Blocco"
        Phase.OVER -> "Tempo extra"
        Phase.PAUSED -> "Pausa"
        Phase.LONG -> "Sblocco lungo"
        Phase.IDLE -> "Pronto"
    }

    fun hint(s: State, now: Long): String {
        if (isLocked(s, now)) return "Hai fatto un imbroglio (${s.lockWhy}). Le app sono libere; potrai ricominciare alla fine del conto alla rovescia"
        return when (s.phase) {
            Phase.BLOCKED -> "App bloccate: resta concentrato"
            Phase.OVER -> if (bonusCapped(s)) "Bonus finiti: premi «Riattiva bonus» per guadagnarne altri $MAX_BONUS"
            else "Prossima ananas bonus tra " + fmt(nextBonusIn(s, now))
            Phase.PAUSED -> "App sbloccate per 5 minuti"
            Phase.LONG -> "30 minuti liberi, te li sei guadagnati"
            Phase.IDLE -> "Premi Inizia per bloccare le app per 30 minuti"
        }
    }

    /** Testo grande del timer. */
    fun clock(s: State, now: Long): String = when {
        isLocked(s, now) -> fmt(s.lockUntil - now)
        s.phase == Phase.IDLE -> fmt(BLOCK)
        s.phase == Phase.OVER -> "+" + fmt(now - s.t0)
        else -> fmt(s.end - now)
    }

    fun nextBonusIn(s: State, now: Long): Long = BONUS - ((now - s.b0) % BONUS)

    fun fmt(ms: Long): String {
        val sec = (maxOf(0L, ms) + 999) / 1000
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val ss = sec % 60
        return if (h > 0) String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, ss)
        else String.format(java.util.Locale.US, "%02d:%02d", m, ss)
    }
}
