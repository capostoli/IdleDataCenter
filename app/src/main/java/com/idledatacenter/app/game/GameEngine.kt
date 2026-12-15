package com.idledatacenter.app.game

import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

/** The kinds of thing a viral moment can hand out. */
enum class OutcomeKind { HYPE, OVERCLOCK, GRANT, TALENT, BREAKTHROUGH }

/** What the player got for tapping a viral moment. [paid] is true when parameters were handed out. */
data class EventOutcome(
    val kind: OutcomeKind,
    val icon: String,
    val title: String,
    val detail: String,
    val paid: Boolean = false,
    /** The kind of compute a Talent Poach staffed, or -1. */
    val index: Int = -1,
)

/**
 * All game rules. Pure Kotlin with no Android dependencies so it can be unit tested on the JVM.
 * Mutates the [state] it is given.
 */
class GameEngine(val state: GameState, private val random: Random = Random.Default) {

    /** What each kind of compute paid out during the most recent [tick]. */
    val lastTickEarnings = DoubleArray(Generators.size)

    /** What each kind of compute earned during the most recent [simulateOffline]. */
    val lastOfflineEarnings = DoubleArray(Generators.size)

    val goals = GoalBook(this, random)

    /** Team members the Procurement perk hired since the caller last cleared this. */
    val procuredHires = ArrayList<Int>()
    /** Research the Procurement perk bought since the caller last cleared this. */
    var procuredResearch = 0
    private var procureTimer = 0.0

    // ---------------------------------------------------------------- milestones

    fun milestonesReached(owned: Int): Int {
        var count = 0
        for (threshold in Milestones) {
            if (owned >= threshold) count++ else break
        }
        return count
    }

    fun nextMilestone(owned: Int): Int? = Milestones.firstOrNull { it > owned }

    fun previousMilestone(owned: Int): Int = Milestones.lastOrNull { it <= owned } ?: 0

    /** Thresholds reached by *every* generator; each one doubles all output. */
    fun globalMilestonesReached(): Int = milestonesReached(state.generators.minOf { it.owned })

    // ---------------------------------------------------------------- multipliers

    fun citationMultiplier(): Double = 1.0 + citationValue() * state.citations

    /** Output each citation adds. */
    fun citationValue(): Double = Balance.CITATION_BONUS

    /** Shipping earns this many times the citations: 1 at first, more with every insight. */
    fun citationGainMultiplier(insights: Int = state.insights): Double = 1.0 + Balance.INSIGHT_BONUS * insights

    fun achievementMultiplier(): Double = 1.0 + Balance.ACHIEVEMENT_BONUS * state.achievements.size

    fun upgradeMultiplier(index: Int): Double {
        var mult = 1.0
        for (id in state.upgrades) {
            val def = Upgrades.byId[id] ?: continue
            if (def.generator == index || def.generator == UpgradeDef.ALL) mult *= def.multiplier
        }
        return mult
    }

    /**
     * [withRush] counts a rush in progress. Live training does; the pace that rewards are paid
     * on does not, or tapping a machine just before claiming would double the payout.
     */
    fun speedMultiplier(index: Int, withBoost: Boolean = true, withRush: Boolean = withBoost): Double {
        var mult = 2.0.pow(milestonesReached(state.generators[index].owned))
        if (withBoost && state.boost == BoostType.OVERCLOCK) mult *= 3.0
        if (withRush && state.generators[index].rush > 0.0) mult *= Balance.RUSH_SPEED
        return mult
    }

    fun profitMultiplier(index: Int, withBoost: Boolean = true): Double {
        var mult = upgradeMultiplier(index) *
            2.0.pow(globalMilestonesReached()) *
            citationMultiplier() *
            achievementMultiplier() *
            2.0.pow(perkLevel(Perks.PEER_REVIEW))
        if (withBoost && state.boost == BoostType.HYPE) mult *= 7.0
        return mult
    }

