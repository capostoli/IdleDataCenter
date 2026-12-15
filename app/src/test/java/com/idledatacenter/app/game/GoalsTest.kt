package com.idledatacenter.app.game

import com.idledatacenter.app.data.SaveCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GoalsTest {
    private fun newEngine(): GameEngine = GameEngine(GameState(), Random(1)).also { it.goals.refill() }

    @Test
    fun `a new lab starts with goals that teach the basics`() {
        val engine = newEngine()
        val goals = engine.state.goals
        assertEquals(3, goals.size)
        assertEquals(Goal(GoalKind.OWN, 0, 0.0, 10.0), goals[0])
        assertEquals(Goal(GoalKind.OWN, 1, 0.0, 1.0), goals[1])
        assertEquals(Goal(GoalKind.HIRE, 0, 0.0, 1.0), goals[2])
    }

    @Test
    fun `an unfinished goal cannot be claimed`() {
        val engine = newEngine()
        assertEquals(0.0, engine.claimGoal(0), 0.0)
        assertEquals(0, engine.state.goalsCompleted)
    }

    @Test
    fun `claiming a finished goal pays out and refills the same slot`() {
        val engine = newEngine()
        engine.state.generators[0].owned = 10
        val before = engine.state.params
        val reward = engine.claimGoal(0)
        assertTrue(reward >= Balance.GOAL_REWARD_MINIMUM)
        assertEquals(before + reward, engine.state.params, 1e-9)
        assertEquals(1, engine.state.goalsCompleted)
        assertEquals(3, engine.state.goals.size)
        val replacement = engine.state.goals[0]
        assertFalse(engine.goals.isDone(replacement))
        assertFalse(engine.state.goals.drop(1).any { it.sameAs(replacement) })
    }

    @Test
    fun `new goals are never duplicates and never already done`() {
        val engine = newEngine()
        val s = engine.state
        s.generators[0].owned = 60
        s.generators[1].owned = 30
        s.generators[2].owned = 5
        repeat(200) {
            // Finish whatever is on offer and claim it.
            for (slot in s.goals.indices) {
                val g = s.goals[slot]
                when (g.kind) {
                    GoalKind.OWN -> s.generators[g.index].owned = maxOf(s.generators[g.index].owned, g.target.toInt())
                    GoalKind.HIRE -> s.generators[g.index].automated = true
                    GoalKind.RESEARCH -> Upgrades.all.filter { it.id !in s.upgrades }.take(2).forEach { s.upgrades.add(it.id) }
                    GoalKind.EARN -> engine.grant(g.target - s.runEarnings + 1.0)
                    GoalKind.VIRAL -> s.eventsCaught += 1
                    GoalKind.TAPS -> s.taps += 30
                }
                engine.claimGoal(slot)
                // The replacement is not met on arrival (others may be: rewards and research move
                // the numbers they count).
                assertFalse("goal already done: ${s.goals[slot]}", engine.goals.isDone(s.goals[slot]))
            }
            val goals = s.goals
            for (i in goals.indices) {
                for (j in i + 1 until goals.size) assertFalse(goals[i].sameAs(goals[j]))
            }
        }
        assertTrue(s.goalsCompleted > 100)
    }

    @Test
    fun `shipping a model draws a fresh set of goals`() {
        val engine = newEngine()
        engine.state.lifetimeEarnings = 1e12
        engine.state.paradigmEarnings = 1e12
        engine.state.goalsCompleted = 5
        engine.prestige()
        assertEquals(3, engine.state.goals.size)
        engine.state.goals.forEach { assertFalse(engine.goals.isDone(it)) }
    }

    @Test
    fun `goals survive a save and load`() {
        val engine = newEngine()
        engine.state.goalsCompleted = 4
        engine.state.highestTierEver = 3
        engine.state.tipsShown += "team"
        val loaded = SaveCodec.decode(SaveCodec.encode(engine.state))!!
        assertEquals(engine.state.goals, loaded.goals)
        assertEquals(4, loaded.goalsCompleted)
        assertEquals(3, loaded.highestTierEver)
        assertTrue("team" in loaded.tipsShown)
    }

    @Test
    fun `goal text reads naturally`() {
        assertEquals("Own 25 Gaming Laptops", GoalBook.describe(Goal(GoalKind.OWN, 0, 0.0, 25.0), false))
        assertEquals("Build a GPU Workstation", GoalBook.describe(Goal(GoalKind.OWN, 1, 0.0, 1.0), false))
        assertEquals("Build an Orbital Compute Ring", GoalBook.describe(Goal(GoalKind.OWN, 8, 0.0, 1.0), false))
        assertEquals("Own 50 Hyperscale Campuses", GoalBook.describe(Goal(GoalKind.OWN, 5, 0.0, 50.0), false))
        assertEquals("Buy 2 research upgrades", GoalBook.describe(Goal(GoalKind.RESEARCH, -1, 3.0, 5.0), false))
        assertEquals(13000.0, GoalBook.niceCeil(12345.0), 0.0)
        assertEquals(200.0, GoalBook.niceCeil(200.0), 0.0)
    }

    @Test
    fun `the ticker only runs headlines the lab has reached and avoids repeats`() {
        val random = Random(3)
        val recent = ArrayList<String>()
        repeat(40) {
            val line = News.next(highestTier = 2, shipped = 0, recent = recent, random = random)
            val headline = News.all.first { it.text == line }
            assertTrue(headline.minTier <= 2 && headline.minShipped == 0)
            assertFalse(line in recent)
            recent += line
            if (recent.size > 10) recent.removeAt(0)
        }
        assertTrue(News.all.size >= 60)
    }

    @Test
    fun `achievements report progress`() {
        val state = GameState()
        val laptops = Achievements.all.first { it.id == "laptop_25" }
        state.generators[0].owned = 5
        assertEquals(0.2f, laptops.progress(state), 1e-6f)
        val big = Achievements.all.first { it.id == "earn_1e12" }
        state.lifetimeEarnings = 1e6
        state.paradigmEarnings = 1e6
        assertEquals(0.5f, big.progress(state), 0.01f)
    }
}
