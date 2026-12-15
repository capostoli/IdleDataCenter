package com.idledatacenter.app.game

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.random.Random

enum class GoalKind(val icon: String) {
    /** Own [Goal.target] of one kind of compute. A target of 1 means "build your first". */
    OWN(""),
    /** Hire the team member for one kind of compute. */
    HIRE("👤"),
    /** Own [Goal.target] research upgrades in this run. */
    RESEARCH("💡"),
    /** Collect parameters this run, counted from [Goal.start]. */
    EARN("📈"),
    /** Catch viral moments, counted from [Goal.start]. */
    VIRAL("✨"),
    /** Tap compute (starting runs by hand, or rushing hired compute), counted from [Goal.start]. */
    TAPS("👆"),
}

/**
 * A short-term objective with a reward. Progress runs from [start] to [target] on whatever
 * number [kind] measures; [index] names the kind of compute for OWN and HIRE, and is -1 otherwise.
 */
data class Goal(val kind: GoalKind, val index: Int, val start: Double, val target: Double) {
    /** Two goals are the same objective if they measure the same thing. */
    fun sameAs(other: Goal): Boolean = kind == other.kind && index == other.index
}

/** Picks and scores goals. Kept apart from [GameEngine] so the rules stay readable. */
class GoalBook(private val engine: GameEngine, private val random: Random) {
    private val state get() = engine.state

    /** The number this goal tracks, right now. */
    fun value(goal: Goal): Double = when (goal.kind) {
        GoalKind.OWN -> state.generators[goal.index].owned.toDouble()
        GoalKind.HIRE -> if (state.generators[goal.index].automated) 1.0 else 0.0
        GoalKind.RESEARCH -> state.upgrades.size.toDouble()
        GoalKind.EARN -> state.runEarnings
        GoalKind.VIRAL -> state.eventsCaught.toDouble()
        GoalKind.TAPS -> state.taps.toDouble()
    }

    fun isDone(goal: Goal): Boolean = value(goal) >= goal.target

    fun fraction(goal: Goal): Float {
        val span = goal.target - goal.start
        if (span <= 0.0) return 1f
        return ((value(goal) - goal.start) / span).toFloat().coerceIn(0f, 1f)
    }

    /** Parameters paid for completing a goal: some seconds of the lab's full output. */
    fun reward(goal: Goal): Double {
        val seconds = when (goal.kind) {
            GoalKind.OWN -> if (goal.target <= 1.0) 30.0 else 20.0
            GoalKind.HIRE -> 30.0
            GoalKind.RESEARCH -> 25.0
            GoalKind.EARN -> 15.0
            GoalKind.VIRAL -> 30.0
            GoalKind.TAPS -> 15.0
        }
        // Paid on what the lab really earns: its automated income, or a share of what everything
        // would make if tapped nonstop. Paying on the full potential let rewards snowball.
        val pace = max(engine.incomePerSecond(withRush = false), engine.potentialPerSecond(withRush = false) * Balance.GOAL_POTENTIAL_SHARE)
        return max(pace * seconds, Balance.GOAL_REWARD_MINIMUM) * engine.goalRewardMultiplier()
    }

    /** Fills empty goal slots. A brand-new lab gets a fixed set that teaches the basics. */
    fun refill() {
        if (state.goals.isEmpty() && state.goalsCompleted == 0 && state.prestiges == 0) {
            state.goals += Goal(GoalKind.OWN, 0, 0.0, 10.0)
            state.goals += Goal(GoalKind.OWN, 1, 0.0, 1.0)
            state.goals += Goal(GoalKind.HIRE, 0, 0.0, 1.0)
        }
        while (state.goals.size < Balance.GOAL_SLOTS) {
            state.goals += pick(state.goals) ?: break
        }
    }

    /**
     * Pays a finished goal through [pay] and swaps in a new one in the same slot. The reward lands
     * first, so the replacement is measured from after it. Returns the reward, or 0 if not done.
     */
    fun claim(slot: Int, pay: (Double) -> Unit): Double {
        val goal = state.goals.getOrNull(slot) ?: return 0.0
        if (!isDone(goal)) return 0.0
        val reward = reward(goal)
        pay(reward)
        state.goalsCompleted++
        val others = state.goals.filterIndexed { i, _ -> i != slot }
        val next = pick(others)
        if (next == null) state.goals.removeAt(slot) else state.goals[slot] = next
        return reward
    }

    /**
     * Whether a goal can still be finished in this lab. Every goal can today: tapping goals once
     * went stale when the whole team was hired, until rushing hired compute counted as a tap.
     * Kept as the one place to say so if a goal kind ever can run out of road again.
     */
    fun isPossible(goal: Goal): Boolean = when (goal.kind) {
        GoalKind.TAPS -> state.generators.any { it.owned > 0 }
        else -> true
    }