    /** Seconds one training run takes right now. */
    fun cycleTime(index: Int, withBoost: Boolean = true, withRush: Boolean = withBoost): Double =
        Generators.all[index].baseTime / speedMultiplier(index, withBoost, withRush)

    /** Parameters one finished training run pays out right now. */
    fun revenuePerCycle(index: Int, withBoost: Boolean = true): Double =
        Generators.all[index].baseRevenue * state.generators[index].owned * profitMultiplier(index, withBoost)

    fun ratePerSecond(index: Int, withBoost: Boolean = true, withRush: Boolean = withBoost): Double =
        if (state.generators[index].owned == 0) 0.0
        else revenuePerCycle(index, withBoost) / cycleTime(index, withBoost, withRush)

    /**
     * Output of automated generators only: what the lab earns with no taps. Rewards and records
     * read it with [withRush] false, so they cannot be pumped by tapping first.
     */
    fun incomePerSecond(withRush: Boolean = true): Double {
        var total = 0.0
        for (i in state.generators.indices) {
            if (state.generators[i].automated) total += ratePerSecond(i, withRush = withRush)
        }
        return total
    }

    /** Output if every owned generator ran back to back. */
    fun potentialPerSecond(withRush: Boolean = true): Double {
        var total = 0.0
        for (i in state.generators.indices) total += ratePerSecond(i, withRush = withRush)
        return total
    }

    // ---------------------------------------------------------------- buying

    /** Cost of the next [count] units of a generator, given how many are owned. */
    fun costFor(index: Int, count: Int, owned: Int = state.generators[index].owned): Double {
        if (count <= 0) return 0.0
        val def = Generators.all[index]
        val g = def.costGrowth
        return def.baseCost * g.pow(owned) * (g.pow(count) - 1.0) / (g - 1.0)
    }

    fun maxAffordable(index: Int, money: Double = state.params): Int {
        val def = Generators.all[index]
        val g = def.costGrowth
        val owned = state.generators[index].owned
        val next = def.baseCost * g.pow(owned)
        if (money < next) return 0
        var n = floor(ln(money * (g - 1.0) / next + 1.0) / ln(g)).toInt().coerceIn(0, MAX_BULK_BUY)
        // Guard against floating point putting us one over or under.
        while (n > 0 && costFor(index, n) > money) n--
        while (n < MAX_BULK_BUY && costFor(index, n + 1) <= money) n++
        return n
    }

    /** How many units the buy button would purchase in the current buy mode. */
    fun purchaseCount(index: Int): Int = when (state.buyMode) {
        BuyMode.MAX -> max(1, maxAffordable(index))
        // Up to the next speed milestone; a kind of compute not built yet starts with one.
        BuyMode.NEXT -> {
            val owned = state.generators[index].owned
            if (owned == 0) 1 else (nextMilestone(owned)?.minus(owned) ?: 1)
        }
        else -> state.buyMode.count
    }

    fun canAfford(cost: Double): Boolean = state.params >= cost

    fun buyGenerator(index: Int): Boolean {
        val count = purchaseCount(index)
        val cost = costFor(index, count)
        if (!canAfford(cost)) return false
        state.params -= cost
        state.generators[index].owned += count
        return true
    }

    /** Starts a manual training run. Returns false if it is already running or nothing is owned. */
    fun startRun(index: Int): Boolean {
        val gen = state.generators[index]
        if (gen.owned == 0 || gen.running || gen.automated) return false
        gen.running = true
        gen.progress = 0.0
        state.taps++
        return true
    }

    /**
     * Tapping compute your team already runs rushes it: double speed for a few seconds, more with
     * every tap up to a cap. It counts as a tap. Returns false if nobody runs it yet.
     */
    fun rush(index: Int): Boolean {
        val gen = state.generators[index]
        if (gen.owned == 0 || !gen.automated) return false
        gen.rush = min(gen.rush + Balance.RUSH_PER_TAP, Balance.RUSH_MAX)
        state.taps++
        return true
    }

