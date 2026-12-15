package com.idledatacenter.app.game

import com.idledatacenter.app.data.SaveCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RetentionTest {

    /** A Random that always rolls [roll] and always picks [pick]. */
    private class FixedRandom(private val roll: Double, private val pick: Int = 0) : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextInt(until: Int): Int = pick.coerceAtMost(until - 1)
        override fun nextDouble(): Double = roll
    }

    private fun engine(roll: Double = 0.5) = GameEngine(GameState(), FixedRandom(roll))

    @Test
    fun `daily ladder climbs on consecutive days and resets after a gap`() {
        val engine = engine()
        assertEquals(1, Daily.claim(engine, 100)?.day)
        assertNull("collected twice in one day", Daily.claim(engine, 100))
        assertEquals(2, Daily.claim(engine, 101)?.day)
        assertEquals(3, Daily.claim(engine, 102)?.day)
        assertEquals("missed a day", 1, Daily.claim(engine, 104)?.day)
    }

    @Test
    fun `day seven pays a hype cycle and the ladder goes round again`() {
        val engine = engine()
        for (d in 0 until 6) Daily.claim(engine, 200L + d)
        val seventh = Daily.claim(engine, 206)
        assertEquals(7, seventh?.day)
        assertTrue(seventh!!.hype)
        assertEquals(BoostType.HYPE, engine.state.boost)
        assertEquals(1, Daily.claim(engine, 207)?.day)
    }

    @Test
    fun `daily grant pays at least the minimum and grows with the lab`() {
        val fresh = engine()
        val small = Daily.offer(fresh, 10)!!.parameters
        assertEquals(Daily.MINIMUM, small, 1e-9)

        val big = engine()
        big.state.generators[3].owned = 100
        big.state.generators[3].automated = true
        big.state.generators[3].running = true
        assertTrue(Daily.offer(big, 10)!!.parameters > small * 100)

        val before = big.state.params
        val paid = Daily.claim(big, 10)!!
        assertEquals(before + paid.parameters, big.state.params, 1e-6)
    }

    @Test
    fun `clock moved back offers nothing`() {
        val engine = engine()
        Daily.claim(engine, 500)
        assertNull(Daily.offer(engine, 499))
    }

    @Test
    fun `rare viral moment hires a team member or researches for free`() {
        val engine = engine(roll = 0.05)
        engine.state.generators[0].owned = 5
        engine.triggerEvent()
        val outcome = engine.collectEvent()
        assertNotNull(outcome)
        assertTrue(outcome!!.title, outcome.title == "Talent Poach" || outcome.title == "Breakthrough")
        val hired = engine.state.generators.any { it.automated }
        val researched = engine.state.upgrades.isNotEmpty()
        assertTrue(hired || researched)
    }

    @Test
    fun `common rolls keep the usual outcomes`() {
        val engine = engine(roll = 0.5)
        engine.triggerEvent()
        val outcome = engine.collectEvent()!!
        assertTrue(outcome.title != "Talent Poach" && outcome.title != "Breakthrough")
    }

    @Test
    fun `offline breakdown names what earned`() {
        val engine = engine()
        val gens = engine.state.generators
        for (i in 0..1) {
            gens[i].owned = 10
            gens[i].automated = true
            gens[i].running = true
        }
        val earned = engine.simulateOffline(600.0)
        assertTrue(earned > 0.0)
        assertTrue(engine.lastOfflineEarnings[0] > 0.0)
        assertTrue(engine.lastOfflineEarnings[1] > 0.0)
        assertEquals(0.0, engine.lastOfflineEarnings[2], 0.0)
        assertEquals(earned, engine.lastOfflineEarnings.sum(), earned * 1e-9)
    }

    @Test
    fun `daily progress and export survive a round trip`() {
        val state = GameState()
        state.lastDailyDay = 12345
        state.dailyStreak = 4
        state.params = 9.5e12
        state.citationsClaimed = 77.0

        val loaded = SaveCodec.decode(SaveCodec.encode(state))!!
        assertEquals(12345L, loaded.lastDailyDay)
        assertEquals(4, loaded.dailyStreak)

        val text = SaveCodec.export(state)
        assertTrue(text.startsWith("IDC1:"))
        val imported = SaveCodec.import("  $text\n")!!
        assertEquals(9.5e12, imported.params, 1.0)
        assertEquals(77.0, imported.citationsClaimed, 0.0)
        assertEquals(4, imported.dailyStreak)
    }

    @Test
    fun `import refuses text that is not a save`() {
        assertNull(SaveCodec.import("hello"))
        assertNull(SaveCodec.import("IDC1:not base64 at all!!"))
        assertNull(SaveCodec.import(""))
    }
}
