package com.idledatacenter.app.game

import kotlin.math.max

/** Today's daily grant: which day of the streak it is and what it pays. */
data class DailyOffer(
    /** 1..7. */
    val day: Int,
    val parameters: Double,
    /** Day 7 also starts a Hype Cycle. */
    val hype: Boolean,
)

/**
 * A daily grant on a seven-day ladder. Coming back on consecutive calendar days climbs the
 * ladder; missing a day starts it over. Days are local calendar days counted from the epoch, so
 * the rules stay pure and testable.
 */
object Daily {
    const val LADDER_DAYS = 7

    /** Minutes of the lab's pace each step of the ladder pays. */
    val minutes = listOf(5.0, 10.0, 15.0, 20.0, 30.0, 45.0, 60.0)

    /** The smallest grant, so a brand-new lab still gets something worth having. */
    const val MINIMUM = 100.0

    /** The grant on offer today, or null if it was already collected (or the clock went back). */
    fun offer(engine: GameEngine, today: Long): DailyOffer? {
        val state = engine.state
        if (state.lastDailyDay >= today) return null
        val day = nextStep(state.lastDailyDay, state.dailyStreak, today)
        val pace = max(engine.incomePerSecond(withRush = false), engine.potentialPerSecond(withRush = false) * Balance.GOAL_POTENTIAL_SHARE)
        val amount = max(pace * minutes[day - 1] * 60.0, MINIMUM)
        return DailyOffer(day, amount, hype = day == LADDER_DAYS)
    }

    /** Pays today's grant. Returns what was paid, or null if there was nothing to collect. */
    fun claim(engine: GameEngine, today: Long): DailyOffer? {
        val offer = offer(engine, today) ?: return null
        engine.grant(offer.parameters)
        if (offer.hype) engine.startBoost(BoostType.HYPE)
        engine.state.dailyStreak = offer.day
        engine.state.lastDailyDay = today
        return offer
    }

    /** Ladder step for [today]: one past yesterday's, back to 1 after a gap, round again after 7. */
    fun nextStep(lastDay: Long, lastStreak: Int, today: Long): Int =
        if (lastDay == today - 1 && lastStreak in 1 until LADDER_DAYS) lastStreak + 1 else 1
}