    /** Scales what team members cost. */
    fun managerCostMultiplier(): Double = Perks.alumniCostMultiplier[perkLevel(Perks.ALUMNI)]

    /** What it costs to hire the team member for one kind of compute. */
    fun managerCost(index: Int): Double = Generators.all[index].managerCost * managerCostMultiplier()

    fun hireManager(index: Int): Boolean {
        val gen = state.generators[index]
        val cost = managerCost(index)
        if (gen.automated || gen.owned == 0 || !canAfford(cost)) return false
        state.params -= cost
        gen.automated = true
        gen.running = true
        return true
    }

    fun buyUpgrade(id: String): Boolean {
        val def = Upgrades.byId[id] ?: return false
        if (id in state.upgrades || !canAfford(def.cost) || !researchVisible(def)) return false
        state.params -= def.cost
        state.upgrades.add(id)
        return true
    }

    /** Research shows up once the compute it boosts is built; lab-wide research always does. */
    fun researchVisible(def: UpgradeDef): Boolean =
        def.generator == UpgradeDef.ALL || state.generators[def.generator].owned > 0

    /** Buys every affordable piece of research, cheapest first. Returns how many were bought. */
    fun buyAllResearch(): Int {
        var bought = 0
        for (def in Upgrades.all) { // sorted by cost
            if (def.id in state.upgrades || !researchVisible(def)) continue
            if (!canAfford(def.cost)) break
            if (buyUpgrade(def.id)) bought++
        }
        return bought
    }

    /** Hires every affordable team member, cheapest first. Returns how many were hired. */
    fun hireAll(): Int = hireAffordable().size

    /** Hires cheapest first while the lab can pay, and returns who was hired. */
    private fun hireAffordable(): List<Int> {
        val hired = ArrayList<Int>()
        while (true) {
            val next = cheapestUnhired() ?: break
            if (!hireManager(next)) break
            hired += next
        }
        return hired
    }

    /** The Procurement perk's shopping trip: hires, then (at level 2) research. */
    private fun procure() {
        val level = perkLevel(Perks.PROCUREMENT)
        if (level <= 0 || !state.autoProcure) return
        procuredHires += hireAffordable()
        if (level >= 2) procuredResearch += buyAllResearch()
    }

    // ---------------------------------------------------------------- simulation

    private fun earn(amount: Double) {
        if (amount <= 0.0 || !amount.isFinite()) return
        state.params += amount
        state.runEarnings += amount
        state.lifetimeEarnings += amount
        state.paradigmEarnings += amount
    }

    /** Hands out parameters directly, counted like any other earnings. */
    fun grant(amount: Double) = earn(amount)

    /** Claims a finished goal and pays its reward. Returns what was paid, or 0. */
    fun claimGoal(slot: Int): Double = goals.claim(slot, ::earn)

    /** Seconds of play until a goal can be swapped again; 0 when one can. */
    fun rerollSecondsLeft(): Double = max(0.0, state.rerollReadyAt - state.playSeconds)

    /** Swaps an unfinished goal for a different one, once every few minutes of play. */
    fun rerollGoal(slot: Int): Boolean {
        if (rerollSecondsLeft() > 0.0) return false
        if (!goals.reroll(slot)) return false
        state.rerollReadyAt = state.playSeconds + Balance.REROLL_COOLDOWN
        return true
    }

    /** Advances the live game by [dt] seconds. */
    fun tick(dt: Double) {
        if (dt <= 0.0) return
        state.playSeconds += dt
        state.runSeconds += dt

        if (state.boost != null) {
            state.boostRemaining -= dt
            if (state.boostRemaining <= 0.0) {
                state.boost = null
                state.boostRemaining = 0.0
            }
        }

        if (state.eventActive) {
            state.eventRemaining -= dt
            if (state.eventRemaining <= 0.0) {
                state.eventActive = false
                scheduleNextEvent()
            }
        } else {
            state.nextEventIn -= dt
            if (state.nextEventIn <= 0.0) {
                state.eventActive = true
                state.eventRemaining = Balance.EVENT_VISIBLE_SECONDS
            }
        }

        for (i in state.generators.indices) {
            lastTickEarnings[i] = advance(i, dt, withBoost = true)
            val gen = state.generators[i]
            if (gen.rush > 0.0) gen.rush = max(0.0, gen.rush - dt)
        }

        procureTimer += dt
        if (procureTimer >= Balance.PROCURE_INTERVAL) {
            procureTimer = 0.0
            procure()
        }

        val income = incomePerSecond(withRush = false)
        if (income > state.bestIncome) state.bestIncome = income
    }