    /** Swaps an unfinished goal for a different one. Returns false if there is nothing else to offer. */
    fun reroll(slot: Int): Boolean {
        val goal = state.goals.getOrNull(slot) ?: return false
        if (isDone(goal)) return false
        val others = state.goals.filterIndexed { i, _ -> i != slot }
        val next = pick(others + goal) ?: return false
        state.goals[slot] = next
        return true
    }

    /** Swaps out goals that can no longer be finished. Returns true if any were replaced. */
    fun retireImpossible(): Boolean {
        var changed = false
        var slot = 0
        while (slot < state.goals.size) {
            val goal = state.goals[slot]
            if (isDone(goal) || isPossible(goal)) {
                slot++
                continue
            }
            changed = true
            val others = state.goals.filterIndexed { i, _ -> i != slot }
            val next = pick(others)
            if (next == null) state.goals.removeAt(slot) else state.goals[slot++] = next
        }
        return changed
    }

    /** Throws out every goal and draws a fresh set. Used when a new lab starts. */
    fun reset() {
        state.goals.clear()
        refill()
    }

    /** A new goal that is not already on offer and not already met, or null if none fits. */
    private fun pick(existing: List<Goal>): Goal? {
        val options = ArrayList<Pair<Goal, Int>>()
        fun offer(goal: Goal, weight: Int) {
            if (existing.none { it.sameAs(goal) } && !isDone(goal) && isPossible(goal)) options += goal to weight
        }

        val gens = state.generators
        val highest = gens.indexOfLast { it.owned > 0 }
        if (highest < Generators.size - 1) offer(Goal(GoalKind.OWN, highest + 1, 0.0, 1.0), 4)
        for (i in 0..highest) {
            val owned = gens[i].owned
            if (owned == 0) continue
            val next = engine.nextMilestone(owned) ?: continue
            offer(Goal(GoalKind.OWN, i, 0.0, next.toDouble()), if (i >= highest - 1) 3 else 1)
        }
        (0..highest).firstOrNull { gens[it].owned > 0 && !gens[it].automated }?.let {
            offer(Goal(GoalKind.HIRE, it, 0.0, 1.0), 3)
        }
        val researchLeft = Upgrades.all.size - state.upgrades.size
        if (researchLeft > 0 && gens[1].owned > 0) {
            val have = state.upgrades.size.toDouble()
            offer(Goal(GoalKind.RESEARCH, -1, have, have + minOf(2, researchLeft)), 2)
        }
        val pace = max(engine.potentialPerSecond(withRush = false), 1.0)
        offer(Goal(GoalKind.EARN, -1, state.runEarnings, state.runEarnings + niceCeil(max(pace * 180.0, 200.0))), 2)
        offer(Goal(GoalKind.VIRAL, -1, state.eventsCaught.toDouble(), state.eventsCaught + 1.0), 1)
        offer(Goal(GoalKind.TAPS, -1, state.taps.toDouble(), state.taps + 30.0), 1)

        val total = options.sumOf { it.second }
        if (total == 0) return null
        var roll = random.nextInt(total)
        for ((goal, weight) in options) {
            roll -= weight
            if (roll < 0) return goal
        }
        return options.last().first
    }

    companion object {
        /** Rounds up to two significant figures: 12345 -> 13000. */
        fun niceCeil(x: Double): Double {
            if (x <= 0.0) return 0.0
            val magnitude = 10.0.pow(floor(log10(x)) - 1)
            return ceil(x / magnitude) * magnitude
        }

        /** "Gaming Laptops", "Hyperscale Campuses". */
        fun plural(name: String): String = if (name.endsWith("s")) name + "es" else name + "s"

        /** What the player has to do, in a few words. */
        fun describe(goal: Goal, scientific: Boolean): String {
            val count = (goal.target - goal.start).toLong()
            return when (goal.kind) {
                GoalKind.OWN -> {
                    val name = Generators.all[goal.index].name
                    if (goal.target <= 1.0) "Build ${article(name)} $name" else "Own ${goal.target.toLong()} ${plural(name)}"
                }
                GoalKind.HIRE -> "Hire ${Generators.all[goal.index].managerName}"
                GoalKind.RESEARCH -> if (count == 1L) "Buy a research upgrade" else "Buy $count research upgrades"
                GoalKind.EARN -> "Collect ${Fmt.number(goal.target - goal.start, scientific)} parameters"
                GoalKind.VIRAL -> if (count == 1L) "Catch a viral moment" else "Catch $count viral moments"
                GoalKind.TAPS -> "Tap your compute $count times"
            }
        }

        fun icon(goal: Goal): String =
            if (goal.kind == GoalKind.OWN) Generators.all[goal.index].icon else goal.kind.icon

        private fun article(name: String): String = if (name.first().lowercaseChar() in "aeiou") "an" else "a"
    }
}
