package com.idledatacenter.app.game

import com.idledatacenter.app.data.SaveCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ParadigmTest {

    private fun engine() = GameEngine(GameState(), Random(1))

    private fun readyToFinish(engine: GameEngine) {
        engine.state.generators.last().owned = 1
        engine.state.params = Balance.FINAL_PROJECT_COST * 1.5
    }

    @Test
    fun `final project appears with a Dyson Swarm and costs its price`() {
        val engine = engine()
        assertFalse(engine.finalProjectUnlocked())
        engine.state.params = Balance.FINAL_PROJECT_COST * 2
        assertFalse("needs a Dyson Swarm", engine.finishFinalProject())

        readyToFinish(engine)
        assertTrue(engine.finalProjectUnlocked())
        assertTrue(engine.finishFinalProject())
        assertTrue(engine.state.finalDone)
        assertEquals(Balance.FINAL_PROJECT_COST * 0.5, engine.state.params, 1e9)
        assertFalse("only once", engine.finishFinalProject())
    }

    @Test
    fun `paradigm shift needs the final project`() {
        val engine = engine()
        assertEquals(0, engine.paradigmShift())
        assertEquals(0, engine.state.paradigms)
    }

    @Test
    fun `paradigm shift wipes citations, perks and lab but keeps achievements and insights`() {
        val engine = engine()
        val s = engine.state
        s.citations = 4000.0
        s.citationsClaimed = 4000.0
        s.citationsSpent = 300.0
        s.perks[Perks.PEER_REVIEW] = 2
        s.achievements += "first_run"
        s.upgrades += Upgrades.all.first().id
        s.lifetimeEarnings = 5e24
        // Exactly what those 4000 citations took, so none more are pending.
        s.paradigmEarnings = engine.lifetimeForCitations(4000.0)
        readyToFinish(engine)
        engine.finishFinalProject()

        val gained = engine.paradigmShift()
        assertEquals(2, gained) // sqrt(4000 / 1000)
        assertEquals(2, s.insights)
        assertEquals(1, s.paradigms)
        assertFalse(s.finalDone)
        assertEquals(0.0, s.citations, 0.0)
        assertEquals(0.0, s.citationsClaimed, 0.0)
        assertEquals(0.0, s.citationsSpent, 0.0)
        assertTrue(s.perks.isEmpty())
        assertTrue(s.upgrades.isEmpty())
        assertEquals(1, s.generators[0].owned)
        assertEquals(0, s.generators.last().owned)
        assertEquals(0.0, s.params, 0.0)
        assertEquals(0.0, s.paradigmEarnings, 0.0)
        assertEquals(5e24, s.lifetimeEarnings, 1e12)
        assertTrue("first_run" in s.achievements)
        assertFalse("no free citations from the old lifetime", engine.pendingCitations() > 0.0)
    }

    @Test
    fun `insights make every ship earn more citations`() {
        val plain = engine()
        plain.state.paradigmEarnings = 1e12
        val withInsights = engine()
        withInsights.state.insights = 10
        withInsights.state.paradigmEarnings = 1e12
        val ratio = withInsights.pendingCitations() / plain.pendingCitations()
        assertEquals(1.0 + 10 * Balance.INSIGHT_BONUS, ratio, 0.02)
        // The progress bar's thresholds follow the same curve.
        val next = withInsights.lifetimeForNextCitation()
        assertTrue(next > withInsights.state.paradigmEarnings)
        assertTrue(withInsights.lifetimeForCurrentCitation() <= withInsights.state.paradigmEarnings)
    }

    @Test
    fun `small earnings count in a new paradigm even after a huge lifetime`() {
        val engine = engine()
        engine.state.lifetimeEarnings = 3e25
        engine.state.paradigmEarnings = 0.0
        engine.grant(2e6)
        assertEquals(2e6, engine.state.paradigmEarnings, 1.0)
        assertTrue(engine.pendingCitations() >= 1.0)
    }

    @Test
    fun `paradigm progress survives a save`() {
        val state = GameState()
        state.insights = 7
        state.paradigms = 2
        state.finalDone = true
        state.lifetimeEarnings = 1e26
        state.paradigmEarnings = 4e20
        val loaded = SaveCodec.decode(SaveCodec.encode(state))!!
        assertEquals(7, loaded.insights)
        assertEquals(2, loaded.paradigms)
        assertTrue(loaded.finalDone)
        assertEquals(4e20, loaded.paradigmEarnings, 1e8)
    }

    @Test
    fun `saves from before paradigms count everything as the first paradigm`() {
        val state = GameState()
        state.lifetimeEarnings = 8e15
        val json = org.json.JSONObject(SaveCodec.encode(state))
        json.remove("paradigmEarnings")
        val loaded = SaveCodec.decode(json.toString())!!
        assertEquals(8e15, loaded.paradigmEarnings, 1.0)
    }
}