    /** Moves one generator forward and returns what it earned. */
    private fun advance(index: Int, seconds: Double, withBoost: Boolean): Double {
        val gen = state.generators[index]
        if (gen.owned == 0) return 0.0
        if (!gen.running) {
            if (!gen.automated) return 0.0
            gen.running = true
        }
        gen.progress += seconds / cycleTime(index, withBoost)
        if (gen.progress < 1.0) return 0.0

        val earned: Double
        if (gen.automated) {
            val cycles = floor(gen.progress)
            gen.progress -= cycles
            state.runsCompleted += cycles
            earned = cycles * revenuePerCycle(index, withBoost)
        } else {
            gen.progress = 0.0
            gen.running = false
            state.runsCompleted += 1.0
            earned = revenuePerCycle(index, withBoost)
        }
        earn(earned)
        return earned
    }

    /**
     * Credits progress for time spent away. Automated generators keep cycling; a manual run that
     * was in flight finishes once. Temporary boosts do not apply. Returns parameters earned.
     */
    fun simulateOffline(seconds: Double): Double {
        val elapsed = seconds.coerceIn(0.0, maxOfflineSeconds())
        if (elapsed <= 0.0) return 0.0
        var earned = 0.0
        for (i in state.generators.indices) {
            state.generators[i].rush = 0.0
            lastOfflineEarnings[i] = advance(i, elapsed, withBoost = false)
            earned += lastOfflineEarnings[i]
        }
        if (earned > 0.0) state.longestAway = max(state.longestAway, elapsed)
        return earned
    }

    // ---------------------------------------------------------------- viral moments

    private fun scheduleNextEvent() {
        val sooner = if (perkLevel(Perks.PRESS) >= 1) 0.7 else 1.0
        state.nextEventIn = sooner * (
            Balance.EVENT_MIN_DELAY + random.nextDouble() * (Balance.EVENT_MAX_DELAY - Balance.EVENT_MIN_DELAY)
            )
    }

    /** How long a viral boost lasts, after perks. */
    fun boostDuration(type: BoostType): Double = type.duration * if (perkLevel(Perks.PRESS) >= 2) 1.5 else 1.0

    /** Forces a viral moment to appear now. Used by the debug menu and tests. */
    fun triggerEvent() {
        state.eventActive = true
        state.eventRemaining = Balance.EVENT_VISIBLE_SECONDS
    }

    fun collectEvent(): EventOutcome? {
        if (!state.eventActive) return null
        state.eventActive = false
        state.eventsCaught++
        scheduleNextEvent()

        // Now and then, a rarer moment that hands you something outright.
        val specials = ArrayList<() -> EventOutcome>()
        cheapestUnhired()?.let { i -> specials += { talentPoach(i) } }
        cheapestOpenResearch()?.let { def -> specials += { breakthrough(def) } }
        if (specials.isNotEmpty() && random.nextDouble() < Balance.SPECIAL_EVENT_CHANCE) {
            return specials[random.nextInt(specials.size)]()
        }

        return when (random.nextInt(3)) {
            0 -> applyBoost(BoostType.HYPE)
            1 -> applyBoost(BoostType.OVERCLOCK)
            else -> {
                val grant = max(potentialPerSecond(withRush = false) * Balance.GRANT_SECONDS, Balance.GRANT_MINIMUM)
                earn(grant)
                EventOutcome(OutcomeKind.GRANT, "💰", "Compute Grant", "+${Fmt.number(grant, state.scientific)} parameters", paid = true)
            }
        }
    }

