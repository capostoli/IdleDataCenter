package com.idledatacenter.app.game

import com.idledatacenter.app.data.SaveCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Buy-to-next-milestone, bulk research and hiring, the lab timer, and goals that went stale. */
class QualityOfLifeTest {
    private fun newEngine(): GameEngine = GameEngine(GameState(), Random(3)).also { it.goals.refill() }

    @Test
    fun `NEXT buys up to the next speed milestone`() {
        val engine = newEngine()
        engine.state.buyMode = BuyMode.NEXT
        engine.state.generators[0].owned = 18
        assertEquals(7, engine.purchaseCount(0))
        engine.state.generators[0].owned = 25
        assertEquals(25, engine.purchaseCount(0))
        // Not built yet: start with one.
        assertEquals(1, engine.purchaseCount(1))
    }

    @Test
    fun `NEXT past the last milestone buys one at a time`() {
        val engine = newEngine()
        engine.state.buyMode = BuyMode.NEXT
        engine.state.generators[0].owned = Milestones.last()
        assertEquals(1, engine.purchaseCount(0))
    }

    @Test
    fun `buy all research takes the cheapest affordable first and skips unbuilt compute`() {
        val engine = newEngine()
        val s = engine.state
        val visible = Upgrades.all.filter { engine.researchVisible(it) }
        s.params = visible[0].cost + visible[1].cost
        val bought = engine.buyAllResearch()
        assertEquals(2, bought)
        assertTrue(visible[0].id in s.upgrades && visible[1].id in s.upgrades)
        assertTrue(s.upgrades.all { engine.researchVisible(Upgrades.byId[it]!!) })
        assertEquals(0.0, s.params, 1e-6)
    }

    @Test
    fun `research for compute that is not built cannot be bought`() {
        val engine = newEngine()
        val hidden = Upgrades.all.first { it.generator == 5 }
        engine.state.params = hidden.cost * 10
        assertFalse(engine.buyUpgrade(hidden.id))
        engine.state.generators[5].owned = 1
        assertTrue(engine.buyUpgrade(hidden.id))
    }

    @Test
    fun `hire all hires everyone affordable, cheapest first`() {
        val engine = newEngine()
        val s = engine.state
        s.generators[1].owned = 1
        s.generators[2].owned = 1
        s.params = engine.managerCost(0) + engine.managerCost(1)
        assertEquals(2, engine.hireAll())
        assertTrue(s.generators[0].automated && s.generators[1].automated)
        assertFalse(s.generators[2].automated)
    }

    @Test
    fun `the lab timer runs with play and restarts on ship, keeping the quickest ship`() {
        val engine = newEngine()
        val s = engine.state
        engine.tick(100.0)
        assertEquals(100.0, s.runSeconds, 1e-9)
        engine.grant(engine.lifetimeForCitations(5.0))
        assertTrue(engine.prestige() >= 1.0)
        assertEquals(0.0, s.runSeconds, 1e-9)
        assertEquals(100.0, s.fastestShip, 1e-9)

        engine.tick(300.0)
        engine.grant(engine.lifetimeForCitations(s.citationsClaimed + 5.0))
        engine.prestige()
        assertEquals("a slower ship does not replace the record", 100.0, s.fastestShip, 1e-9)
    }

    @Test
    fun `a tapping goal stays on offer once every kind of compute is automated, since rushing counts`() {
        val engine = newEngine()
        val s = engine.state
        s.goals.clear()
        s.goals += Goal(GoalKind.TAPS, -1, 0.0, 30.0)
        for (gen in s.generators) if (gen.owned > 0) gen.automated = true
        assertFalse(engine.goals.retireImpossible())
        repeat(30) { assertTrue(engine.rush(0)) }
        assertTrue(engine.goals.isDone(s.goals.single()))
    }

    @Test
    fun `a finished tapping goal stays claimable after automating`() {
        val engine = newEngine()
        val s = engine.state
        s.goals.clear()
        s.goals += Goal(GoalKind.TAPS, -1, 0.0, 30.0)
        s.taps = 30
        for (gen in s.generators) if (gen.owned > 0) gen.automated = true
        assertFalse(engine.goals.retireImpossible())
        assertEquals(GoalKind.TAPS, s.goals.single().kind)
    }

    @Test
    fun `the lab timer and quickest ship survive a save`() {
        val s = GameState()
        s.runSeconds = 321.0
        s.fastestShip = 654.0
        s.buyMode = BuyMode.NEXT
        val loaded = SaveCodec.decode(SaveCodec.encode(s))!!
        assertEquals(321.0, loaded.runSeconds, 1e-9)
        assertEquals(654.0, loaded.fastestShip, 1e-9)
        assertEquals(BuyMode.NEXT, loaded.buyMode)
    }
}
