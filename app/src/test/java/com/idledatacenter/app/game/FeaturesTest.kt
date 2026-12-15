package com.idledatacenter.app.game

import com.idledatacenter.app.data.SaveCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Rushing hired compute, the Procurement perk, goal swaps, the journal and the new achievements. */
class FeaturesTest {
    private fun newEngine(): GameEngine = GameEngine(GameState(), Random(5)).also { it.goals.refill() }

    @Test
    fun `rushing doubles a hired machine's speed for a while and counts as a tap`() {
        val engine = newEngine()
        val s = engine.state
        val base = engine.cycleTime(0)
        assertFalse("nobody runs it yet", engine.rush(0))
        s.generators[0].automated = true
        assertTrue(engine.rush(0))
        assertEquals(1L, s.taps)
        assertEquals(base / Balance.RUSH_SPEED, engine.cycleTime(0), 1e-9)
        // Offline progress and other "no boost" readings ignore it.
        assertEquals(base, engine.cycleTime(0, withBoost = false), 1e-9)

        repeat(20) { engine.rush(0) }
        assertEquals("capped", Balance.RUSH_MAX, s.generators[0].rush, 1e-9)
        engine.tick(Balance.RUSH_MAX + 0.01)
        assertEquals(0.0, s.generators[0].rush, 1e-9)
        assertEquals(base, engine.cycleTime(0), 1e-9)
    }

    @Test
    fun `a rushed machine earns about twice as much`() {
        val plain = newEngine().also { it.state.generators[0].automated = true; it.state.generators[0].owned = 10 }
        val rushed = newEngine().also { it.state.generators[0].automated = true; it.state.generators[0].owned = 10 }
        repeat(6) { rushed.rush(0) }
        repeat(80) {
            plain.tick(0.05)
            rushed.tick(0.05)
        }
        // Whole runs plus the run in progress, so payout timing does not skew the comparison.
        fun work(e: GameEngine) = e.state.runsCompleted + e.state.generators[0].progress
        val ratio = work(rushed) / work(plain)
        assertTrue("ratio $ratio", ratio in 1.95..2.05)
    }

    @Test
    fun `procurement hires and then buys research on its own, and can be switched off`() {
        val engine = newEngine()
        val s = engine.state
        s.params = 1e9
        engine.tick(Balance.PROCURE_INTERVAL)
        assertFalse("no perk, no shopping", s.generators[0].automated)

        s.perks[Perks.PROCUREMENT] = 1
        engine.tick(Balance.PROCURE_INTERVAL)
        assertTrue(s.generators[0].automated)
        assertEquals(listOf(0), engine.procuredHires)
        assertTrue("level 1 leaves research alone", s.upgrades.isEmpty())

        s.perks[Perks.PROCUREMENT] = 2
        s.autoProcure = false
        engine.tick(Balance.PROCURE_INTERVAL)
        assertTrue("switched off", s.upgrades.isEmpty())
        s.autoProcure = true
        engine.tick(Balance.PROCURE_INTERVAL)
        assertTrue(s.upgrades.isNotEmpty())
        assertEquals(s.upgrades.size, engine.procuredResearch)
    }

    @Test
    fun `a goal can be swapped for a different one, then not again for a while`() {
        val engine = newEngine()
        val s = engine.state
        val before = s.goals[1]
        assertTrue(engine.rerollGoal(1))
        assertFalse(s.goals[1].sameAs(before))
        assertTrue(s.goals.none { other -> s.goals.count { it.sameAs(other) } > 1 })
        assertFalse("cooling down", engine.rerollGoal(0))
        engine.tick(Balance.REROLL_COOLDOWN)
        assertTrue(engine.rerollGoal(0))
    }

    @Test
    fun `a finished goal cannot be swapped`() {
        val engine = newEngine()
        val s = engine.state
        s.goals[0] = Goal(GoalKind.TAPS, -1, 0.0, 0.0)
        assertFalse(engine.rerollGoal(0))
        assertEquals(0.0, engine.rerollSecondsLeft(), 0.0)
    }

    @Test
    fun `time away is remembered when it paid`() {
        val engine = newEngine()
        val s = engine.state
        engine.simulateOffline(5000.0)
        assertEquals("nobody hired, nothing paid", 0.0, s.longestAway, 0.0)
        s.generators[0].automated = true
        engine.simulateOffline(9 * 3600.0)
        assertEquals(9 * 3600.0, s.longestAway, 1e-6)
        assertTrue(Achievements.all.first { it.id == "away_8h" }.isUnlocked(s))
    }

    @Test
    fun `new achievements unlock on what they describe`() {
        val s = GameState()
        fun unlocked(id: String) = Achievements.all.first { it.id == id }.isUnlocked(s)
        assertFalse(unlocked("ship_fast"))
        s.fastestShip = 540.0
        assertTrue(unlocked("ship_fast"))
        s.dailyStreak = 7
        assertTrue(unlocked("streak_7"))
        for (def in Perks.all) s.perks[def.id] = 1
        assertTrue(unlocked("perks_all"))
        s.paradigms = 2
        assertTrue(unlocked("paradigm_3"))
        assertNotEquals(
            "ids are unique",
            Achievements.all.size,
            Achievements.all.map { it.id }.toSet().size + 1,
        )
        assertEquals(Achievements.all.size, Achievements.all.map { it.id }.toSet().size)
    }

    @Test
    fun `the journal, goal cooldown and procurement switch survive a save`() {
        val s = GameState()
        s.journal += JournalEntry(1_700_000_000_000L, JournalKind.TIER, "GPU Workstation online", "Your first real GPU.", 1)
        s.journal += JournalEntry(0L, JournalKind.SHIP, "Model 1 shipped", "+5 citations")
        s.rerollReadyAt = 1234.0
        s.autoProcure = false
        s.longestAway = 3600.0
        val loaded = SaveCodec.decode(SaveCodec.encode(s))!!
        assertEquals(s.journal, loaded.journal)
        assertEquals(1234.0, loaded.rerollReadyAt, 0.0)
        assertFalse(loaded.autoProcure)
        assertEquals(3600.0, loaded.longestAway, 0.0)
    }

    @Test
    fun `rush wears off when a new lab starts`() {
        val engine = newEngine()
        val s = engine.state
        s.generators[0].automated = true
        engine.rush(0)
        engine.grant(engine.lifetimeForCitations(5.0))
        engine.prestige()
        assertEquals(0.0, s.generators[0].rush, 0.0)
    }

    @Test
    fun `rushing before a claim does not raise the reward`() {
        val engine = newEngine()
        val s = engine.state
        for (g in 0..2) { s.generators[g].owned = 30; s.generators[g].automated = true }
        val goal = s.goals.first()
        val reward = engine.goals.reward(goal)
        val daily = Daily.offer(engine, today = 10)!!.parameters
        val income = engine.incomePerSecond(withRush = false)
        repeat(6) { for (g in 0..2) engine.rush(g) }
        assertTrue("rush really is on", engine.incomePerSecond() > income * 1.9)
        assertEquals(reward, engine.goals.reward(goal), reward * 1e-9)
        assertEquals(daily, Daily.offer(engine, today = 10)!!.parameters, daily * 1e-9)
        engine.tick(0.05)
        assertTrue("best income is not pumped", s.bestIncome <= income * 1.0001)
    }
}