    /** The team member for the cheapest built kind of compute that has none yet. */
    private fun cheapestUnhired(): Int? = state.generators.indices
        .filter { state.generators[it].owned > 0 && !state.generators[it].automated }
        .minByOrNull { managerCost(it) }

    /** The cheapest research the lab could buy, affordable or not. */
    private fun cheapestOpenResearch(): UpgradeDef? = Upgrades.all.firstOrNull { def ->
        def.id !in state.upgrades && researchVisible(def)
    }

    private fun talentPoach(index: Int): EventOutcome {
        val gen = state.generators[index]
        gen.automated = true
        gen.running = true
        val def = Generators.all[index]
        return EventOutcome(OutcomeKind.TALENT, "🤝", "Talent Poach", "${def.managerName} joins for free to run your ${GoalBook.plural(def.name)}", index = index)
    }

    private fun breakthrough(def: UpgradeDef): EventOutcome {
        state.upgrades.add(def.id)
        return EventOutcome(OutcomeKind.BREAKTHROUGH, "💡", "Breakthrough", "${def.name} researched for free")
    }

    /** Starts a boost directly, as the daily grant's last step does. */
    fun startBoost(type: BoostType) {
        applyBoost(type)
    }

    private fun applyBoost(type: BoostType): EventOutcome {
        state.boost = type
        state.boostRemaining = boostDuration(type)
        val kind = if (type == BoostType.HYPE) OutcomeKind.HYPE else OutcomeKind.OVERCLOCK
        return EventOutcome(kind, type.icon, type.title, "${type.effect} for ${state.boostRemaining.toInt()}s")
    }

    // ---------------------------------------------------------------- prestige

    fun citationsForLifetime(lifetime: Double): Double = floor(
        citationGainMultiplier() * Balance.CITATION_SCALE *
            (max(lifetime, 0.0) / Balance.CITATION_BASE).pow(Balance.CITATION_POWER) + 1e-9,
    )

    /** Lifetime parameters at which [citations] in total have been earned. */
    fun lifetimeForCitations(citations: Double): Double = Balance.CITATION_BASE *
        (citations / (citationGainMultiplier() * Balance.CITATION_SCALE)).pow(1.0 / Balance.CITATION_POWER)

    /** Citations the player would gain by shipping the model right now. */
    fun pendingCitations(): Double =
        max(0.0, citationsForLifetime(paradigmEarnings()) - state.citationsClaimed)

    /** Parameters collected in this paradigm, which is what citations are earned from. */
    private fun paradigmEarnings(): Double = state.paradigmEarnings

    /** How many times larger all output would be after shipping now. 1.0 = no gain. */
    fun shipMultiplier(): Double {
        val now = citationMultiplier()
        val after = 1.0 + citationValue() * (state.citations + pendingCitations())
        return after / now
    }

    /** Parameters this paradigm needs before one more citation becomes available. */
    fun lifetimeForNextCitation(): Double =
        lifetimeForCitations(state.citationsClaimed + pendingCitations() + 1.0)

    /** Parameters this paradigm had when the current pending count was reached. */
    fun lifetimeForCurrentCitation(): Double =
        lifetimeForCitations(state.citationsClaimed + pendingCitations())

    /** Ships the model: banks pending citations and resets the lab. Returns citations gained. */
    fun prestige(): Double {
        val gained = pendingCitations()
        if (gained < 1.0) return 0.0
        state.citations += gained
        state.citationsClaimed += gained
        state.prestiges++
        if (state.fastestShip <= 0.0 || state.runSeconds < state.fastestShip) state.fastestShip = state.runSeconds
        resetLab(keepTeam = perkLevel(Perks.RETENTION) > 0)
        return gained
    }

    // ---------------------------------------------------------------- the end of a paradigm

