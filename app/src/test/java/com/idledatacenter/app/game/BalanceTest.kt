package com.idledatacenter.app.game

import org.junit.Test

/** Plays the game with [BalanceSimulation] and prints a pacing timeline to the test output. */
class BalanceTest {
    private val verbose = System.getenv("PACING_VERBOSE") == "1"

    @Test
    fun `pacing report`() {
        val sim = BalanceSimulation()
        repeat(5) {
            sim.play(4 * 3600.0) { sim.firstTime("cite100") }
            sim.ship()
        }
        println("=== PACING ===")
        sim.log.filter { verbose || !(it.contains("research ") || it.contains("goal claimed")) }.forEach(::println)
        println("goals completed: ${sim.state.goalsCompleted}, paying ${Fmt.number(sim.goalRewards)} in total")
    }
}
