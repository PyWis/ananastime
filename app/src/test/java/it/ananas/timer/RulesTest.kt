package it.ananas.timer

import it.ananas.timer.Rules.BLOCK
import it.ananas.timer.Rules.BONUS
import it.ananas.timer.Rules.HOUR
import it.ananas.timer.Rules.MIN
import it.ananas.timer.Rules.PAUSE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private val day = "2026-12-17"
    private val start = 1_000_000_000L
    private val boot = 7

    /** Orologio "onesto": ora di sistema e tempo dall'accensione avanzano insieme. */
    private fun at(ms: Long, boot: Int = this.boot) = Clock(start + ms, 50_000L + ms, boot)

    private fun go(s: State, ms: Long, perms: Boolean = true) = Rules.advance(s, at(ms), day, perms)

    private fun started() = Rules.startBlock(State(), at(0), day)!!

    @Test
    fun blockGivesOneAnanas() {
        val r = go(started(), BLOCK)
        assertEquals(Phase.OVER, r.state.phase)
        assertEquals(1, r.state.n)
        assertEquals(1, r.msgs.size)
    }

    @Test
    fun noAnanasBeforeEnd() {
        val r = go(started(), BLOCK - 1)
        assertEquals(Phase.BLOCKED, r.state.phase)
        assertEquals(0, r.state.n)
    }

    @Test
    fun bonusIsCappedAtThree() {
        val r = go(started(), BLOCK + 10 * HOUR)
        assertEquals(1 + Rules.MAX_BONUS, r.state.n)
        assertEquals(Rules.MAX_BONUS, r.state.bon)
        assertTrue(Rules.bonusCapped(r.state))
    }

    @Test
    fun bonusOneAtATime() {
        var s = go(started(), BLOCK).state
        s = go(s, BLOCK + BONUS - 1).state
        assertEquals(1, s.n)
        s = go(s, BLOCK + BONUS).state
        assertEquals(2, s.n)
        assertFalse(Rules.bonusCapped(s))
    }

    @Test
    fun reactivateAllowsThreeMore() {
        var s = go(started(), BLOCK + 3 * BONUS).state
        assertNull("prima del limite non si riattiva", Rules.reactivate(go(started(), BLOCK).state, 0))
        val t = BLOCK + 5 * HOUR
        s = go(s, t).state
        s = Rules.reactivate(s, start + t)!!
        s = go(s, t + 10 * HOUR).state
        assertEquals(1 + 2 * Rules.MAX_BONUS, s.n)
    }

    @Test
    fun breakThenNewBlockStartsAutomatically() {
        val s = go(started(), BLOCK).state
        val p = Rules.takeBreak(s, start + BLOCK)!!.state
        assertEquals(Phase.PAUSED, p.phase)
        assertFalse(Rules.isBlocking(p, start + BLOCK + 1))
        val r = go(p, BLOCK + PAUSE)
        assertEquals(Phase.BLOCKED, r.state.phase)
        assertEquals(start + BLOCK + PAUSE + BLOCK, r.state.end)
    }

    @Test
    fun fiveAnanasGiveLongUnlock() {
        val s = go(started().copy(n = 4), BLOCK).state
        val r = Rules.takeBreak(s, start + BLOCK)!!
        assertEquals(Phase.LONG, r.state.phase)
        assertEquals(0, r.state.n)
        assertEquals(1, r.state.big)
    }

    @Test
    fun stopKeepsAnanas() {
        val s = go(started(), BLOCK + BONUS).state
        val stopped = Rules.stop(s)
        assertEquals(Phase.IDLE, stopped.phase)
        assertEquals(2, stopped.n)
    }

    @Test
    fun clockMovedForwardIsPunished() {
        val s = started()
        // l'orologio dice +30 min, ma dall'accensione è passato 1 minuto
        val r = Rules.advance(s, Clock(start + BLOCK, 50_000L + MIN, boot), day, true)
        assertEquals(Phase.IDLE, r.state.phase)
        assertEquals(0, r.state.n)
        assertEquals(Rules.WHY_CLOCK, r.state.lockWhy)
        assertTrue(Rules.isLocked(r.state, start + BLOCK + 71 * HOUR))
        assertFalse(Rules.isLocked(r.state, start + BLOCK + 72 * HOUR))
        assertNull(Rules.startBlock(r.state, Clock(start + BLOCK + HOUR, 50_000L + MIN + HOUR, boot), day))
    }

    @Test
    fun smallClockCorrectionIsAllowed() {
        val s = started()
        val r = Rules.advance(s, Clock(start + 10 * MIN + 30_000, 50_000L + 10 * MIN, boot), day, true)
        assertEquals(Phase.BLOCKED, r.state.phase)
        assertEquals(0L, r.state.lockUntil)
    }

    @Test
    fun rebootIsNotPunished() {
        val s = started()
        // dopo un riavvio il tempo dall'accensione riparte da zero
        val r = Rules.advance(s, Clock(start + 10 * MIN, 5_000L, boot + 1), day, true)
        assertEquals(Phase.BLOCKED, r.state.phase)
        assertEquals(boot + 1, r.state.refBoot)
    }

    @Test
    fun revokedPermissionIsPunished() {
        val r = go(started(), MIN, perms = false)
        assertEquals(Phase.IDLE, r.state.phase)
        assertEquals(Rules.WHY_PERMS, r.state.lockWhy)
    }

    @Test
    fun revokedPermissionWhileIdleIsFine() {
        val r = go(State(), MIN, perms = false)
        assertEquals(0L, r.state.lockUntil)
    }

    @Test
    fun lockEndsAfter72Hours() {
        val locked = Rules.punish(started(), at(0), Rules.WHY_CLOCK).state
        val r = go(locked, 72 * HOUR)
        assertEquals(0L, r.state.lockUntil)
        assertNotNull(Rules.startBlock(r.state, at(72 * HOUR), day))
    }

    @Test
    fun resetKeepsLock() {
        val locked = Rules.punish(started().copy(n = 3), at(0), Rules.WHY_CLOCK).state
        val r = Rules.reset(locked, day)
        assertEquals(0, r.n)
        assertEquals(locked.lockUntil, r.lockUntil)
    }

    @Test
    fun newDayResetsDailyStats() {
        val s = go(started(), BLOCK).state
        val r = Rules.advance(s, at(BLOCK + 1), "2026-12-18", true)
        assertEquals(0, r.state.tot)
        assertEquals(1, r.state.n)
    }

    @Test
    fun formatting() {
        assertEquals("30:00", Rules.fmt(BLOCK))
        assertEquals("72:00:00", Rules.fmt(72 * HOUR))
        assertEquals("00:00", Rules.fmt(-5))
    }
}
