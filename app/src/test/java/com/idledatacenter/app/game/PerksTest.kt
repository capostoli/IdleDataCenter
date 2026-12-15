package com.idledatacenter.app.game

import com.idledatacenter.app.data.SaveCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PerksTest {
    private fun engineWithCitations(citations: Double): GameEngine {
        val state = GameState()
        state.citations = citations
        state.citationsClaimed = citations
        return GameEngine(state, Random(1)).also { it.goals.refill() }
    }

    @Test
    fun `buying a perk spends citations but keeps their bonus`() {
        val engine = engineWithCitations(100.0)
        val bonusBefore = engine.citationMultiplier()
        assertTrue(engine.buyPerk(Perks.PEER_REVIEW))
        assertEquals(50.0, engine.availableCitations(), 1e-9)
        assertEquals(bonusBefore, engine.citationMultiplier(), 1e-9)
        assertEquals(1, engine.perkLevel(Perks.PEER_REVIEW))
    }

    @Test
    fun `perks cannot be bought without enough citations or past their last level`() {
        val engine = engineWithCitations(4.0)
        assertFalse(engine.buyPerk(Perks.HEAD_START))
        engine.state.citations = 1e9
        repeat(3) { assertTrue(engine.buyPerk(Perks.HEAD_START)) }
        assertNull(engine.perkCost(Perks.HEAD_START))
        assertFalse(engine.buyPerk(Perks.HEAD_START))
    }

    @Test
    fun `peer review doubles output per level`() {
        val engine = engineWithCitations(1e9)
        val before = engine.ratePerSecond(0)
        engine.buyPerk(Perks.PEER_REVIEW)
        engine.buyPerk(Perks.PEER_REVIEW)
        assertEquals(before * 4.0, engine.ratePerSecond(0), before * 1e-9)
    }

    @Test
    fun `head start and retention shape the next lab`() {
        val engine = engineWithCitations(1e9)
        repeat(2) { engine.buyPerk(Perks.HEAD_START) }
        engine.buyPerk(Perks.RETENTION)
        val s = engine.state
        s.generators[0].owned = 50
        s.generators[0].automated = true
        s.generators[3].owned = 5
        s.lifetimeEarnings = 1e15
        s.paradigmEarnings = 1e15
        s.citationsClaimed = 0.0
        assertTrue(engine.prestige() > 0.0)
        assertEquals(10, s.generators[0].owned)
        assertEquals(10, s.generators[1].owned)
        assertEquals(0, s.generators[2].owned)
        assertEquals(0, s.generators[3].owned)
        assertTrue(s.generators[0].automated)
    }

    @Test
    fun `alumni, night shift and grant writer change their numbers`() {
        val engine = engineWithCitations(1e9)
        val fullPrice = engine.managerCost(0)
        engine.buyPerk(Perks.ALUMNI)
        assertEquals(fullPrice * 0.7, engine.managerCost(0), 1e-9)

        assertEquals(Balance.MAX_OFFLINE_SECONDS, engine.maxOfflineSeconds(), 0.0)
        engine.buyPerk(Perks.NIGHT_SHIFT)
        assertEquals(36 * 3600.0, engine.maxOfflineSeconds(), 0.0)

        val goal = engine.state.goals.first()
        val reward = engine.goals.reward(goal)
        engine.buyPerk(Perks.GRANTS)
        assertEquals(reward * 1.25, engine.goals.reward(goal), reward * 1e-9)
    }

    @Test
    fun `perks survive a save and load`() {
        val engine = engineWithCitations(1e9)
        engine.buyPerk(Perks.PRESS)
        engine.buyPerk(Perks.PEER_REVIEW)
        val loaded = SaveCodec.decode(SaveCodec.encode(engine.state))!!
        assertEquals(engine.state.perks, loaded.perks)
        assertEquals(engine.state.citationsSpent, loaded.citationsSpent, 0.0)
    }
}