    /** The Superintelligence project appears once a Dyson Swarm is built. */
    fun finalProjectUnlocked(): Boolean = state.finalDone || state.generators.last().owned > 0

    fun canFinishFinalProject(): Boolean =
        finalProjectUnlocked() && !state.finalDone && state.params >= Balance.FINAL_PROJECT_COST

    /** Spends the parameters and trains the superintelligence. */
    fun finishFinalProject(): Boolean {
        if (!canFinishFinalProject()) return false
        state.params -= Balance.FINAL_PROJECT_COST
        state.finalDone = true
        return true
    }

    /** Insights a paradigm shift would give now, at least one. */
    fun pendingInsights(): Int {
        val claimed = state.citationsClaimed + pendingCitations()
        return max(1, sqrt(claimed / Balance.INSIGHT_CITATIONS).toInt())
    }

    /**
     * Starts the game over in a new paradigm: lab, citations and perks are wiped, insights are
     * gained. Achievements, statistics and settings stay. Returns insights gained, or 0 if the
     * Superintelligence project is not finished.
     */
    fun paradigmShift(): Int {
        if (!state.finalDone) return 0
        val gained = pendingInsights()
        state.insights += gained
        state.paradigms++
        state.finalDone = false
        state.citations = 0.0
        state.citationsClaimed = 0.0
        state.citationsSpent = 0.0
        state.perks.clear()
        state.paradigmEarnings = 0.0
        resetLab(keepTeam = false)
        return gained
    }

    /** Back to one laptop: what shipping and a paradigm shift have in common. */
    private fun resetLab(keepTeam: Boolean) {
        state.params = 0.0
        state.runEarnings = 0.0
        state.runSeconds = 0.0
        for (gen in state.generators) {
            gen.owned = 0
            gen.progress = 0.0
            gen.running = false
            gen.rush = 0.0
            if (!keepTeam) gen.automated = false
        }
        state.generators[0].owned = 1
        for (i in 0 until perkLevel(Perks.HEAD_START)) {
            state.generators[i].owned = maxOf(state.generators[i].owned, Perks.HEAD_START_UNITS)
        }
        state.upgrades.clear()
        state.boost = null
        state.boostRemaining = 0.0
        goals.reset()
    }

    // ---------------------------------------------------------------- perks

    fun perkLevel(id: String): Int = state.perks[id] ?: 0

    /** Citations that can still be spent on perks. */
    fun availableCitations(): Double = max(0.0, state.citations - state.citationsSpent)

    /** Price of the next level of a perk, or null once it is maxed. */
    fun perkCost(id: String): Double? {
        val def = Perks.byId[id] ?: return null
        return def.costs.getOrNull(perkLevel(id))
    }

    fun buyPerk(id: String): Boolean {
        val cost = perkCost(id) ?: return false
        if (availableCitations() < cost) return false
        state.citationsSpent += cost
        state.perks[id] = perkLevel(id) + 1
        return true
    }

    /** The longest stretch of time away that still pays out. */
    fun maxOfflineSeconds(): Double =
        Balance.MAX_OFFLINE_SECONDS + perkLevel(Perks.NIGHT_SHIFT) * Perks.NIGHT_SHIFT_HOURS * 3600.0

    /** Scales goal rewards. */
    fun goalRewardMultiplier(): Double = Perks.grantMultiplier[perkLevel(Perks.GRANTS)]

    // ---------------------------------------------------------------- achievements

    /** Unlocks anything newly earned and returns it. */
    fun checkAchievements(): List<AchievementDef> {
        var unlocked: MutableList<AchievementDef>? = null
        for (def in Achievements.all) {
            if (def.id in state.achievements) continue
            if (def.isUnlocked(state)) {
                state.achievements.add(def.id)
                (unlocked ?: ArrayList<AchievementDef>().also { unlocked = it }).add(def)
            }
        }
        return unlocked ?: emptyList()
    }

    companion object {
        const val MAX_BULK_BUY = 100_000
    }
}
