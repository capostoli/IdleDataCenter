package com.idledatacenter.app.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    /** A Random that always picks the same event reward. */
    private class FixedRandom(private val pick: Int) : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextInt(until: Int): Int = pick
        override fun nextDouble(): Double = 0.5
    }

    private fun newEngine(pick: Int = 0): GameEngine = GameEngine(GameState(), FixedRandom(pick))

    private val laptop = Generators.all[0]
    private val workstation = Generators.all[1]

    // ------------------------------------------------------------ costs

    @Test
    fun `a new lab starts with one free laptop and no parameters`() {
        val state = GameState()
        assertEquals(1, state.generators[0].owned)
        assertEquals(0.0, state.params, 0.0)
        assertTrue(state.generators.drop(1).all { it.owned == 0 })
    }

    @Test
    fun `the next unit costs base cost times growth per unit owned`() {
        val engine = newEngine()
        assertEquals(laptop.baseCost * laptop.costGrowth, engine.costFor(0, 1), 1e-9)
        assertEquals(workstation.baseCost, engine.costFor(1, 1), 1e-9)
    }

    @Test
    fun `a bulk purchase costs the same as buying one at a time`() {
        val engine = newEngine()
        var oneByOne = 0.0
        for (i in 0 until 10) oneByOne += engine.costFor(0, 1, owned = 1 + i)
        assertEquals(oneByOne, engine.costFor(0, 10), 1e-6)
    }

    @Test
    fun `max affordable is the largest purchase the balance covers`() {
        val engine = newEngine()
        for (money in listOf(0.0, 4.0, 4.5, 100.0, 12_345.0, 9.9e9)) {
            engine.state.params = money
            val n = engine.maxAffordable(0)
            assertTrue("cost of $n must fit in $money", engine.costFor(0, n) <= money)
            assertTrue("cost of ${n + 1} must exceed $money", engine.costFor(0, n + 1) > money)
        }
    }

    @Test
    fun `buying deducts the cost and adds the units`() {
        val engine = newEngine()
        engine.state.params = 100.0
        val cost = engine.costFor(1, 1)
        assertTrue(engine.buyGenerator(1))
        assertEquals(1, engine.state.generators[1].owned)
        assertEquals(100.0 - cost, engine.state.params, 1e-9)
    }

    @Test
    fun `buying fails without enough parameters`() {
        val engine = newEngine()
        engine.state.params = 1.0
        assertFalse(engine.buyGenerator(1))
        assertEquals(0, engine.state.generators[1].owned)
        assertEquals(1.0, engine.state.params, 0.0)
    }

    @Test
    fun `buy mode max buys everything affordable`() {
        val engine = newEngine()
        engine.state.params = 1_000.0
        engine.state.buyMode = BuyMode.MAX
        val expected = engine.maxAffordable(0)
        assertTrue(expected > 1)
        assertTrue(engine.buyGenerator(0))
        assertEquals(1 + expected, engine.state.generators[0].owned)
        assertTrue(engine.state.params >= 0.0)
    }

    @Test
    fun `buy mode x10 needs the full price of ten`() {
        val engine = newEngine()
        engine.state.buyMode = BuyMode.X10
        engine.state.params = engine.costFor(0, 10) - 0.01
        assertFalse(engine.buyGenerator(0))
        engine.state.params = engine.costFor(0, 10)
        assertTrue(engine.buyGenerator(0))
        assertEquals(11, engine.state.generators[0].owned)
    }

    // ------------------------------------------------------------ training runs

    @Test
    fun `a manual run pays out once and then stops`() {
        val engine = newEngine()
        assertTrue(engine.startRun(0))
        engine.tick(0.5)
        assertEquals(0.0, engine.state.params, 0.0)
        engine.tick(0.6)
        assertEquals(laptop.baseRevenue, engine.state.params, 1e-9)
        assertFalse(engine.state.generators[0].running)

        engine.tick(10.0)
        assertEquals("idle laptops earn nothing", laptop.baseRevenue, engine.state.params, 1e-9)
    }

    @Test
    fun `a run cannot be started twice or on hardware you do not own`() {
        val engine = newEngine()
        assertTrue(engine.startRun(0))
        assertFalse(engine.startRun(0))
        assertFalse(engine.startRun(1))
        assertEquals(1L, engine.state.taps)
    }

    @Test
    fun `an automated generator completes many runs in one long tick`() {
        val engine = newEngine()
        engine.state.generators[0].automated = true
        engine.tick(10.5)
        assertEquals(10.0 * laptop.baseRevenue, engine.state.params, 1e-9)
        assertEquals(0.5, engine.state.generators[0].progress, 1e-9)
        assertEquals(10.0, engine.state.runsCompleted, 0.0)
    }

    @Test
    fun `earnings count toward run and lifetime totals`() {
        val engine = newEngine()
        engine.state.generators[0].automated = true
        engine.tick(3.0)
        assertEquals(engine.state.params, engine.state.runEarnings, 0.0)
        assertEquals(engine.state.params, engine.state.lifetimeEarnings, 0.0)
    }

    // ------------------------------------------------------------ multipliers

    @Test
    fun `each ownership milestone doubles training speed`() {
        val engine = newEngine()
        assertEquals(laptop.baseTime, engine.cycleTime(0), 1e-12)
        engine.state.generators[0].owned = 25
        assertEquals(laptop.baseTime / 2, engine.cycleTime(0), 1e-12)
        engine.state.generators[0].owned = 100
        assertEquals(laptop.baseTime / 8, engine.cycleTime(0), 1e-12)
        assertEquals(200, engine.nextMilestone(100))
        assertEquals(100, engine.previousMilestone(150))
    }

    @Test
    fun `owning 25 of everything doubles all output`() {
        val engine = newEngine()
        for (gen in engine.state.generators) gen.owned = 24
        val before = engine.profitMultiplier(3)
        for (gen in engine.state.generators) gen.owned = 25
        assertEquals(before * 2, engine.profitMultiplier(3), 1e-9)
    }

    @Test
    fun `a generator upgrade triples only that generator`() {
        val engine = newEngine()
        val upgrade = Upgrades.all.first { it.generator == 0 }
        engine.state.params = upgrade.cost
        assertTrue(engine.buyUpgrade(upgrade.id))
        assertEquals(0.0, engine.state.params, 1e-9)
        assertEquals(3.0, engine.profitMultiplier(0), 1e-9)
        assertEquals(1.0, engine.profitMultiplier(1), 1e-9)
        assertFalse("cannot buy twice", engine.buyUpgrade(upgrade.id))
    }

    @Test
    fun `a global upgrade boosts every generator`() {
        val engine = newEngine()
        val upgrade = Upgrades.all.first { it.generator == UpgradeDef.ALL }
        engine.state.params = upgrade.cost
        assertTrue(engine.buyUpgrade(upgrade.id))
        for (i in engine.state.generators.indices) {
            assertEquals(upgrade.multiplier, engine.profitMultiplier(i), 1e-9)
        }
    }

    @Test
    fun `there are three upgrades per generator plus global ones with unique ids`() {
        for (gen in Generators.all) {
            assertEquals(3, Upgrades.all.count { it.generator == gen.index })
        }
        assertEquals(Upgrades.all.size, Upgrades.byId.size)
        assertEquals(Upgrades.all.map { it.cost }.sorted(), Upgrades.all.map { it.cost })
    }

    @Test
    fun `hiring a manager costs parameters and automates the generator`() {
        val engine = newEngine()
        engine.state.params = laptop.managerCost - 1
        assertFalse(engine.hireManager(0))
        engine.state.params = laptop.managerCost
        assertTrue(engine.hireManager(0))
        assertTrue(engine.state.generators[0].automated)
        assertEquals(0.0, engine.state.params, 1e-9)
        assertEquals(laptop.baseRevenue / laptop.baseTime, engine.incomePerSecond(), 1e-9)
        assertFalse("already hired", engine.hireManager(0))
    }

    // ------------------------------------------------------------ offline

    @Test
    fun `offline time pays automated generators only`() {
        val engine = newEngine()
        engine.state.generators[0].automated = true
        engine.state.generators[1].owned = 5
        val earned = engine.simulateOffline(600.0)
        assertEquals(600.0 * laptop.baseRevenue, earned, 1e-6)
        assertEquals(earned, engine.state.params, 1e-6)
    }

    @Test
    fun `a manual run in flight finishes exactly once while away`() {
        val engine = newEngine()
        engine.state.generators[1].owned = 2
        assertTrue(engine.startRun(1))
        val earned = engine.simulateOffline(3_600.0)
        assertEquals(2 * workstation.baseRevenue, earned, 1e-9)
        assertFalse(engine.state.generators[1].running)
    }

    @Test
    fun `offline progress is capped`() {
        val engine = newEngine()
        engine.state.generators[0].automated = true
        val earned = engine.simulateOffline(Balance.MAX_OFFLINE_SECONDS * 10)
        assertEquals(Balance.MAX_OFFLINE_SECONDS * laptop.baseRevenue, earned, 1e-3)
    }

    @Test
    fun `offline progress ignores temporary boosts`() {
        val engine = newEngine()
        engine.state.generators[0].automated = true
        engine.state.boost = BoostType.HYPE
        engine.state.boostRemaining = 30.0
        assertEquals(100.0 * laptop.baseRevenue, engine.simulateOffline(100.0), 1e-6)
    }

    // ------------------------------------------------------------ viral moments

    @Test
    fun `a viral moment appears after the delay and expires if ignored`() {
        val engine = newEngine()
        engine.tick(Balance.FIRST_EVENT_DELAY - 1)
        assertFalse(engine.state.eventActive)
        engine.tick(2.0)
        assertTrue(engine.state.eventActive)
        engine.tick(Balance.EVENT_VISIBLE_SECONDS + 1)
        assertFalse(engine.state.eventActive)
        assertNull(engine.collectEvent())
        assertEquals(0, engine.state.eventsCaught)
    }

    @Test
    fun `hype cycle multiplies output by seven until it runs out`() {
        val engine = newEngine(pick = 0)
        engine.triggerEvent()
        val outcome = engine.collectEvent()
        assertNotNull(outcome)
        assertEquals(BoostType.HYPE, engine.state.boost)
        assertEquals(7.0, engine.profitMultiplier(0), 1e-9)
        assertEquals(1, engine.state.eventsCaught)

        engine.tick(BoostType.HYPE.duration + 0.1)
        assertNull(engine.state.boost)
        assertEquals(1.0, engine.profitMultiplier(0), 1e-9)
    }

    @Test
    fun `overclock triples training speed`() {
        val engine = newEngine(pick = 1)
        engine.triggerEvent()
        engine.collectEvent()
        assertEquals(BoostType.OVERCLOCK, engine.state.boost)
        assertEquals(laptop.baseTime / 3, engine.cycleTime(0), 1e-12)
    }

    @Test
    fun `a compute grant pays parameters immediately`() {
        val engine = newEngine(pick = 2)
        engine.state.generators[0].owned = 50
        val expected = engine.potentialPerSecond() * Balance.GRANT_SECONDS
        engine.triggerEvent()
        val outcome = engine.collectEvent()
        assertEquals("Compute Grant", outcome?.title)
        assertEquals(expected, engine.state.params, 1e-6)
        assertNull(engine.state.boost)
    }

    // ------------------------------------------------------------ prestige

    @Test
    fun `no citations are available early on`() {
        val engine = newEngine()
        engine.state.lifetimeEarnings = 1e3
        engine.state.paradigmEarnings = 1e3
        assertEquals(0.0, engine.pendingCitations(), 0.0)
        assertEquals(0.0, engine.prestige(), 0.0)
        assertEquals(0, engine.state.prestiges)
    }

    @Test
    fun `citations grow with the fourth root of lifetime parameters`() {
        val engine = newEngine()
        // 5.1 * (1e10 / 1e6) ^ (1/4) = 5.1 * 10
        assertEquals(51.0, engine.citationsForLifetime(1e10), 0.0)
        // Sixteen times the parameters doubles the citations.
        assertEquals(102.0, engine.citationsForLifetime(1.6e11), 0.0)
        for (c in listOf(1.0, 7.0, 50.0, 240.0, 12345.0)) {
            val at = engine.lifetimeForCitations(c)
            assertEquals("exactly enough for $c", c, engine.citationsForLifetime(at), 0.0)
            assertEquals("just short of $c", c - 1, engine.citationsForLifetime(at * 0.999999), 0.0)
        }
    }

    @Test
    fun `shipping a model banks citations and resets the lab`() {
        val engine = newEngine()
        val state = engine.state
        state.lifetimeEarnings = 1e10
        state.paradigmEarnings = 1e10
        state.runEarnings = 1e10
        state.params = 5e9
        state.generators[0].owned = 300
        state.generators[4].owned = 20
        state.generators[4].automated = true
        state.upgrades.add(Upgrades.all.first().id)
        state.achievements.add("first_run")

        assertEquals(51.0, engine.pendingCitations(), 0.0)
        assertEquals(1.0 + 51 * Balance.CITATION_BONUS, engine.shipMultiplier(), 1e-9)
        assertEquals(51.0, engine.prestige(), 0.0)

        assertEquals(51.0, state.citations, 0.0)
        assertEquals(1, state.prestiges)
        assertEquals(0.0, state.params, 0.0)
        assertEquals(0.0, state.runEarnings, 0.0)
        assertEquals(1, state.generators[0].owned)
        assertEquals(0, state.generators[4].owned)
        assertFalse(state.generators[4].automated)
        assertTrue(state.upgrades.isEmpty())
        assertEquals("lifetime total survives", 1e10, state.lifetimeEarnings, 0.0)
        assertTrue("achievements survive", "first_run" in state.achievements)

        assertEquals(1.0 + 51 * Balance.CITATION_BONUS, engine.citationMultiplier(), 1e-9)
        assertEquals("nothing left to claim", 0.0, engine.pendingCitations(), 0.0)
        assertEquals("shipping again gains nothing", 1.0, engine.shipMultiplier(), 1e-9)
    }

    @Test
    fun `only newly earned citations are claimable on the next release`() {
        val engine = newEngine()
        engine.state.lifetimeEarnings = 1e10
        engine.state.paradigmEarnings = 1e10
        engine.prestige()
        engine.state.lifetimeEarnings = 1.6e11
        engine.state.paradigmEarnings = 1.6e11
        assertEquals(51.0, engine.pendingCitations(), 0.0)
        // 51 more on top of 51 owned: (1 + 2.04) / (1 + 1.02)
        assertEquals(3.04 / 2.02, engine.shipMultiplier(), 1e-9)
        assertTrue(engine.lifetimeForNextCitation() > engine.state.paradigmEarnings)
        assertTrue(engine.lifetimeForCurrentCitation() <= engine.state.paradigmEarnings)
    }

    // ------------------------------------------------------------ achievements

    @Test
    fun `achievements unlock once and add a production bonus`() {
        val engine = newEngine()
        assertTrue(engine.checkAchievements().isEmpty())
        engine.startRun(0)
        engine.tick(1.1)
        val unlocked = engine.checkAchievements()
        assertEquals(listOf("first_run"), unlocked.map { it.id })
        assertTrue(engine.checkAchievements().isEmpty())
        assertEquals(1.0 + Balance.ACHIEVEMENT_BONUS, engine.achievementMultiplier(), 1e-9)
    }

    @Test
    fun `achievement ids are unique`() {
        val ids = Achievements.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `best income tracks the highest automated rate seen`() {
        val engine = newEngine()
        engine.state.generators[0].automated = true
        engine.tick(0.1)
        assertEquals(engine.incomePerSecond(), engine.state.bestIncome, 1e-9)
    }
}
