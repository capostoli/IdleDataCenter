package com.idledatacenter.app.data

import com.idledatacenter.app.game.BoostType
import com.idledatacenter.app.game.BuyMode
import com.idledatacenter.app.game.GameState
import com.idledatacenter.app.game.Upgrades
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveCodecTest {

    @Test
    fun `a save survives a round trip`() {
        val original = GameState().apply {
            params = 1.2345e18
            runEarnings = 9.9e18
            lifetimeEarnings = 4.2e21
            citations = 321.0
            citationsClaimed = 321.0
            generators[0].owned = 412
            generators[0].automated = true
            generators[0].running = true
            generators[0].progress = 0.625
            generators[3].owned = 57
            upgrades.add(Upgrades.all[0].id)
            upgrades.add(Upgrades.all[5].id)
            achievements.add("first_run")
            achievements.add("own_3")
            taps = 1_234L
            runsCompleted = 98_765.0
            prestiges = 3
            eventsCaught = 7
            playSeconds = 5_432.1
            bestIncome = 7.7e15
            boost = BoostType.OVERCLOCK
            boostRemaining = 12.5
            nextEventIn = 44.0
            lastSeen = 1_800_000_000_000L
            soundOn = false
            hapticsOn = false
            scientific = true
            buyMode = BuyMode.MAX
        }

        val loaded = SaveCodec.decode(SaveCodec.encode(original))
        assertNotNull(loaded)
        loaded!!

        assertEquals(original.params, loaded.params, 0.0)
        assertEquals(original.runEarnings, loaded.runEarnings, 0.0)
        assertEquals(original.lifetimeEarnings, loaded.lifetimeEarnings, 0.0)
        assertEquals(original.citations, loaded.citations, 0.0)
        assertEquals(original.citationsClaimed, loaded.citationsClaimed, 0.0)
        assertEquals(412, loaded.generators[0].owned)
        assertTrue(loaded.generators[0].automated)
        assertTrue(loaded.generators[0].running)
        assertEquals(0.625, loaded.generators[0].progress, 0.0)
        assertEquals(57, loaded.generators[3].owned)
        assertFalse(loaded.generators[3].automated)
        assertEquals(original.upgrades, loaded.upgrades)
        assertEquals(original.achievements, loaded.achievements)
        assertEquals(1_234L, loaded.taps)
        assertEquals(98_765.0, loaded.runsCompleted, 0.0)
        assertEquals(3, loaded.prestiges)
        assertEquals(7, loaded.eventsCaught)
        assertEquals(5_432.1, loaded.playSeconds, 0.0)
        assertEquals(7.7e15, loaded.bestIncome, 0.0)
        assertEquals(BoostType.OVERCLOCK, loaded.boost)
        assertEquals(12.5, loaded.boostRemaining, 0.0)
        assertEquals(44.0, loaded.nextEventIn, 0.0)
        assertEquals(1_800_000_000_000L, loaded.lastSeen)
        assertFalse(loaded.soundOn)
        assertFalse(loaded.hapticsOn)
        assertTrue(loaded.scientific)
        assertEquals(BuyMode.MAX, loaded.buyMode)
    }

    @Test
    fun `unreadable text is rejected instead of crashing`() {
        assertNull(SaveCodec.decode(""))
        assertNull(SaveCodec.decode("not json"))
        assertNull(SaveCodec.decode("[1,2,3]"))
    }

    @Test
    fun `an empty object loads as a fresh game`() {
        val loaded = SaveCodec.decode("{}")
        assertNotNull(loaded)
        assertEquals(1, loaded!!.generators[0].owned)
        assertEquals(0.0, loaded.params, 0.0)
        assertTrue(loaded.soundOn)
    }

    @Test
    fun `unknown ids and bad numbers are dropped`() {
        val text = """
            {"params":-50,"upgrades":["gen0_0","made_up"],"achievements":["first_run","nope"],
             "generators":[{"owned":-4,"progress":7.5}],"boost":"HYPE","boostRemaining":0}
        """.trimIndent()
        val loaded = SaveCodec.decode(text)!!
        assertEquals(0.0, loaded.params, 0.0)
        assertEquals(setOf("gen0_0"), loaded.upgrades)
        assertEquals(setOf("first_run"), loaded.achievements)
        assertEquals(1, loaded.generators[0].owned)
        assertEquals(1.0, loaded.generators[0].progress, 0.0)
        assertNull("a boost with no time left is cleared", loaded.boost)
    }

    @Test
    fun `non finite values are written as zero`() {
        val state = GameState().apply { params = Double.POSITIVE_INFINITY }
        val loaded = SaveCodec.decode(SaveCodec.encode(state))!!
        assertEquals(0.0, loaded.params, 0.0)
    }
}
