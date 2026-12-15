package com.idledatacenter.app.game

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * A rough model of an engaged player, used to check pacing. It integrates income analytically
 * (no per-run granularity), taps manual compute within a human tap budget, and always buys the
 * purchase that pays for itself soonest. Not a test by itself: see [BalanceTest].
 */
class BalanceSimulation(
    /** How many manual runs per second the simulated player can start, across all compute. */
    private val tapsPerSecond: Double = 2.0,
    private val step: Double = 0.1,
) {
    val state = GameState()
    val engine = GameEngine(state, Random(7))
    var time = 0.0
        private set

    /** Play time across every run. */
    var totalTime = 0.0
        private set

    /** Total play time when the Superintelligence project was finished, if it was. */
    var finishedAt: Double? = null
        private set
    val log = ArrayList<String>()

    private val seen = HashSet<String>()

    init {
        state.buyMode = BuyMode.X1
        engine.goals.refill()
    }

    /** Parameters this player has collected from goals, for the report. */
    var goalRewards = 0.0
        private set

    fun note(key: String, text: String) {
        if (seen.add(key)) log += "${Fmt.duration(time).padStart(8)}  $text"
    }

    fun firstTime(key: String): Boolean = key in seen

    /** Parameters per second this player actually earns, counting how often they can tap. */
    fun effectiveIncome(): Double {
        var total = 0.0
        for (i in state.generators.indices) total += effective(i)
        return total
    }

    private fun manualCount(): Int = state.generators.count { it.owned > 0 && !it.automated }

    /**
     * A person does not restart a run the instant it ends: they glance over, find the bar, tap.
     * The more compute they are juggling by hand, the longer each one sits idle.
     */
    fun effective(index: Int): Double {
        val gen = state.generators[index]
        if (gen.owned == 0) return 0.0
        val rate = engine.ratePerSecond(index, withBoost = false)
        if (gen.automated) return rate
        val cycle = engine.cycleTime(index, withBoost = false)
        val idle = REACTION_SECONDS + SECONDS_PER_EXTRA_BAR * (manualCount() - 1)
        val budget = tapsPerSecond / max(1, manualCount())
        return rate * min(cycle / (cycle + idle), budget * cycle)
    }

    private companion object {
        const val REACTION_SECONDS = 0.8
        const val SECONDS_PER_EXTRA_BAR = 0.9
        const val VIRAL_EVERY_SECONDS = 150.0
    }

    private var tapCredit = 0.0

    /** Whether this player spends citations on perks after shipping. */
    var buyPerks = true

    /** Whether this player claims goals. */
    var claimGoals = true

    private data class Option(val label: String, val cost: Double, val gain: Double, val buy: () -> Boolean)

    private fun gainFrom(change: () -> Unit, undo: () -> Unit): Double {
        val before = effectiveIncome()
        change()
        val after = effectiveIncome()
        undo()
        return after - before
    }

    private fun options(): List<Option> {
        val list = ArrayList<Option>()
        val highest = state.generators.indexOfLast { it.owned > 0 }
        for (i in 0..min(highest + 1, Generators.size - 1)) {
            val gen = state.generators[i]
            val cost = engine.costFor(i, 1)
            val gain = gainFrom({ gen.owned++ }, { gen.owned-- })
            list += Option("buy ${Generators.all[i].name}", cost, gain) { engine.buyGenerator(i) }
            if (gen.owned > 0 && !gen.automated) {
                val mgr = Generators.all[i].managerCost * engine.managerCostMultiplier()
                val g = gainFrom({ gen.automated = true }, { gen.automated = false })
                list += Option("hire ${Generators.all[i].managerName}", mgr, g) { engine.hireManager(i) }
            }
        }
        for (def in Upgrades.all) {
            if (def.id in state.upgrades) continue
            if (def.generator != UpgradeDef.ALL && state.generators[def.generator].owned == 0) continue
            val gain = gainFrom({ state.upgrades.add(def.id) }, { state.upgrades.remove(def.id) })
            list += Option("research ${def.name}", def.cost, gain) { engine.buyUpgrade(def.id) }
        }
        return list
    }

    /** Runs until [seconds] of play have passed or [stop] says so. */
    fun play(seconds: Double, stop: () -> Boolean = { false }) {
        val end = time + seconds
        var decideTimer = 0.0
        while (time < end && !stop()) {
            val income = effectiveIncome()
            engine.grant(income * step)
            // The things a real player does that the income model leaves out, so goals that
            // count them do not stall: tapping, and catching a viral moment now and then.
            if (manualCount() > 0) {
                tapCredit += tapsPerSecond * step
                while (tapCredit >= 1.0) {
                    state.taps++
                    tapCredit -= 1.0
                }
            }
            if ((time / VIRAL_EVERY_SECONDS).toInt() != ((time + step) / VIRAL_EVERY_SECONDS).toInt()) state.eventsCaught++
            time += step
            totalTime += step
            decideTimer += step
            if (decideTimer >= 0.5) {
                decideTimer = 0.0
                decide()
            }
            observe()
        }
    }

    private fun decide() {
        if (engine.finishFinalProject()) {
            finishedAt = totalTime
            log += "${Fmt.duration(time).padStart(8)}  SUPERINTELLIGENCE trained (total play ${Fmt.duration(totalTime)})"
            return
        }
        if (claimGoals) {
            for (slot in state.goals.indices.reversed()) {
                val reward = engine.claimGoal(slot)
                if (reward > 0.0) {
                    goalRewards += reward
                    note("goal${state.goalsCompleted}", "goal claimed (+${Fmt.number(reward)})")
                }
            }
        }
        repeat(50) {
            val income = max(effectiveIncome(), 1e-9)
            val best = options()
                .filter { it.gain > 0.0 }
                .minByOrNull { max(0.0, (it.cost - state.params) / income) + it.cost / it.gain }
                ?: return
            if (state.params < best.cost) return
            if (!best.buy()) return
            note(best.label + if (best.label.startsWith("buy")) "" else "", best.label)
        }
    }

    private fun observe() {
        for ((i, gen) in state.generators.withIndex()) {
            if (gen.owned >= 25) note("25-$i", "25 × ${Generators.all[i].name}")
            if (gen.owned >= 100) note("100-$i", "100 × ${Generators.all[i].name}")
        }
        val pending = engine.pendingCitations()
        if (pending >= 1) note("cite1", "first citation available")
        val bonusNow = engine.citationValue() * state.citations
        val bonusAfter = engine.citationValue() * (state.citations + pending)
        val gainRatio = (1 + bonusAfter) / (1 + bonusNow)
        if (gainRatio >= 1.5) note("cite50", "shipping now would be worth ×1.5 (${pending.toInt()} citations)")
        if (gainRatio >= 2.0) note("cite100", "shipping now would be worth ×2 (${pending.toInt()} citations)")
        if (gainRatio >= 4.0) note("cite300", "shipping now would be worth ×4 (${pending.toInt()} citations)")
        for (m in listOf(1, 2, 3, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240)) {
            if (time >= m * 60.0) note("min$m", "— ${m}m: ${Fmt.number(effectiveIncome())}/s, " +
                "${Fmt.number(state.runEarnings)} this run")
        }
    }

    fun shiftParadigm(): Int {
        val gained = engine.paradigmShift()
        seen.clear()
        log += "${Fmt.duration(time).padStart(8)}  PARADIGM SHIFT for $gained insights"
        time = 0.0
        return gained
    }

    fun ship(): Double {
        val gained = engine.prestige()
        seen.clear()
        log += "${Fmt.duration(time).padStart(8)}  SHIPPED for ${gained.toInt()} citations " +
            "(total ${state.citations.toInt()}, play so far ${Fmt.duration(totalTime)})"
        if (buyPerks) {
            // Cheapest first, which is roughly what a player does with a new currency.
            while (true) {
                val next = Perks.all
                    .mapNotNull { def -> engine.perkCost(def.id)?.let { def to it } }
                    .filter { it.second <= engine.availableCitations() }
                    .minByOrNull { it.second } ?: break
                engine.buyPerk(next.first.id)
                log += "          perk: ${next.first.name} ${engine.perkLevel(next.first.id)}"
            }
        }
        time = 0.0
        return gained
    }
}
