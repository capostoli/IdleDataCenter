package com.idledatacenter.app.game

import org.junit.Test

/** Plays the game with [BalanceSimulation] and prints a pacing timeline to the test output. */
class BalanceTest {
    private val verbose = System.getenv("PACING_VERBOSE") == "1"

    @Test
    fun `pacing report`() {
        val sim = BalanceSimulation()
        var runs = 0
        while (sim.finishedAt == null && runs < MAX_RUNS) {
            sim.play(4 * 3600.0) { sim.firstTime("cite100") || sim.finishedAt != null }
            if (sim.finishedAt == null) sim.ship()
            runs++
        }
        println("=== PACING ===")
        sim.log.filter { verbose || !(it.contains("research ") || it.contains("goal claimed")) }.forEach(::println)
        println("goals completed: ${sim.state.goalsCompleted}, paying ${Fmt.number(sim.goalRewards)} in total")
        println("superintelligence: " + (sim.finishedAt?.let { Fmt.duration(it) } ?: "not reached in $MAX_RUNS runs") +
            ", insights on offer: ${sim.engine.pendingInsights()}")

        // The second paradigm, to check insights make it quicker without making it trivial.
        if (sim.finishedAt != null) {
            val firstEnding = sim.finishedAt!!
            val insights = sim.shiftParadigm()
            var more = 0
            while (sim.finishedAt == firstEnding && more < MAX_RUNS) {
                sim.play(4 * 3600.0) { sim.firstTime("cite100") || sim.finishedAt != firstEnding }
                if (sim.finishedAt == firstEnding) sim.ship()
                more++
            }
            println("paradigm 2 with $insights insights: " +
                if (sim.finishedAt != firstEnding) "superintelligence after ${Fmt.duration(sim.finishedAt!! - firstEnding)} more" else "not finished")
            val shift = sim.log.indexOfLast { it.contains("PARADIGM SHIFT") }
            sim.log.drop(shift).filter { verbose || it.contains("SHIPPED") || it.contains("SUPER") || it.contains("PARADIGM") || it.contains("—") || it.contains("cite") || it.contains("citation") }
                .take(40).forEach(::println)
        }
    }

    private companion object {
        const val MAX_RUNS = 14
    }
}
